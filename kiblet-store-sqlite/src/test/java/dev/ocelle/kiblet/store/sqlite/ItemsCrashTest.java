// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.addAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.store.sqlite.CrashTest.Kill;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** A killed process or a full disk leaves the items and links with what they belong to, or neither. */
class ItemsCrashTest {

    @TempDir
    Path temp;

    /** What is done to the database of {@link #start}. */
    enum Step {
        /** Opening alone: the database is one of the layout before. */
        UPGRADE(store -> { }),
        PROPOSAL(store -> addAll(store, List.of(ItemsTest.MADE_FROM_A_RECORD))),
        /** Its second record is new. */
        READING(SourceRecordsTest.CHANGES.get(1)::accept);

        private final Consumer<SqliteStore> change;

        Step(Consumer<SqliteStore> change) {
            this.change = change;
        }

        /** Notes only the statements of the step itself. */
        void run(Path database, Statements statements, Runnable begin) {
            if (this == UPGRADE) {
                begin.run();
            }
            try (var store = CrashChild.open(database, statements)) {
                if (this != UPGRADE) {
                    begin.run();
                }
                change.accept(store);
            }
        }
    }

    /** Arguments: the database, the step, "before" or "after", the number of the statement. */
    static final class Child {
        public static void main(String[] arguments) {
            var statements = new Statements();
            Step.valueOf(arguments[1]).run(Path.of(arguments[0]), statements,
                    () -> CrashChild.haltAt(statements, arguments[2], Integer.parseInt(arguments[3])));
        }
    }

    private Path start(Step step) throws Exception {
        var database = temp.resolve("start.db");
        if (step == Step.UPGRADE) {
            return older(database);
        }
        try (var store = SqliteStore.open(database)) {
            addAll(store, HistoryGuardTest.ACTS);
            SourceRecordsTest.change(store, 1);
        }
        return database;
    }

    private static Path older(Path database) throws Exception {
        LayoutTest.fillOlder(database, LayoutTest.withoutOrigin(), store -> {
            addAll(store, HistoryGuardTest.ACTS);
            SourceRecordsTest.change(store, SourceRecordsTest.CHANGES.size());
        });
        return database;
    }

    /** Before each statement that writes, and before and after the commit. */
    @ParameterizedTest
    @EnumSource
    void aKillLeavesTheOldStateOrTheNewOneAndTheSameCanBeDoneAgain(Step step) throws Exception {
        var start = start(step);
        var before = BackupTest.everyRow(start);
        var done = Files.copy(start, temp.resolve("done.db"));
        var statements = new Statements();
        step.run(done, statements, statements::restart);
        var after = BackupTest.everyRow(done);
        var all = statements.seen();
        var begin = all.indexOf("BEGIN IMMEDIATE") + 1;
        var kills = CrashTest.killsInThePullRequestRun(all).stream().filter(kill -> kill.number() > begin).toList();
        assertTrue(all.stream().anyMatch(sql -> sql.startsWith("INSERT INTO item ")
                || sql.startsWith("INSERT INTO version_item ")), all::toString);

        var committed = new Kill("after", all.lastIndexOf("COMMIT") + 1);
        ChildProcess.forEach(kills.size(), index -> {
            var kill = kills.get(index - 1);
            try {
                var database = Files.copy(start, temp.resolve("killed-" + index + ".db"));
                var child = ChildProcess.run(temp.resolve("child-" + index), Child.class, database.toString(),
                        step.name(), kill.when(), String.valueOf(kill.number()));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                assertEquals(kill.equals(committed) ? after : before, BackupTest.everyRow(database));
                if (!kill.equals(committed)) {
                    step.run(database, new Statements(), () -> { });
                }
                assertEquals(after, BackupTest.everyRow(database), "done again");
            } catch (Exception | AssertionError e) {
                throw new AssertionError("killed " + kill, e);
            }
        });
    }

    /** The file may not grow, so SQLite says what it says for a full disk. */
    @Test
    void aFullDiskInTheUpgradeLeavesTheOldLayoutAndTheNextStartUpgrades() throws Exception {
        var database = older(temp.resolve("older.db"));
        var upgraded = Files.copy(database, temp.resolve("upgraded.db"));
        SqliteStore.open(upgraded).close();

        SearchIndexCrashTest.upgradeWhenThereIsRoom(database, LayoutTest.layoutWith());

        assertEquals(BackupTest.everyRow(upgraded), BackupTest.everyRow(database));
    }
}
