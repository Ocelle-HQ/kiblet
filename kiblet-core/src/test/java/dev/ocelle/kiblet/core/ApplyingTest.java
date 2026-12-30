// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.kinds;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.Applying.NotNamed;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Sections 1 and 2 of the contract, through a desk. Apple has the kinds build and docs. */
class ApplyingTest {

    private static final List<String> NONE = List.of();

    private final DeskFixture desks = new DeskFixture();
    private final ProjectDesk apple = desks.apple;

    // Section 1

    @Test
    void anEmptyListIsNotNamedAndNothingIsSaid() {
        rule("docs only", "docs", "docs/**");

        assertApplying(NONE, NONE, Optional.empty(), Optional.empty(), "docs only");
    }

    @Test
    void kindsAndFilesThatCanBeUsedAreNamed() {
        rule("docs only", "docs", "docs/**");

        assertApplying(List.of("build"), List.of("src/a.c"), Optional.empty(), Optional.empty());
        assertApplying(List.of("build", "build"), List.of("src/a.c", "src/a.c"), Optional.empty(), Optional.empty());
    }

    @Test
    void with50KindsTheyAreNamedAndWith51NoneIs() {
        rule("docs only", "docs", "");

        assertApplying(Collections.nCopies(50, "build"), NONE, Optional.empty(), Optional.empty());
        assertApplying(Collections.nCopies(51, "build"), NONE, Optional.of(new NotNamed.TooMany(50)),
                Optional.empty(), "docs only");
        assertApplying(Collections.nCopies(51, "nope"), NONE, Optional.of(new NotNamed.TooMany(50)),
                Optional.empty(), "docs only");
    }

    @Test
    void with200FilesTheyAreNamedAndWith201NoneIs() {
        rule("docs only", "", "docs/**");

        assertApplying(NONE, Collections.nCopies(200, "src/a.c"), Optional.empty(), Optional.empty());
        assertApplying(NONE, Collections.nCopies(201, "src/a.c"), Optional.empty(),
                Optional.of(new NotNamed.TooMany(200)), "docs only");
    }

    @Test
    void aKindThatIsNotOnTheListMakesAllKindsCountAsNotNamed() {
        rule("docs only", "docs", "");

        for (var unknown : List.of("tests", "Build", "no such kind", "")) {
            assertApplying(List.of("build", unknown), NONE, unusable(1, unknown), Optional.empty(), "docs only");
        }
    }

    @Test
    void aFileThatCannotBeUsedMakesAllFilesCountAsNotNamed() {
        rule("docs only", "", "docs/**");
        var parts = "a/".repeat(50);
        var long1001 = "a".repeat(1_001);
        var bad = List.of("", "/", "/a", "a//b", "a//", ".", "./a", "a/..", "a\\b", "src/*.c", "a?.c", "a/{b",
                "~", "~/a", "C:/a", "c:a", "https://git.example/a.c", "src/...", ".../a",
                parts + "a", long1001, "a\u0000b", "a\rb", "a\u202Eb",
                "a\u200D\u200D\u200Db", "   ", "a\uD800");

        for (var file : bad) {
            var shown = file.length() > 200 ? file.substring(0, 200) : file;
            assertApplying(NONE, List.of("src/a.c", file), Optional.empty(), unusable(1, shown), "docs only");
        }
    }

    /** As sent, each would be left out by a rule for the file that is meant. */
    @Test
    void aFileWithSpaceAroundItOrALineNumberCannotBeUsed() {
        rule("java", "", "src/*.java");
        var bad = List.of(" src/A.java", "src/A.java ", "\tsrc/A.java", "src/A.java\n", "src/A.java\u00A0",
                "src/A.java /", "src/A.java:42", "src/A.java:42:7", "src/A.java:7/", "src/A.java:42-50",
                "src/A.java#L42", "src/A.java#L42-L50", "src/A.java:42,50", "src/a:42.java", "src/1:2.c",
                "src/A.java:L42", "src/A.java:foo", "src/A.java::foo", "src/A.java:", "src/A.java#42",
                "src/A.java#l42", "src/A.java(42)", "src/A.java(42:7)", "src/A.java(42-50)", "src/A.java[42]",
                "src/A.java(42)/", "src/A.java(L42)", "src/A.java[L42]", "src/A.java(l42-L50)", "src/A.java#main",
                "src/A.java#section-2", "src/A.java#", "src/A.java#main/");

        for (var file : bad) {
            assertApplying(NONE, List.of(file), Optional.empty(), unusable(1, file), "java");
        }
    }

    @Test
    void aFileWithSomethingAroundItOrBeforeItCannotBeUsed() {
        rule("java", "", "src/*.java");
        var bad = List.of("@src/A.java", "\"src/A.java\"", "'src/A.java'", "`src/A.java`", "'src/A.java",
                "src/A.java'", "file:src/A.java", "<src/A.java>", "\u2018src/A.java\u2019", "\u201Csrc/A.java\u201D",
                "(src/A.java)", "[src/A.java]", "(A.java)", "(src/(x)/[y]/A.java)", "(src/)");

        for (var file : bad) {
            assertApplying(NONE, List.of(file), Optional.empty(), unusable(1, file), "java");
        }
    }

    /** Taken as one file, rules for {@code **}{@code /*.java} would be missing without a word. */
    @Test
    void severalFilesInOneEntryCannotBeUsed() {
        rule("java", "", "**/*.java");
        var bad = List.of("src/A.java\ndocs/a.md", "src/A.java\r\ndocs/a.md", "src/A.java\tdocs/a.md",
                "src/A.java, docs/a.md", "src/A.java,\u00A0docs/a.md", "src/A.java,docs/a.md", "src/A.java;docs/a.md",
                "src/A.java docs/a.md", "src/A.java\u00A0docs/a.md", "src/A.java\u3000docs/a.md", "My Docs/a.md",
                "src/A.java|docs/a.md", "src/A.java:docs/a.md",
                "src/A.java\u3001docs/a.md", "src/A.java\uFF0Cdocs/a.md", "src/A.java\uFF1Bdocs/a.md",
                "src/A.java\uFF1Adocs/a.md",
                "src/A.java\u200B", "src/A.java\u200D",
                "src/A.java\uFE0F", "src/A\u200Cb.java",
                // These draw nothing, although Unicode calls them neither space nor ignorable.
                "src/A.java\u2800", "src/A.java\uD81B\uDFE4", "src/A.java\uD834\uDD59");

        for (var file : bad) {
            assertApplying(NONE, List.of(file), Optional.empty(), unusable(1, file), "java");
        }
    }

    @Test
    void aSignThatNamesNoLineCanBeUsed() {
        rule("java", "", "src/*.java");

        for (var file : List.of("src/42", "42", "src/C#/Lines.cs", "src/L42", "L42", "#L", "4#L/2", "src/#a",
                "src/(42)/a.c", "src/f(x)", "src/()", "it's/a.c", "app/(group)/[id]/page.tsx",
                "packages/@scope/x.ts", "C#/A.cs", "src/C#", "src/#a", "a#b", "src/a#b/c.ts", "src/a#b.c",
                "(group)/page.tsx", "(group)", "(group)/", "(group)/[id]", "(group)/(sub)/", "[id]/page.tsx",
                "src/f(L)", "it\u2019s/a.c")) {
            assertApplying(NONE, List.of(file, "src/A.java"), Optional.empty(), Optional.empty(), "java");
        }
    }

    @Test
    void theFilesAtTheEdgeCanBeUsed() {
        rule("docs only", "", "docs/**");
        var fine = List.of("src/a.c", "src/", "a".repeat(998) + ".c", "a/".repeat(49) + "a.c",
                "a/".repeat(50), "\uD83D\uDE00".repeat(998) + ".c", "a~/x.c", "a.../x.c",
                "src/[id]/(x)}.c");

        for (var file : fine) {
            assertApplying(NONE, List.of(file, "src/a.c"), Optional.empty(), Optional.empty());
        }
    }

    @Test
    void theFirstThreeAreShownCutAfter200CharactersAndAllAreCounted() {
        var faces = "\uD83D\uDE00".repeat(201);

        var applying = apple.rulesFor(new Work(List.of("x".repeat(201), "build", "y", faces, "z"),
                List.of("*" + "x".repeat(199), "a.c", "/", faces + "*", "/")));

        assertEquals(Optional.of(new NotNamed.Unusable(
                List.of("x".repeat(200), "y", "\uD83D\uDE00".repeat(200)), 4)), applying.kindsNotNamed());
        assertEquals(Optional.of(new NotNamed.Unusable(
                List.of("*" + "x".repeat(199), "/", "\uD83D\uDE00".repeat(200)), 4)), applying.filesNotNamed());
    }

    @Test
    void aNullListOrEntryIsRefused() {
        var withNull = Arrays.asList("a", null);

        assertThrows(NullPointerException.class, () -> new Work(null, NONE));
        assertThrows(NullPointerException.class, () -> new Work(NONE, null));
        assertThrows(NullPointerException.class, () -> new Work(withNull, NONE));
        assertThrows(NullPointerException.class, () -> new Work(NONE, withNull));
        assertThrows(NullPointerException.class, () -> apple.rulesFor(null));
    }

    // Section 2

    @Test
    void aRuleThatNamesNeitherIsAlwaysGiven() {
        rule("always", "", "");

        assertGiven(List.of("build"), List.of("src/a.c"), "always");
        assertGiven(NONE, NONE, "always");
    }

    @Test
    void aRuleWithKindsOnlyIsGivenByAKind() {
        rule("kinds", "docs", "");

        assertGiven(List.of("build", "docs"), List.of("src/a.c"), "kinds");
        assertGiven(NONE, List.of("src/a.c"), "kinds");
        assertGiven(List.of("build"), NONE);
        assertGiven(List.of("build"), List.of("src/a.c"));
    }

    @Test
    void aRuleWithPathsOnlyIsGivenByAFile() {
        rule("paths", "", "docs/**");

        assertGiven(List.of("build"), List.of("src/a.c", "docs/a.md"), "paths");
        assertGiven(List.of("build"), NONE, "paths");
        assertGiven(NONE, List.of("src/a.c"));
        assertGiven(List.of("build"), List.of("src/a.c"));
    }

    @Test
    void theSameTextWithOtherPathsCountsOnlyAfterANewYes() {
        var rule = rule("paths", "", "docs/**");
        var moved = apple.proposeVersion(rule.rule(), content("paths", IN_APPLE, "", "src/**"));

        assertGiven(NONE, List.of("docs/a.md"), "paths");
        assertGiven(NONE, List.of("src/a.c"));

        desks.yes(moved);
        assertGiven(NONE, List.of("docs/a.md"));
        assertGiven(NONE, List.of("src/a.c"), "paths");
    }

    @Test
    void aRuleWithBothIsGivenByAKindOrAFile() {
        rule("both", "docs", "docs/**");

        assertGiven(List.of("docs"), List.of("src/a.c"), "both");
        assertGiven(List.of("build"), List.of("docs/a.md"), "both");
        assertGiven(NONE, List.of("src/a.c"), "both");
        assertGiven(List.of("build"), NONE, "both");
        assertGiven(List.of("build"), List.of("src/a.c"));
    }

    @Test
    void aKindThatTheProjectDoesNotHaveCannotBeJudged() {
        desks.inForce("unknown", EVERYWHERE);
        var rule = desks.owner.proposeRule(content("elsewhere", EVERYWHERE, "tests", ""));
        desks.yes(rule);

        assertGiven(List.of("build"), List.of("src/a.c"), "unknown", "elsewhere");
    }

    @Test
    void aRuleWithOneKnownAndOneUnknownKindIsGiven() {
        desks.yes(desks.owner.proposeRule(DeskFixture.withKinds(content("mixed", EVERYWHERE, "", ""),
                "docs", "tests")));

        assertGiven(List.of("build"), List.of("src/a.c"), "mixed");
    }

    @Test
    void aPathThatCanBeSeveralPatternsHidesNoRule() {
        rule("lines", "", "*.java\n*.kt");
        rule("spaces", "", "src/** lib/**");
        rule("semicolon", "", "src/**;lib/**");
        rule("go", "", "src/...");
        rule("one", "", "src/**");

        assertGiven(NONE, List.of("lib/A.kt"), "lines", "spaces", "semicolon", "go");
    }

    @Test
    void theRulesKeepTheirOrderAndAnotherProjectsRuleNeverComes() {
        rule("first", "", "docs/**");
        rule("second", "docs", "");
        desks.inForce("banana", IN_BANANA);
        desks.owner.proposeRule(content("waits", IN_APPLE, "", ""));

        var applying = apple.rulesFor(new Work(NONE, NONE));

        assertEquals(apple.rules(), applying.rules());
        assertEquals(kinds("build", "docs"), applying.kinds());
    }

    @Test
    void aPublicProjectGetsOnlyWhatIsReleased() {
        desks.released(rule("released", "", "docs/**"));
        rule("private", "", "docs/**");
        desks.released(rule("other files", "", "lib/**"));
        desks.setPublic(APPLE, true);

        assertGiven(NONE, List.of("docs/a.md"), "released");
    }

    @Test
    void anUnknownProjectIsRefused() {
        var nowhere = new Kiblet(new MemoryStore(), () -> DeskFixture.NOW, UUID::randomUUID)
                .forProject(DeskFixture.NOWHERE, DeskFixture.ROBOT);
        var work = new Work(NONE, NONE);

        var refused = assertThrows(Refused.class, () -> nowhere.rulesFor(work));

        assertEquals(new Reason.UnknownProject(DeskFixture.NOWHERE), refused.reason());
    }

    /** A rule of apple in force; an empty kind or path means none. */
    private Proposal rule(String text, String kind, String path) {
        return desks.yes(desks.owner.proposeRule(content(text, IN_APPLE, kind, path)));
    }

    private static Content content(String text, Reach reach, String kind, String path) {
        var content = new Content(text, "because", Priority.P0, reach, Set.of(),
                path.isEmpty() ? Set.of() : Set.of(path), List.of());
        if (kind.isEmpty()) {
            return content;
        }
        // A rule for all projects may name a kind that a project does not have.
        return DeskFixture.withKinds(content, kind);
    }

    private static Optional<NotNamed> unusable(int count, String... first) {
        return Optional.of(new NotNamed.Unusable(List.of(first), count));
    }

    private void assertGiven(List<String> kinds, List<String> files, String... texts) {
        assertEquals(Set.of(texts), Set.copyOf(texts(apple.rulesFor(new Work(kinds, files)))));
    }

    private void assertApplying(List<String> kinds, List<String> files, Optional<NotNamed> kindsNotNamed,
            Optional<NotNamed> filesNotNamed, String... texts) {
        var applying = apple.rulesFor(new Work(kinds, files));

        assertEquals(kindsNotNamed, applying.kindsNotNamed(), "kinds " + kinds);
        assertEquals(filesNotNamed, applying.filesNotNamed(), "files " + files);
        assertEquals(List.of(texts), texts(applying), "rules for " + kinds + " " + files);
    }

    private static List<String> texts(Applying applying) {
        return applying.rules().stream().map(rule -> rule.content().text()).toList();
    }
}
