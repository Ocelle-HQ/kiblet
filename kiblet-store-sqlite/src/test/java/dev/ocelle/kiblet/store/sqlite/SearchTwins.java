// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The acts of a database once more in memory. Both must find the same rules in the same order: one through the index,
 * the other through all versions.
 */
final class SearchTwins {

    static final RuleId NO_RULE = new RuleId(new UUID(0, 1));
    private static final List<ProjectId> ASKERS = List.of(new ProjectId("apple"), new ProjectId("banana"),
            new ProjectId("cherry"));

    private final Path database;
    private final SqliteStore onDisk;
    private final MemoryStore inMemory = new MemoryStore();
    private final List<String> texts = new ArrayList<>();
    private int stored;
    private RuleId newest = NO_RULE;

    /** @param onDisk the store of this database, which already has what {@link #follow} gets */
    SearchTwins(Path database, SqliteStore onDisk) {
        this.database = database;
        this.onDisk = onDisk;
    }

    /**
     * Takes the entries that are new, and compares what is found by the newest text, and at the end by all texts
     * together, which takes longer.
     */
    void follow(List<Entry> history, boolean isLast) {
        for (var entry : history.subList(stored, history.size())) {
            if (entry.act() instanceof Act.Proposed proposed) {
                texts.add(proposed.content().text() + "\n" + proposed.content().reason());
                texts.addAll(proposed.searchWords());
                newest = proposed.rule();
            }
            add(inMemory, entry);
        }
        stored = history.size();
        if (!texts.isEmpty()) {
            assertFindTheSame(inMemory, onDisk, ASKERS, List.of(texts.getLast()), NO_RULE);
            if (isLast) {
                assertFindTheSame(inMemory, onDisk, ASKERS, List.of(String.join("\n", texts)), newest);
            }
        }
    }

    /** Compares the index of the database with one that is made again. */
    void end() throws SQLException {
        SearchIndexTest.assertAsMadeAgain(database);
    }

    static void assertFindTheSame(Store expected, Store actual, List<ProjectId> askers, Collection<String> questions,
            RuleId without) {
        for (var question : questions) {
            assertEquals(find(expected, question), find(actual, question), "what the owner finds by " + question);
            for (var asker : askers) {
                assertEquals(alike(expected, asker, question, without), alike(actual, asker, question, without),
                        () -> "what " + asker.value() + " finds by " + question);
            }
        }
    }

    private static List<RuleId> find(Store store, String question) {
        return store.ask(ALICE, view -> view.find(question));
    }

    private static List<VisibleRule> alike(Store store, ProjectId asker, String question, RuleId without) {
        return store.ask(asker, view -> view.alike(question, without, 100));
    }

    static void add(Store store, Entry entry) {
        if (entry.project().isPresent()) {
            store.change(entry.project().get(), changes -> {
                changes.propose(entry.at(), entry.by(), (Act.Proposed) entry.act());
                return null;
            });
        } else {
            store.change(new Owner(entry.by()), changes -> {
                changes.add(entry.at(), entry.act());
                return null;
            });
        }
    }
}
