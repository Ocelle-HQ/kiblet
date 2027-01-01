// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.SOURCE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.at;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.management.ThreadMXBean;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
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

/** {@code record_done} answers a report that is held back like a made-up one, whatever its size. */
class RecordDoneTest {

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final EntryId MADE_UP = id(999);
    private static final EntryId HELD = id(1);

    @TempDir
    Path temp;

    private final Statements statements = new Statements();
    private SqliteStore store;
    private ProjectDesk apple;

    @BeforeEach
    void holdAReportWithMillionsOfCharactersOfStandings() {
        store = CrashChild.open(temp.resolve("kiblet.db"), statements);
        store.change(ALICE, changes -> {
            changes.add(at(0), new Act.ProjectMade(new Project(APPLE, "Apple", false, Set.of())));
            return null;
        });
        var headings = IntStream.range(0, 200_000).mapToObj(number -> "differs section " + number + "\n")
                .collect(Collectors.joining());
        store.change(SOURCE, changes -> {
            changes.noticed(at(1), entry(HELD, "whole COUNTS\n" + headings, Optional.of(ReportKind.NEW)));
            changes.noticed(at(2), entry(id(2), "whole WAITS\n" + headings, Optional.empty()));
            return null;
        });
        apple = new Kiblet(store, () -> at(3), UUID::randomUUID, List.of(new Source(SOURCE, false, Optional.empty())))
                .forProject(APPLE, ALICE.person());
    }

    @AfterEach
    void close() {
        store.close();
    }

    private static Noticed entry(EntryId id, String standings, Optional<ReportKind> report) {
        return new Noticed(id, 1, "docs/1.md", "rev", "text", "standings 1\n" + standings, report, Optional.empty());
    }

    @Test
    void noStatementReadsATextOrStandings() {
        assertEquals(statementsFor(MADE_UP), statementsFor(HELD));
        var ofEntries = statementsFor(HELD).stream().filter(sql -> sql.contains("record_entry")).toList();
        assertTrue(!ofEntries.isEmpty(), "the statements are not seen");
        assertEquals(List.of(), ofEntries.stream()
                .filter(sql -> sql.contains("standings") || sql.contains("text") || sql.contains("*")).toList());
    }

    private List<String> statementsFor(EntryId report) {
        statements.restart();
        refuse(report);
        return List.copyOf(statements.seen());
    }

    @Test
    void theAnswerHoldsNothingOfTheStandings() {
        refuse(MADE_UP);
        for (var report : List.of(MADE_UP, HELD)) {
            var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
            var before = threads.getCurrentThreadAllocatedBytes();
            refuse(report);
            var held = threads.getCurrentThreadAllocatedBytes() - before;
            assertTrue(held < 1_000_000, () -> "the answer for " + report + " held " + held + " bytes");
        }
    }

    private void refuse(EntryId report) {
        assertEquals(new Reason.UnknownReport(report),
                assertThrows(Refused.class, () -> apple.dealtWith(report)).reason());
    }
}
