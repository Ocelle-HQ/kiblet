// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ItemIdTest {

    private static final Optional<ProjectId> SHOP = Optional.of(new ProjectId("shop"));
    private static final Optional<ProjectId> ALL = Optional.empty();

    private static ItemId id(String address, String branch, String folder, Optional<ProjectId> project, int number) {
        return ItemId.ofRecord(new SourceKey("team", address, branch, folder, project), number);
    }

    private static ItemId fixed(String id) {
        return new ItemId(UUID.fromString(id));
    }

    /** Written down once and for all: stored links have these. If this is red, mend the code, never the test. */
    @Test
    void theFormNeverChanges() {
        assertEquals(fixed("8c554b3e-9d5f-3d8a-8df7-0530206c4136"),
                id("https://git.example.com/shop.git", "main", "docs/adr", SHOP, 7));
        assertEquals(fixed("46d58d48-7c7b-30d1-9363-2a632f4006ce"),
                id("https://git.example.com/shop.git", "main", "docs/adr", ALL, 7));
        assertEquals(fixed("eae2e8dd-37c8-37cb-88ca-7e340106558c"),
                id("/häuser/\ud83c\udfe0", "main", "ent-\n-scheidungen", SHOP, 12345));
    }

    @Test
    void eachPartOfThePlaceAndTheNumberChangeIt() {
        var ids = Stream.of(id("a", "b", "c", SHOP, 1), id("x", "b", "c", SHOP, 1), id("a", "x", "c", SHOP, 1),
                id("a", "b", "x", SHOP, 1), id("a", "b", "c", ALL, 1),
                id("a", "b", "c", Optional.of(new ProjectId("desk")), 1), id("a", "b", "c", SHOP, 2)).toList();

        assertEquals(ids, ids.stream().distinct().toList());
    }

    /** issue 32, criterion 3: a source that gets another name keeps its links. */
    @Test
    void theNameOfTheSourceDoesNot() {
        assertEquals(id("a", "b", "c", SHOP, 1),
                ItemId.ofRecord(new SourceKey("another", "a", "b", "c", SHOP), 1));
    }

    /** Also when a part has what stands between two parts, or looks like a source for all projects. */
    @Test
    void placesWhosePartsRunIntoEachOtherDiffer() {
        var ids = List.of(id("ab", "c", "d", ALL, 1), id("a", "bc", "d", ALL, 1), id("a", "b", "cd", ALL, 1),
                id("", "abc", "d", ALL, 1), id("abc", "", "d", ALL, 1), id("abcd", "", "", ALL, 1),
                id("a", "1:b", "c", ALL, 1), id("a1:b", "", "c", ALL, 1), id("a", "b", "c", ALL, 11),
                id("a", "b", "c1", ALL, 1), id("-", "a", "b", ALL, 1), id("a", "b", "", ALL, 1),
                id("a", "a", "b", Optional.of(new ProjectId("0")), 1));

        assertEquals(ids.size(), ids.stream().collect(Collectors.toSet()).size());
    }

    @Test
    void nothingMayBeMissing() {
        assertThrows(NullPointerException.class, () -> new ItemId(null));
        assertThrows(NullPointerException.class, () -> new Item(null, id("a", "b", "c", ALL, 1)));
        assertThrows(NullPointerException.class, () -> new Item(ItemKind.RECORD, null));
    }
}
