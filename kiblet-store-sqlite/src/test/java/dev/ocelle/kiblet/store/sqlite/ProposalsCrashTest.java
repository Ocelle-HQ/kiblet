// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ACTS;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ACTS_OF_TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.store.sqlite.CrashTest.Kill;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A process that is killed in an act about a proposal, or in the upgrade that makes the tables for them, leaves the old
 * state or the new one.
 */
class ProposalsCrashTest {

    @TempDir
    Path temp;

    /** Arguments: the database, how many acts to confirm first, "before" or "after", the number of the statement. */
    static final class Child {
        public static void main(String[] arguments) {
            var statements = new Statements();
            var store = CrashChild.open(Path.of(arguments[0]), statements);
            var confirmed = Integer.parseInt(arguments[1]);
            HistoryGuardTest.addAll(store, ACTS_OF_TODAY.subList(0, confirmed));
            CrashChild.haltAt(statements, arguments[2], Integer.parseInt(arguments[3]));
            HistoryGuardTest.addAll(store, List.of(ACTS_OF_TODAY.get(confirmed)));
        }
    }

    /** Before each statement that writes, and before and after the commit. */
    @Test
    void aKillLeavesTheOldStateOrTheNewOneAndTheSameActCanBeDoneAgain() throws Exception {
        for (var act : List.of(last(Act.Proposed.class), last(Act.Approved.class), last(Act.Rejected.class),
                last(Act.Withdrawn.class))) {
            assertOldOrNew(act);
        }
    }

    /** The place in ACTS_OF_TODAY. The last yes ends a version that waits, and so does the withdrawal. */
    private static int last(Class<? extends Act> kind) {
        return IntStream.range(0, ACTS_OF_TODAY.size()).filter(index -> kind.isInstance(ACTS_OF_TODAY.get(index)))
                .max().orElseThrow();
    }

    private void assertOldOrNew(int act) throws Exception {
        var folder = java.nio.file.Files.createDirectory(temp.resolve("act-" + act));
        var statements = new Statements();
        var after = folder.resolve("after.db");
        try (var store = CrashChild.open(after, statements)) {
            HistoryGuardTest.addAll(store, ACTS_OF_TODAY.subList(0, act));
            java.nio.file.Files.copy(after, folder.resolve("before.db"));
            statements.restart();
            HistoryGuardTest.addAll(store, List.of(ACTS_OF_TODAY.get(act)));
        }
        var all = statements.seen();
        var kills = CrashTest.killsInThePullRequestRun(all);
        assertTrue(kills.size() >= 4, kills::toString);
        var rowsBefore = BackupTest.everyRow(folder.resolve("before.db"));
        var rowsAfter = BackupTest.everyRow(after);
        ChildProcess.forEach(kills.size(), index -> {
            var kill = kills.get(index - 1);
            try {
                var database = folder.resolve(index + ".db");
                var child = ChildProcess.run(folder.resolve("child-" + index), Child.class, database.toString(),
                        String.valueOf(act), kill.when(), String.valueOf(kill.number()));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                // Opened as a server does, which rolls back what was not confirmed.
                SqliteStore.open(database).close();
                var isStored = kill.equals(new Kill("after", all.size()));
                assertEquals(isStored ? rowsAfter : rowsBefore, BackupTest.everyRow(database));
                ProposalsTest.assertFits(database);
                // issue 28, criterion 8: the rule and its entry are both there or both not.
                SearchIndexTest.assertAsMadeAgain(database);
                if (!isStored) {
                    try (var store = SqliteStore.open(database)) {
                        HistoryGuardTest.addAll(store, List.of(ACTS_OF_TODAY.get(act)));
                    }
                    assertEquals(rowsAfter, BackupTest.everyRow(database), "done again");
                }
            } catch (Exception | AssertionError e) {
                throw new AssertionError(ACTS_OF_TODAY.get(act) + ", killed " + kill, e);
            }
        });
    }

    /** Upgrades to the layout with these tables, and no further. {@link SearchIndexCrashTest} has the next one. */
    private static void upgrade(Path database, Statements statements) throws Exception {
        Database.open(database, new Files(), LayoutTest.withoutSearch(), statements).close();
    }

    /** Opens the database as a server does and halts at the given statement. */
    static final class Upgrade {
        public static void main(String[] arguments) throws Exception {
            var statements = new Statements();
            CrashChild.haltAt(statements, arguments[1], Integer.parseInt(arguments[2]));
            upgrade(Path.of(arguments[0]), statements);
        }
    }

    /** Before the script, each statement of the step in Java, the number and the commit, and after the commit. */
    @Test
    void aKilledUpgradeLeavesEveryRowInTheOldLayoutOrTheNewOneAndTheNextStartGoesOn() throws Exception {
        var older = temp.resolve("older.db");
        LayoutTest.fillOlder(older, LayoutTest.withoutProposals(),
                store -> ExceptionRecordsTest.fill(store, ExceptionRecordsTest.CHANGES.size()));
        var all = statementsOfTheUpgrade(older);
        var begin = all.indexOf("BEGIN IMMEDIATE") + 1;
        var commit = all.lastIndexOf("COMMIT") + 1;
        assertTrue(commit - begin > 2 + ACTS.stream().filter(Act.Proposed.class::isInstance).count(), all::toString);

        var kills = new ArrayList<Kill>();
        IntStream.rangeClosed(begin + 1, commit).forEach(number -> kills.add(new Kill("before", number)));
        kills.add(new Kill("after", commit));
        assertUpgraded(older, kills, BackupTest.everyRow(older));
    }

    /** The first of two files is stored, and the process ends before the second one. */
    @Test
    void aKillBetweenTwoLayoutsLeavesTheFirstAndTheNextStartEndsWithBoth() throws Exception {
        var older = temp.resolve("older.db");
        ExceptionRecordsCrashTest.fillWithoutExceptions(older);
        var first = java.nio.file.Files.copy(older, temp.resolve("first.db"));
        LayoutTest.open(first, LayoutTest.withoutProposals());

        assertUpgraded(older, List.of(new Kill("after", statementsOfTheUpgrade(older).indexOf("COMMIT") + 1)),
                BackupTest.everyRow(first));
    }

    /** Each kill leaves the rows {@code before}, but the one after the last commit those of the whole upgrade. */
    private void assertUpgraded(Path older, List<Kill> kills, List<String> before) throws Exception {
        var upgraded = java.nio.file.Files.copy(older, temp.resolve("upgraded.db"));
        upgrade(upgraded, new Statements());
        var after = BackupTest.everyRow(upgraded);
        var layout = LayoutTest.layoutOf(upgraded);
        // Last: it opens the store of today, which upgrades further.
        ProposalsTest.assertFits(upgraded);
        var last = new Kill("after", statementsOfTheUpgrade(older).lastIndexOf("COMMIT") + 1);
        ChildProcess.forEach(kills.size(), index -> {
            var kill = kills.get(index - 1);
            try {
                var database = java.nio.file.Files.copy(older, temp.resolve("killed-" + index + ".db"));
                var child = ChildProcess.run(temp.resolve("child-" + index), Upgrade.class, database.toString(),
                        kill.when(), String.valueOf(kill.number()));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                assertEquals(kill.equals(last) ? after : before, BackupTest.everyRow(database));
                upgrade(database, new Statements());
                assertEquals(after, BackupTest.everyRow(database), "after the next start");
                assertEquals(layout, LayoutTest.layoutOf(database), "after the next start");
            } catch (Exception | AssertionError e) {
                throw new AssertionError("killed " + kill, e);
            }
        });
    }

    private List<String> statementsOfTheUpgrade(Path older) throws Exception {
        var counted = java.nio.file.Files.copy(older, temp.resolve("counted.db"),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        var statements = new Statements();
        upgrade(counted, statements);
        return statements.seen();
    }
}
