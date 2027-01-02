// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.SOURCE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.at;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.management.ThreadMXBean;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Whether a report may be named is kept with each entry, so that no question of a project reads standings for it. */
class OffersTest {

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final String COUNTS = "standings 1\nwhole COUNTS\n";
    private static final String ENDED = "standings 1\nwhole NO_LONGER_COUNTS\n";
    private static final String WAITS = "standings 1\nwhole WAITS\n";

    @TempDir
    Path temp;

    private Path database;

    @BeforeEach
    void nameTheDatabase() {
        database = temp.resolve("kiblet.db");
    }

    private static Noticed entry(int id, String standings, boolean isReport) {
        return new Noticed(id(id), 1, "docs/1.md", "rev", "text", standings,
                isReport ? Optional.of(ReportKind.NEW) : Optional.empty(),
                Optional.of(new QuestionId(new UUID(4, id))));
    }

    private static void read(SqliteStore store, Noticed entry) {
        store.change(SOURCE, changes -> {
            changes.noticed(at(1), entry);
            return null;
        });
    }

    private static void answer(SqliteStore store, Noticed entry) {
        store.change(ALICE, changes -> {
            changes.answer(at(1), SOURCE, entry, true);
            return null;
        });
    }

    private List<String> offers() throws SQLException {
        try (var foreign = LayoutTest.foreign(database)) {
            return LayoutTest.column(foreign, "SELECT substr(entry, -1) || ' ' || may_be_named FROM record_offer"
                    + " ORDER BY entry");
        }
    }

    /** issue 32, criterion 2: an entry of an answer has its row too, and one without a report before it has none. */
    @Test
    void eachEntryOfARecordWithAReportHasAnAnswerAndAnUpgradeMakesItForTheLast() throws SQLException {
        try (var store = SqliteStore.open(database)) {
            read(store, entry(1, WAITS, false));
            read(store, entry(2, COUNTS, true));
            read(store, entry(3, WAITS, false));
            answer(store, entry(4, COUNTS, false));
            // Turned around, the rule would say yes: what is new here cannot end what counted before.
            read(store, entry(5, COUNTS + "decision 1 COUNTS\ndecision 2 WAITS\n", false));
        }
        assertEquals(List.of("2 1", "3 0", "4 1", "5 0"), offers());

        ItemsTest.backToLayoutFive(database);
        SqliteStore.open(database).close();
        assertEquals(List.of("5 0"), offers(), "after an upgrade");
        try (var store = SqliteStore.open(database)) {
            assertReport(store, id(2), false);
            answer(store, entry(6, COUNTS, false));
            assertReport(store, id(2), true);
        }
        assertEquals(List.of("5 0", "6 1"), offers());
    }

    /** The first report would give another answer, now and after an upgrade. */
    @Test
    void ofTwoReportsOfARecordTheLastOneDecides() throws SQLException {
        try (var store = SqliteStore.open(database)) {
            read(store, entry(1, COUNTS, true));
            read(store, entry(2, ENDED, true));
            read(store, entry(3, ENDED, false));
        }
        assertEquals(List.of("1 1", "2 1", "3 1"), offers());

        ItemsTest.backToLayoutFive(database);
        SqliteStore.open(database).close();
        assertEquals(List.of("3 1"), offers(), "after an upgrade");
    }

    private static void assertReport(SqliteStore store, EntryId report, boolean mayBeNamed) {
        assertEquals(Optional.of(new LastReport(SOURCE, 1, id(2), mayBeNamed)),
                store.ask(APPLE, view -> view.report(Set.of(SOURCE), report)));
    }

    /** It can have some gigabytes of entries. What is read of them one by one is only the two that the rule needs. */
    @Test
    void theUpgradeFindsTheEntriesInIndexesAlone() throws SQLException {
        SqliteStore.open(database).close();
        var plan = ItemsTest.plan(database, Offers.RECORDS);
        var ofEntries = plan.stream().filter(step -> step.startsWith("SEARCH") || step.startsWith("SCAN")).toList();
        assertEquals(2, ofEntries.size(), plan::toString);
        assertTrue(ofEntries.stream().allMatch(step -> step.contains("USING COVERING INDEX")), plan::toString);
    }

    /**
     * issue 32, criterion 2: the standings of a file have a line for each heading that changed, and no limit. What
     * they weigh shows in no step of SQLite, but in what the question holds.
     */
    @Test
    void standingsOfMillionsOfCharactersAreNotReadForTheQuestion() {
        var headings = IntStream.range(0, 200_000).mapToObj(number -> "differs section " + number + "\n")
                .collect(Collectors.joining());
        assertTrue(headings.length() > 3_000_000);
        try (var store = SqliteStore.open(database)) {
            read(store, entry(2, COUNTS + headings, true));
            read(store, entry(3, WAITS + headings, false));
            for (var report : List.of(id(1), id(2), id(3), id(999))) {
                assertReport(store, report, false);
                var held = held(() -> assertReport(store, report, false));
                assertTrue(held < 1_000_000, () -> "the question for " + report + " held " + held + " bytes");
            }
        }
    }

    /** The bytes that were asked for while it ran. */
    private static long held(Runnable question) {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        var before = threads.getCurrentThreadAllocatedBytes();
        question.run();
        return threads.getCurrentThreadAllocatedBytes() - before;
    }
}
