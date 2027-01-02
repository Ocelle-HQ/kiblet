// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.SOURCE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.at;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.management.ThreadMXBean;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.WaitingReport;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code waiting_records} takes the same time whatever the size of what is held back. */
class WaitingRecordsTest {

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final String TEXT = "## Status\n\nAccepted.\n\n## Decision\n\nWe do.\n";
    private static final String LONG_TEXT = TEXT + "x".repeat(3_000_000);
    private static final String LONG_STANDINGS = IntStream.range(0, 200_000)
            .mapToObj(number -> "differs section " + number + "\n").collect(Collectors.joining());

    @TempDir
    Path temp;

    private final Statements statements = new Statements();
    private SqliteStore store;
    private ProjectDesk apple;
    private int next = 1;

    @BeforeEach
    void listOneReport() {
        store = CrashChild.open(temp.resolve("kiblet.db"), statements);
        store.change(ALICE, changes -> {
            changes.add(at(0), new Act.ProjectMade(new Project(APPLE, "Apple", false, Set.of())));
            return null;
        });
        apple = new Kiblet(store, () -> at(3), UUID::randomUUID, List.of(new Source(SOURCE, false, Optional.empty())))
                .forProject(APPLE, ALICE.person());
        read(1, TEXT, "whole COUNTS\n", true);
    }

    @AfterEach
    void close() {
        store.close();
    }

    private EntryId read(int number, String text, String standings, boolean isReport) {
        var id = id(next++);
        store.change(SOURCE, changes -> {
            changes.noticed(at(1), new Noticed(id, number, "docs/" + number + ".md", "rev", text,
                    "standings 1\n" + standings, isReport ? Optional.of(ReportKind.NEW) : Optional.empty(),
                    Optional.empty()));
            return null;
        });
        return id;
    }

    @Test
    void aReportThatIsHeldBackIsNotRead() {
        read(2, LONG_TEXT, "whole COUNTS\n" + LONG_STANDINGS, true);
        read(2, LONG_TEXT, "whole WAITS\n" + LONG_STANDINGS, false);
        assertOnlyTheFirstIsRead();
    }

    @Test
    void aRecordThatWaitsAndNeverHadAReportIsNotRead() {
        read(2, LONG_TEXT, "whole WAITS\n" + LONG_STANDINGS, false);
        assertOnlyTheFirstIsRead();
    }

    private void assertOnlyTheFirstIsRead() {
        var first = List.of(id(1));
        assertEquals(first, listed());
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        var before = threads.getCurrentThreadAllocatedBytes();
        assertEquals(first, listed());
        var held = threads.getCurrentThreadAllocatedBytes() - before;
        assertTrue(held < 1_000_000, () -> "the list held " + held + " bytes");
    }

    /** Else SQLite could look at a text that nobody gets. Whole rows are read once, of the records that are given. */
    @Test
    void noStatementLooksAtATextToFindWhatIsGiven() {
        statements.restart();
        assertEquals(List.of(id(1)), listed());
        var ofEntries = statements.seen().stream().filter(sql -> sql.contains("record_entry")).toList();
        assertEquals(List.of(), ofEntries.stream()
                .filter(sql -> sql.contains("text") || sql.contains("standings")).toList());
        var whole = ofEntries.stream().filter(sql -> sql.contains("SELECT * FROM record_entry")).toList();
        assertEquals(1, whole.size(), whole::toString);
        assertTrue(whole.getFirst().contains("WHERE o.may_be_named = 1)\nSELECT * FROM record_entry WHERE seq IN ("
                + "SELECT reported FROM named UNION ALL SELECT newest FROM named)"), whole::toString);
    }

    @Test
    void itIsReadAgainWhenItIsListed() {
        var report = read(2, LONG_TEXT, "whole COUNTS\n", true);
        read(2, LONG_TEXT, "whole WAITS\n", false);
        assertEquals(List.of(id(1)), listed());
        read(2, LONG_TEXT, "whole COUNTS\n", false);
        assertEquals(List.of(id(1), report), listed());
    }

    private List<EntryId> listed() {
        return apple.reports().stream().map(WaitingReport::id).toList();
    }
}
