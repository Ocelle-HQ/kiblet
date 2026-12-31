// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.kinds;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** Each call of a desk is one call of the store, so nothing can come between a check and what it allows. */
class OneCallTest {

    private final MemoryStore inner = new MemoryStore();
    private final Counting store = new Counting(inner);

    /** Works on the inner store: it prepares, and its changes land in between. */
    private final DeskFixture others = new DeskFixture(inner);

    private final Kiblet kiblet = new Kiblet(store, () -> NOW, UUID::randomUUID);
    private final OwnerDesk owner = kiblet.forOwner(ALICE);
    private final ProjectDesk apple = kiblet.forProject(APPLE, ROBOT);

    @Test
    void makingADeskCallsNoStore() {
        assertEquals("0 asks, 0 changes", store.calls());
    }

    @Test
    void everyQuestionIsOneAsk() {
        var inForce = others.inForce("a", IN_APPLE);
        var rule = inForce.rule();

        assertCalls("1 asks, 0 changes", owner::projects);
        assertCalls("1 asks, 0 changes", owner::rulesInForce);
        assertCalls("1 asks, 0 changes", owner::waitingProposals);
        assertCalls("1 asks, 0 changes", owner::rules);
        assertCalls("1 asks, 0 changes", () -> owner.rule(rule));
        assertCalls("1 asks, 0 changes", () -> owner.look(inForce.version()));
        assertCalls("1 asks, 0 changes", () -> owner.preview(inForce.version()));
        assertCalls("1 asks, 0 changes", owner::history);
        assertCalls("1 asks, 0 changes", () -> owner.whatAgentsGet(APPLE, List.of("build")));
        assertCalls("1 asks, 0 changes", apple::project);
        assertCalls("1 asks, 0 changes", apple::rules);
        assertCalls("1 asks, 0 changes", () -> apple.rulesFor(new Work(List.of("build"), List.of("src/a.txt"))));
        assertCalls("1 asks, 0 changes", apple::proposals);
        assertCalls("1 asks, 0 changes", kiblet::checkStore);
        assertCalls("1 asks, 0 changes", owner::sources);
        assertCalls("1 asks, 0 changes", apple::reports);
        var id = ExceptionFixture.ask(others.apple, inForce, ExceptionFixture.CASE_1, "a");
        assertCalls("1 asks, 0 changes", apple::exceptions);
        assertCalls("1 asks, 0 changes", () -> apple.exception(id));
        assertCalls("1 asks, 0 changes", owner::exceptions);
        assertCalls("1 asks, 0 changes", owner::exceptionsWithRules);
        assertCalls("1 asks, 0 changes", () -> owner.exception(id));
        assertCalls("1 asks, 0 changes", () -> owner.drift(Optional.empty(), Optional.empty(), 1));
    }

    @Test
    void everyChangeAboutAnExceptionIsOneChange() {
        var inForce = others.inForce("a", IN_APPLE);
        for (var again = 0; again < 2; again++) {
            assertCalls("0 asks, 1 changes", () -> ExceptionFixture.drift(apple, inForce, ExceptionFixture.CASE_1));
            assertCalls("0 asks, 1 changes", () -> ExceptionFixture.answerTo(apple, inForce, ExceptionFixture.CASE_1,
                    "a", ExceptionFixture.TEXTS));
        }
        var first = others.apple.exceptions().getFirst().request().id();
        var second = ExceptionFixture.ask(others.apple, inForce, ExceptionFixture.CASE_1, "b");
        assertCalls("0 asks, 1 changes", () -> owner.yes(first));
        assertCalls("0 asks, 1 changes", () -> owner.withdraw(first));
        assertCalls("0 asks, 1 changes", () -> owner.no(second));
    }

    /** Two sessions of one project, or two keys, at once. */
    @Test
    void ofTwoRequestsForOneBreakTheSecondIsToldTheFirst() {
        var inForce = others.inForce("a", IN_APPLE);
        store.before = () -> ExceptionFixture.ask(others.apple, inForce, ExceptionFixture.CASE_1, "a");

        var answer = ExceptionFixture.answerTo(apple, inForce, ExceptionFixture.CASE_1, "a",
                ExceptionFixture.because("another reason"));

        assertInstanceOf(AskAnswer.Already.class, answer);
        assertEquals(1, others.owner.exceptions().size());
    }

    @Test
    void ofTwoAnswersToOneRequestTheSecondIsToldTheFirst() {
        var inForce = others.inForce("a", IN_APPLE);
        var id = ExceptionFixture.ask(others.apple, inForce, ExceptionFixture.CASE_1, "a");
        store.before = () -> others.owner.no(id);

        assertEquals(new Reason.ExceptionAnswered(new Answer(false, ALICE, NOW), false),
                assertThrows(Refused.class, () -> owner.yes(id)).reason());
    }

    @Test
    void aYesAfterANewVersionIsRefused() {
        var inForce = others.inForce("a", IN_APPLE);
        var id = ExceptionFixture.ask(others.apple, inForce, ExceptionFixture.CASE_1, "a");
        store.before = () -> others.inForce(inForce, "b", IN_APPLE);

        assertEquals(new Reason.ExceptionEnded(id), assertThrows(Refused.class, () -> owner.yes(id)).reason());
    }

    @Test
    void everyChangeIsOneChange() {
        var cherry = new ProjectId("cherry");
        var inForce = others.inForce("a", IN_APPLE);
        var waiting = others.owner.proposeRule(content("b", IN_APPLE)).version();
        var rejected = others.owner.proposeRule(content("c", IN_APPLE)).version();

        assertCalls("0 asks, 1 changes", () -> owner.makeProject(cherry, "Cherry", Set.of()));
        assertCalls("0 asks, 1 changes", () -> owner.changeProject(cherry, "Red", Set.of()));
        assertCalls("0 asks, 1 changes", () -> owner.setPublic(cherry, true));
        assertCalls("0 asks, 1 changes", () -> owner.proposeRule(content("d", IN_APPLE)));
        assertCalls("0 asks, 1 changes", () -> owner.proposeVersion(inForce.rule(), content("e", IN_APPLE)));
        assertCalls("0 asks, 1 changes", () -> owner.yes(waiting));
        assertCalls("0 asks, 1 changes", () -> owner.no(rejected));
        assertCalls("0 asks, 1 changes", () -> owner.no(List.of(waiting, rejected)));
        assertCalls("0 asks, 1 changes", () -> owner.writeAndApprove(new VersionId(new UUID(8, 1)), Optional.empty(),
                Optional.empty(), content("w", IN_APPLE), false));
        others.setPublic(APPLE, true);
        var shown = others.owner.proposeRule(content("s", IN_APPLE)).version();
        assertCalls("0 asks, 1 changes", () -> owner.yes(shown, true));
        assertCalls("0 asks, 1 changes", () -> owner.allowInPublic(inForce.version()));
        assertCalls("0 asks, 1 changes", () -> owner.withdraw(inForce.version()));
        assertCalls("0 asks, 1 changes", () -> apple.proposeRule(content("f", IN_APPLE)));
        var own = others.apple.proposeRule(content("g", IN_APPLE)).rule();
        assertCalls("0 asks, 1 changes", () -> apple.proposeVersion(own, content("h", IN_APPLE)));
        Limit none = (_, _) -> { };
        for (var again = 0; again < 2; again++) {
            assertCalls("0 asks, 1 changes", () -> apple.proposeRule(content("i", IN_APPLE), List.of(), none));
            assertCalls("0 asks, 1 changes", () -> apple.proposeVersion(own, content("j", IN_APPLE), List.of(), none));
        }
    }

    @Test
    void everyChangeAboutASourceIsOneChange() {
        var source = new SourceFixture(new Counting(new MemoryStore()));
        source.put(1, "Accepted.", "We do.").put(2, "draft", "Accepted.", "We do.");

        assertOneChange(source, source::readOnce);
        assertOneChange(source, () -> source.kiblet.forSource(SourceFixture.TEAM).failed(Failure.OTHER));
        var report = source.report(1);
        var question = source.question(2);
        assertOneChange(source, () -> source.apple.dealtWith(report));
        assertOneChange(source, () -> source.owner.dealtWith(report));
        assertOneChange(source, () -> source.owner.answer(question.id(), question.entry(), true));
    }

    private static void assertOneChange(SourceFixture source, Runnable call) {
        var store = (Counting) source.store;
        store.asks = 0;
        store.changes = 0;
        call.run();
        assertEquals("0 asks, 1 changes", store.calls());
    }

    @Test
    void textIsCheckedBeforeTheStoreIsCalled() {
        assertCalls("0 asks, 0 changes", () -> assertThrows(Refused.class,
                () -> owner.proposeRule(content(" ", IN_APPLE))));
        var version = new VersionId(new UUID(8, 1));
        Optional<RuleId> aNewRule = Optional.empty();
        Optional<VersionId> nothingSeen = Optional.empty();
        var blank = content(" ", IN_APPLE);
        assertCalls("0 asks, 0 changes", () -> assertThrows(Refused.class,
                () -> owner.writeAndApprove(version, aNewRule, nothingSeen, blank, false)));
        assertCalls("0 asks, 0 changes", () -> assertThrows(Refused.class,
                () -> apple.proposeRule(content(" ", IN_APPLE))));
        assertCalls("0 asks, 0 changes", () -> assertThrows(Refused.class,
                () -> apple.reportDrift(version, ExceptionFixture.CASE_1, " ", _ -> true)));
        assertCalls("0 asks, 0 changes", () -> assertThrows(Refused.class, () -> apple.askException(version,
                ExceptionFixture.CASE_1, " ", ExceptionFixture.TEXTS, ExceptionFixture.NO_LIMIT)));
    }

    /** So a long reading of texts does not keep others waiting. That there is no folder shows when it is looked at. */
    @Test
    void aFolderIsUnderstoodBeforeTheStoreIsCalled() {
        var store = new Counting(new MemoryStore());
        var desk = new SourceFixture(store).kiblet.forSource(SourceFixture.TEAM);
        store.changes = 0;

        assertThrows(NullPointerException.class, () -> desk.read(null));

        assertEquals("0 asks, 0 changes", store.calls());
    }

    private void assertCalls(String expected, Runnable call) {
        store.asks = 0;
        store.changes = 0;
        call.run();
        assertEquals(expected, store.calls());
    }

    @Test
    void ofTwoYesesToOneVersionTheSecondIsToldTheFirst() {
        var version = others.owner.proposeRule(content("a", IN_APPLE)).version();

        assertComesSecond(() -> others.owner.yes(version),
                new Reason.AlreadyAnswered(new Answer(true, ALICE, NOW), Optional.empty()),
                () -> owner.yes(version));
    }

    @Test
    void ofTwoAnswersToOneQuestionTheSecondIsToldTheFirst() {
        var store = new Counting(new MemoryStore());
        var source = new SourceFixture(store);
        source.put(1, "draft", "Accepted.", "We do.").readOnce();
        var question = source.question(1);
        store.before = () -> {
            store.before = () -> {};
            source.owner.answer(question.id(), question.entry(), true);
        };

        assertEquals(new Reason.QuestionAnswered(new Answer(true, ALICE, NOW)),
                assertThrows(Refused.class,
                        () -> source.owner.answer(question.id(), question.entry(), false)).reason());
    }

    @Test
    void aYesAfterANewProposalIsToldTheNewest() {
        var first = others.owner.proposeRule(content("a", IN_APPLE));
        // The ids of the fixture go up by one.
        var second = new VersionId(new UUID(0, first.version().value().getLeastSignificantBits() + 1));

        assertComesSecond(() -> others.owner.proposeVersion(first.rule(), content("b", IN_APPLE)),
                new Reason.NotNewest(second), () -> owner.yes(first.version()));
    }

    @Test
    void aYesToAReplacementAfterTheWithdrawalIsRefused() {
        var old = others.inForce("old", IN_APPLE);
        var next = others.owner.proposeRule(content("new", IN_APPLE, whole(old)));

        assertComesSecond(() -> others.owner.withdraw(old.version()),
                new Reason.NotInForce(old.version()), () -> owner.yes(next.version()));
    }

    @Test
    void aWithdrawalAfterAYesToANewerVersionIsToldTheNewer() {
        var first = others.inForce("a", IN_APPLE);
        var second = others.owner.proposeVersion(first.rule(), content("b", IN_APPLE));

        assertComesSecond(() -> others.owner.yes(second.version()),
                new Reason.NotTheVersionInForce(Optional.of(second.version())),
                () -> owner.withdraw(first.version()));
    }

    @Test
    void aProjectLearnsThatTheRuleNowBelongsToTheOwner() {
        var first = others.inForce("a", IN_APPLE);

        assertComesSecond(() -> others.owner.proposeVersion(first.rule(), content("b", EVERYWHERE)),
                new Reason.NewVersionsFromOwner(), () -> apple.proposeVersion(first.rule(), content("c", IN_APPLE)));
    }

    @Test
    void ofTwoWhoMakeAProjectTheSecondIsRefused() {
        var cherry = new ProjectId("cherry");

        assertComesSecond(() -> others.owner.makeProject(cherry, "Cherry", kinds("build")),
                new Reason.ProjectExists(cherry), () -> owner.makeProject(cherry, "Cherry", kinds("build")));
    }

    private void assertComesSecond(Runnable first, Reason expected, Runnable second) {
        var entries = others.owner.history().size();
        store.before = first;

        assertEquals(expected, assertThrows(Refused.class, second::run).reason());

        assertEquals(entries + 1, others.owner.history().size());
    }

    /** Counts calls, and can let one other change land just before it hands on a change. */
    private static final class Counting implements Store {

        private final Store inner;
        private int asks;
        private int changes;
        private Runnable before = () -> {};

        Counting(Store inner) {
            this.inner = inner;
        }

        String calls() {
            return asks + " asks, " + changes + " changes";
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            asks++;
            return inner.ask(asker, question);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            asks++;
            return inner.ask(asker, question);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            changes++;
            before.run();
            return inner.change(asker, change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            changes++;
            before.run();
            return inner.change(asker, change);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            changes++;
            before.run();
            return inner.change(reader, change);
        }

        @Override
        public void close() {
            inner.close();
        }
    }
}
