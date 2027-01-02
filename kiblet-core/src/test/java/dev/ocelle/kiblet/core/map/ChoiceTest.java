// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ChoiceTest {

    private static final Reach EVERYWHERE = new Reach.AllProjects();
    private static final Reach APPLE = new Reach.OneProject(new ProjectId("apple"));
    private static final Reach BANANA = new Reach.OneProject(new ProjectId("banana"));
    private static final WorkKind JAVA = new WorkKind("java");
    private static final WorkKind DOCS = new WorkKind("docs");
    private static final GroupKey.OfKind NO_KIND = new GroupKey.OfKind(Optional.empty());

    private static Choice choice(Reach reach, GroupKey.OfKind kind) {
        return new Choice(Optional.ofNullable(reach), Optional.ofNullable(kind));
    }

    @Test
    void everythingHasEachVersion() {
        assertTrue(Choice.EVERYTHING.has(APPLE, Set.of(JAVA)));
        assertTrue(Choice.EVERYTHING.has(EVERYWHERE, Set.of()));
    }

    @Test
    void allProjectsIsAProjectOfItsOwnAndNoKindAKind() {
        assertTrue(choice(EVERYWHERE, null).has(EVERYWHERE, Set.of()));
        assertFalse(choice(EVERYWHERE, null).has(APPLE, Set.of()));
        assertFalse(choice(APPLE, null).has(EVERYWHERE, Set.of()));
        assertFalse(choice(APPLE, null).has(BANANA, Set.of()));
        assertTrue(choice(null, NO_KIND).has(APPLE, Set.of()));
        assertFalse(choice(null, NO_KIND).has(APPLE, Set.of(JAVA)));
        assertFalse(choice(null, new GroupKey.OfKind(Optional.of(JAVA))).has(APPLE, Set.of()));
    }

    @Test
    void bothPartsMustFit() {
        var javaOfApple = choice(APPLE, new GroupKey.OfKind(Optional.of(JAVA)));
        assertTrue(javaOfApple.has(APPLE, Set.of(JAVA, DOCS)));
        assertFalse(javaOfApple.has(APPLE, Set.of(DOCS)));
        assertFalse(javaOfApple.has(BANANA, Set.of(JAVA)));
    }

    @Test
    void whatNamesNothingComesFirstAndTheRestByCodePoint() {
        var reaches = Stream.of("", "a-b", "a0", "aa", "b").map(name -> name.isEmpty() ? EVERYWHERE
                : new Reach.OneProject(new ProjectId(name))).<GroupKey>map(GroupKey.OfReach::new).toList();
        assertEquals(reaches, reaches.reversed().stream().sorted(GroupKey.ORDER).toList());
        var kinds = List.<GroupKey>of(NO_KIND, new GroupKey.OfKind(Optional.of(DOCS)),
                new GroupKey.OfKind(Optional.of(JAVA)));
        assertEquals(kinds, kinds.reversed().stream().sorted(GroupKey.ORDER).toList());
    }
}
