// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.addAll;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.proposed;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.SOURCE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.at;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What the port does not show about the items that versions are made from. */
class ItemsTest {

    /** From a record that has an entry after the first of {@link SourceRecordsTest#CHANGES}. */
    static final Act MADE_FROM_A_RECORD = madeFrom(5, 8, ItemId.ofRecord(SOURCE, 1));

    private static final ProjectId APPLE = new ProjectId("apple");

    @TempDir
    Path temp;

    private Path database;

    @BeforeEach
    void nameTheDatabase() {
        database = temp.resolve("kiblet.db");
    }

    private static Act.Proposed madeFrom(int rule, int version, ItemId item) {
        var without = proposed(rule, version, 1);
        return new Act.Proposed(without.rule(), without.version(), without.number(), without.content(),
                Optional.empty(), List.of(), List.of(new Item(ItemKind.RECORD, item)));
    }

    private static SourceKey source(String name, String folder, Optional<ProjectId> project) {
        return new SourceKey(name, SOURCE.address(), SOURCE.branch(), folder, project);
    }

    /** Takes back what layout 6 made, so that the next start makes it from the entries alone. */
    static void backToLayoutFive(Path database) throws SQLException {
        try (var foreign = LayoutTest.foreign(database)) {
            LayoutTest.execute(foreign, "DROP TABLE version_item; DROP TABLE item; DROP INDEX record_entry_by_report;"
                    + " DROP TABLE record_offer; PRAGMA user_version = 5");
        }
    }

    private static void read(Store store, SourceKey source, int id, int number) {
        store.change(source, changes -> {
            changes.noticed(at(id), entry(id, number, ReportKind.NEW, null));
            return null;
        });
    }

    /**
     * issue 32, criterion 3: another name of the source and a later entry add nothing. Every other part of the source
     * makes another place. An upgrade gives the same.
     */
    @Test
    void aRecordIsOneItemFromItsFirstEntryOn() throws SQLException {
        var renamed = source("renamed", SOURCE.folder(), SOURCE.project());
        var ofApple = source(SOURCE.name(), SOURCE.folder(), Optional.of(APPLE));
        var moved = source(SOURCE.name(), "moved", SOURCE.project());
        var otherAddress = new SourceKey(SOURCE.name(), "https://example.org/other.git", SOURCE.branch(),
                SOURCE.folder(), SOURCE.project());
        var otherBranch = new SourceKey(SOURCE.name(), SOURCE.address(), "other", SOURCE.folder(), SOURCE.project());
        try (var store = SqliteStore.open(database)) {
            read(store, renamed, 1, 2);
            read(store, SOURCE, 2, 1);
            read(store, SOURCE, 3, 2);
            read(store, ofApple, 4, 1);
            read(store, renamed, 5, 1);
            read(store, moved, 6, 1);
            read(store, otherAddress, 7, 1);
            read(store, otherBranch, 8, 1);
            store.change(ALICE, changes -> {
                changes.answer(at(9), SOURCE, entry(9, 2, null, 1), true);
                changes.answer(at(10), SOURCE, entry(10, 3, null, 2), true);
                return null;
            });
        }
        var expected = List.of(line(SOURCE, 1, 2), line(SOURCE, 1, 1), line(ofApple, 3, 1), line(moved, 4, 1),
                line(otherAddress, 5, 1), line(otherBranch, 6, 1), line(SOURCE, 1, 3));
        assertEquals(expected, items(database));

        backToLayoutFive(database);
        SqliteStore.open(database).close();
        assertEquals(expected, items(database), "after an upgrade");
    }

    private static String line(SourceKey source, int place, int number) {
        return ItemId.ofRecord(source, number).value() + " RECORD " + place + " " + number;
    }

    /** In the order in which they were added. */
    static List<String> items(Path database) throws SQLException {
        try (var foreign = LayoutTest.foreign(database)) {
            return LayoutTest.column(foreign, "SELECT concat_ws(' ', id, kind, place, number) FROM item ORDER BY seq");
        }
    }

    /** Else its link would be lost without a word. */
    @Test
    void aVersionFromARecordWithoutAnEntryIsNotStored() {
        try (var store = SqliteStore.open(database)) {
            SourceRecordsTest.change(store, 1);
            var before = store.ask(ALICE, OwnerView::history);
            var unknown = List.<Act>of(madeFrom(5, 8, ItemId.ofRecord(SOURCE, 99)));
            var failed = assertThrows(StoreFailed.class, () -> addAll(store, unknown));
            assertFalse(failed.outcomeUnknown());
            assertTrue(failed.getCause().getMessage().contains("has no entry"), failed.getCause()::getMessage);
            assertEquals(before, store.ask(ALICE, OwnerView::history));
        }
    }

    /** issue 32, criterion 9: agents wait no longer for what only the owner sees. */
    @Test
    void onlyTheOwnerAndAVersionWithALinkReadOrWriteLinks() {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            addAll(store, HistoryGuardTest.ACTS);
            SourceRecordsTest.change(store, SourceRecordsTest.CHANGES.size());
            addAll(store, List.of(MADE_FROM_A_RECORD));
            statements.restart();
            store.ask(APPLE, view -> List.of(view.approved(), view.waiting(), view.settled(5), view.closedLike("x"),
                    view.rule(HistoryGuardTest.rule(5)), view.version(HistoryGuardTest.version(8)), view.reports()));
            store.change(APPLE, changes -> {
                changes.propose(Instant.EPOCH, ALICE.person(), proposed(9, 90, 1));
                return null;
            });
            addAll(store, List.of(proposed(9, 91, 2)));
            assertEquals(List.of(), aboutItems(statements));
            store.ask(ALICE, OwnerView::rules);
            assertEquals(1, aboutItems(statements).size(), "the statements are not seen");
        }
    }

    private static List<String> aboutItems(Statements statements) {
        return statements.seen().stream().filter(sql -> sql.contains("item")).toList();
    }

    /**
     * The source first, and the identifier only for being equal. Of two entries the row is read, which has their
     * identifier before the text. No statement names their text or their standings.
     */
    @Test
    void theQuestionForAReportReadsNoTextAndNoStandings() throws SQLException {
        var statements = new Statements();
        try (var store = CrashChild.open(database, statements)) {
            SourceRecordsTest.change(store, 2);
            statements.restart();
            store.ask(APPLE, view -> view.report(Set.of(SOURCE), SourceRecordsTest.id(2)));
        }
        var questions = statements.seen().stream().filter(sql -> sql.contains("record_entry")).toList();
        assertEquals(List.of(SourceRecords.FIRST_AND_NAMED, SourceRecords.LAST_REPORT, SourceRecords.LAST_REPORT),
                questions);
        assertTrue(questions.stream().noneMatch(
                sql -> sql.contains("text") || sql.contains("standings") || sql.contains("*")), questions::toString);
        assertEquals(List.of("SCAN s VIRTUAL TABLE INDEX 1:",
                "SEARCH r USING COVERING INDEX record_entry_by_report (source=? AND id=?) LEFT-JOIN",
                "CORRELATED SCALAR SUBQUERY 1",
                "SEARCH record_entry USING COVERING INDEX record_entry_with_report (source=?)",
                "USE TEMP B-TREE FOR ORDER BY"), plan(database, questions.getFirst()));
        assertEquals(List.of("SEARCH r USING INTEGER PRIMARY KEY (rowid=?)",
                "SCALAR SUBQUERY 1",
                "SEARCH record_entry USING COVERING INDEX record_entry_with_report (source=? AND number=?)",
                "SEARCH n USING INTEGER PRIMARY KEY (rowid=?)",
                "SCALAR SUBQUERY 2",
                "SEARCH record_entry USING COVERING INDEX record_entry_by_record (source=? AND number=?)",
                "SEARCH o USING PRIMARY KEY (entry=?)"), plan(database, questions.getLast()));
    }

    /** What makes the items needs no text. */
    @Test
    void theRecordsAreFoundForTheUpgradeWithoutReadingAText() throws SQLException {
        SqliteStore.open(database).close();
        var plan = plan(database, Items.RECORDS);
        var ofEntries = plan.stream().filter(step -> step.contains("record_entry")).toList();
        assertEquals(1, ofEntries.size(), plan::toString);
        assertTrue(ofEntries.getFirst().contains("USING COVERING INDEX record_entry_by_record"), plan::toString);
    }

    static List<String> plan(Path database, String sql) throws SQLException {
        var plan = new ArrayList<String>();
        try (var foreign = LayoutTest.foreign(database); var statement = foreign.createStatement();
                var steps = statement.executeQuery("EXPLAIN QUERY PLAN " + sql)) {
            while (steps.next()) {
                plan.add(steps.getString("detail"));
            }
        }
        return plan;
    }

    @Test
    void aRestoredBackupHasTheLinks() throws Exception {
        List<?> rules;
        try (var store = SqliteStore.open(database)) {
            SourceRecordsTest.change(store, 1);
            addAll(store, List.of(MADE_FROM_A_RECORD));
            rules = store.ask(ALICE, OwnerView::rules);
        }
        Backup.make(database, temp.resolve("backup.gz"));
        var restored = temp.resolve("restored.db");
        Restore.from(temp.resolve("backup.gz"), restored);
        try (var store = SqliteStore.open(restored)) {
            assertEquals(rules, store.ask(ALICE, OwnerView::rules));
            assertEquals(List.of(new Item(ItemKind.RECORD, ItemId.ofRecord(SOURCE, 1))),
                    store.ask(ALICE, OwnerView::rules).getFirst().versions().getFirst().madeFrom());
            assertEquals(1, store.ask(APPLE, ProjectView::reports).size());
        }
        assertEquals(items(database), items(restored));
    }
}
