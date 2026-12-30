// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.rule;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.version;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.SourceChanges;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.ProgressHandler;

/** A question of a project does the same work however much other projects have. */
class ProjectQuestionTest {

    private static final ProjectId APPLE = new ProjectId("apple");

    @TempDir
    Path temp;

    private Connection raw;
    private SqliteStore store;
    private final Map<SourceKey, List<EntryId>> reports = new HashMap<>();
    private int nextEntry = 1;

    /** One rule of another project is there from the start: SQLite needs a step more when it meets a next row. */
    @BeforeEach
    void openAStoreWithAppleAndOneOtherProject() throws Exception {
        store = new SqliteStore(Database.open(temp.resolve("kiblet.db"), new Files(), LayoutTest.layoutWith(),
                real -> raw = real));
        addProjectWithARule(APPLE, 1);
        addProjectWithARule(new ProjectId("banana-2"), 2);
    }

    @AfterEach
    void close() {
        store.close();
    }

    @Test
    void theRulesAndProjectsOfOthersAreNotRead() throws SQLException {
        var steps = steps(() -> assertEquals(1, store.ask(APPLE, ProjectView::rules).size()));
        var ownSteps = steps(() -> assertEquals("name", store.ask(APPLE, ProjectView::project).orElseThrow().name()));
        var ownerSteps = steps(() -> store.ask(ALICE, OwnerView::rules));

        IntStream.range(3, 50).forEach(number -> addProjectWithARule(new ProjectId("banana-" + number), number));

        assertEquals(steps, steps(() -> store.ask(APPLE, ProjectView::rules)), "steps for the rules");
        assertEquals(ownSteps, steps(() -> store.ask(APPLE, ProjectView::project)), "steps for the project");
        assertNotEquals(ownerSteps, steps(() -> store.ask(ALICE, OwnerView::rules)), "the steps are not counted");
    }

    /** Which proposals are its own depends on the entries about the project, not on those about others. */
    @Test
    void howOftenOthersWentPublicAndBackIsNotRead() throws SQLException {
        goPublicAndBack(APPLE);
        change(APPLE, true);
        goPublicAndBack(new ProjectId("banana-2"));
        var steps = steps(() -> assertEquals(1, store.ask(APPLE, ProjectView::rules).size()));

        IntStream.range(3, 50).forEach(number -> {
            var banana = new ProjectId("banana-" + number);
            addProjectWithARule(banana, number);
            goPublicAndBack(banana);
        });

        assertEquals(steps, steps(() -> store.ask(APPLE, ProjectView::rules)), "steps for the rules");
        goPublicAndBack(APPLE);
        assertNotEquals(steps, steps(() -> store.ask(APPLE, ProjectView::rules)), "the steps are not counted");
    }

    private void goPublicAndBack(ProjectId project) {
        for (var isPublic : List.of(true, false, true, false)) {
            change(project, isPublic);
        }
    }

    private void change(ProjectId project, boolean isPublic) {
        store.change(ALICE, changes -> {
            changes.add(Instant.EPOCH, new Act.ProjectChanged(new Project(project, "name", isPublic, Set.of())));
            return null;
        });
    }

    @Test
    void theRecordsReportsAndMarksOfOthersAreNotRead() throws SQLException {
        var shared = source(Optional.empty());
        var ofApple = source(Optional.of(APPLE));
        for (var source : List.of(shared, ofApple, source(Optional.of(new ProjectId("banana-2"))))) {
            addRecords(source);
        }
        // First, because the own marks of apple are read too.
        var toMark = steps(() -> mark(APPLE, reports.get(shared).get(0)));
        var toReports = steps(() -> assertEquals(6, store.ask(APPLE, ProjectView::reports).size()));
        var toKnown = steps(() -> store.change(ofApple, SourceChanges::known));
        var ofTheOwner = steps(() -> store.ask(ALICE, OwnerView::sources));

        IntStream.range(3, 53).forEach(number -> {
            var banana = new ProjectId("banana-" + number);
            var source = source(Optional.of(banana));
            addRecords(source);
            mark(banana, reports.get(source).getFirst());
            reports.get(shared).forEach(report -> mark(banana, report));
        });

        assertEquals(toReports, steps(() -> store.ask(APPLE, ProjectView::reports)), "steps for the reports");
        assertEquals(toKnown, steps(() -> store.change(ofApple, SourceChanges::known)), "steps for a reading");
        assertEquals(toMark, steps(() -> mark(APPLE, reports.get(shared).get(1))), "steps for a mark");
        assertNotEquals(ofTheOwner, steps(() -> store.ask(ALICE, OwnerView::sources)), "the steps are not counted");
    }

    private static SourceKey source(Optional<ProjectId> project) {
        return new SourceKey("records", "https://example.org/records.git", "main", "docs", project);
    }

    /** Three records with a report, and a state. */
    private void addRecords(SourceKey source) {
        store.change(source, changes -> {
            for (var number = 1; number <= 3; number++) {
                var entry = SourceRecordsTest.entry(nextEntry++, number, ReportKind.NEW, null);
                changes.noticed(Instant.EPOCH, entry);
                reports.computeIfAbsent(source, key -> new ArrayList<>()).add(entry.id());
            }
            changes.state(Instant.EPOCH, SourceRecordsTest.STATE);
            return null;
        });
    }

    private void mark(ProjectId project, EntryId report) {
        store.change(project, changes -> {
            changes.dealtWith(Instant.EPOCH, ALICE.person(), report);
            return null;
        });
    }

    /** With a row in every table that a rule can have. */
    private void addProjectWithARule(ProjectId project, int number) {
        var content = new Content("text", "because", Priority.P0, new Reach.OneProject(project),
                Set.of(new WorkKind("java")), Set.of("src/*.java"), List.of(new Link.ComesFrom("a meeting")));
        store.change(ALICE, changes -> {
            changes.add(Instant.EPOCH,
                    new Act.ProjectMade(new Project(project, "name", false, Set.of(new WorkKind("java")))));
            changes.add(Instant.EPOCH,
                    new Act.Proposed(rule(number), version(number), 1, content, Optional.empty()));
            changes.add(Instant.EPOCH, new Act.Approved(version(number), Set.of(), Set.of()));
            changes.add(Instant.EPOCH, new Act.AllowedInPublic(version(number)));
            return null;
        });
    }

    /** How many steps of its own SQLite takes for a call. Unlike a time, this number is the same on every run. */
    private int steps(Runnable call) throws SQLException {
        var steps = new AtomicInteger();
        ProgressHandler.setHandler(raw, 1, new ProgressHandler() {
            @Override
            protected int progress() {
                steps.incrementAndGet();
                return 0;
            }
        });
        call.run();
        ProgressHandler.clearHandler(raw);
        return steps.get();
    }
}
