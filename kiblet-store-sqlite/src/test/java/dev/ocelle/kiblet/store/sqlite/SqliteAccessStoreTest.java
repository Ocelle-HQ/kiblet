// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.AccessChange.ALICE;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.APPLE;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.FORGOTTEN;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.HASH;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.NEW;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.NEW_HASH;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.RUNNING;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.at;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.fingerprint;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.id;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.key;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.store.sqlite.AccessChange.State;
import dev.ocelle.kiblet.store.tests.Keys;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Calls that fail or meet others. {@link SqliteAccessStoreContractTest} tests everything else. */
class SqliteAccessStoreTest {

    @TempDir
    Path temp;

    private Path file;
    private Statements statements;
    /** The newest connection of the store, past {@link #statements}. */
    private Connection raw;
    private SqliteAccessStore store;

    @BeforeEach
    void openAStore() {
        openAStore("access.db");
    }

    private void openAStore(String name) {
        file = temp.resolve(name);
        statements = new Statements();
        store = open(real -> {
            raw = real;
            return statements.apply(real);
        });
        statements.restart();
    }

    /** For {@code addKey}. */
    private void ownerIsSignedIn() {
        store.makeOwner(ALICE);
        store.addSignIn(RUNNING, HASH);
        statements.restart();
    }

    private SqliteAccessStore open(UnaryOperator<Connection> wrap) {
        return SqliteAccessStore.open(file, new Files(), wrap, System::nanoTime);
    }

    // One transaction

    @ParameterizedTest
    @EnumSource
    void aChangeKeepsOthersFromWritingFromItsFirstStatementToItsCommit(AccessChange change) throws Exception {
        change.prepare(store);
        statements.restart();
        try (var other = LayoutTest.foreign(file)) {
            LayoutTest.execute(other, "PRAGMA busy_timeout = 0");
            statements.before((number, sql) -> {
                if (!sql.startsWith("BEGIN") && statements.seen().contains("BEGIN IMMEDIATE")) {
                    var refused = assertThrows(SQLException.class,
                            () -> LayoutTest.execute(other, "BEGIN IMMEDIATE"), "before " + sql);
                    assertTrue(refused.getMessage().contains("SQLITE_BUSY"), refused.getMessage());
                }
            });
            change.make(store);
        }
        var seen = statements.seen().stream().filter(sql -> !sql.startsWith("PRAGMA")).toList();
        assertEquals("BEGIN IMMEDIATE", seen.getFirst());
        assertEquals("COMMIT", seen.getLast());
        assertEquals(1, seen.stream().filter(sql -> sql.equals("COMMIT")).count());
    }

    /**
     * A new password before each statement in turn. Either it comes in before the check, and the old hash gets
     * nothing, or it has to wait. A store that checks before its transaction, or in one of its own, gives true here.
     */
    @ParameterizedTest
    @EnumSource(names = {"ADD_SIGN_IN", "PROVE"})
    void aNewPasswordNeverComesBetweenTheCheckOfTheHashAndTheWrite(AccessChange change) {
        change.prepare(store);
        statements.restart();
        change.make(store);
        var all = statements.seen().size();
        var outcomes = new HashSet<Boolean>();
        for (var i = 1; i <= all; i++) {
            var target = i;
            openAStore("access-" + i + ".db");
            change.prepare(store);
            var other = impatient();
            var cameIn = new AtomicBoolean();
            statements.restart();
            statements.before((number, sql) -> {
                if (number == target) {
                    cameIn.set(succeeds(() -> other.newPassword(NEW_HASH, at(6))));
                }
            });

            var given = change == AccessChange.PROVE ? store.prove(RUNNING.id(), at(5), HASH)
                    : store.addSignIn(NEW, HASH);

            assertEquals(!cameIn.get(), given, "a new password before statement " + i);
            assertEquals(cameIn.get(), other.signIns().isEmpty(), "a new password before statement " + i);
            outcomes.add(given);
        }
        assertEquals(Set.of(true, false), outcomes);
    }

    @Test
    void theNewHashIsNeverSeenBesideASignInFromBefore() {
        AccessChange.NEW_PASSWORD.prepare(store);
        var other = SqliteAccessStore.open(file);
        var hashes = new ArrayList<String>();
        statements.restart();
        statements.after((number, sql) -> {
            var hash = other.owner().orElseThrow().passwordHash();
            assertEquals(hash.equals(NEW_HASH), other.signIns().isEmpty(), "after " + sql);
            hashes.add(hash);
        });

        store.newPassword(NEW_HASH, at(5));

        assertEquals(NEW_HASH, hashes.getLast());
        assertEquals(1, hashes.stream().filter(NEW_HASH::equals).count(), "only after the COMMIT");
    }

    /** A store that does not wait for others. */
    private AccessStore impatient() {
        return open(real -> new Statements().before((number, sql) -> {
            if (sql.startsWith("BEGIN")) {
                LayoutTest.execute(real, "PRAGMA busy_timeout = 0");
            }
        }).apply(real));
    }

    private static boolean succeeds(Runnable change) {
        try {
            change.run();
            return true;
        } catch (StoreFailed e) {
            return false;
        }
    }

    // Failures

    @ParameterizedTest
    @EnumSource
    void aStatementThatFailsStoresNothingAndTheNextCallWorks(AccessChange change) {
        change.prepare(store);
        var before = State.of(store);
        statements.restart();
        var last = "";
        for (var i = 1; !last.equals("COMMIT"); i++) {
            statements.before(Statements.fail(i));

            var failed = assertThrows(StoreFailed.class, () -> change.make(store));

            var seen = statements.seen();
            last = seen.getLast();
            assertEquals(i, seen.size(), "a statement ran after the failed one: " + seen);
            assertEquals(last.equals("COMMIT"), failed.outcomeUnknown(), last);
            assertTrue(failed.getMessage().startsWith(file + ": "), failed.getMessage());
            statements.restart();
            assertEquals(before, State.of(store), "failed at " + last);
            statements.restart();
        }
        change.make(store);
        assertNotEquals(before, State.of(store));
    }

    @Test
    void aCommitThatFailsAfterItWasStoredIsUnknownAndTheNextCallSeesTheChange() {
        ownerIsSignedIn();
        statements.after(Statements.fail("COMMIT"));

        var failed = assertThrows(StoreFailed.class, () -> store.addKey(key(1), RUNNING.id(), at(1)));

        assertTrue(failed.outcomeUnknown());
        statements.restart();
        assertEquals(List.of(key(1)), store.keys(APPLE));
    }

    @Test
    void aBusyCommitStoresNothingAndTheNextCallWorks() throws Exception {
        ownerIsSignedIn();
        try (var reader = LayoutTest.foreign(file)) {
            LayoutTest.execute(reader, "BEGIN");
            LayoutTest.column(reader, "SELECT id FROM agent_key");
            statements.before((number, sql) -> {
                if (sql.equals("COMMIT")) {
                    LayoutTest.execute(raw, "PRAGMA busy_timeout = 0");
                }
            });
            var failed = assertThrows(StoreFailed.class, () -> store.addKey(key(1), RUNNING.id(), at(1)));
            assertFalse(failed.outcomeUnknown());
            assertTrue(failed.getCause().getMessage().contains("SQLITE_BUSY"), failed.getCause().getMessage());
        }
        statements.restart();
        assertEquals(List.of(), store.keys(APPLE));
        assertTrue(store.addKey(key(2), RUNNING.id(), at(1)));
        assertEquals(List.of(key(2)), store.keys(APPLE));
    }

    @Test
    void aFailedQuestionIsKnownAndTheNextOneWorks() {
        Keys.add(store, key(1));
        statements.restart();
        store.keys(APPLE);
        var all = statements.seen().size();
        for (var i = 1; i <= all; i++) {
            statements.restart();
            statements.before(Statements.fail(i));
            assertFalse(assertThrows(StoreFailed.class, () -> store.keys(APPLE)).outcomeUnknown());
        }
        statements.restart();
        assertEquals(List.of(key(1)), store.keys(APPLE));
    }

    /** The time does not fit into milliseconds. */
    @Test
    void aValueThatCannotBeWrittenIsAFailureAndStoresNothing() {
        AccessChange.NEW_PASSWORD.prepare(store);
        var before = State.of(store);

        assertFalse(assertThrows(StoreFailed.class, () -> store.newPassword(NEW_HASH, Instant.MAX)).outcomeUnknown());

        assertEquals(before, State.of(store));
    }

    @Test
    void aFailureShowsNoHashAndNoFingerprint() {
        AccessChange.ADD_SIGN_IN.prepare(store);
        var again = new SignIn(id(9), RUNNING.fingerprint(), "again", at(2), at(100), Optional.empty());
        for (Consumer<AccessStore> call : List.<Consumer<AccessStore>>of(
                store -> store.addSignIn(again, HASH),
                store -> store.addKey(new AgentKey(id(9), fingerprint(1), APPLE, "again", at(2), at(100),
                        Optional.empty()), RUNNING.id(), at(1)),
                store -> store.newPassword(HASH, Instant.MAX))) {
            var text = new StringWriter();
            assertThrows(StoreFailed.class, () -> call.accept(store)).printStackTrace(new PrintWriter(text));
            for (var secret : List.of(HASH, RUNNING.fingerprint().value(), fingerprint(1).value())) {
                assertFalse(text.toString().contains(secret), text.toString());
            }
        }
    }

    @Test
    void aMissingFileIsAFailureForEveryCallAndNoneIsMade() throws Exception {
        java.nio.file.Files.delete(file);
        for (var change : AccessChange.values()) {
            assertFalse(assertThrows(StoreFailed.class, () -> change.make(store)).outcomeUnknown());
        }
        for (Consumer<AccessStore> question : List.<Consumer<AccessStore>>of(AccessStore::owner, AccessStore::signIns,
                store -> store.signIn(fingerprint(1)), store -> store.earlierSignIn(fingerprint(1)),
                store -> store.key(fingerprint(1)), store -> store.keys(APPLE))) {
            assertThrows(StoreFailed.class, () -> question.accept(store));
        }
        assertEquals(Set.of("access.db.lock"), DatabaseTest.files(temp).keySet());
    }

    @ParameterizedTest
    @ValueSource(strings = {"application_id = 1263092300", "user_version = 2", "user_version = 0"})
    void aCallThatFindsAnotherMarkOrNumberFailsAndChangesNothing(String changed) throws Exception {
        ownerIsSignedIn();
        try (var foreign = LayoutTest.foreign(file)) {
            LayoutTest.execute(foreign, "PRAGMA " + changed);
        }
        var before = java.nio.file.Files.readAllBytes(file);

        assertFalse(assertThrows(StoreFailed.class, () -> store.addKey(key(1), RUNNING.id(), at(1))).outcomeUnknown());
        assertThrows(StoreFailed.class, () -> store.keys(APPLE));

        assertArrayEquals(before, java.nio.file.Files.readAllBytes(file));
    }

    /** As when an old file is put in the place of the one that was opened. */
    @Test
    void aCallThatFindsAnOlderNumberFails() {
        var newer = new SqliteAccessStore(file, 2, UnaryOperator.identity());
        var failed = assertThrows(StoreFailed.class, () -> newer.keys(APPLE));
        assertEquals("the layout is 1 and not 2", failed.getCause().getMessage());
    }

    // Settings and connections

    @Test
    void aCallWhoseSettingDoesNotHoldFails() {
        ownerIsSignedIn();
        statements.before((number, sql) -> {
            if (sql.equals("PRAGMA synchronous")) {
                LayoutTest.execute(raw, "PRAGMA synchronous = 2");
            }
        });
        var failed = assertThrows(StoreFailed.class, () -> store.addKey(key(1), RUNNING.id(), at(1)));
        assertTrue(failed.getCause().getMessage().contains("synchronous is 2 and not 3"));
    }

    @Test
    void noConnectionStaysOpenAfterACall() throws Exception {
        var all = new ArrayList<Connection>();
        var own = open(real -> {
            all.add(real);
            return real;
        });
        AccessChange.ADD_SIGN_IN.prepare(own);
        State.of(own);
        assertThrows(StoreFailed.class, () -> own.addKey(key(1), RUNNING.id(), at(1)));

        assertTrue(all.size() > 10);
        for (var connection : all) {
            assertTrue(connection.isClosed());
        }
    }

    @Test
    void aFingerprintThatTheSameCallWouldForgetIsStillTaken() {
        AccessChange.ADD_SIGN_IN.prepare(store);
        var before = State.of(store);
        var again = new SignIn(id(9), FORGOTTEN.fingerprint(), "again", NEW.begin(), NEW.end(), Optional.empty());

        assertFalse(assertThrows(StoreFailed.class, () -> store.addSignIn(again, HASH)).outcomeUnknown());

        assertEquals(before, State.of(store));
    }

    @Test
    void aSignInThatEndsAsItBeginsIsAddedToo() {
        AccessChange.MAKE_OWNER.make(store);
        var signIn = AccessChange.signIn(1, at(1), at(1));

        assertTrue(store.addSignIn(signIn, HASH));

        assertEquals(List.of(signIn), store.signIns());
    }

    /** The shared tests add the key first. */
    @Test
    void aSignInAndAKeyMayShareAFingerprintInThisOrderToo() {
        AccessChange.MAKE_OWNER.make(store);
        store.addSignIn(RUNNING, HASH);
        assertTrue(store.addKey(key(3), RUNNING.id(), at(1)));

        assertEquals(Optional.of(RUNNING), store.signIn(fingerprint(3)));
        assertEquals(Optional.of(key(3)), store.key(fingerprint(3)));
    }
}
