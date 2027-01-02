// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.ItemLine;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.FeedContract;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteFeedTest extends FeedContract {

    private static final Owner OWNER = new Owner(new Identity("Alice", Identity.Kind.PERSON));
    private static final SourceKey SHARED = new SourceKey("shared", "/repos/shared", "main", "adr", Optional.empty());

    @TempDir
    Path temp;
    private int places;

    @Override
    protected Supplier<Store> newPlace() {
        var database = temp.resolve(++places + ".db");
        return () -> SqliteStore.open(database);
    }

    private Part part(Store store, FeedPosition after) {
        return store.ask(OWNER, view -> view.since(List.of(SHARED), after, 100));
    }

    private static Noticed entry(int id, int number) {
        return new Noticed(new EntryId(new UUID(4, id)), number, "adr.md", "rev", "text", "standings 1\n",
                Optional.empty(), Optional.empty());
    }

    private static Act.Proposed proposed(int rule, int number) {
        return new Act.Proposed(new RuleId(new UUID(1, rule)), new VersionId(new UUID(2, rule * 10_000 + number)), number,
                new Content("text", "because", Priority.P0, new Reach.AllProjects(), Set.of(), Set.of(), List.of()),
                Optional.empty());
    }

    private static void propose(Store store, Stream<Act.Proposed> versions) {
        store.change(OWNER, changes -> {
            versions.forEach(version -> changes.add(Instant.EPOCH, version));
            return null;
        });
    }

    /** Both together hold the store too long. */
    @Test
    void aPartThatCannotHaveAllRulesLeavesTheRecordsForALaterOne() {
        try (var store = newPlace().get()) {
            store.change(SHARED, changes -> {
                changes.noticed(Instant.EPOCH, entry(1, 1));
                return null;
            });
            propose(store, Stream.of(proposed(1, 1), proposed(2, 1)));

            var first = store.ask(OWNER, view -> view.since(List.of(SHARED), FeedPosition.START, 1));
            assertEquals(List.of(1, 0), List.of(first.rules().size(), first.items().size()));
            assertEquals(1, part(store, first.upTo()).items().size());
        }
    }

    @Test
    void aPartEndsEarlyIfItsRulesHaveManyVersions() {
        try (var store = newPlace().get()) {
            propose(store, IntStream.rangeClosed(1, 2_000).mapToObj(number -> proposed(1, number)));
            propose(store, Stream.of(proposed(2, 1)));

            var first = part(store, FeedPosition.START);
            assertEquals(List.of(new RuleId(new UUID(1, 1))), first.rules().stream().map(RuleLine::rule).toList());
            assertEquals(1, part(store, first.upTo()).rules().size());
        }
    }

    /** One record can have thousands of entries after its last one in the part before. */
    @Test
    void aPartLooksAtALimitedNumberOfEntries() {
        try (var store = newPlace().get()) {
            store.change(SHARED, changes -> {
                IntStream.rangeClosed(1, 2_500).forEach(entry ->
                        changes.noticed(Instant.EPOCH, entry(entry, entry == 1 ? 1 : 2)));
                return null;
            });

            var first = part(store, FeedPosition.START);
            assertEquals(List.of(1), first.items().stream().map(ItemLine::number).toList());
            assertEquals(2_000, first.upTo().records());
            assertFalse(first.isNewest());

            var second = part(store, first.upTo());
            assertEquals(List.of(2), second.items().stream().map(ItemLine::number).toList());
            assertTrue(second.isNewest());
        }
    }

    /** The texts are in the table of the versions, and behind the first columns of an entry. */
    @Test
    void aPartReadsNoTextAndPutsNoEntriesInOrder() throws SQLException {
        assertEquals(List.of("CO-ROUTINE e", "SCAN effect", "SCAN e", "SEARCH p USING PRIMARY KEY (version=?)",
                "USE TEMP B-TREE FOR GROUP BY", "USE TEMP B-TREE FOR ORDER BY"), plan(SqliteFeed.CHANGED));
        assertEquals(List.of("SEARCH record_entry USING INTEGER PRIMARY KEY (rowid>?)"), plan(SqliteFeed.ENTRIES));
        assertEquals(List.of("SCAN wanted VIRTUAL TABLE INDEX 1:", "SEARCH p USING INDEX proposal_by_rule (rule=?)",
                "CORRELATED SCALAR SUBQUERY 1", "SEARCH e USING PRIMARY KEY (version=?)", "USE TEMP B-TREE FOR ORDER BY"),
                plan(SqliteFeed.VERSIONS));
    }

    private List<String> plan(String sql) throws SQLException {
        return ItemsTest.plan(temp.resolve("1.db"), sql);
    }
}
