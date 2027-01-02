// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.addAll;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.rule;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.version;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.store.sqlite.CrashChild.Contents;
import dev.ocelle.kiblet.store.sqlite.CrashTest.Kill;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A killed process or a full disk leaves the rows of the index with those of the rules, or neither. A kill in an act is
 * in {@link ProposalsCrashTest}.
 */
class SearchIndexCrashTest {

    @TempDir
    Path temp;

    /** Opens the database as a server does and halts at the given statement. */
    static final class Upgrade {
        public static void main(String[] arguments) throws Exception {
            var statements = new Statements();
            CrashChild.haltAt(statements, arguments[1], Integer.parseInt(arguments[2]));
            upgrade(Path.of(arguments[0]), statements);
        }
    }

    /** Upgrades to the layout with the index, and no further. {@link ItemsCrashTest} has the next one. */
    private static void upgrade(Path database, UnaryOperator<Connection> watch) throws Exception {
        Database.open(database, new Files(), LayoutTest.withoutOrigin(), watch).close();
    }

    /** issue 28, criterion 8: before each statement that writes, and before and after the commit. */
    @Test
    void aKilledUpgradeLeavesTheOldLayoutOrTheWholeIndexAndTheNextStartGoesOn() throws Exception {
        var older = older();
        var before = BackupTest.everyRow(older);
        var statements = new Statements();
        var upgraded = java.nio.file.Files.copy(older, temp.resolve("upgraded.db"));
        upgrade(upgraded, statements);
        SearchIndexTest.assertAsMadeAgain(upgraded);
        var after = BackupTest.everyRow(upgraded);

        var all = statements.seen();
        var begin = all.indexOf("BEGIN IMMEDIATE") + 1;
        var kills = CrashTest.killsInThePullRequestRun(all).stream().filter(kill -> kill.number() > begin).toList();
        assertTrue(kills.size() > 3 * versions(), kills::toString);
        ChildProcess.forEach(kills.size(), index -> {
            var kill = kills.get(index - 1);
            try {
                var database = java.nio.file.Files.copy(older, temp.resolve("killed-" + index + ".db"));
                var child = ChildProcess.run(temp.resolve("child-" + index), Upgrade.class, database.toString(),
                        kill.when(), String.valueOf(kill.number()));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                assertEquals(kill.equals(new Kill("after", all.lastIndexOf("COMMIT") + 1)) ? after : before,
                        BackupTest.everyRow(database));
                upgrade(database, UnaryOperator.identity());
                assertEquals(after, BackupTest.everyRow(database), "after the next start");
            } catch (Exception | AssertionError e) {
                throw new AssertionError("killed " + kill, e);
            }
        });
    }

    /** A database of the layout before, with every kind of act. */
    private Path older() throws Exception {
        var older = temp.resolve("older.db");
        LayoutTest.fillOlder(older, LayoutTest.withoutSearch(), store -> addAll(store, HistoryGuardTest.ACTS));
        return older;
    }

    private static long versions() {
        return HistoryGuardTest.ACTS.stream().filter(Act.Proposed.class::isInstance).count();
    }

    /** The file may not grow, so SQLite says what it says for a full disk. */
    @Test
    void aFullDiskInAnActStoresNothingAndTheStoreStillAnswers() throws Exception {
        var raw = new AtomicReference<Connection>();
        try (var store = new SqliteStore(Database.open(temp.resolve("kiblet.db"), new Files(), LayoutTest.layoutWith(),
                real -> {
                    raw.set(real);
                    return real;
                }))) {
            // Else the row would go into the free part of a page.
            var words = IntStream.range(0, 1_200).mapToObj(number -> "woord" + number).collect(Collectors.joining(" "));
            var proposed = new Act.Proposed(rule(1), version(1), 1, new Content(words, "because", Priority.P0,
                    new Reach.AllProjects(), Set.of(), Set.of(), List.of()), Optional.empty(), List.of("kaas", "melk"));
            assertStoredWhenThereIsRoom(store, raw.get(), proposed);
            assertEquals(List.of(rule(1)), find(store, "kaas"));
            assertStoredWhenThereIsRoom(store, raw.get(), new Act.Approved(version(1), Set.of(), Set.of()));
        }
        SearchIndexTest.assertAsMadeAgain(temp.resolve("kiblet.db"));
    }

    private static void assertStoredWhenThereIsRoom(SqliteStore store, Connection raw, Act act) throws SQLException {
        var pages = Integer.parseInt(LayoutTest.column(raw, "PRAGMA page_count").getFirst());
        var before = Contents.of(store);
        var found = find(store, "kaas");
        var free = 0;
        for (var isStored = false; !isStored; free++) {
            LayoutTest.column(raw, "PRAGMA max_page_count = " + (pages + free));
            try {
                addAll(store, List.of(act));
                isStored = true;
            } catch (StoreFailed failed) {
                assertFalse(failed.outcomeUnknown(), "with " + free + " free pages: " + failed.getMessage());
                assertEquals(before, Contents.of(store), "with " + free + " free pages");
                assertEquals(found, find(store, "kaas"), "with " + free + " free pages");
            }
        }
        assertTrue(free > 1, "the disk was never full");
        assertEquals(before.history().size() + 1, Contents.of(store).history().size());
    }

    private static List<RuleId> find(SqliteStore store, String question) {
        return store.ask(ALICE, view -> view.find(question));
    }

    @Test
    void aFullDiskInTheUpgradeLeavesTheOldLayoutAndTheNextStartUpgrades() throws Exception {
        var database = older();
        upgradeWhenThereIsRoom(database, LayoutTest.withoutOrigin());
        SearchIndexTest.assertAsMadeAgain(database);
        try (var store = SqliteStore.open(database)) {
            assertEquals(versions() / 2, find(store, "text").size());
        }
    }

    /** With a page more each time. As long as they are too few, nothing changes. */
    static void upgradeWhenThereIsRoom(Path database, Layout newer) throws Exception {
        var before = BackupTest.everyRow(database);
        var layout = LayoutTest.layoutOf(database);
        long pages;
        try (var foreign = LayoutTest.foreign(database)) {
            pages = Long.parseLong(LayoutTest.column(foreign, "PRAGMA page_count").getFirst());
        }
        var free = 0;
        for (var isUpgraded = false; !isUpgraded; free++) {
            var most = pages + free;
            try {
                Database.open(database, new Files(), newer, real -> limited(real, most)).close();
                isUpgraded = true;
            } catch (DatabaseRefused refused) {
                assertTrue(refused.getMessage().contains("full"), refused.getMessage());
                assertEquals(layout, LayoutTest.layoutOf(database), "with " + free + " free pages");
                assertEquals(before, BackupTest.everyRow(database), "with " + free + " free pages");
            }
        }
        assertTrue(free > 3, "the disk was never full");
    }

    private static Connection limited(Connection real, long pages) {
        try {
            LayoutTest.column(real, "PRAGMA max_page_count = " + pages);
            return real;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Else the upgrade would give a search word that nobody has. */
    @Test
    void anOlderDatabaseHasNoSearchWords() throws Exception {
        var database = older();
        SqliteStore.open(database).close();
        try (var foreign = LayoutTest.foreign(database)) {
            assertEquals(List.of(), LayoutTest.column(foreign, "SELECT word FROM version_search_word"));
        }
        var olderLayout = LayoutTest.withoutSearch();
        assertThrows(DatabaseRefused.class, () -> LayoutTest.open(database, olderLayout));
    }
}
