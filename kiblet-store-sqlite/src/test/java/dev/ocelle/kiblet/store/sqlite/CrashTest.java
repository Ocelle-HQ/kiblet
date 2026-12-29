// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.store.Effect;
import dev.ocelle.kiblet.store.sqlite.CrashChild.Changes;
import dev.ocelle.kiblet.store.sqlite.CrashChild.Contents;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A process that is killed in a change leaves the old state or the new one. {@link CrashChild} is that process.
 * What a power cut would lose is not shown here: a killed process leaves everything that it gave to the system.
 */
class CrashTest {

    @TempDir
    Path temp;

    record Kill(String when, int number) {}

    /** Before each statement that writes, so also after the one before it, then before and after the commit. */
    @ParameterizedTest
    @ValueSource(ints = {Changes.APPROVAL, Changes.REPLACEMENT})
    void aKillAtAnyWriteOrAroundTheCommitLeavesTheOldStateOrTheNewOne(int change) throws Exception {
        var all = statementsOf(change);
        var kills = killsInThePullRequestRun(all);
        assertTrue(kills.size() >= 5, kills::toString);
        assertOldOrNew(change, all, kills);
    }

    @Tag("weekly")
    @ParameterizedTest
    @ValueSource(ints = {Changes.APPROVAL, Changes.REPLACEMENT})
    void aKillAtAnyOtherMomentLeavesTheOldState(int change) throws Exception {
        var all = statementsOf(change);
        var kills = kills(all);
        kills.removeIf(kill -> isInThePullRequestRun(kill, all));
        assertOldOrNew(change, all, kills);
    }

    static List<Kill> killsInThePullRequestRun(List<String> all) {
        var kills = kills(all);
        kills.removeIf(kill -> !isInThePullRequestRun(kill, all));
        return kills;
    }

    private static List<Kill> kills(List<String> all) {
        var kills = new ArrayList<Kill>();
        for (var number = 1; number <= all.size(); number++) {
            kills.add(new Kill("before", number));
            kills.add(new Kill("after", number));
        }
        return kills;
    }

    private static boolean isInThePullRequestRun(Kill kill, List<String> all) {
        var sql = all.get(kill.number() - 1);
        return sql.equals("COMMIT")
                || kill.when().equals("before") && !sql.startsWith("BEGIN") && !sql.startsWith("SELECT");
    }

    /** The changes before this one were confirmed to the child, so they are in the old state. */
    private void assertOldOrNew(int change, List<String> all, List<Kill> kills) throws Exception {
        assertEquals("BEGIN IMMEDIATE", all.getFirst());
        assertEquals("COMMIT", all.getLast());
        var before = Contents.after(change - 1);
        var after = Contents.after(change);
        ChildProcess.forEach(kills.size(), index -> {
            var kill = kills.get(index - 1);
            try {
                var database = temp.resolve(index + ".db");
                var child = ChildProcess.run(temp.resolve("child-" + index), CrashChild.class, database.toString(),
                        String.valueOf(change - 1), kill.when(), String.valueOf(kill.number()));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                var sql = all.get(kill.number() - 1);
                assertTrue(child.output().contains("halted at " + sql.lines().findFirst().orElseThrow()),
                        child.output());
                var isStored = kill.equals(new Kill("after", all.size()));
                assertEquals(isStored ? after : before, Contents.of(database));
            } catch (Exception | AssertionError e) {
                throw new AssertionError("killed " + kill, e);
            }
        });
    }

    /** The statements of this change, in this process. */
    private List<String> statementsOf(int change) {
        var statements = new Statements();
        try (var store = CrashChild.open(temp.resolve("counted.db"), statements)) {
            var changes = new Changes(store);
            for (var i = 1; i < change; i++) {
                changes.next();
            }
            statements.restart();
            changes.next();
            var seen = statements.seen();
            assertEquals(Contents.after(change), Contents.of(store));
            return seen;
        }
    }

    @Test
    void theTwoChangesAreWhatTheirNamesSay() {
        assertEquals(Set.of(State.IN_FORCE, State.REPLACED), statesOf(Changes.APPROVAL));
        assertEquals(EnumSet.of(State.IN_FORCE, State.REPLACED, State.OUTDATED), statesOf(Changes.REPLACEMENT));
    }

    private static Set<State> statesOf(int change) {
        return Contents.after(change).history().getLast().act().effects().stream().map(Effect::state)
                .collect(Collectors.toSet());
    }

    /** Proposes something big with a small cache, so that SQLite writes to the main file before the commit. */
    static final class HaltsWithPagesInTheMainFile {
        public static void main(String[] arguments) throws Exception {
            var raw = new Connection[1];
            var statements = new Statements();
            var store = new SqliteStore(Database.open(Path.of(arguments[0]), new Files(), LayoutTest.layoutWith(),
                    real -> {
                        raw[0] = real;
                        return statements.apply(real);
                    }));
            LayoutTest.execute(raw[0], "PRAGMA cache_size = 1");
            statements.before((number, sql) -> {
                if (sql.equals("COMMIT")) {
                    Runtime.getRuntime().halt(Statements.HALTED);
                }
            });
            var paths = IntStream.range(0, 50).mapToObj(i -> i + "x".repeat(9_000)).collect(Collectors.toSet());
            new Kiblet(store, InstantSource.system(), UUID::randomUUID).forOwner(CrashChild.ALICE).proposeRule(
                    new Content("big", "because", Priority.P0, new Reach.AllProjects(), Set.of(), paths, List.of()));
        }
    }

    /** A database with some changes, and the journal of a server that was killed while pages were in the main file. */
    static Path killedWithPagesInTheMainFile(Path folder, int changes) throws Exception {
        var database = folder.resolve("killed.db");
        try (var store = SqliteStore.open(database)) {
            var all = new Changes(store);
            for (var i = 0; i < changes; i++) {
                all.next();
            }
        }
        var old = java.nio.file.Files.readAllBytes(database);
        var child = ChildProcess.run(folder.resolve("child"), HaltsWithPagesInTheMainFile.class, database.toString());
        assertEquals(Statements.HALTED, child.exitCode(), child.output());
        assertTrue(java.nio.file.Files.size(Database.beside(database, "-journal")) > 0);
        assertFalse(Arrays.equals(old, java.nio.file.Files.readAllBytes(database)), "the main file has not changed");
        return database;
    }

    @Test
    void pagesThatReachedTheMainFileBeforeTheCommitAreRolledBack() throws Exception {
        var database = killedWithPagesInTheMainFile(temp, 5);
        assertEquals(Contents.after(5), Contents.of(database));
    }
}
