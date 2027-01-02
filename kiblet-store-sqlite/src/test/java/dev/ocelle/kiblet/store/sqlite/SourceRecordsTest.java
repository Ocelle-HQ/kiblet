// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.BackupTest.everyRow;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.store.sqlite.CrashChild.Contents;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What the port does not show about sources. {@link SqliteSourceRecordsContractTest} tests everything else. */
class SourceRecordsTest {

    static final SourceKey SOURCE = new SourceKey("records", "https://example.org/records.git", "main", "docs",
            Optional.empty());
    static final SourceState STATE = new SourceState(Optional.of("rev 1"), Optional.of(at(1)),
            Optional.of(Failure.TOO_SLOW), Optional.of(at(2)), "messages");
    private static final ProjectId APPLE = new ProjectId("apple");
    private static final Identity ROBOT = new Identity("Robot", Identity.Kind.AGENT);

    /**
     * A first reading; a reading with a changed record, a new one and a state; an answer; a mark. Together they fill
     * every table about sources.
     */
    static final List<Consumer<Store>> CHANGES = List.of(
            store -> store.change(SOURCE, changes -> {
                changes.noticed(at(1), entry(1, 1, ReportKind.NEW, null));
                return null;
            }),
            store -> store.change(SOURCE, changes -> {
                changes.noticed(at(2), entry(2, 1, ReportKind.CHANGED, 1));
                changes.noticed(at(2), entry(3, 2, ReportKind.NEW, null));
                changes.state(at(2), STATE);
                return null;
            }),
            store -> store.change(ALICE, changes -> {
                changes.answer(at(3), SOURCE, entry(4, 1, null, 1), true);
                return null;
            }),
            store -> store.change(APPLE, changes -> {
                changes.dealtWith(at(4), ROBOT, id(2));
                return null;
            }));

    @TempDir
    Path temp;

    private Path database;

    @BeforeEach
    void nameTheDatabase() {
        database = temp.resolve("kiblet.db");
    }

    static Instant at(long millis) {
        return Instant.ofEpochMilli(millis);
    }

    static EntryId id(int number) {
        return new EntryId(new UUID(3, number));
    }

    /** No report or no question: null. */
    static Noticed entry(int id, int number, ReportKind report, Integer question) {
        return new Noticed(id(id), number, "docs/" + number + ".md", "rev " + id, "text " + id,
                "standings 1\nwhole COUNTS\ndiffers decision " + id + "\n", Optional.ofNullable(report),
                Optional.ofNullable(question).map(q -> new QuestionId(new UUID(4, q))));
    }

    /** The first so many of {@link #CHANGES}. */
    static void change(Store store, int howMany) {
        CHANGES.subList(0, howMany).forEach(change -> change.accept(store));
    }

    /** Every row of a new database after the first so many of {@link #CHANGES}. */
    static List<String> rowsAfter(int howMany, Path database) throws SQLException {
        try (var store = SqliteStore.open(database)) {
            change(store, howMany);
        }
        return BackupTest.everyRow(database);
    }

    @Test
    void everyOlderRowStaysAfterAnswersMarksAndLaterReadings() throws Exception {
        try (var store = SqliteStore.open(database)) {
            change(store, CHANGES.size());
            store.change(SOURCE, changes -> {
                changes.noticed(at(5), entry(5, 1, ReportKind.NO_LONGER_COUNTS, 2));
                changes.state(at(5), new SourceState(Optional.of("rev 5"), Optional.of(at(5)), Optional.empty(),
                        Optional.empty(), ""));
                return null;
            });
            store.change(ALICE, changes -> {
                changes.answer(at(6), SOURCE, entry(6, 1, null, 2), false);
                changes.dealtWith(at(7), id(5));
                return null;
            });
        }

        assertRows("""
                1 1 1 1 text 1 differs decision 1 NEW - - -
                2 1 1 2 text 2 differs decision 2 CHANGED 1 - -
                3 1 2 2 text 3 differs decision 3 NEW - - -
                4 1 1 3 text 4 differs decision 4 - 1 1 Alice
                5 1 1 5 text 5 differs decision 5 NO_LONGER_COUNTS 2 - -
                6 1 1 6 text 6 differs decision 6 - 2 0 Alice
                """, "substr(id, -1), source, number, at, text, trim(substr(standings, 26), char(10)), report,"
                + " substr(question, -1), is_yes, answered_by FROM record_entry ORDER BY seq");
        assertRows("""
                1 2 rev 1 1 TOO_SLOW 2 messages
                1 5 rev 5 5 - -\s
                """, "source, at, revision, read_since, failure, failing_since, messages FROM source_state"
                + " ORDER BY seq");
        assertRows("""
                2 apple 4 Robot AGENT
                5  7 Alice PERSON
                """, "substr(entry, -1), project, at, who, who_kind FROM report_mark ORDER BY entry");
    }

    /** The columns of each row, with a space between them and - for null. */
    private void assertRows(String expected, String columnsAndTable) throws SQLException {
        var from = columnsAndTable.indexOf(" FROM ");
        var columns = columnsAndTable.substring(0, from).replaceAll("(substr\\(\\w+, -1\\)|\\w+)(, |$)",
                "coalesce($1, '-')$2");
        try (var foreign = LayoutTest.foreign(database)) {
            assertEquals(expected.lines().toList(), LayoutTest.column(foreign,
                    "SELECT concat_ws(' ', " + columns + ")" + columnsAndTable.substring(from)));
        }
    }

    /** Every statement but the commit, which {@link SqliteStoreTest} tests. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void aStatementThatFailsStoresNothingAndTheNextCallWorks(int number) throws Exception {
        var statements = new Statements();
        List<String> all;
        try (var other = CrashChild.open(temp.resolve("counted.db"), statements)) {
            change(other, number - 1);
            statements.restart();
            CHANGES.get(number - 1).accept(other);
            all = statements.seen();
        }
        assertEquals("COMMIT", all.getLast());
        assertTrue(all.stream().anyMatch(sql -> sql.startsWith("INSERT")), all::toString);

        try (var store = CrashChild.open(database, statements)) {
            change(store, number - 1);
            var before = store.ask(ALICE, OwnerView::sources);
            for (var i = 1; i < all.size(); i++) {
                statements.restart();
                statements.before(Statements.fail(i));

                var failed = assertThrows(StoreFailed.class, () -> CHANGES.get(number - 1).accept(store),
                        all.get(i - 1));

                assertFalse(failed.outcomeUnknown());
                statements.restart();
                assertEquals(before, store.ask(ALICE, OwnerView::sources), all.get(i - 1));
            }
            CHANGES.get(number - 1).accept(store);
        }
        assertEquals(rowsAfter(number, temp.resolve("clean.db")), BackupTest.everyRow(database));
    }

    @Test
    void aStatementThatFailsWhileThePastIsReadFailsTheCall() {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            change(store, CHANGES.size());
            List<Runnable> calls =
                    List.of(() -> past(store, 1),
                            () -> store.change(SOURCE, changes -> changes.leftOutRecords(_ -> true)));
            for (var call : calls) {
                statements.restart();
                call.run();
                var all = statements.seen();
                assertEquals("COMMIT", all.getLast());
                for (var i = 1; i < all.size(); i++) {
                    statements.restart();
                    statements.before(Statements.fail(i));

                    var failed = assertThrows(StoreFailed.class, call::run, all.get(i - 1));

                    assertFalse(failed.outcomeUnknown());
                }
                statements.restart();
                call.run();
            }
        }
    }

    @Test
    void aDatabaseFromBeforeThereWereSourcesKeepsItsRulesAndHasNoRecords() throws Exception {
        var written = new AtomicReference<Contents>();
        LayoutTest.fillOlder(database, LayoutTest.withoutSources(), store -> {
            HistoryGuardTest.addAll(store, HistoryGuardTest.ACTS);
            written.set(Contents.of(store));
        });
        var before = written.get();
        assertEquals("1", LayoutTest.layoutOf(database).getFirst());

        try (var store = SqliteStore.open(database)) {
            assertEquals(before, Contents.of(store));
            assertEquals(List.of(), store.ask(ALICE, OwnerView::sources));
            assertEquals(List.of(), store.ask(APPLE, ProjectView::reports));
            change(store, CHANGES.size());
            assertEquals(before, Contents.of(store));
        }
        assertEquals(String.valueOf(LayoutTest.LAST), LayoutTest.layoutOf(database).getFirst());
    }

    /** The number of queries does not grow with the records, and 2,000 of them take well under a second. */
    @Test
    void whatIsKnownOfASourceIsReadWithFewQueries() {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            change(store, CHANGES.size());
            statements.restart();
            assertEquals(2, known(store).records().size());
            var few = statements.seen();
            store.change(SOURCE, changes -> {
                for (var number = 3; number <= 2_000; number++) {
                    changes.noticed(at(5), entry(2 * number, number, ReportKind.NEW, null));
                    changes.noticed(at(6), entry(2 * number + 1, number, null, number));
                }
                return null;
            });
            statements.restart();

            var start = System.nanoTime();
            assertEquals(2_000, known(store).records().size());
            var millis = Duration.ofNanos(System.nanoTime() - start).toMillis();

            assertEquals(few, statements.seen());
            assertTrue(millis < 1_000, millis + " ms");
        }
    }

    /** So the time grows with the entries that have a report or a question, not with every entry and its text. */
    @ParameterizedTest
    @ValueSource(strings = {"report", "question"})
    void reportsAndQuestionsAreFoundByTheirOwnIndex(String column) throws SQLException {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            change(store, CHANGES.size());
            statements.restart();
            known(store);
            store.ask(APPLE, ProjectView::reports);
            store.ask(APPLE, ProjectView::refusedRecords);
        }
        var queries = statements.seen().stream().filter(sql -> sql.contains(column + " IS NOT NULL")).toList();
        assertFalse(queries.isEmpty());
        for (var sql : queries) {
            var plan = plan(sql);
            assertTrue(plan.toString().contains("USING COVERING INDEX record_entry_with_" + column), plan::toString);
        }
    }

    /** Of each record only the newest entry and the last one with a report are read as a whole, by their number. */
    @Test
    void whatAProjectAsksAboutRecordsReadsNoOtherText() throws SQLException {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            change(store, CHANGES.size());
            statements.restart();
            store.ask(APPLE, view -> List.of(view.reports(), view.refusedRecords()));
        }
        var queries = statements.seen().stream().filter(sql -> sql.contains("record_entry")).toList();
        assertEquals(1, queries.stream().filter(sql -> sql.contains("is_yes = 0")).count(), queries::toString);
        for (var sql : queries) {
            var plan = plan(sql);
            assertTrue(plan.stream().filter(step -> step.contains(" record_entry "))
                    .allMatch(step -> step.contains("USING COVERING INDEX")
                            || step.contains("USING INTEGER PRIMARY KEY (rowid=?)")), () -> sql + plan);
        }
    }

    @Test
    void theLeftOutRecordsAreFoundWithoutReadingAText() throws SQLException {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            change(store, CHANGES.size());
            store.change(ALICE, changes -> {
                changes.answer(at(5), SOURCE, entry(5, 1, null, 2), false);
                return null;
            });
            statements.restart();
            assertEquals(Map.of(1, id(5)), store.change(SOURCE, changes -> changes.leftOutRecords(_ -> true)));
        }
        var queries = statements.seen().stream().filter(sql -> sql.contains("record_entry")).toList();
        assertFalse(queries.isEmpty());
        for (var sql : queries) {
            assertFalse(sql.contains("*") || sql.contains("text"), sql);
            var plan = plan(sql);
            assertTrue(plan.stream().filter(step -> step.matches("(SEARCH|SCAN) (r|q|e) .*"))
                    .allMatch(step -> step.contains("USING COVERING INDEX")
                            || step.contains("USING INTEGER PRIMARY KEY (rowid=?)")), () -> sql + plan);
            assertTrue(plan.stream().noneMatch(step -> step.startsWith("SCAN r") || step.startsWith("SCAN q")
                    || step.startsWith("SCAN e")), () -> sql + plan);
        }
    }

    /** So no text of another record or another project is passed, and no whole row is sorted. */
    @Test
    void thePastOfARecordIsReadByItsIndexWithoutASort() throws SQLException {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            change(store, CHANGES.size());
            statements.restart();
            assertEquals(3, past(store, 1).size());
        }
        var queries = statements.seen().stream().filter(sql -> sql.contains("record_entry")).toList();
        assertEquals(1, queries.size(), queries::toString);
        var plan = plan(queries.getFirst());
        assertTrue(plan.stream().anyMatch(step -> step
                .contains("USING COVERING INDEX record_entry_by_record (source=? AND number=?)")), plan::toString);
        assertTrue(plan.stream().anyMatch(step -> step.contains("USING INTEGER PRIMARY KEY (rowid=?)")),
                plan::toString);
        assertTrue(plan.stream().noneMatch(step -> step.contains("TEMP B-TREE")
                        || step.startsWith("SCAN") && !step.startsWith("SCAN s VIRTUAL TABLE")),
                plan::toString);
    }

    /** The rows are those that the version before wrote: neither what is stored nor the layout changed. */
    @Test
    void aDatabaseWithEntriesFromBeforeAnswersBothQuestionsAboutThePast() throws SQLException {
        try (var store = SqliteStore.open(database)) {
            var kiblet = kiblet(store);
            var owner = kiblet.forOwner(CrashChild.ALICE);
            owner.makeProject(APPLE, "Apple", Set.of());
            kiblet.forSource(SOURCE).read(folder("r1", "Money", "Accepted.", "1. Cents.\n2. Down.", "Context"));
            kiblet.forSource(SOURCE).read(folder("r2", "Zebra title", "Accepted. Superseded in part.",
                    "1. The zebra may.\n2. The zebra must.", "Zebra heading"));
            var question = owner.sources().getFirst().questions().getFirst();
            owner.answer(question.id(), question.entry(), false);
        }
        var before = everyRow(database);

        try (var store = SqliteStore.open(database)) {
            var left = store.change(SOURCE, changes -> changes.leftOutRecords(_ -> true));
            var past = past(store, 1);

            assertEquals(Set.of(1), left.keySet());
            assertEquals(past.getLast().entry().id(), left.get(1));
            assertEquals(List.of(Optional.empty(), Optional.empty(), Optional.of(false)),
                    past.stream().map(Past::answer).toList());
            assertTrue(past.get(1).entry().text().contains("The zebra may."), past::toString);
        }
        assertEquals(before, everyRow(database));
    }

    private static List<Past> past(Store store, int number) {
        return store.change(SOURCE, changes -> {
            var found = new ArrayList<Past>();
            changes.past(number, _ -> true, found::add);
            return found;
        });
    }

    private List<String> plan(String sql) throws SQLException {
        var plan = new ArrayList<String>();
        try (var foreign = LayoutTest.foreign(database); var statement = foreign.createStatement();
                var rows = statement.executeQuery("EXPLAIN QUERY PLAN " + sql)) {
            while (rows.next()) {
                plan.add(rows.getString("detail"));
            }
        }
        return plan;
    }

    /**
     * issue 20, criterion 6. The entries are those that the version before wrote: what is stored did not change, only
     * what a project gets of it.
     */
    @Test
    void aDatabaseWithARefusedTextGivesItToNoProjectAndStaysAsItIs() throws SQLException {
        try (var store = SqliteStore.open(database)) {
            var kiblet = kiblet(store);
            var owner = kiblet.forOwner(CrashChild.ALICE);
            owner.makeProject(APPLE, "Apple", Set.of());
            kiblet.forSource(SOURCE).read(folder("r1", "Money", "Accepted.", "1. Cents.\n2. Down.", "Context"));
            kiblet.forSource(SOURCE).read(folder("r2", "Zebra title", "Accepted. Superseded in part.",
                    "1. The zebra may.\n2. The zebra must.", "Zebra heading"));
            var question = owner.sources().getFirst().questions().getFirst();
            owner.answer(question.id(), question.entry(), false);
        }
        var before = everyRow(database);

        try (var store = SqliteStore.open(database)) {
            var kiblet = kiblet(store);
            var reports = kiblet.forProject(APPLE, ROBOT).reports();
            assertEquals(1, reports.size());
            assertFalse(reports.toString().toLowerCase(Locale.ROOT).contains("zebra"), reports::toString);
            var shown = kiblet.forOwner(CrashChild.ALICE).sources().getFirst().reports().getFirst();
            for (var words : List.of("Zebra title", "The zebra may.", "The zebra must.", "Zebra heading")) {
                assertTrue(shown.record().text().orElseThrow().contains(words), words);
            }
            assertEquals(Optional.of("ADR-0001: Zebra title"), shown.record().title());
            assertTrue(shown.report().differs().sections().contains("Zebra heading"), shown::toString);
        }
        assertEquals(before, everyRow(database));
    }

    private static Kiblet kiblet(Store store) {
        return new Kiblet(store, () -> at(1), UUID::randomUUID, List.of(new Source(SOURCE, false, Optional.empty())));
    }

    private static FolderAt folder(String revision, String title, String status, String decision, String heading) {
        return new FolderAt(revision, List.of(new FileAt.TextFile("docs/0001-r.md", "---\ntitle: \"ADR-0001: " + title
                + "\"\ndoc_status: active\nkind: ADR\n---\n## Status\n\n" + status + "\n\n## Decision\n\n" + decision
                + "\n\n## " + heading + "\n\nMore.\n")));
    }

    private static KnownSource known(Store store) {
        return store.change(SOURCE, SourceChanges::known);
    }

    /** It is valid UTF-8, so a file can have it. SQLite's own functions end a text there. */
    @Test
    void aTextWithACharacterZeroComesBackWhole() {
        var entry = new Noticed(id(1), 1, "docs/1.md", "rev", "before\0after", "\0", Optional.empty(),
                Optional.empty());
        try (var store = SqliteStore.open(database)) {
            store.change(SOURCE, changes -> {
                changes.noticed(at(1), entry);
                return null;
            });
            assertEquals(entry, known(store).records().getFirst().newest());
        }
    }

    @Test
    void anAnswerWithoutAQuestionAndAMarkOfNoEntryAreRefused() {
        try (var store = SqliteStore.open(database)) {
            assertThrows(IllegalArgumentException.class, () -> store.change(ALICE, changes -> {
                changes.answer(at(1), SOURCE, entry(1, 1, null, null), true);
                return null;
            }));
            assertThrows(StoreFailed.class, () -> store.change(ALICE, changes -> {
                changes.dealtWith(at(1), id(1));
                return null;
            }));
            assertEquals(List.of(), store.ask(ALICE, OwnerView::sources));
        }
    }
}
