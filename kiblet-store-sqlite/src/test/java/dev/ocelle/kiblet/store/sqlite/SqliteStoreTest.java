// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ACTS;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.addAll;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.proposed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What happens when storage fails. {@link SqliteStoreContractTest} tests everything else. */
class SqliteStoreTest {

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final Act FIRST = proposed(8, 80, 1);
    private static final Act NEXT = proposed(9, 90, 1);

    @TempDir
    Path temp;

    private Path database;
    private Statements statements;
    /** The connection of the store, past {@link #statements}. */
    private Connection raw;
    private SqliteStore store;

    @BeforeEach
    void openAStoreWithOneEntry() {
        database = temp.resolve("kiblet.db");
        open();
        addAll(store, List.of(FIRST));
        statements.restart();
    }

    @AfterEach
    void close() {
        store.close();
    }

    private void open() {
        statements = new Statements();
        store = new SqliteStore(Database.open(database, new Files(), LayoutTest.layoutWith(), real -> {
            raw = real;
            return statements.apply(real);
        }));
        statements.restart();
    }

    private void reopen() {
        store.close();
        open();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aStatementThatFailsBeforeTheCommitStoresNothingAndTheNextChangeWorks(boolean caught) {
        var all = statementsOfAFullChange();
        assertEquals("BEGIN IMMEDIATE", all.getFirst());
        assertEquals("COMMIT", all.getLast());
        for (var i = 1; i < all.size(); i++) {
            statements.restart();
            statements.before(Statements.fail(i));

            var failed = assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
                for (var act : ACTS) {
                    try {
                        changes.add(Instant.EPOCH, act);
                    } catch (StoreFailed e) {
                        if (!caught) {
                            throw e;
                        }
                        assertThrows(StoreFailed.class, changes::history);
                        assertThrows(StoreFailed.class, changes::rules);
                        assertThrows(StoreFailed.class, changes::projects);
                    }
                }
                return null;
            }), all.get(i - 1));

            assertFalse(failed.outcomeUnknown());
            var seen = statements.seen();
            assertEquals(i + 1, seen.size(), "a statement ran after the failed one: " + seen);
            assertEquals("ROLLBACK", seen.getLast());
            statements.restart();
            assertStored(FIRST);
        }
        addAll(store, List.of(NEXT));
        reopen();
        assertStored(FIRST, NEXT);
    }

    /** Runs on a store of its own. */
    private List<String> statementsOfAFullChange() {
        var counting = new Statements();
        try (var other = new SqliteStore(Database.open(temp.resolve("other.db"), new Files(),
                LayoutTest.layoutWith(), counting))) {
            counting.restart();
            addAll(other, ACTS);
            return counting.seen();
        }
    }

    @Test
    void aFailedQuestionIsKnownAndTheNextOneWorks() {
        store.ask(ALICE, OwnerView::history);
        var last = statements.seen().size();
        assertEquals("BEGIN", statements.seen().getFirst());
        assertEquals("ROLLBACK", statements.seen().getLast());
        for (var i = 1; i < last; i++) {
            statements.restart();
            statements.before(Statements.fail(i));
            var failed = assertThrows(StoreFailed.class, () -> store.ask(ALICE, OwnerView::history));
            assertFalse(failed.outcomeUnknown());
            statements.restart();
            assertStored(FIRST);
        }
    }

    @Test
    void aFailureIsReportedEvenIfTheFunctionThrowsSomethingElse() {
        statements.before(Statements.fail(2));
        assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
            try {
                changes.add(Instant.EPOCH, NEXT);
            } catch (StoreFailed e) {
                throw new IllegalArgumentException("thrown by the function");
            }
            return null;
        }));
        statements.restart();
        assertStored(FIRST);
    }

    // COMMIT and ROLLBACK

    @Test
    void afterAFailedCommitTheOutcomeIsUnknownAndNothingWorksUntilOpenedAgain() throws Exception {
        statements.before(Statements.fail("COMMIT"));
        assertOutcomeUnknownAndGivenUp();
        reopen();
        assertStored(FIRST);
    }

    @Test
    void aCommitThatFailsAfterItWasStoredIsFoundWhenOpenedAgain() throws Exception {
        statements.after(Statements.fail("COMMIT"));
        assertOutcomeUnknownAndGivenUp();
        reopen();
        assertStored(FIRST, NEXT);
    }

    @Test
    void aBusyCommitStoresNothingAndTheNextChangeWorks() throws Exception {
        try (var reader = readerInTheWay()) {
            var failed = assertThrows(StoreFailed.class, () -> addAll(store, List.of(NEXT)));
            assertFalse(failed.outcomeUnknown());
            LayoutTest.execute(reader, "COMMIT");
        }
        assertStored(FIRST);
        addAll(store, List.of(proposed(7, 70, 1)));
        reopen();
        assertStored(FIRST, proposed(7, 70, 1));
    }

    @Test
    void aBusyCommitThatCannotBeRolledBackIsUnknown() throws Exception {
        try (var reader = readerInTheWay()) {
            statements.before(Statements.fail("ROLLBACK"));
            var failed = assertOutcomeUnknownAndGivenUp();
            assertTrue(failed.getSuppressed()[0].getMessage().contains("SQLITE_BUSY"));
        }
        reopen();
        assertStored(FIRST);
    }

    /** Another connection that reads keeps a commit from writing. */
    private Connection readerInTheWay() throws SQLException {
        LayoutTest.execute(raw, "PRAGMA busy_timeout = 50");
        var reader = LayoutTest.foreign(database);
        LayoutTest.execute(reader, "BEGIN");
        LayoutTest.column(reader, "SELECT seq FROM history");
        return reader;
    }

    private StoreFailed assertOutcomeUnknownAndGivenUp() throws SQLException {
        var failed = assertThrows(StoreFailed.class, () -> addAll(store, List.of(NEXT)));
        assertTrue(failed.outcomeUnknown());
        assertGivenUp();
        return failed;
    }

    private void assertGivenUp() throws SQLException {
        assertTrue(raw.isClosed());
        statements.restart();
        for (var later : List.<Runnable>of(() -> addAll(store, List.of(NEXT)),
                () -> store.ask(ALICE, OwnerView::history), () -> store.ask(APPLE, ProjectView::approved))) {
            var refused = assertThrows(StoreFailed.class, later::run);
            assertTrue(refused.getMessage().contains("Restart Kiblet"), refused.getMessage());
            assertFalse(refused.outcomeUnknown(), "a refused call stored nothing");
        }
        assertEquals(List.of(), statements.seen());
    }

    @Test
    void aFailedRollbackAfterTheFunctionThrewStoresNothingAndGivesUp() throws Exception {
        statements.before(Statements.fail("ROLLBACK"));
        var failed = assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
            changes.add(Instant.EPOCH, NEXT);
            throw new IllegalArgumentException("thrown by the function");
        }));
        assertFalse(failed.outcomeUnknown());
        assertEquals("thrown by the function", failed.getSuppressed()[0].getMessage());
        assertGivenUp();
        reopen();
        assertStored(FIRST);
    }

    @Test
    void aFailedRollbackAfterAFailedStatementNamesBoth() {
        statements.before((number, sql) -> {
            if (!sql.startsWith("BEGIN")) {
                throw new SQLException("made to fail: " + sql);
            }
        });
        var failed = assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
            addOrCatch(changes, NEXT, true);
            throw new IllegalArgumentException("thrown by the function");
        }));
        assertEquals("made to fail: ROLLBACK", failed.getCause().getMessage());
        assertTrue(failed.getSuppressed()[0].getCause().getMessage().startsWith("made to fail: SELECT"));
    }

    @Test
    void aFailedEndOfAQuestionGivesUpToo() throws Exception {
        statements.before(Statements.fail("ROLLBACK"));
        var failed = assertThrows(StoreFailed.class, () -> store.ask(ALICE, OwnerView::history));
        assertFalse(failed.outcomeUnknown());
        assertGivenUp();
    }

    // A full disk

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aFullDiskStoresNothingAlsoIfTheFunctionGoesOnWithSomethingThatFits(boolean caught) throws Exception {
        limitPages(2);
        var failed = assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
            changes.add(Instant.EPOCH, proposed(7, 70, 1));
            addOrCatch(changes, tooBig(), caught);
            changes.add(Instant.EPOCH, NEXT);
            return null;
        }));
        assertFalse(failed.outcomeUnknown());
        assertInstanceOf(SQLException.class, failed.getCause());
        assertTrue(failed.getCause().getMessage().contains("SQLITE_FULL"), failed.getCause().getMessage());
        assertStored(FIRST);

        addAll(store, List.of(NEXT));
        reopen();
        assertStored(FIRST, NEXT);
    }

    /** SQLite may end the transaction itself when the disk is full. Then every later statement would count alone. */
    @Test
    void aTransactionThatSqliteHasAlreadyEndedStoresNothing() {
        statements.before((number, sql) -> {
            if (sql.startsWith("INSERT INTO version ")) {
                LayoutTest.execute(raw, "ROLLBACK");
                throw new SQLException("made to fail, and the transaction is gone");
            }
        });
        var failed = assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
            addOrCatch(changes, NEXT, true);
            addOrCatch(changes, ACTS.getFirst(), true);
            return null;
        }));
        assertFalse(failed.outcomeUnknown());
        statements.restart();
        assertStored(FIRST);
        addAll(store, List.of(NEXT));
        reopen();
        assertStored(FIRST, NEXT);
    }

    private static void addOrCatch(OwnerChanges changes, Act act, boolean caught) {
        try {
            changes.add(Instant.EPOCH, act);
        } catch (StoreFailed e) {
            if (!caught) {
                throw e;
            }
        }
    }

    private static Act tooBig() {
        return new Act.Proposed(HistoryGuardTest.rule(6), HistoryGuardTest.version(60), 1,
                new Content("x".repeat(100_000), "because", Priority.P0, new Reach.AllProjects(), Set.of(), Set.of(),
                        List.of()), Optional.empty());
    }

    private void limitPages(int more) throws SQLException {
        var pages = Integer.parseInt(LayoutTest.column(raw, "PRAGMA page_count").getFirst());
        LayoutTest.execute(raw, "PRAGMA max_page_count = " + (pages + more));
    }

    // Other ways to break a call

    @Test
    void anActThatCannotBeWrittenStoresNothingEvenIfTheFunctionGoesOn() {
        assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
            assertThrows(StoreFailed.class, () -> changes.add(Instant.MAX, NEXT));
            return null;
        }));
        assertStored(FIRST);
    }

    /** Without the check, the entry would be stored here without its version. */
    @Test
    void anErrorInsideAnActStoresNothingEvenIfTheFunctionGoesOn() {
        statements.before((number, sql) -> {
            if (sql.startsWith("INSERT INTO version ")) {
                throw new StackOverflowError("made to fail");
            }
        });
        var failed = assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
            assertThrows(Throwable.class, () -> changes.add(Instant.EPOCH, NEXT));
            return null;
        }));
        assertInstanceOf(StackOverflowError.class, failed.getCause());
        assertFalse(failed.outcomeUnknown());
        statements.restart();
        assertStored(FIRST);
    }

    @Test
    void aViewCannotBeUsedAfterItsCall() {
        var kept = new ArrayList<OwnerChanges>();
        store.change(ALICE, kept::add);
        assertThrows(IllegalStateException.class, () -> kept.getFirst().add(Instant.EPOCH, NEXT));
        assertThrows(IllegalStateException.class, () -> kept.getFirst().history());
        assertStored(FIRST);
    }

    /** The transaction is gone, so what such a view wrote would be stored alone. */
    @Test
    void aViewCannotBeUsedAfterItsCallThrew() {
        var kept = new ArrayList<OwnerChanges>();
        assertThrows(IllegalArgumentException.class, () -> store.change(ALICE, changes -> {
            kept.add(changes);
            throw new IllegalArgumentException("thrown by the function");
        }));
        assertThrows(IllegalStateException.class, () -> kept.getFirst().add(Instant.EPOCH, NEXT));
        assertStored(FIRST);
    }

    /** It could still be running when the call ends, and then store an act alone. */
    @Test
    void aViewCannotBeUsedOnAnotherThread() {
        store.change(ALICE, changes -> {
            var other = CompletableFuture.runAsync(() -> changes.add(Instant.EPOCH, NEXT));
            var failed = assertThrows(ExecutionException.class, () -> other.get(10, TimeUnit.SECONDS));
            assertInstanceOf(IllegalStateException.class, failed.getCause());
            changes.add(Instant.EPOCH, ACTS.getFirst());
            return null;
        });
        assertStored(FIRST, ACTS.getFirst());
    }

    @Test
    void anUnknownKindOfLinkIsAFailure() throws Exception {
        LayoutTest.execute(raw,
                "INSERT INTO version_link (version, position, kind) SELECT id, 1, 'new-kind' FROM version");
        var failed = assertThrows(StoreFailed.class, () -> store.ask(ALICE, OwnerView::rules));
        assertTrue(failed.getCause().getMessage().contains("new-kind"));
    }

    @Test
    void anUnknownActIsAFailure() throws Exception {
        LayoutTest.execute(raw, "INSERT INTO history (seq, at, who, who_kind, act)"
                + " VALUES (2, 0, 'Alice', 'PERSON', 'new-act')");
        var failed = assertThrows(StoreFailed.class, () -> store.ask(ALICE, OwnerView::history));
        assertTrue(failed.getCause().getMessage().contains("new-act"));
    }

    // Closing

    @Test
    void closingFromInsideACallIsRefusedAndASecondCloseDoesNothing() {
        store.ask(ALICE, view -> assertThrows(IllegalStateException.class, store::close));
        assertStored(FIRST);
        store.close();
        store.close();
    }

    @Test
    void aFailedCloseIsReportedAndFreesTheDatabase() throws Exception {
        statements.failClose();
        assertThrows(StoreFailed.class, store::close);
        assertThrows(IllegalStateException.class, () -> store.ask(ALICE, OwnerView::history));
        raw.close();
        open();
        assertStored(FIRST);
    }

    /** The connection is still open here, with the transaction in it. */
    @Test
    void afterAnUnknownOutcomeNothingWorksEvenIfTheConnectionCouldNotBeClosed() {
        statements.failClose();
        statements.before(Statements.fail("COMMIT"));
        var failed = assertThrows(StoreFailed.class, () -> addAll(store, List.of(NEXT)));
        assertTrue(failed.outcomeUnknown());
        assertEquals("made to fail: close", failed.getSuppressed()[0].getMessage());
        statements.restart();
        for (var i = 0; i < 3; i++) {
            assertThrows(StoreFailed.class, () -> addAll(store, List.of(NEXT)));
        }
        reopen();
        assertStored(FIRST);
    }

    private void assertStored(Act... acts) {
        assertEquals(List.of(acts),
                store.ask(ALICE, OwnerView::history).stream().map(entry -> entry.act()).toList());
    }
}
