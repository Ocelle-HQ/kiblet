// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.version;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.at;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.sqlite.ProgressHandler;

/** What the port does not show about exceptions and drift. {@link SqliteExceptionsContractTest} tests the rest. */
class ExceptionRecordsTest {

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final ProjectId BANANA = new ProjectId("banana");
    private static final Identity ROBOT = new Identity("Robot", Identity.Kind.AGENT);
    private static final DriftReport ABOUT = new DriftReport(version(3), new Case("work", "place"), "wrong");
    private static final RequestTexts TEXTS = new RequestTexts("reason", "side effects", Optional.of("refutation"));

    /** A request, the yes to it, its withdrawal and a drift report. Together they fill the tables of this package. */
    static final List<Consumer<Store>> CHANGES = List.of(
            store -> ask(store, APPLE, 1),
            store -> byOwner(store, changes -> changes.answer(at(2), id(1), true)),
            store -> byOwner(store, changes -> changes.withdraw(at(3), id(1))),
            store -> drift(store, APPLE, "digest 4"));

    @TempDir
    Path temp;

    static ExceptionId id(int number) {
        return new ExceptionId(new UUID(5, number));
    }

    static void ask(Store store, ProjectId project, int number) {
        store.change(project, changes -> {
            changes.ask(at(1), ROBOT, id(number), ABOUT, TEXTS, "digest 1");
            return null;
        });
    }

    static void drift(Store store, ProjectId project, String digest) {
        store.change(project, changes -> {
            changes.drift(at(4), ROBOT, ABOUT, digest);
            return null;
        });
    }

    static void byOwner(Store store, Consumer<OwnerChanges> change) {
        store.change(ALICE, changes -> {
            change.accept(changes);
            return null;
        });
    }

    /** Rules and projects, and the first so many of {@link #CHANGES}. */
    static void fill(SqliteStore store, int howMany) {
        HistoryGuardTest.addAll(store, HistoryGuardTest.ACTS);
        CHANGES.subList(0, howMany).forEach(change -> change.accept(store));
    }

    /** Every row of a new database after {@link #fill}. */
    static List<String> rowsAfter(int howMany, Path database) throws SQLException {
        try (var store = SqliteStore.open(database)) {
            fill(store, howMany);
        }
        return BackupTest.everyRow(database);
    }

    @Test
    void eachRowHasWhoWhenAndWhatTheHistoryHadThen() throws Exception {
        var database = temp.resolve("kiblet.db");
        try (var store = SqliteStore.open(database)) {
            fill(store, CHANGES.size());
        }
        var acts = HistoryGuardTest.ACTS.size();
        try (var foreign = LayoutTest.foreign(database)) {
            assertEquals(List.of("1 apple " + acts + " 1 Robot AGENT work place digest 1 wrong reason side effects"
                    + " refutation"), LayoutTest.column(foreign, """
                    SELECT concat_ws(' ', seq, project, after_history, at, who, who_kind, work, place, digest, wrong,
                        reason, side_effects, refutation) FROM exception_request"""));
            assertEquals(List.of("1 2 Alice"),
                    LayoutTest.column(foreign, "SELECT concat_ws(' ', is_yes, at, who) FROM exception_answer"));
            assertEquals(List.of("3 Alice"),
                    LayoutTest.column(foreign, "SELECT concat_ws(' ', at, who) FROM exception_withdrawal"));
            assertEquals(List.of("1 apple " + acts + " 4 Robot AGENT work place digest 4 wrong"),
                    LayoutTest.column(foreign, """
                    SELECT concat_ws(' ', seq, project, after_history, at, who, who_kind, work, place, digest, wrong)
                    FROM drift_report"""));
        }
    }

    /** Every statement but the commit, which {@link SqliteStoreTest} tests. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void aStatementThatFailsStoresNothingAndTheNextCallWorks(int number) throws Exception {
        var database = temp.resolve("kiblet.db");
        var statements = new Statements();
        var change = CHANGES.get(number - 1);
        List<String> all;
        try (var other = CrashChild.open(temp.resolve("counted.db"), statements)) {
            fill(other, number - 1);
            statements.restart();
            change.accept(other);
            all = statements.seen();
        }
        assertEquals("COMMIT", all.getLast());
        assertTrue(all.stream().anyMatch(sql -> sql.startsWith("INSERT")), all::toString);

        var before = rowsAfter(number - 1, temp.resolve("before.db"));
        try (var store = CrashChild.open(database, statements)) {
            fill(store, number - 1);
            for (var i = 1; i < all.size(); i++) {
                statements.restart();
                statements.before(Statements.fail(i));

                assertFalse(assertThrows(StoreFailed.class, () -> change.accept(store), all.get(i - 1))
                        .outcomeUnknown());
                assertEquals(before, BackupTest.everyRow(database), all.get(i - 1));
            }
            statements.restart();
            change.accept(store);
        }
        assertEquals(rowsAfter(number, temp.resolve("clean.db")), BackupTest.everyRow(database));
    }

    @Test
    void aSecondAnswerAndWhatIsAboutNothingAreRefused() throws Exception {
        var database = temp.resolve("kiblet.db");
        try (var store = SqliteStore.open(database)) {
            fill(store, CHANGES.size());
            var before = BackupTest.everyRow(database);
            var none = new DriftReport(new VersionId(new UUID(2, 99)), ABOUT.about(), "wrong");
            List<Consumer<Store>> mistakes = List.of(
                    same -> ask(same, BANANA, 1),
                    same -> byOwner(same, changes -> changes.answer(at(9), id(1), false)),
                    same -> byOwner(same, changes -> changes.withdraw(at(9), id(1))),
                    same -> byOwner(same, changes -> changes.answer(at(9), id(2), true)),
                    same -> byOwner(same, changes -> changes.withdraw(at(9), id(2))),
                    same -> same.change(APPLE, changes -> {
                        changes.ask(at(9), ROBOT, id(3), none, TEXTS, "digest");
                        return null;
                    }),
                    same -> same.change(APPLE, changes -> {
                        changes.drift(at(9), ROBOT, none, "digest");
                        return null;
                    }));
            for (var mistake : mistakes) {
                assertThrows(StoreFailed.class, () -> mistake.accept(store));
            }
            assertEquals(before, BackupTest.everyRow(database));
        }
    }

    // What is read

    /** Issue 9: also with thousands of rows a question of a project reads only its own, in their order. */
    @Test
    void eachQuestionUsesItsIndexAndDoesNotSort() throws Exception {
        var byProject = "exception_request_by_project (project=? AND after_history>?)";
        assertPlan("COVERING INDEX " + byProject, store -> store.ask(APPLE, ProjectView::exceptions));
        assertPlan(byProject, store -> store.ask(APPLE, view -> view.texts(id(1))));
        assertPlan("COVERING INDEX drift_report_by_digest (project=? AND digest=? AND after_history>?)",
                store -> store.ask(APPLE, view -> view.hasDrift("digest")));
        assertPlan("drift_report_in_order (project=?)",
                store -> store.ask(ALICE, view -> view.drift(Optional.of(APPLE), Optional.empty(), 10)));
        assertPlan("drift_report_in_order (project=? AND rowid<?)",
                store -> store.ask(ALICE, view -> view.drift(Optional.of(APPLE), Optional.of(5L), 10)));
        assertPlan("INTEGER PRIMARY KEY (rowid<?)",
                store -> store.ask(ALICE, view -> view.drift(Optional.empty(), Optional.of(5L), 10)));
        assertPlan("SCAN r", store -> store.ask(ALICE, OwnerView::exceptions));
    }

    /** The plan of the statement that reads one of the two big tables. */
    private void assertPlan(String expected, Consumer<Store> question) throws SQLException {
        var statements = new Statements();
        var database = temp.resolve("plans.db");
        try (var store = CrashChild.open(database, statements)) {
            statements.restart();
            question.accept(store);
        }
        var queries = statements.seen().stream()
                .filter(sql -> sql.contains("exception_request") || sql.contains("drift_report")).toList();
        assertEquals(1, queries.size(), queries::toString);
        try (var foreign = LayoutTest.foreign(database); var statement = foreign.createStatement();
                var rows = statement.executeQuery("EXPLAIN QUERY PLAN " + queries.getFirst())) {
            var plan = new ArrayList<String>();
            while (rows.next()) {
                plan.add(rows.getString("detail"));
            }
            assertTrue(plan.getFirst().contains(expected), plan::toString);
            assertTrue(plan.stream().noneMatch(line -> line.contains("TEMP B-TREE")), plan::toString);
        }
    }

    @Test
    void aListOfRequestsAsksForNoLongText() {
        var statements = new Statements();
        try (var store = CrashChild.open(temp.resolve("kiblet.db"), statements)) {
            fill(store, CHANGES.size());
            statements.restart();
            assertEquals(1, store.ask(APPLE, ProjectView::exceptions).size());
            assertEquals(1, store.ask(ALICE, OwnerView::exceptions).size());
        }
        var queries = statements.seen().stream().filter(sql -> sql.contains("exception_request")).toList();
        assertEquals(2, queries.size(), queries::toString);
        for (var sql : queries) {
            for (var text : List.of("reason", "side_effects", "refutation", "*")) {
                assertFalse(sql.contains(text), sql);
            }
        }
    }

    /** Neither what others have, nor what was there before the project became public, makes a reply slower. */
    @Test
    void whatOthersHaveAndWhatWasBeforeIsNotRead() throws Exception {
        var raw = new Connection[1];
        try (var store = new SqliteStore(Database.open(temp.resolve("kiblet.db"), new Files(), LayoutTest.layoutWith(),
                real -> raw[0] = real))) {
            fill(store, CHANGES.size());
            isPublic(store, false);
            isPublic(store, true);
            for (var project : List.of(APPLE, BANANA)) {
                ask(store, project, project.equals(APPLE) ? 2 : 3);
                drift(store, project, "digest 5");
            }
            List<Consumer<Store>> questions = List.of(
                    same -> assertEquals(1, same.ask(APPLE, ProjectView::exceptions).size()),
                    same -> assertEquals(Optional.of(TEXTS), same.ask(APPLE, view -> view.texts(id(2)))),
                    same -> assertEquals(Optional.empty(), same.ask(APPLE, view -> view.texts(id(3)))),
                    same -> assertEquals(true, same.ask(APPLE, view -> view.hasDrift("digest 5"))),
                    same -> assertEquals(false, same.ask(APPLE, view -> view.hasDrift("digest 4"))));
            var before = steps(raw[0], store, questions);
            var ofTheOwner = steps(raw[0], store, List.of(same -> same.ask(ALICE, OwnerView::exceptions)));

            IntStream.range(10, 60).forEach(number -> {
                ask(store, BANANA, number);
                drift(store, BANANA, "digest " + number % 7);
            });

            assertEquals(before, steps(raw[0], store, questions), "steps after others have more");
            assertNotEquals(ofTheOwner, steps(raw[0], store, List.of(same -> same.ask(ALICE, OwnerView::exceptions))),
                    "the steps are not counted");
            // The identifier of another project's request takes as long as a made-up one.
            assertEquals(before.get(2), steps(raw[0], store, List.of(
                    same -> same.ask(APPLE, view -> view.texts(id(99))))).getFirst(), "steps for a made-up request");
        }
    }

    @Test
    void whatWasBeforeAProjectBecamePublicIsNotRead() throws Exception {
        var few = stepsAfter(1, "few.db");
        assertEquals(few, stepsAfter(50, "many.db"));
    }

    /** The steps of each question of a project that stored so many things before it became public, and one after. */
    private List<Integer> stepsAfter(int before, String name) throws SQLException {
        var raw = new Connection[1];
        try (var store = new SqliteStore(Database.open(temp.resolve(name), new Files(), LayoutTest.layoutWith(),
                real -> raw[0] = real))) {
            HistoryGuardTest.addAll(store, HistoryGuardTest.ACTS);
            isPublic(store, false);
            IntStream.range(0, before).forEach(number -> {
                ask(store, APPLE, 100 + number);
                drift(store, APPLE, "digest");
            });
            isPublic(store, true);
            ask(store, APPLE, 1);
            return steps(raw[0], store, List.of(
                    same -> assertEquals(1, same.ask(APPLE, ProjectView::exceptions).size()),
                    same -> assertEquals(Optional.empty(), same.ask(APPLE, view -> view.texts(id(100)))),
                    same -> assertEquals(false, same.ask(APPLE, view -> view.hasDrift("digest")))));
        }
    }

    private static void isPublic(Store store, boolean isPublic) {
        byOwner(store, changes -> changes.add(at(5),
                new Act.ProjectChanged(new Project(APPLE, "Apple", isPublic, Set.of()))));
    }

    /** As in {@link ProjectQuestionTest}: unlike a time, this number is the same on every run. */
    private static List<Integer> steps(Connection raw, Store store, List<Consumer<Store>> questions)
            throws SQLException {
        var found = new ArrayList<Integer>();
        for (var question : questions) {
            var steps = new AtomicInteger();
            ProgressHandler.setHandler(raw, 1, new ProgressHandler() {
                @Override
                protected int progress() {
                    steps.incrementAndGet();
                    return 0;
                }
            });
            question.accept(store);
            ProgressHandler.clearHandler(raw);
            found.add(steps.get());
        }
        return found;
    }
}
