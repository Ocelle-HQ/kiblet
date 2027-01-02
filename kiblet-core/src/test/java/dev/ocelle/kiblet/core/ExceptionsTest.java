// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.NO_VERSION;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.against;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.part;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static dev.ocelle.kiblet.core.ExceptionFixture.CASE_1;
import static dev.ocelle.kiblet.core.ExceptionFixture.NO_LIMIT;
import static dev.ocelle.kiblet.core.ExceptionFixture.OTHER_WORK;
import static dev.ocelle.kiblet.core.ExceptionFixture.PLACE;
import static dev.ocelle.kiblet.core.ExceptionFixture.SAME_PLACE;
import static dev.ocelle.kiblet.core.ExceptionFixture.SAME_WORK;
import static dev.ocelle.kiblet.core.ExceptionFixture.TEXTS;
import static dev.ocelle.kiblet.core.ExceptionFixture.WORK;
import static dev.ocelle.kiblet.core.ExceptionFixture.allowed;
import static dev.ocelle.kiblet.core.ExceptionFixture.answerTo;
import static dev.ocelle.kiblet.core.ExceptionFixture.ask;
import static dev.ocelle.kiblet.core.ExceptionFixture.askInOtherWork;
import static dev.ocelle.kiblet.core.ExceptionFixture.assertAsked;
import static dev.ocelle.kiblet.core.ExceptionFixture.assertRequests;
import static dev.ocelle.kiblet.core.ExceptionFixture.because;
import static dev.ocelle.kiblet.core.ExceptionFixture.drift;
import static dev.ocelle.kiblet.core.ExceptionFixture.inForce;
import static dev.ocelle.kiblet.core.ExceptionFixture.rejected;
import static dev.ocelle.kiblet.core.ExceptionFixture.states;
import static dev.ocelle.kiblet.core.ExceptionFixture.withdrawn;
import static dev.ocelle.kiblet.core.RequestState.APPROVED;
import static dev.ocelle.kiblet.core.RequestState.REJECTED;
import static dev.ocelle.kiblet.core.RequestState.WAITING;
import static dev.ocelle.kiblet.core.RequestState.WITHDRAWN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import dev.ocelle.kiblet.core.AskAnswer.Already;
import dev.ocelle.kiblet.core.AskAnswer.Full;
import dev.ocelle.kiblet.core.AskAnswer.NotGiven;
import dev.ocelle.kiblet.core.DriftAnswer.CountedBefore;
import dev.ocelle.kiblet.core.DriftAnswer.Current;
import dev.ocelle.kiblet.core.DriftAnswer.InForce;
import dev.ocelle.kiblet.core.DriftAnswer.OwnProposal;
import dev.ocelle.kiblet.core.DriftAnswer.Unknown;
import dev.ocelle.kiblet.core.source.Cause;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The rows of a drift report and the order for a request, as {@code contracts/core.md} of the mission has them. */
class ExceptionsTest {

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;
    private final ProjectDesk apple = desks.apple;
    private final Proposal rule = desks.inForce("Round down.", IN_APPLE);

    // Rows 1 and 2

    @Test
    void withoutAnExceptionNothingIsAllowed() {
        assertEquals(new InForce(List.of(), 0, List.of(), 0, List.of(), 0, 0, DriftAnswer.Stored.NEW),
                drift(apple, rule, CASE_1));
    }

    /** Issue 9, criterion 7. */
    @Test
    void anExceptionForCase1AllowsNothingInCase2() {
        var otherRule = desks.inForce("Use tabs.", IN_APPLE);
        var yes = allowed(desks, rule, CASE_1, "It rounds up.");

        assertRequests(List.of(yes), inForce(apple, rule, CASE_1).allowed());
        assertRequests(List.of(yes),
                inForce(apple, rule, new Case(" " + WORK + "\t", "\u00A0" + PLACE)).allowed());
        for (var other : List.of(SAME_PLACE, SAME_WORK, new Case(WORK + "/", PLACE),
                new Case(WORK, "src/export/csv.java"), new Case(PLACE, WORK))) {
            assertRequests(List.of(), inForce(apple, rule, other).allowed());
        }
        assertRequests(List.of(), inForce(apple, otherRule, CASE_1).allowed());
        assertRequests(List.of(), inForce(apple, otherRule, SAME_PLACE).elsewhere());
    }

    /** SC-003: Kiblet does not judge whether the break is the allowed one. */
    @Test
    void whatIsWrongInTheReportChangesNoList() {
        allowed(desks, rule, CASE_1, "It rounds up.");
        rejected(desks, rule, CASE_1, "It uses a float.");
        ask(apple, rule, CASE_1, "It has no test.");
        var before = inForce(apple, rule, CASE_1);

        for (var wrong : List.of("It rounds up.", "It uses a float.", "It has no test.", "Something else.")) {
            var now = assertInstanceOf(InForce.class, apple.reportDrift(rule.version(), CASE_1, wrong, _ -> true));
            assertEquals(new InForce(before.allowed(), before.moreAllowed(), before.asked(), before.moreAsked(),
                    before.elsewhere(), before.nearby(), before.others(), now.stored()), now);
        }
    }

    @Test
    void theNewestTenExceptionsAreShown() {
        var all = new ArrayList<ExceptionId>();
        for (var i = 0; i < 10; i++) {
            all.addFirst(allowed(desks, rule, CASE_1, "Break " + i));
        }
        assertRequests(all, inForce(apple, rule, CASE_1).allowed());
        assertEquals(0, inForce(apple, rule, CASE_1).moreAllowed());

        all.addFirst(allowed(desks, rule, CASE_1, "Break 10"));
        assertRequests(all.subList(0, 10), inForce(apple, rule, CASE_1).allowed());
        assertEquals(1, inForce(apple, rule, CASE_1).moreAllowed());
    }

    @Test
    void whatWasAskedHereIsShownFirstWhatWaitsThenTheNewest() {
        var no1 = rejected(desks, rule, CASE_1, "no 1");
        var waits1 = ask(apple, rule, CASE_1, "waits 1");
        var takenBack = withdrawn(desks, rule, CASE_1, "taken back");
        var waits2 = ask(apple, rule, CASE_1, "waits 2");
        var no3 = rejected(desks, rule, CASE_1, "no 3");
        ask(apple, rule, SAME_PLACE, "waits elsewhere");
        ask(apple, rule, SAME_WORK, "waits elsewhere");

        var five = inForce(apple, rule, CASE_1);
        assertAsked(List.of(waits2, waits1, no3, takenBack, no1), five.asked());
        assertEquals(List.of(WAITING, WAITING, REJECTED, WITHDRAWN, REJECTED), states(five.asked()));
        assertEquals(0, five.moreAsked());

        var waits3 = ask(apple, rule, CASE_1, "waits 3");
        var six = inForce(apple, rule, CASE_1);
        assertAsked(List.of(waits3, waits2, waits1, no3, takenBack), six.asked());
        assertEquals(1, six.moreAsked());
    }

    @Test
    void afterANoAndAYesForTheSameBreakOnlyTheExceptionIsShown() {
        rejected(desks, rule, CASE_1, "It rounds\r\nup.");
        var other = rejected(desks, rule, CASE_1, "It uses a float.");
        var yes = ask(apple, rule, CASE_1, " It rounds\nup.\n", because("A better reason."));
        assertEquals(3, inForce(apple, rule, CASE_1).asked().size());
        owner.yes(yes);

        assertRequests(List.of(yes), inForce(apple, rule, CASE_1).allowed());
        assertAsked(List.of(other), inForce(apple, rule, CASE_1).asked());

        // Also when ten newer exceptions hide the yes.
        IntStream.range(0, 10).forEach(i -> allowed(desks, rule, CASE_1, "Break " + i));
        assertAsked(List.of(other), inForce(apple, rule, CASE_1).asked());
        assertEquals(0, inForce(apple, rule, CASE_1).moreAsked());
    }

    /** The yes was for another case, so here the no still says something. */
    @Test
    void aYesInAnotherCaseHidesNoNo() {
        var no = rejected(desks, rule, CASE_1, "It rounds up.");
        allowed(desks, rule, SAME_PLACE, "It rounds up.");

        assertAsked(List.of(no), inForce(apple, rule, CASE_1).asked());
    }

    @Test
    void whatWasWithdrawnAllowsNothingAndIsNamedInItsOwnCase() {
        var id = withdrawn(desks, rule, CASE_1, "It rounds up.");

        var here = inForce(apple, rule, CASE_1);
        assertAsked(List.of(id), here.asked());
        assertEquals(List.of(WITHDRAWN), states(here.asked()));
        assertEquals(List.of(), here.allowed());
        assertEquals(new InForce(List.of(), 0, List.of(), 0, List.of(), 0, 0, DriftAnswer.Stored.NEW),
                drift(apple, rule, SAME_PLACE));
    }

    @Test
    void exceptionsOfOtherWorkAtThisPlaceAreShownOnlyIfNothingIsAllowedHere() {
        var all = new ArrayList<ExceptionId>();
        for (var work : List.of("shop 1", "shop 2", "shop 3")) {
            all.addFirst(allowed(desks, rule, new Case(work, "\t" + PLACE), "It rounds up."));
        }
        ask(apple, rule, new Case("shop 5", PLACE), "waits");
        rejected(desks, rule, new Case("shop 6", PLACE), "no");
        allowed(desks, rule, SAME_WORK, "another place");
        assertRequests(all, inForce(apple, rule, CASE_1).elsewhere());
        // The one for this work at another place.
        assertNotShown(1, 0, rule, CASE_1);

        all.addFirst(allowed(desks, rule, new Case("shop 4", PLACE), "It rounds up."));
        assertRequests(all.subList(0, 3), inForce(apple, rule, CASE_1).elsewhere());
        // The one at this place that is not shown, and the one for this work at another place.
        assertNotShown(2, 0, rule, CASE_1);
        assertRequests(List.of(), inForce(apple, rule, CASE_1).allowed());

        allowed(desks, rule, CASE_1, "It rounds up.");
        assertRequests(List.of(), inForce(apple, rule, CASE_1).elsewhere());
        // Something is allowed here now, so all that is not for this case is one number.
        assertNotShown(0, 5, rule, CASE_1);
    }

    private void assertNotShown(int nearby, int others, Proposal of, Case about) {
        var answer = inForce(apple, of, about);
        assertEquals(List.of(nearby, others), List.of(answer.nearby(), answer.others()), "nearby and others");
    }

    private void allowedTimes(int times, Proposal of, Case about) {
        IntStream.range(0, times).forEach(i -> allowed(desks, of, about, "Break " + i));
    }

    /** Only what is not shown is counted, and only what counts now, from this version. */
    @Test
    void withNothingAllowedHereWhatIsNotShownIsNearbyOrAnother() {
        var otherRule = desks.inForce("Use tabs.", IN_APPLE);
        allowedTimes(1, otherRule, SAME_PLACE);
        ask(apple, rule, SAME_PLACE, "waits");
        rejected(desks, rule, SAME_WORK, "no");
        withdrawn(desks, rule, SAME_WORK, "taken back");
        assertNotShown(0, 0, rule, CASE_1);

        var elsewhere = new Case(OTHER_WORK, SAME_WORK.place());
        allowedTimes(2, rule, elsewhere);
        assertNotShown(0, 2, rule, CASE_1);
        // The three at this place that are shown are counted nowhere.
        allowedTimes(3, rule, SAME_PLACE);
        assertNotShown(0, 2, rule, CASE_1);
        allowedTimes(4, rule, new Case("shop pull request 9", PLACE));
        assertNotShown(4, 2, rule, CASE_1);
        allowedTimes(2, rule, SAME_WORK);
        assertNotShown(6, 2, rule, CASE_1);
        // Work and place are compared as for the case itself.
        allowedTimes(1, rule, new Case("\u00A0" + WORK + " ", "src/export/Json.java"));
        assertNotShown(7, 2, rule, CASE_1);
    }

    @Test
    void withSomethingAllowedHereAllThatIsNotForThisCaseIsAnother() {
        var otherRule = desks.inForce("Use tabs.", IN_APPLE);
        allowedTimes(1, otherRule, SAME_PLACE);
        allowedTimes(11, rule, CASE_1);
        assertNotShown(0, 0, rule, CASE_1);
        assertEquals(1, inForce(apple, rule, CASE_1).moreAllowed());

        allowedTimes(4, rule, SAME_PLACE);
        allowedTimes(1, rule, SAME_WORK);
        allowedTimes(1, rule, new Case(OTHER_WORK, SAME_WORK.place()));
        ask(apple, rule, SAME_PLACE, "waits");
        assertNotShown(0, 6, rule, CASE_1);
        assertRequests(List.of(), inForce(apple, rule, CASE_1).elsewhere());
    }

    // Row 3

    private static Optional<Current> current(Proposal proposal) {
        return Optional.of(new Current(proposal.rule(), proposal.version(), proposal.number()));
    }

    private void assertCountedBefore(Optional<Current> expected, Proposal old) {
        assertEquals(new CountedBefore(expected), drift(apple, old, CASE_1));
    }

    @Test
    void anOldVersionLeadsToTheOneThatCounts() {
        var second = desks.inForce(rule, "Round half up.", IN_APPLE);
        assertCountedBefore(current(second), rule);
        var third = desks.inForce(rule, "Do not round.", IN_APPLE);
        assertCountedBefore(current(third), rule);
        assertCountedBefore(current(third), second);

        owner.withdraw(third.version());
        assertCountedBefore(Optional.empty(), rule);
        assertCountedBefore(Optional.empty(), third);
    }

    @Test
    void aReplacedRuleLeadsAlongTheReplacements() {
        var second = desks.inForce("Do not round.", IN_APPLE, whole(rule));
        assertCountedBefore(current(second), rule);
        var third = desks.inForce("Use whole numbers.", IN_APPLE, whole(second));
        assertCountedBefore(current(third), rule);

        owner.withdraw(third.version());
        assertCountedBefore(Optional.empty(), rule);
    }

    @Test
    void onlyAWholeReplacementLeadsOn() {
        desks.inForce("in part", IN_APPLE, part(rule));
        desks.inForce("against", IN_APPLE, against(rule));
        owner.proposeRule(content("only proposed", IN_APPLE, whole(rule)));
        owner.withdraw(rule.version());

        assertCountedBefore(Optional.empty(), rule);
    }

    @Test
    void ofSeveralReplacementsTheNearestCountsAndThenTheLowestIdentifier() {
        var first = desks.inForce("first", IN_APPLE, whole(rule));
        var second = desks.inForce(rule, "Round half up.", IN_APPLE);
        var other = desks.inForce("other", IN_APPLE, whole(second));
        assertCountedBefore(current(first), rule);
        assertCountedBefore(current(first), second);

        desks.inForce("further", IN_APPLE, whole(first));
        assertCountedBefore(current(other), rule);
    }

    /** Each replaced the other once, and now neither counts. */
    @Test
    void aCircleOfReplacementsEnds() {
        var second = desks.inForce("Do not round.", IN_APPLE, whole(rule));
        var back = desks.inForce(rule, "Round half up.", IN_APPLE, whole(second));
        assertCountedBefore(current(back), second);
        owner.withdraw(back.version());

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertCountedBefore(Optional.empty(), rule));
    }

    /** Naming the last rule would tell of the hidden one between. */
    @Test
    void aPublicProjectIsNotLedThroughAHiddenRule() {
        desks.released(rule);
        var hidden = desks.inForce("hidden", IN_APPLE, whole(rule));
        var last = desks.released(desks.inForce("last", IN_APPLE, whole(hidden)));
        assertCountedBefore(current(last), rule);

        desks.setPublic(APPLE, true);
        assertCountedBefore(Optional.empty(), rule);
        assertEquals(new Unknown(), drift(apple, hidden, CASE_1));
    }

    @Test
    void aPublicProjectIsNotLedThroughAHiddenVersion() {
        desks.released(rule);
        var hidden = desks.inForce(rule, "hidden", IN_APPLE);
        var last = desks.released(desks.inForce("last", IN_APPLE, whole(hidden)));
        assertCountedBefore(current(last), rule);

        desks.setPublic(APPLE, true);
        assertCountedBefore(Optional.empty(), rule);
    }

    @Test
    void aPublicProjectIsLedToWhatItGets() {
        desks.released(rule);
        desks.setPublic(APPLE, true);
        var second = desks.inForce(rule, "Round half up.", IN_APPLE);
        assertCountedBefore(Optional.empty(), rule);

        desks.released(second);
        assertCountedBefore(current(second), rule);
    }

    // Row 4

    private void assertOwn(ProposalState state, Optional<Current> current, Proposal own) {
        assertEquals(new OwnProposal(state, current), drift(apple, own, CASE_1));
    }

    @Test
    void anOwnProposalHasTheStateThatTheProjectSees() {
        for (var isPublic : List.of(false, true)) {
            desks.setPublic(APPLE, isPublic);
            var waits = apple.proposeRule(content("waits " + isPublic, IN_APPLE));
            assertOwn(ProposalState.WAITING, Optional.empty(), waits);
            var newer = apple.proposeVersion(waits.rule(), content("newer " + isPublic, IN_APPLE));
            assertOwn(ProposalState.ENDED, Optional.empty(), waits);
            assertOwn(ProposalState.WAITING, Optional.empty(), newer);
            owner.no(newer.version());
            assertOwn(ProposalState.REJECTED, Optional.empty(), newer);
        }
    }

    @Test
    void anOwnProposalNamesTheVersionOfItsRuleThatCounts() {
        var own = apple.proposeVersion(rule.rule(), content("Round half up.", IN_APPLE));
        assertOwn(ProposalState.WAITING, current(rule), own);

        // Not by the project itself.
        var second = desks.inForce(rule, "Do not round.", IN_APPLE);
        assertOwn(ProposalState.ENDED, current(second), own);

        desks.setPublic(APPLE, true);
        var inPublic = apple.proposeRule(content("in public", IN_APPLE));
        desks.yes(inPublic);
        assertOwn(ProposalState.WAITING, Optional.empty(), inPublic);
        assertEquals(new Unknown(), drift(apple, own, CASE_1));
    }

    @Test
    void anOwnProposalThatCountedIsNoProposalAnyMore() {
        var own = desks.yes(apple.proposeRule(content("own", IN_APPLE)));
        assertInstanceOf(InForce.class, drift(apple, own, CASE_1));

        owner.withdraw(own.version());
        assertCountedBefore(Optional.empty(), own);
    }

    // Row 5

    /** Issue 9, criterion 10: a hidden version, one of another project and a made-up one are the same. */
    @Test
    void everythingElseIsUnknown() {
        var ofBanana = desks.inForce("of banana", IN_BANANA);
        var foreign = desks.banana.proposeRule(content("by banana", EVERYWHERE));
        var ofTheOwner = owner.proposeRule(content("by the owner", IN_APPLE));
        var rejected = owner.proposeRule(content("rejected", IN_APPLE));
        owner.no(rejected.version());
        var fromBefore = apple.proposeRule(content("from before", IN_APPLE));
        desks.setPublic(APPLE, true);

        for (var version : List.of(NO_VERSION, ofBanana.version(), foreign.version(), ofTheOwner.version(),
                rejected.version(), fromBefore.version(), rule.version(), new VersionId(rule.rule().value()))) {
            assertEquals(new Unknown(), drift(apple, version, CASE_1));
            assertEquals(new NotGiven(new Unknown()),
                    apple.askException(version, CASE_1, "It rounds up.", TEXTS, NO_LIMIT));
        }
        assertEquals(List.of(), owner.drift(Optional.empty(), Optional.empty(), 10));
    }

    @Test
    void whatTheProjectDoesNotGetIsNeitherStoredNorCounted() {
        var second = desks.inForce(rule, "Round half up.", IN_APPLE);
        var own = apple.proposeRule(content("own", IN_APPLE));

        for (var version : List.of(rule.version(), own.version(), NO_VERSION)) {
            var answer = apple.reportDrift(version, CASE_1, "It rounds up.", _ -> {
                throw new AssertionError("asked for what is not stored");
            });
            assertEquals(new NotGiven(answer), apple.askException(version, CASE_1, "It rounds up.", TEXTS, _ -> {
                throw new AssertionError("asked for what is not stored");
            }));
        }
        assertEquals(new CountedBefore(current(second)), drift(apple, rule, CASE_1));
        assertEquals(List.of(), owner.drift(Optional.empty(), Optional.empty(), 10));
        assertEquals(List.of(), owner.exceptions());
    }

    // A request: the order of the contract. Each test would get another answer if two steps changed places.

    private void assertAlready(ExceptionId id, RequestState state, AskAnswer answer) {
        var already = assertInstanceOf(Already.class, answer);
        assertEquals(id, already.asked().request().id());
        assertEquals(state, already.asked().state());
    }

    private AskAnswer again(Case about, String wrong, String reason) {
        var before = owner.exceptions().size();
        var answer = apple.askException(rule.version(), about, wrong, because(reason), _ -> {
            throw new AssertionError("asked for what is not stored");
        });
        assertEquals(before, owner.exceptions().size());
        return answer;
    }

    @Test
    void textsComeBeforeTheProjectAndTheProjectBeforeTheVersion() {
        var nowhere = new Kiblet(new MemoryStore(), () -> DeskFixture.NOW, UUID::randomUUID)
                .forProject(NOWHERE, ROBOT);

        assertEquals(new Reason.Blank(Reason.Field.WRONG), assertThrows(Refused.class,
                () -> nowhere.askException(NO_VERSION, CASE_1, " ", TEXTS, NO_LIMIT)).reason());
        assertEquals(new Reason.UnknownProject(NOWHERE), assertThrows(Refused.class,
                () -> nowhere.askException(NO_VERSION, CASE_1, "It rounds up.", TEXTS, NO_LIMIT)).reason());
    }

    @Test
    void theVersionComesBeforeAnEarlierRequest() {
        var waits = ask(apple, rule, CASE_1, "It rounds up.");
        var second = desks.inForce(rule, "Round half up.", IN_APPLE);

        assertEquals(new NotGiven(new CountedBefore(current(second))),
                answerTo(apple, rule, CASE_1, "It rounds up.", TEXTS));
        assertEquals(RequestState.ENDED, apple.exception(waits).asked().state());
    }

    @Test
    void forOneBreakOnlyOneWaitsOrIsApproved() {
        var id = ask(apple, rule, CASE_1, "It rounds\nup.", because("one"));
        assertAlready(id, WAITING, again(CASE_1, "It rounds\nup.", "one"));
        assertAlready(id, WAITING, again(new Case(WORK + " ", " " + PLACE), "\u00A0It rounds\r\nup.\t\r\n", "two"));

        owner.yes(id);
        assertAlready(id, APPROVED, again(CASE_1, "It rounds\nup.", "two"));
    }

    /** The one for the same break counts, not the older no with the same words. */
    @Test
    void whatWaitsOrIsApprovedComesBeforeTheSameWords() {
        var no = ask(apple, rule, CASE_1, "It rounds up.", because("one"));
        owner.no(no);
        assertAlready(no, REJECTED, again(CASE_1, "It rounds up.", "one"));
        var next = ask(apple, rule, CASE_1, "It rounds up.", because("two"));

        assertAlready(next, WAITING, again(CASE_1, "It rounds up.", "one"));
        owner.yes(next);
        assertAlready(next, APPROVED, again(CASE_1, "It rounds up.", "one"));
        owner.withdraw(next);
        assertAlready(next, WITHDRAWN, again(CASE_1, "It rounds up.", "two"));
        assertAlready(no, REJECTED, again(CASE_1, "It rounds up.", "one"));
    }

    @Test
    void anEarlierRequestComesBeforeThreeThatWait() {
        var no = rejected(desks, rule, CASE_1, "It rounds up.");
        var waiting = ask(apple, rule, CASE_1, "waits 1");
        ask(apple, rule, CASE_1, "waits 2");
        ask(apple, rule, CASE_1, "waits 3");

        assertAlready(waiting, WAITING, again(CASE_1, "waits 1", "another reason"));
        assertAlready(no, REJECTED, again(CASE_1, "It rounds up.", TEXTS.reason()));
        assertInstanceOf(Full.class, again(CASE_1, "It rounds up.", "another reason"));
    }

    @Test
    void threeThatWaitForACaseComeBeforeTwentyOfTheProject() {
        var three = new ArrayList<ExceptionId>();
        for (var i = 0; i < 3; i++) {
            three.addFirst(ask(apple, rule, CASE_1, "waits " + i));
        }
        askInOtherWork(apple, rule, 17);

        assertAsked(three, assertInstanceOf(Full.class, again(CASE_1, "waits 4", "one")).waiting());
        owner.no(three.getFirst());
        askInOtherWork(apple, desks.inForce("Use tabs.", IN_APPLE), 1);
        assertEquals(new Reason.TooManyWaiting(20),
                assertThrows(Refused.class, () -> again(CASE_1, "waits 4", "one")).reason());
    }

    /** Only what waits takes a place: not what was answered, and not what has ended. */
    @Test
    void aProjectHasTwentyThatWait() {
        rejected(desks, rule, CASE_1, "no");
        allowed(desks, rule, CASE_1, "yes");
        withdrawn(desks, rule, CASE_1, "withdrawn");
        askInOtherWork(apple, rule, 19);
        var last = ask(apple, rule, CASE_1, "waits 20");
        assertEquals(new Reason.TooManyWaiting(20),
                assertThrows(Refused.class, () -> again(SAME_WORK, "waits 21", "one")).reason());
        assertAlready(last, WAITING, again(CASE_1, "waits 20", "one"));

        var second = desks.inForce(rule, "Round half up.", IN_APPLE);
        ask(apple, second, CASE_1, "waits 21");
    }

    @Test
    void theLimitIsAskedLastAndOnceAndCanStopTheRequest() {
        var asked = new ArrayList<Identity>();
        var full = new IllegalStateException("the key is at its limit");
        Consumer<Identity> stops = _ -> {
            throw full;
        };
        assertSame(full, assertThrows(IllegalStateException.class,
                () -> apple.askException(rule.version(), CASE_1, "It rounds up.", TEXTS, stops)));
        assertEquals(List.of(), owner.exceptions());

        apple.askException(rule.version(), CASE_1, "It rounds up.", TEXTS, asked::add);
        assertEquals(List.of(ROBOT), asked);

        askInOtherWork(apple, rule, 19);
        assertEquals(new Reason.TooManyWaiting(20), assertThrows(Refused.class,
                () -> apple.askException(rule.version(), SAME_WORK, "It rounds up.", TEXTS, stops)).reason());
    }

    /** Issue 9, criterion 7: what became of a request in case 1 says nothing about case 2. */
    @Test
    void anotherCaseGetsARequestOfItsOwn() {
        var otherRule = desks.inForce("Use tabs.", IN_APPLE);
        for (var answered : List.<Consumer<ExceptionId>>of(_ -> { }, owner::yes, owner::no)) {
            var wrong = "It rounds up. " + owner.exceptions().size();
            answered.accept(ask(apple, rule, CASE_1, wrong));

            ask(apple, rule, SAME_PLACE, wrong);
            ask(apple, rule, SAME_WORK, wrong);
            ask(apple, otherRule, CASE_1, wrong);
        }
    }

    @Test
    void threeThatWaitInCase1LeaveRoomInCase2() {
        var otherRule = desks.inForce("Use tabs.", IN_APPLE);
        for (var i = 0; i < 3; i++) {
            ask(apple, rule, CASE_1, "waits " + i);
        }
        assertInstanceOf(Full.class, again(CASE_1, "waits 4", "one"));

        ask(apple, rule, SAME_PLACE, "waits 4");
        ask(apple, rule, SAME_WORK, "waits 4");
        ask(apple, otherRule, CASE_1, "waits 4");
    }

    /** Issue 9: a second break in the same case has an answer of its own. */
    @Test
    void aNoToAnotherBreakLeavesTheExceptionAsItWas() {
        var yes = allowed(desks, rule, CASE_1, "It rounds up.");
        var no = rejected(desks, rule, CASE_1, "It uses a float.");

        assertRequests(List.of(yes), inForce(apple, rule, CASE_1).allowed());
        assertAsked(List.of(no), inForce(apple, rule, CASE_1).asked());
    }

    // The same words

    @Test
    void afterANoEveryOtherWordMakesANewRequest() {
        var texts = new RequestTexts("ab", "c", Optional.empty());
        owner.no(ask(apple, rule, CASE_1, "wrong", texts));

        for (var other : List.of(new RequestTexts("a", "bc", Optional.empty()),
                new RequestTexts("ab", "C", Optional.empty()), new RequestTexts("a b", "c", Optional.empty()),
                new RequestTexts("ab", "c", Optional.of("-")), new RequestTexts("ab", "c", Optional.of("ab")),
                new RequestTexts("ab1:c", "-", Optional.empty()))) {
            owner.no(ask(apple, rule, CASE_1, "wrong", other));
        }
        assertEquals(7, owner.exceptions().stream().map(asked -> asked.request().digest()).distinct().count());
    }

    @Test
    void whiteSpaceAroundAWordAndTheFormOfLineEndsDoNotCount() {
        var no = ask(apple, rule, CASE_1, "wrong", new RequestTexts("a\nb", "c\nd", Optional.of("e\nf")));
        owner.no(no);

        assertAlready(no, REJECTED, answerTo(apple, rule, CASE_1, "\twrong\u2007",
                new RequestTexts("\r\na\r\nb ", "\u3000c\r\nd\n", Optional.of(" e\r\nf\r\n"))));
        ask(apple, rule, CASE_1, "wrong", new RequestTexts("a \nb", "c\nd", Optional.of("e\nf")));
    }

    @Test
    void theDigestIsThatOfTheContract() {
        ask(apple, rule, CASE_1, " wrong", new RequestTexts("reason\r\n", "side", Optional.empty()));
        ask(apple, rule, CASE_1, "more", new RequestTexts("reason", "side", Optional.of("no")));

        assertEquals(List.of(Cause.fingerprint("4:more6:reason4:side2:no"),
                        Cause.fingerprint("5:wrong6:reason4:side-")),
                owner.exceptions().stream().map(asked -> asked.request().digest()).toList());
        assertEquals(Cause.fingerprint("36:" + rule.version().value() + "3:a b4:a  b1:x"),
                Exceptions.digest(new DriftReport(rule.version(), new Case(" a \t b", "a  b "), "x\n")));
    }

    /** Copying a name that Kiblet shows gives the same case. */
    @Test
    void workAndPlaceStayAsWritten() {
        var written = new Case("  " + OTHER_WORK, PLACE + " ");
        ask(apple, rule, written, " It rounds up. ");

        var request = apple.exceptions().getFirst().request();
        assertEquals(written, request.about());
        assertEquals(" It rounds up. ", request.wrong());
    }
}
