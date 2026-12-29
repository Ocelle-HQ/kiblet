// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Search words are built from parts, because the rules also read this file. */
class RepositoryRulesTest {

    private static final String LICENCE = "// SPDX-License-Identifier: EUPL-1.2\n";
    private static final String WRAPPER = "gradle/wrapper/gradle-wrapper.properties";
    private static final String WORKFLOW = ".github/workflows/ci.yml";
    private static final String HASH = "0123456789abcdef0123456789abcdef01234567";
    private static final String SUPPRESS = "Suppress" + "Warnings";
    private static final String GENERATED = "Gener" + "ated";

    @TempDir
    Path root;

    private final List<String> paths = new ArrayList<>();

    @BeforeEach
    void aGoodWrapper() throws IOException {
        write(WRAPPER, "distributionSha256Sum=" + "0a".repeat(32) + "\n");
    }

    // Java files

    @Test
    void aGoodJavaFilePasses() throws IOException {
        write("A.java", LICENCE + "/** {@link Gen} is not an annotation. */ @Override class A { Object g = " + GENERATED + ".class; }");
        assertGood();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "class A { }", "\n// SPDX-License-Identifier: EUPL-1.2\n",
            " // SPDX-License-Identifier: EUPL-1.2\n", "// SPDX-License-Identifier: EUPL-1.2 or later\n",
            "\ufeff// SPDX-License-Identifier: EUPL-1.2\n", "// SPDX-License-Identifier: MIT\n"})
    void theFirstLineMustBeTheLicence(String text) throws IOException {
        write("src/A.java", text);
        assertBad("src/A.java: the first line is not");
    }

    @Test
    void aSuppressionIsFound() throws IOException {
        for (var use : List.of("@" + SUPPRESS + "(\"all\")", "@java.lang." + SUPPRESS + "(\"all\")", "// NO" + "SONAR",
                // Java reads a unicode escape like the letter itself.
                "@Suppress\\uu0057" + "arnings(\"all\")",
                // Java ignores some characters in names, such as the soft hyphen.
                "@Suppress\u00ad" + "Warnings(\"all\")")) {
            write("A.java", LICENCE + use + "\nclass A { }");
            assertBad("A.java: contains");
        }
    }

    @Test
    void anAnnotationThatHidesCodeFromCoverageIsFound() throws IOException {
        for (var use : List.of("@" + GENERATED, "@javax.annotation.processing." + GENERATED + "(\"x\")",
                "@ jakarta . annotation\n. " + GENERATED, "@/* why */" + GENERATED, "@// why\n" + GENERATED,
                "@Outer." + GENERATED, "@Lombok" + GENERATED, "@/*/ why */" + GENERATED, "@// why\r" + GENERATED,
                // Java ignores U+0000 in a name, and reads no escape after a second backslash.
                "@Gener\\u0000" + "ated", "@/* \\\\u002a/ */" + GENERATED,
                // javac does read one here, because the first backslash is itself an escape.
                "@/* \\u005c\\\\u002a/" + GENERATED,
                // An ignored character does not vanish outside a name, so this comment goes on.
                "@/* *\u0000/ why */" + GENERATED)) {
            write("A.java", LICENCE + use + " class A { }");
            assertBad("A.java: uses an annotation");
        }
    }

    @Test
    void aJavaFileThatCannotBeReadIsAFinding() throws IOException {
        write("A.java", LICENCE);
        Files.write(root.resolve("A.java"), (LICENCE + "// \u00e4").getBytes(StandardCharsets.ISO_8859_1));
        assertBad("A.java: cannot be read");
        // javac reads the escapes after half of a surrogate pair in its own way, so such a file is refused.
        write("A.java", LICENCE + "@/* \\ud800\\\\u002a/" + GENERATED + " class A { }");
        assertBad("A.java: cannot be read: java.lang.IllegalArgumentException: half of a surrogate pair");
    }

    @Test
    void everyBadFileIsNamed() throws IOException {
        write("A.java", "");
        write("b/B.java", LICENCE + "// NO" + "SONAR");
        assertEquals(2, findings().size(), findings().toString());
    }

    @Test
    void aDeletedFileIsSkipped() {
        paths.add("Gone.java");
        assertGood();
    }

    // Workflows and actions

    @Test
    void pinnedAndLocalActionsPass() throws IOException {
        write(WORKFLOW, """
                on: {push: , workflow_dispatch: }
                env: {NUMBER: 1, RATIO: 0.5, DAY: 2026-12-28, YES: true}
                # uses: someone/action@v1
                jobs:
                  shared:
                    uses: ./.github/workflows/shared.yml
                  other:
                    uses: someone/repo/.github/workflows/x.yml@%1$s
                  build:
                    steps:
                      - run: "echo uses: someone/action@v1"
                      - uses: someone/action@%1$s # v1
                      - {uses: 'someone/action/path@%1$s'}
                """.formatted(HASH));
        assertGood();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "uses: someone/action@v1",
            "uses: 'someone/action@v1'",
            "\"uses\": \"someone/action@v1\"",
            "{uses: someone/action@v1}",
            "uses   : someone/action@v1",
            "uses: someone/action@main",
            "uses: someone/action@0123456",
            "uses: someone/action@0123456789ABCDEF0123456789ABCDEF01234567",
            "uses: someone/action@0123456789abcdef0123456789abcdef012345678",
            "uses: someone/action@v1 # 0123456789abcdef0123456789abcdef01234567",
            "uses: someone/action",
            "uses: docker://alpine:3",
            "uses: ../action",
            "uses:",
            "uses: [someone/action@v1]",
            "{uses: someone/action@v1, uses: ./local}",
            "!!pairs [uses: someone/action@v1]",
            "!!set {uses: someone/action@v1}"})
    void anActionThatIsNotPinnedIsFound(String step) throws IOException {
        write(WORKFLOW, "jobs:\n  build:\n    steps:\n      - " + step + "\n");
        assertBad(WORKFLOW + ": ");
    }

    @Test
    void aReusableWorkflowMustBePinnedToo() throws IOException {
        write(WORKFLOW, "jobs:\n  build:\n    uses: someone/repo/.github/workflows/x.yml@v1\n");
        assertBad(WORKFLOW + ": 'someone/repo/.github/workflows/x.yml@v1' is not pinned");
    }

    @ParameterizedTest
    @ValueSource(strings = {".github/workflows/ci.yaml", "action.yml", "action.yaml",
            ".github/actions/setup/action.yml", "tools/a/b/action.yaml"})
    void everyWorkflowAndActionFileIsRead(String path) throws IOException {
        write(path, "runs:\n  steps:\n    - uses: someone/action@v1\n");
        assertBad(path + ": 'someone/action@v1' is not pinned");
    }

    @ParameterizedTest
    @ValueSource(strings = {"jobs: [", "a: 1\n---\nuses: someone/action@v1\n", "a: !!java.net.URL [http://localhost]"})
    void aWorkflowThatIsNotReadableYamlIsAFinding(String text) throws IOException {
        write(WORKFLOW, text);
        assertBad(WORKFLOW + ": is not readable YAML");
    }

    @Test
    void otherYamlFilesAreNotRead() throws IOException {
        write("docs/example.yml", "uses: someone/action@v1");
        write(".github/dependabot.yml", "uses: someone/action@v1");
        assertGood();
    }

    // Wrapper

    @ParameterizedTest
    @ValueSource(strings = {"", "#distributionSha256Sum=0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a",
            "distributionSha256Sum=", "distributionSha256Sum=0a0a",
            "distributionSha256Sum=xa0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a0a", "a=\\u00"})
    void aWrapperWithoutChecksumIsFound(String text) throws IOException {
        paths.clear();
        write(WRAPPER, text);
        assertBad(WRAPPER + ": ");
    }

    @Test
    void aListWithoutTheWrapperIsAFinding() {
        paths.clear();
        assertBad(WRAPPER + ": is not in the list of files");
    }

    @Test
    void aDeletedWrapperIsAFinding() throws IOException {
        Files.delete(root.resolve(WRAPPER));
        assertBad(WRAPPER + ": cannot be read");
    }

    private void write(String path, String text) throws IOException {
        var file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
        if (!paths.contains(path)) {
            paths.add(path);
        }
    }

    private List<String> findings() {
        return RepositoryRules.findings(root, paths);
    }

    private void assertGood() {
        assertEquals(List.of(), findings());
    }

    private void assertBad(String start) {
        var findings = findings();
        assertEquals(1, findings.size(), findings.toString());
        assertTrue(findings.getFirst().startsWith(start), findings.toString());
    }
}
