// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** A repeat of a closed proposal is found by this value, without its text. */
class ContentDigestTest {

    private static final Reach EVERYWHERE = new Reach.AllProjects();
    private static final Set<String> KINDS = Set.of("java", "docs");
    private static final Set<String> PATHS = Set.of("src/*.java", "docs/**");
    private static final Content CONTENT = content("First line.\nSecond line.\u00A0", EVERYWHERE, KINDS, PATHS);

    private static Content content(String text, Reach reach, Set<String> kinds, Set<String> paths) {
        return new Content(text, "because", Priority.P0, reach,
                kinds.stream().map(WorkKind::new).collect(Collectors.toSet()), paths, List.of());
    }

    private static String digest(String text, Set<String> kinds, Set<String> paths) {
        return content(text, EVERYWHERE, kinds, paths).digest();
    }

    /** Databases hold this value. If it changes, a repeat of what they hold is not found any more. */
    @Test
    void theValueNeverChanges() {
        assertEquals("fc63121a-2f8c-3b58-a045-e046bd458807", CONTENT.digest());
    }

    @Test
    void whiteSpaceAroundTheTextAndTheFormOfItsLineEndsDoNotCount() {
        for (var text : List.of(" \n\tFirst line.\r\nSecond line.\u00A0", "First line.\nSecond line.\u00A0 \r\n",
                "\u3000First line.\nSecond line.\u00A0\u2003")) {
            assertEquals(CONTENT.digest(), digest(text, KINDS, PATHS), text);
        }
        assertNotEquals(CONTENT.digest(), digest("First line.\nSecond line.", KINDS, PATHS),
                "a no-break space is not cut off");
    }

    @Test
    void textReachKindsAndPathsCount() {
        var digests = List.of(CONTENT.digest(), digest("Another line.", KINDS, PATHS),
                content(CONTENT.text(), new Reach.OneProject(new ProjectId("apple")), KINDS, PATHS).digest(),
                content(CONTENT.text(), new Reach.OneProject(new ProjectId("banana")), KINDS, PATHS).digest(),
                digest(CONTENT.text(), Set.of("java"), PATHS), digest(CONTENT.text(), KINDS, Set.of("docs/**")));
        assertEquals(digests.size(), new HashSet<>(digests).size(), digests::toString);
    }

    @Test
    void reasonPriorityAndLinksDoNotCount() {
        assertEquals(CONTENT.digest(), new Content(CONTENT.text(), "another reason", Priority.P2, CONTENT.reach(),
                CONTENT.kinds(), CONTENT.paths(), List.of(new Link.ComesFrom("a meeting"),
                        new Link.Replaces(new VersionId(new UUID(2, 1)), Optional.empty()))).digest());
    }

    /** The pinned value depends on it too: the order in a set differs from one run of Java to the next. */
    @Test
    void theOrderOfKindsAndPathsDoesNotCount() {
        var names = List.of("e", "d", "c", "b", "a", "aa", "bb", "cc");
        assertEquals(digest("text", new LinkedHashSet<>(names), new LinkedHashSet<>(names)),
                digest("text", new LinkedHashSet<>(names.reversed()), new LinkedHashSet<>(names.reversed())));
    }

    @Test
    void valuesThatRunIntoEachOtherDiffer() {
        var digests = List.of(digest("a", Set.of("b"), Set.of("c")), digest("ab", Set.of(), Set.of("c")),
                digest("a", Set.of("b", "c"), Set.of()), digest("a", Set.of(), Set.of("b", "c")),
                digest("a", Set.of(), Set.of("bc")), digest("a", Set.of(), Set.of("1:b1:c")),
                content("a", new Reach.OneProject(new ProjectId("b")), Set.of(), Set.of("c")).digest());
        assertEquals(digests.size(), new HashSet<>(digests).size(), digests::toString);
    }
}
