// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Applies the rules to this repository: committed files and new ones. */
class RepositoryTest {

    @TempDir
    Path temp;

    @Test
    void theRepositoryFollowsItsRules() throws Exception {
        var root = Path.of(System.getProperty("rootDir"));
        var findings = RepositoryRules.findings(root, files(root));
        assertEquals(0, findings.size(), () -> "\n" + String.join("\n", findings) + "\n");
    }

    /** Sonar silently skips a module that is missing here. */
    @Test
    void sonarKnowsEverySourceFolder() throws Exception {
        var root = Path.of(System.getProperty("rootDir"));
        var sonar = new Properties();
        try (var reader = Files.newBufferedReader(root.resolve("sonar-project.properties"))) {
            sonar.load(reader);
        }
        var folders = files(root).stream()
                .filter(file -> file.matches("[^/]+/src/[^/]+/java/.+\\.java"))
                .map(file -> file.substring(0, file.indexOf("/java/") + "/java".length()))
                .collect(Collectors.toCollection(TreeSet::new));
        var listed = new TreeSet<>(List.of((sonar.getProperty("sonar.sources") + "," + sonar.getProperty("sonar.tests")).split(",")));
        assertEquals(folders, listed);
        for (var folder : folders) {
            var module = folder.substring(0, folder.indexOf('/'));
            var isMain = folder.endsWith("/src/main/java");
            assertTrue(sonar.getProperty(isMain ? "sonar.java.binaries" : "sonar.java.test.binaries")
                    .contains(module + "/build/classes/java/"), folder);
            assertTrue(sonar.getProperty(isMain ? "sonar.java.libraries" : "sonar.java.test.libraries")
                    .contains(module + "/build/sonar-libraries/"), folder);
            assertTrue(!isMain || sonar.getProperty("sonar.coverage.jacoco.xmlReportPaths")
                    .contains(module + "/build/reports/jacoco/"), folder);
        }
    }

    private List<String> files(Path root) throws IOException, InterruptedException {
        var errors = temp.resolve("errors");
        var git = new ProcessBuilder("git", "ls-files", "-z", "--cached", "--others", "--exclude-standard")
                .directory(root.toFile()).redirectError(errors.toFile()).start();
        var names = git.getInputStream().readAllBytes();
        assertEquals(0, git.waitFor(), () -> "git ls-files failed: " + read(errors));
        // This decoder refuses broken UTF-8. A repaired name would look like a deleted file.
        return List.of(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(names)).toString().split("\0"));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            return e.toString();
        }
    }
}
