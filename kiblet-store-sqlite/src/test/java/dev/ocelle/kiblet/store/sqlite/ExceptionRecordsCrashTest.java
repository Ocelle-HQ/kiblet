// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.ExceptionRecordsTest.CHANGES;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.store.sqlite.CrashTest.Kill;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A process that is killed in a request, an answer, a withdrawal, a drift report or the upgrade that makes their tables
 * leaves the old state or the new one.
 */
class ExceptionRecordsCrashTest {

    @TempDir
    Path temp;

    /** Arguments: the database, how many changes to confirm first, "before" or "after", the number of the statement. */
    static final class Child {
        public static void main(String[] arguments) {
            var statements = new Statements();
            var store = CrashChild.open(Path.of(arguments[0]), statements);
            var confirmed = Integer.parseInt(arguments[1]);
            ExceptionRecordsTest.fill(store, confirmed);
            CrashChild.haltAt(statements, arguments[2], Integer.parseInt(arguments[3]));
            CHANGES.get(confirmed).accept(store);
        }
    }

    /** Issue 9, criterion 11. Before each statement that writes, and before and after the commit. */
    @Test
    void aKillLeavesTheOldStateOrTheNewOneAndTheSameChangeCanBeDoneAgain() throws Exception {
        for (var change = 1; change <= CHANGES.size(); change++) {
            assertOldOrNew(change);
        }
    }

    private void assertOldOrNew(int change) throws Exception {
        var folder = java.nio.file.Files.createDirectory(temp.resolve("change-" + change));
        var all = statementsOf(change, folder.resolve("counted.db"));
        var kills = CrashTest.killsInThePullRequestRun(all);
        assertTrue(kills.size() >= 3, kills::toString);
        var before = ExceptionRecordsTest.rowsAfter(change - 1, folder.resolve("before.db"));
        var after = ExceptionRecordsTest.rowsAfter(change, folder.resolve("after.db"));
        ChildProcess.forEach(kills.size(), index -> {
            var kill = kills.get(index - 1);
            try {
                var database = folder.resolve(index + ".db");
                var child = ChildProcess.run(folder.resolve("child-" + index), Child.class, database.toString(),
                        String.valueOf(change - 1), kill.when(), String.valueOf(kill.number()));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                assertTrue(child.output().contains("halted at " + all.get(kill.number() - 1)), child.output());
                // Opened as a server does, which rolls back what was not confirmed.
                SqliteStore.open(database).close();
                var isStored = kill.equals(new Kill("after", all.size()));
                assertEquals(isStored ? after : before, BackupTest.everyRow(database));
                if (!isStored) {
                    try (var store = SqliteStore.open(database)) {
                        CHANGES.get(change - 1).accept(store);
                    }
                    assertEquals(after, BackupTest.everyRow(database), "done again");
                }
            } catch (Exception | AssertionError e) {
                throw new AssertionError("change " + change + ", killed " + kill, e);
            }
        });
    }

    private static List<String> statementsOf(int change, Path database) {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            ExceptionRecordsTest.fill(store, change - 1);
            statements.restart();
            CHANGES.get(change - 1).accept(store);
            return statements.seen();
        }
    }

    /** Upgrades the database as a server does, up to these tables, and halts at the given statement. */
    static final class Upgrade {
        public static void main(String[] arguments) {
            var statements = new Statements();
            CrashChild.haltAt(statements, arguments[1], Integer.parseInt(arguments[2]));
            upgrade(Path.of(arguments[0]), statements);
        }
    }

    @Test
    void aKilledUpgradeLeavesEveryRowInTheOldLayoutOrTheNewOneAndTheNextStartGoesOn() throws Exception {
        var older = temp.resolve("older.db");
        fillWithoutExceptions(older);
        var before = BackupTest.everyRow(older);
        var upgraded = java.nio.file.Files.copy(older, temp.resolve("upgraded.db"));
        var statements = new Statements();
        upgrade(upgraded, statements);
        var after = BackupTest.everyRow(upgraded);
        var all = statements.seen();
        var begin = all.indexOf("BEGIN IMMEDIATE") + 1;
        assertEquals("COMMIT", all.get(begin + 2));

        // Before the script, the number and the commit, and after the commit.
        var kills = List.of(new Kill("before", begin + 1), new Kill("before", begin + 2),
                new Kill("before", begin + 3), new Kill("after", begin + 3));
        ChildProcess.forEach(kills.size(), index -> {
            var kill = kills.get(index - 1);
            try {
                var database = java.nio.file.Files.copy(older, temp.resolve("killed-" + index + ".db"));
                var child = ChildProcess.run(temp.resolve("child-" + index), Upgrade.class, database.toString(),
                        kill.when(), String.valueOf(kill.number()));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                assertEquals(kill.when().equals("after") ? after : before, BackupTest.everyRow(database));
                upgrade(database, new Statements());
                assertEquals(after, BackupTest.everyRow(database), "after the next start");
            } catch (Exception | AssertionError e) {
                throw new AssertionError("killed " + kill, e);
            }
        });
    }

    private static void upgrade(Path database, Statements statements) {
        new SqliteStore(Database.open(database, new Files(), LayoutTest.withoutProposals(), statements)).close();
    }

    static void fillWithoutExceptions(Path database) throws Exception {
        LayoutTest.fillOlder(database, LayoutTest.withoutExceptions(), store -> {
            HistoryGuardTest.addAll(store, HistoryGuardTest.ACTS);
            SourceRecordsTest.CHANGES.forEach(change -> change.accept(store));
        });
    }
}
