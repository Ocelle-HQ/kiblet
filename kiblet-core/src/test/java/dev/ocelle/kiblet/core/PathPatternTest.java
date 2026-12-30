// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class PathPatternTest {

    private record Row(String pattern, String file, boolean matches, String rule) {}

    /** The table of section 3 of the contract, in its order. */
    private static final List<Row> TABLE = List.of(
            yes("src/**", "src/a/B.java", "1"),
            no("src/**", "src2/A.java", "1"),
            yes("src/*.java", "src/A.java", "1"),
            no("src/*.java", "src/a/C.java", "1"),
            yes("docs/**/x.md", "docs/x.md", "1"),
            yes("a/**/b/**/c.txt", "a/x/b/y/z/c.txt", "1"),
            no("a/**/b/**/c.txt", "a/x/y/c.txt", "1"),
            yes("a*b.txt", "axxbyb.txt", "1"),
            yes("a*.c", "a.c", "1"),
            yes("**", "a", "1"),
            yes("src/**.java", "src/a/B.java", "1"),
            yes("**/*.ts,**/*.tsx", "src/a.ts", "comma"),
            yes("src/*.{ts,tsx},lib/*.js", "lib/a.js", "comma"),
            yes("src/** lib/**", "lib/a.c", "several"),
            yes("src/*.java\nsrc/*.kt", "src/a.kt", "several"),
            yes("src/**;lib/**", "lib/a.c", "several"),
            yes("My Docs/**", "src/a.c", "several"),
            yes("src/api /**", "lib/x.ts", "several"),
            yes("src/**|lib/**", "lib/a.c", "several"),
            yes("src/**:lib/**", "lib/a.c", "several"),
            yes("@(a/b|c)/x.ts", "c/x.ts", "several"),
            yes("\"src/**\"", "src/a.c", "around"),
            yes("`src/**`", "src/a.c", "around"),
            yes("'src/**'", "src/a.c", "around"),
            yes("@src/**", "src/a.c", "around"),
            yes("file:src/**", "src/a.c", "around"),
            yes("src/A.java#L42", "src/A.java", "place"),
            yes("docs/guide.md#limits", "docs/guide.md", "place"),
            yes("~/src/**", "src/a.c", "around"),
            yes("<src/**>", "src/a.c", "around"),
            no("packages/@scope/**", "packages/other/x.ts", "1"),
            no("app/(group)/**", "lib/x.ts", "6"),
            no("app/[id]/**", "lib/x.ts", "6"),
            yes("src/...", "lib/a.go", "..."),
            no("src/a.../x.go", "lib/a.go", "..."),
            yes("{src,**}/x.ts", "a/b/x.ts", "1"),
            yes(".github/**", ".github/workflows/ci.yml", "1"),
            yes("*.java", "a/b/C.java", "2"),
            no("*.java", "a/b/C.kt", "2"),
            yes("README.md", "docs/README.md", "2"),
            yes("**/*.java", "C.java", "1"),
            yes("src", "src/a/B.java", "2, 3"),
            yes("src/main", "src/main/a.txt", "3"),
            no("src/main", "src/main.txt", "3"),
            no("src/a", "src/ab/C.java", "3"),
            yes("src/*", "src/a/B.java", "3"),
            yes("src/api/**", "src/", "4"),
            yes("src/api/**", "src", "4"),
            no("src/api/**", "docs/", "4"),
            yes(".github/workflows/*.yml", ".github", "4"),
            no("src/*.java", "src/Makefile", "4"),
            yes("Makefile", "Makefile", "2"),
            yes("SRC/App.java", "src/app.java", "5"),
            yes("src/*.{js,ts}", "src/a.ts", "6"),
            no("src/*.{js,ts}", "docs/a.ts", "6"),
            yes("app/[id]/page.tsx", "app/[id]/page.tsx", "6"),
            yes("{src,lib}/**", "lib/a.c", "6"),
            yes("docs/über.md", "docs/x.md", "6"),
            no("app/(tabs)/_layout.tsx", "app/lib/y.py", "6"),
            no("packages/{a,b}/src/*.ts", "docs/x.ts", "6"),
            yes("src\\main\\*.java", "src/main/A.java", "7"),
            yes("src\\main/A.java", "src/main/A.java", "7"),
            yes("!**/*.test.ts", "a.js", "7"),
            yes("{a,{b}/c,d}/x.txt", "a/x.txt", "7"),
            yes("{src/a,lib/b}/c.txt", "lib/b/c.txt", "7"),
            no("lib/{a/b,c}/d.txt", "src/c/d.txt", "7"));

    /** Cases that the table does not show; each has the number of its rule too. */
    private static final List<Row> MORE = List.of(
            yes("a,b/{x", "other.txt", "comma"),
            yes("{a,b", "other.txt", "comma"),
            yes("a},{b", "other.txt", "comma"),
            yes("{a,{b,c}", "other.txt", "comma"),
            yes("(a,b)/x", "other.txt", "comma"),
            yes("src/{a,b", "other.txt", "comma"),
            yes("*.java\n*.kt", "a.kt", "several"),
            yes("**/*.java **/*.kt", "a.kt", "several"),
            yes("**/*.java\r\n**/*.kt", "a.kt", "several"),
            yes("**/*.java\t**/*.kt", "a.kt", "several"),
            yes("**/*.java;**/*.kt", "a.kt", "several"),
            yes("**/*.java\u00A0**/*.kt", "a.kt", "several"),
            yes("**/*.java\u3000**/*.kt", "a.kt", "several"),
            yes("src/**\u2800lib/**", "lib/a.kt", "several"),
            yes("src/**\u200Dlib/**", "lib/a.kt", "several"),
            yes("src/{a, b}/x.c", "other.txt", "several"),
            yes(".../x.go", "a.c", "..."),
            yes("src/.../x.go", "a.c", "..."),
            no("src/..../x.go", "a.c", "..."),
            yes("conf.d/x/*.c", "conf.d/", "4"),
            no("conf.d/x/*.c", "conf.d", "4"),
            yes("src/a**", "src/b/c.txt", "1"),
            yes("src/{a}**", "src/b/c.txt", "1"),
            yes("src/*", "src/.env", "1"),
            no("*a*b", "xbxa.c", "1"),
            yes("x/a*b*c*d.e", "x/aXbYcZd.e", "1"),
            yes("x/a**b*", "x/z.c", "1"),
            no("x/a*bb*c", "x/ab.c", "1"),
            no("x/ab*ba", "x/aba", "1"),
            no("x/abc*", "x/abd", "1"),
            no("x/*abc", "x/abd", "1"),
            yes("docs/a.md", "docs/", "4"),
            yes(".env", "a/.envrc", "4"),
            no(".env", "a/.envrc.txt", "4"),
            no("src/a.txt", ".hidden.d/a.txt", "4"),
            no("src/*.java", "SRC/a.kt", "5"),
            yes("src/ü*", "SRC/x", "6"),
            yes(" src/x.c", "other.txt", "several"),
            yes("src\t/x.c", "other.txt", "several"),
            yes("src/a?.c", "src/zzz.c", "6"),
            yes("src/a].c", "src/zzz.c", "6"),
            yes("lib/a{,b}/x.c", "lib/c/d/y.h", "7"),
            yes("lib/a{b,,c}/x.c", "lib/c/d/y.h", "7"),
            yes("lib/a{b,}/x.c", "lib/c/d/y.h", "7"),
            yes("lib/a{b/x.c", "lib/c/d/y.h", "7"),
            yes("lib/a)b/x.c", "lib/c/d/y.h", "7"),
            yes("lib/{(})/x.c", "lib/c/d/y.h", "7"),
            yes("lib/(a/b)/x.c", "lib/c/d/y.h", "7"),
            yes("lib/a|b/x.c", "src/c.h", "several"),
            yes("src/{a|b}/x.c", "lib/c.h", "several"),
            yes("src/[a:b]/x.c", "lib/c.h", "several"),
            yes("'src/**", "src/a.c", "around"),
            yes("src/**'", "lib/a.c", "around"),
            no("it's/**", "lib/a.c", "1"),
            yes("src/A.java#42", "src/A.java", "place"),
            yes("src/A.java#l42", "src/A.java", "place"),
            yes("src/A.java#", "src/A.java", "place"),
            yes("src/*.java#main", "src/A.java", "place"),
            yes("src/A#b.java#main", "src/A#b.java", "place"),
            no("src/C#/**", "lib/a.c", "1"),
            no("C#/A.cs", "lib/a.c", "1"),
            no("src/#a", "lib/a.c", "1"),
            no("src/a#b/c.ts", "lib/a.c", "1"),
            no("src/a.b/c#d", "lib/a.c", "1"),
            no("src/a#b.c", "lib/a.c", "1"),
            yes("\u2018src/**\u2019", "src/a.c", "around"),
            yes("\u201Csrc/**\u201D", "src/a.c", "around"),
            yes("src/**\u3001lib/**", "lib/a.c", "several"),
            yes("src/**\uFF0Clib/**", "lib/a.c", "several"),
            yes("src/**\uFF1Blib/**", "lib/a.c", "several"),
            yes("src/**\uFF1Alib/**", "lib/a.c", "several"),
            no("src/it\u2019s/a.c", "lib/a.c", "6"),
            no("src/v[0-9]", "lib/a.c", "6"));

    private static final Duration TOO_SLOW = Duration.ofSeconds(10);

    @Test
    void everyRowOfTheTable() {
        assertRows(TABLE);
    }

    @Test
    void casesBesideTheTable() {
        assertRows(MORE);
    }

    @Test
    void oneOfSeveralPatternsIsEnough() {
        var pattern = PathPattern.of(List.of("src/**", "docs/**"));

        assertTrue(pattern.matches(PathPattern.Target.of("docs/a.md")));
        assertFalse(pattern.matches(PathPattern.Target.of("lib/a.c")));
    }

    @Test
    void patternsOfMoreThan4000CharactersInAllMatchEveryFile() {
        var file = PathPattern.Target.of("lib/a.c");
        var half = "src/" + "a".repeat(1_996);

        assertFalse(PathPattern.of(List.of(half, half.replace("src", "doc"))).matches(file));
        assertTrue(PathPattern.of(List.of(half, half.replace("src", "docs"))).matches(file));
    }

    /**
     * The most that a request may name against the longest patterns, then one more of each, which counts as not
     * named or matches every file.
     */
    @Test
    void theWorstCaseEndsInTime() {
        assertInTime(4_000, 50, 200, 1_000);
        assertInTime(4_001, 50, 200, 1_000);
        assertInTime(4_000, 51, 200, 1_000);
        assertInTime(4_000, 50, 201, 1_000);
        assertInTime(4_000, 50, 200, 1_001);
    }

    private static void assertInTime(int characters, int parts, int files, int length) {
        // One long name, against long texts between two stars that it nearly holds.
        var longName = measure(files, "a".repeat(length - 2) + ".c",
                IntStream.range(0, 8).mapToObj(number -> "*" + "a".repeat(characters / 8 - 4) + "b" + number + "*")
                        .toList());
        // As many names as a file may have, against one pattern with as many parts as fit, and against many.
        var deep = "a/".repeat(parts - 1);
        var deepName = deep + "a".repeat(length - deep.length() - 2) + ".c";
        var manyParts = measure(files, deepName,
                List.of("**/a/".repeat(characters / 5 - 1) + "b".repeat(5 + characters % 5)));
        var manyPatterns = measure(files, deepName, IntStream.range(0, 50)
                .mapToObj(number -> "**/*" + "a".repeat(characters / 50 - 7) + (10 + number) + "*").toList());
        System.out.println("worst case, " + characters + " characters, " + parts + " parts, " + files
                + " files of " + length + ": " + longName.toMillis() + " ms, " + manyParts.toMillis() + " ms, "
                + manyPatterns.toMillis() + " ms");
        for (var time : List.of(longName, manyParts, manyPatterns)) {
            assertTrue(time.compareTo(TOO_SLOW) < 0, time.toString());
        }
    }

    private static Duration measure(int files, String file, List<String> paths) {
        var content = new Content("a", "b", null, new Reach.AllProjects(), Set.of(), Set.copyOf(paths), List.of());
        var rule = new GivenRule(new RuleId(new UUID(0, 1)), new VersionId(new UUID(0, 2)), 1, content);
        var work = new Work(List.of(), Collections.nCopies(files, file));

        var start = System.nanoTime();
        Applying.of(work, Set.of(), List.of(rule));
        return Duration.ofNanos(System.nanoTime() - start);
    }

    private static void assertRows(List<Row> rows) {
        var checks = new ArrayList<Executable>();
        for (var row : rows) {
            checks.add(() -> assertEquals(row.matches(),
                    PathPattern.of(List.of(row.pattern())).matches(PathPattern.Target.of(row.file())),
                    "rule " + row.rule() + ": " + row.pattern() + " and " + row.file()));
        }
        assertAll(checks);
    }

    private static Row yes(String pattern, String file, String rule) {
        return new Row(pattern, file, true, rule);
    }

    private static Row no(String pattern, String file, String rule) {
        return new Row(pattern, file, false, rule);
    }
}
