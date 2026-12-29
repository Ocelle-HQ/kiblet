// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.CHANGES;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.store.sqlite.CrashTest.Kill;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A process that is killed in a reading, an answer or a mark leaves the old state or the new one. */
class SourceRecordsCrashTest {

    private static final int READING = 2;

    @TempDir
    Path temp;

    /** Arguments: the database, how many changes to confirm first, "before" or "after", the number of the statement. */
    static final class Child {
        public static void main(String[] arguments) {
            var statements = new Statements();
            var store = CrashChild.open(Path.of(arguments[0]), statements);
            var confirmed = Integer.parseInt(arguments[1]);
            SourceRecordsTest.change(store, confirmed);
            CrashChild.haltAt(statements, arguments[2], Integer.parseInt(arguments[3]));
            CHANGES.get(confirmed).accept(store);
        }
    }

    /** Before each statement that writes, and before and after the commit. */
    @Test
    void aKillLeavesTheOldStateOrTheNewOneAndTheSameChangeCanBeDoneAgain() throws Exception {
        for (var change = READING; change <= CHANGES.size(); change++) {
            assertOldOrNew(change);
        }
    }

    private void assertOldOrNew(int change) throws Exception {
        var folder = java.nio.file.Files.createDirectory(temp.resolve("change-" + change));
        var all = statementsOf(change, folder.resolve("counted.db"));
        var kills = CrashTest.killsInThePullRequestRun(all);
        assertTrue(kills.size() >= 3, kills::toString);
        var before = SourceRecordsTest.rowsAfter(change - 1, folder.resolve("before.db"));
        var after = SourceRecordsTest.rowsAfter(change, folder.resolve("after.db"));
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
            SourceRecordsTest.change(store, change - 1);
            statements.restart();
            CHANGES.get(change - 1).accept(store);
            return statements.seen();
        }
    }
}
