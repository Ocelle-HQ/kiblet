// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.rule;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.version;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Past;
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
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.ProgressHandler;

/** A question of a project does the same work however much other projects have. */
class ProjectQuestionTest {

    private static final ProjectId APPLE = new ProjectId("apple");

    /** What {@link #addRulesInEveryState} adds to the numbers of its rules. */
    private static final int WAITING = 1;
    private static final int WAITING_FOR_ALL = 2;
    private static final int APPROVED = 3;
    private static final int REJECTED = 10;
    private static final int ENDED = 11;
    private static final int REJECTED_FOR_ALL = 20;
    private static final int ENDED_FOR_ALL = 21;

    @TempDir
    Path temp;

    private Connection raw;
    private SqliteStore store;
    private final Statements statements = new Statements();
    private final Map<SourceKey, List<EntryId>> reports = new HashMap<>();
    private int nextEntry = 1;

    /** One rule of another project is there from the start: SQLite needs a step more when it meets a next row. */
    @BeforeEach
    void openAStoreWithAppleAndOneOtherProject() throws Exception {
        store = new SqliteStore(Database.open(temp.resolve("kiblet.db"), new Files(), LayoutTest.layoutWith(),
                real -> statements.apply(raw = real)));
        addProjectWithARule(APPLE, 1);
        addProjectWithARule(new ProjectId("banana-2"), 2);
    }

    @AfterEach
    void close() {
        store.close();
    }

    @Test
    void theProjectsOfOthersAreNotRead() throws SQLException {
        var ownSteps = steps(() -> assertEquals("name", store.ask(APPLE, ProjectView::project).orElseThrow().name()));
        var ownerSteps = steps(() -> store.ask(ALICE, OwnerView::rules));

        IntStream.range(3, 50).forEach(number -> addProjectWithARule(new ProjectId("banana-" + number), number));

        assertEquals(ownSteps, steps(() -> store.ask(APPLE, ProjectView::project)), "steps for the project");
        assertNotEquals(ownerSteps, steps(() -> store.ask(ALICE, OwnerView::rules)), "the steps are not counted");
    }

    /**
     * issue 18: how long a question takes does not grow with the proposals of others. Each of them has a rule in every
     * state, for itself and, without a yes, for all projects.
     */
    @Test
    void theRulesOfOthersAreNotRead() throws SQLException {
        addRulesInEveryState(APPLE, 100);
        addRulesInEveryState(new ProjectId("banana-2"), 200);
        var before = stepsOfEachQuestion();

        IntStream.range(3, 50).forEach(number -> {
            var banana = new ProjectId("banana-" + number);
            addProjectWithARule(banana, number);
            addRulesInEveryState(banana, 100 * number);
        });

        assertEquals(before, stepsOfEachQuestion());
    }

    /**
     * issue 28: the same for what may look alike. FTS5 reads its own tables through a tree, so a few steps depend on
     * how it is built. The index is made one part first, else its number of parts shows, which every change moves.
     * {@link SearchIndexTest} counts what is read of it.
     */
    @Test
    void theRulesOfOthersAreNotReadForWhatMayLookAlike() throws SQLException {
        addRulesInEveryState(APPLE, 100);
        addRulesInEveryState(new ProjectId("banana-2"), 200);
        var before = stepsOfAlike();

        IntStream.range(3, 50).forEach(number -> addRulesInEveryState(new ProjectId("banana-" + number), 100 * number));

        var after = stepsOfAlike();
        assertTrue(Math.abs(after - before) < 20, () -> before + " and then " + after);
        addRulesInEveryState(APPLE, 10_000);
        assertTrue(stepsOfAlike() > before + 100, "the steps are not counted");
    }

    private int stepsOfAlike() throws SQLException {
        LayoutTest.execute(raw, "INSERT INTO search (search) VALUES ('optimize')");
        return steps(() -> assertNotEquals(List.of(),
                store.ask(APPLE, view -> view.alike("text because", rule(500_000), 50))));
    }

    private Map<String, Integer> stepsOfEachQuestion() throws SQLException {
        var steps = new TreeMap<String, Integer>();
        for (var question : Map.<String, Function<ProjectView, Object>>of(
                "approved", ProjectView::approved,
                "waiting", ProjectView::waiting,
                "settled", view -> view.settled(50),
                "closedLike", view -> view.closedLike(content(100 + REJECTED, new Reach.OneProject(APPLE)).digest()),
                "rule", view -> view.rule(rule(100 + REJECTED)),
                "version", view -> view.version(version(100 + REJECTED))).entrySet()) {
            steps.put(question.getKey(), steps(() -> assertNotEquals(0, sizeOf(store.ask(APPLE, question.getValue())),
                    question.getKey())));
        }
        return steps;
    }

    private static int sizeOf(Object answer) {
        return answer instanceof Optional<?> one ? (int) one.stream().count() : ((List<?>) answer).size();
    }

    /** What the project proposed itself and what was closed is only a longer way for {@code settled}. */
    @Test
    void theClosedProposalsOfTheProjectAreNotReadForTheOtherParts() throws SQLException {
        addRulesInEveryState(APPLE, 100);
        // So that a row follows in the index of the digests from the start.
        IntStream.range(2, 10).forEach(number -> addClosedRules(APPLE, 100 * number, new Reach.OneProject(APPLE)));
        var before = stepsOfEachQuestion();

        IntStream.range(10, 50).forEach(number -> addClosedRules(APPLE, 100 * number, new Reach.OneProject(APPLE)));

        var after = stepsOfEachQuestion();
        for (var question : List.of("approved", "waiting", "closedLike")) {
            assertEquals(before.get(question), after.get(question), question);
        }
        assertNotEquals(before.get("settled"), after.get("settled"), "the steps are not counted");
    }

    /**
     * By the time of a reply nobody can tell that another project has a rule for itself, however many versions it has.
     */
    @Test
    void aRuleOfAnotherProjectTakesAsLongAsOneThatDoesNotExist() throws SQLException {
        var banana = new ProjectId("banana-2");
        addRulesInEveryState(APPLE, 100);
        addRulesInEveryState(banana, 200);
        addRulesInEveryState(APPLE, 900);
        store.change(banana, changes -> {
            for (var number = 1; number <= 30; number++) {
                changes.propose(Instant.EPOCH, ALICE.person(), new Act.Proposed(rule(300), version(300 + number),
                        number, content(300 + number, new Reach.OneProject(banana)),
                        number == 1 ? Optional.empty() : Optional.of(version(299 + number))));
            }
            return null;
        });

        var noRule = steps(() -> assertEquals(Optional.empty(), store.ask(APPLE, view -> view.rule(rule(500)))));
        var noVersion =
                steps(() -> assertEquals(Optional.empty(), store.ask(APPLE, view -> view.version(version(500)))));

        for (var number : List.of(2, 200 + WAITING, 200 + REJECTED, 200 + ENDED, 200 + APPROVED, 300)) {
            assertEquals(noRule, steps(() -> assertEquals(Optional.empty(),
                    store.ask(APPLE, view -> view.rule(rule(number))))), "steps for rule " + number);
        }
        for (var number : List.of(2, 200 + WAITING, 200 + REJECTED, 200 + ENDED, 200 + APPROVED, 301, 330)) {
            assertEquals(noVersion, steps(() -> assertEquals(Optional.empty(),
                    store.ask(APPLE, view -> view.version(version(number))))), "steps for version " + number);
        }
        assertNotEquals(noRule, steps(() -> store.ask(APPLE, view -> view.rule(rule(100 + REJECTED)))),
                "the steps are not counted");
    }

    /** One rule in each state, proposed by the project itself; their numbers follow {@code from}. */
    private void addRulesInEveryState(ProjectId project, int from) {
        var alone = new Reach.OneProject(project);
        propose(project, from + WAITING, alone);
        propose(project, from + WAITING_FOR_ALL, new Reach.AllProjects());
        propose(project, from + APPROVED, alone);
        store.change(ALICE, changes -> {
            changes.add(Instant.EPOCH, new Act.Approved(version(from + APPROVED), Set.of(), Set.of()));
            return null;
        });
        addClosedRules(project, from, alone);
        addClosedRules(project, from + REJECTED_FOR_ALL - REJECTED, new Reach.AllProjects());
    }

    private void addClosedRules(ProjectId project, int from, Reach reach) {
        propose(project, from + REJECTED, reach);
        propose(project, from + ENDED, reach);
        store.change(ALICE, changes -> {
            changes.add(Instant.EPOCH, new Act.Rejected(version(from + REJECTED)));
            // Its newer version is rejected, so that the rule has nothing that waits.
            changes.add(Instant.EPOCH, new Act.Proposed(rule(from + ENDED), version(from + ENDED + 50), 2,
                    content(from + ENDED + 50, reach), Optional.of(version(from + ENDED))));
            changes.add(Instant.EPOCH, new Act.Rejected(version(from + ENDED + 50)));
            return null;
        });
    }

    private void propose(ProjectId project, int number, Reach reach) {
        store.change(project, changes -> {
            changes.propose(Instant.EPOCH, ALICE.person(), new Act.Proposed(rule(number), version(number), 1,
                    content(number, reach), Optional.empty()));
            return null;
        });
    }

    private static Content content(int number, Reach reach) {
        return new Content("text " + number, "because", Priority.P0, reach, Set.of(new WorkKind("java")),
                Set.of("src/*.java"), List.of(new Link.ComesFrom("a meeting")));
    }

    /** Which proposals are its own depends on the entries about the project, not on those about others. */
    @Test
    void howOftenOthersWentPublicAndBackIsNotRead() throws SQLException {
        goPublicAndBack(APPLE);
        change(APPLE, true);
        goPublicAndBack(new ProjectId("banana-2"));
        var steps = steps(() -> assertEquals(1, store.ask(APPLE, ProjectView::approved).size()));

        IntStream.range(3, 50).forEach(number -> {
            var banana = new ProjectId("banana-" + number);
            addProjectWithARule(banana, number);
            goPublicAndBack(banana);
        });

        assertEquals(steps, steps(() -> store.ask(APPLE, ProjectView::approved)), "steps for the rules");
        goPublicAndBack(APPLE);
        assertNotEquals(steps, steps(() -> store.ask(APPLE, ProjectView::approved)), "the steps are not counted");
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
        var toRefused = steps(() -> assertEquals(Map.of(shared, Set.of(4), ofApple, Set.of(4)),
                store.ask(APPLE, ProjectView::refusedRecords)));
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
        assertEquals(toRefused, steps(() -> store.ask(APPLE, ProjectView::refusedRecords)),
                "steps for the refused records");
        assertEquals(toKnown, steps(() -> store.change(ofApple, SourceChanges::known)), "steps for a reading");
        assertEquals(toMark, steps(() -> mark(APPLE, reports.get(shared).get(1))), "steps for a mark");
        assertNotEquals(ofTheOwner, steps(() -> store.ask(ALICE, OwnerView::sources)), "the steps are not counted");
    }

    /**
     * issue 32, criterion 2: by the time of a reply nobody can tell that an identifier belongs to a report that the
     * core does not ask for, also when others are done with it, nor that one is there and held back. Every identifier
     * that is not there is as much work too.
     */
    @Test
    void everyReportTakesAsLongAsOneThatDoesNotExist() throws SQLException {
        var shared = source(Optional.empty());
        var ofApple = source(Optional.of(APPLE));
        var closed = new SourceKey("closed", "https://example.org/closed.git", "main", "docs", Optional.empty());
        var ofBanana = source(Optional.of(new ProjectId("banana-2")));
        for (var source : List.of(shared, ofApple, closed, ofBanana)) {
            addRecords(source);
        }
        mark(new ProjectId("banana-2"), reports.get(ofBanana).getFirst());
        mark(new ProjectId("banana-2"), reports.get(closed).getFirst());
        // A longer text, so that a look at it shows. The first report of record 1 is an older one then.
        var held = noticed(shared, 2, null, 77);
        var changed = noticed(shared, 1, ReportKind.CHANGED, null);
        reports.get(shared).addAll(List.of(held, changed));
        var named = Set.of(shared, ofApple);
        var madeUp = workOfReport(named, SourceRecordsTest.id(999_999));

        for (var source : List.of(shared, ofApple, closed, ofBanana)) {
            for (var report : reports.get(source)) {
                assertEquals(madeUp, workOfReport(named, report), source + " " + report);
            }
        }
        var beside = reports.values().stream().flatMap(List::stream).map(EntryId::value)
                .flatMap(id -> Stream.of(new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits() - 1),
                        new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits() + 1)));
        for (var id : Stream.concat(beside, Stream.of(new UUID(0, 0), new UUID(-1, -1))).toList()) {
            assertEquals(madeUp, workOfReport(named, new EntryId(id)), id.toString());
        }
        assertNotEquals(madeUp, workOfReport(Set.of(shared, ofApple, closed), SourceRecordsTest.id(999_999)),
                "the work is not counted");
    }

    private EntryId noticed(SourceKey source, int number, ReportKind report, Integer question) {
        var entry = SourceRecordsTest.entry(nextEntry++, number, report, question);
        store.change(source, changes -> {
            changes.noticed(Instant.EPOCH, new Noticed(entry.id(), number, entry.file(), entry.revision(),
                    "long ".repeat(10_000), entry.standings(), entry.report(), entry.question()));
            return null;
        });
        return entry.id();
    }

    @Test
    void howManyReportsThereAreDoesNotMatterForOne() throws SQLException {
        var shared = source(Optional.empty());
        addRecords(shared);
        addRecords(source(Optional.of(new ProjectId("banana-2"))));
        var report = reports.get(shared).getFirst();
        var before = workOfReport(Set.of(shared), report);

        store.change(shared, changes -> {
            for (var number = 10; number < 60; number++) {
                changes.noticed(Instant.EPOCH, SourceRecordsTest.entry(nextEntry++, number, ReportKind.NEW, null));
            }
            return null;
        });

        assertEquals(before, workOfReport(Set.of(shared), SourceRecordsTest.id(999_999)), "made up");
        assertEquals(before, workOfReport(Set.of(shared), report), "found");
    }

    /** The statements and the steps of SQLite. */
    private List<Object> workOfReport(Set<SourceKey> named, EntryId report) throws SQLException {
        statements.restart();
        var steps = steps(() -> assertTrue(store.ask(APPLE, view -> view.report(named, report)).isPresent()));
        return List.of(statements.seen(), steps);
    }

    @Test
    void thePastOfOtherProjectsIsNotRead() throws SQLException {
        var shared = source(Optional.empty());
        var ofApple = source(Optional.of(APPLE));
        for (var source : List.of(shared, ofApple, source(Optional.of(new ProjectId("banana-2"))))) {
            addRecords(source);
        }
        var toLeftOut = stepsToTheLeftOut(ofApple, shared);
        var toPast = stepsToThePast(ofApple, shared);

        IntStream.range(3, 53).forEach(number -> addRecords(source(Optional.of(new ProjectId("banana-" + number)))));

        assertEquals(toLeftOut, stepsToTheLeftOut(ofApple, shared), "steps for the left out records");
        assertEquals(toPast, stepsToThePast(ofApple, shared), "steps for the past");
        addRecords(ofApple);
        assertNotEquals(toLeftOut, stepsToTheLeftOut(ofApple, shared), "the steps are not counted");
        assertNotEquals(toPast, stepsToThePast(ofApple, shared), "the steps are not counted");
    }

    /** Of a source of a project and of one for all. */
    private List<Integer> stepsToTheLeftOut(SourceKey ofAProject, SourceKey forAll) throws SQLException {
        var steps = new ArrayList<Integer>();
        for (var reader : List.of(ofAProject, forAll)) {
            steps.add(steps(() -> assertEquals(Set.of(4),
                    store.change(reader, changes -> changes.leftOutRecords(_ -> true)).keySet())));
        }
        return steps;
    }

    private List<Integer> stepsToThePast(SourceKey ofAProject, SourceKey forAll) throws SQLException {
        var steps = new ArrayList<Integer>();
        for (var reader : List.of(ofAProject, forAll)) {
            steps.add(steps(() -> store.change(reader, changes -> {
                var found = new ArrayList<Past>();
                changes.past(4, _ -> true, found::add);
                assertNotEquals(0, found.size());
                return null;
            })));
        }
        return steps;
    }

    private static SourceKey source(Optional<ProjectId> project) {
        return new SourceKey("records", "https://example.org/records.git", "main", "docs", project);
    }

    /** Three records with a report, one that was refused and has none, and a state. */
    private void addRecords(SourceKey source) {
        var asked = SourceRecordsTest.entry(nextEntry, 4, null, nextEntry);
        var refused = SourceRecordsTest.entry(nextEntry + 1, 4, null, nextEntry);
        nextEntry += 2;
        store.change(source, changes -> {
            for (var number = 1; number <= 3; number++) {
                var entry = SourceRecordsTest.entry(nextEntry++, number, ReportKind.NEW, null);
                changes.noticed(Instant.EPOCH, entry);
                reports.computeIfAbsent(source, key -> new ArrayList<>()).add(entry.id());
            }
            changes.noticed(Instant.EPOCH, asked);
            changes.state(Instant.EPOCH, SourceRecordsTest.STATE);
            return null;
        });
        store.change(ALICE, changes -> {
            changes.answer(Instant.EPOCH, source, refused, false);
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
