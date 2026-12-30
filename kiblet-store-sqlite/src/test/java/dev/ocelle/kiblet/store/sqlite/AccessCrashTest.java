// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.AccessChange.HASH;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.RUNNING;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.at;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.key;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.store.sqlite.AccessChange.State;
import dev.ocelle.kiblet.store.tests.Keys;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Several processes with one access file, and killed ones. What a power cut would lose is not shown here. */
class AccessCrashTest {

    private static final int CLAIMS = 4;

    @TempDir
    Path temp;

    // Kills

    /** {@code number}: of the statement before which the process ends, or 0 for after the commit. */
    private record Kill(AccessChange change, int number, String sql) {}

    /** Makes one change and ends in it, as a kill would. */
    static final class Changes {
        public static void main(String[] arguments) {
            var statements = new Statements();
            var store = SqliteAccessStore.open(Path.of(arguments[0]), new Files(), statements, System::nanoTime);
            statements.restart();
            var target = Integer.parseInt(arguments[2]);
            statements.before(Statements.halt(target));
            statements.after((number, sql) -> {
                if (target == 0 && sql.equals("COMMIT")) {
                    Runtime.getRuntime().halt(Statements.HALTED);
                }
            });
            AccessChange.valueOf(arguments[1]).make(store);
        }
    }

    /**
     * Two changes with more than one statement, and one with a check in it. {@link SqliteAccessStoreTest} shows for
     * every change that it is one transaction, and the kills show what SQLite makes of one.
     */
    @Test
    void aKillAtAnyWriteOrAroundTheCommitLeavesTheChangeWholeOrNotAtAll() throws Exception {
        var kills = new ArrayList<Kill>();
        for (var change : List.of(AccessChange.NEW_PASSWORD, AccessChange.ADD_SIGN_IN, AccessChange.ADD_KEY)) {
            kills.addAll(killsIn(change));
        }
        ChildProcess.forEach(kills.size(), index -> {
            var kill = kills.get(index - 1);
            try {
                var file = temp.resolve(index + ".db");
                var store = SqliteAccessStore.open(file);
                kill.change().prepare(store);
                var before = State.of(store);

                var child = ChildProcess.run(temp.resolve("child-" + index), Changes.class, file.toString(),
                        kill.change().name(), String.valueOf(kill.number()));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                assertEquals(kill.number() == 0 ? after(kill.change()) : before, State.of(store));
                Keys.add(store, key(5));
                assertEquals(Optional.of(key(5)), store.key(key(5).fingerprint()), "the next call");
            } catch (Exception | AssertionError e) {
                throw new AssertionError("killed at " + kill, e);
            }
        });
    }

    private List<Kill> killsIn(AccessChange change) {
        var statements = new Statements();
        var store = SqliteAccessStore.open(temp.resolve("counted-" + change), new Files(), statements,
                System::nanoTime);
        change.prepare(store);
        statements.restart();
        change.make(store);
        var kills = new ArrayList<Kill>();
        for (var number = 1; number <= statements.seen().size(); number++) {
            var sql = statements.seen().get(number - 1);
            if (!sql.startsWith("PRAGMA") && !sql.startsWith("BEGIN") && !sql.startsWith("SELECT")) {
                kills.add(new Kill(change, number, sql));
            }
        }
        assertTrue(kills.size() >= 2 && kills.getLast().sql().equals("COMMIT"), kills::toString);
        kills.add(new Kill(change, 0, "after the COMMIT"));
        return kills;
    }

    /** The store of {@link #killsIn}, which made the whole change. */
    private State after(AccessChange change) {
        return State.of(SqliteAccessStore.open(temp.resolve("counted-" + change)));
    }

    // Claims at the same moment

    /** Opens the file and makes an account, each when the parent says so. */
    static final class Claims {
        public static void main(String[] arguments) throws IOException {
            // Loads everything, so that the claims come close together.
            SqliteAccessStore.open(Path.of(arguments[1])).owner();
            ChildProcess.waitForParent("ready");
            var store = SqliteAccessStore.open(Path.of(arguments[0]));
            ChildProcess.waitForParent("open");
            System.out.println("made: " + store.makeOwner(new OwnerAccount(arguments[2], "made-up-hash", at(0))));
        }
    }

    @Test
    void ofFourProcessesThatClaimAtTheSameMomentOneMakesTheAccount() throws Exception {
        var file = temp.resolve("access.db");
        var children = new ArrayList<ChildProcess>();
        try {
            for (var i = 0; i < CLAIMS; i++) {
                children.add(ChildProcess.start(temp.resolve("child-" + i), Claims.class, file.toString(),
                        temp.resolve("own-" + i).toString(), "Owner " + i));
            }
            for (var moment : List.of("ready", "open")) {
                for (var child : children) {
                    child.await(moment);
                }
                for (var child : children) {
                    child.goOn();
                }
            }
            var winners = new ArrayList<String>();
            for (var i = 0; i < CLAIMS; i++) {
                var result = children.get(i).end();
                assertEquals(0, result.exitCode(), result.output());
                if (result.output().contains("made: true")) {
                    winners.add("Owner " + i);
                }
            }
            assertEquals(1, winners.size(), winners::toString);
            assertEquals(winners.getFirst(), SqliteAccessStore.open(file).owner().orElseThrow().name());
        } finally {
            for (var child : children) {
                child.close();
            }
        }
        try (var foreign = LayoutTest.foreign(file)) {
            assertEquals(List.of("1"), LayoutTest.column(foreign, "SELECT count(*) FROM owner"));
        }
    }

    // Reading beside changes

    /** Gives proofs until the parent says stop. */
    static final class Proves {
        public static void main(String[] arguments) throws IOException {
            var store = SqliteAccessStore.open(Path.of(arguments[0]));
            System.out.println("changing");
            var changes = 0;
            while (System.in.available() == 0) {
                changes++;
                if (!store.prove(RUNNING.id(), at(changes), HASH)) {
                    throw new IllegalStateException("no proof " + changes);
                }
            }
            System.out.println("changes: " + changes);
        }
    }

    @Test
    void noQuestionFailsWhileAnotherProcessChanges() throws Exception {
        var file = temp.resolve("access.db");
        var store = SqliteAccessStore.open(file);
        AccessChange.PROVE.prepare(store);
        try (var child = ChildProcess.start(temp.resolve("child"), Proves.class, file.toString())) {
            child.await("changing");
            var proofs = new HashSet<Optional<?>>();
            var begin = System.nanoTime();
            var questions = 0;
            // A second, and on a busy computer until it has seen enough changes.
            while (System.nanoTime() - begin < Duration.ofSeconds(proofs.size() > 5 ? 1 : 60).toNanos()) {
                proofs.add(store.signIn(RUNNING.fingerprint()).orElseThrow().provenAt());
                questions++;
            }
            child.goOn();
            var result = child.end();
            assertEquals(0, result.exitCode(), result.output());
            assertTrue(proofs.size() > 5, questions + " questions saw " + proofs.size() + ", " + result.output());
        }
    }
}
