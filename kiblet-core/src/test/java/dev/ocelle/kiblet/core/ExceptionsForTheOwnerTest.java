// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static dev.ocelle.kiblet.core.ExceptionFixture.CASE_1;
import static dev.ocelle.kiblet.core.ExceptionFixture.PLACE;
import static dev.ocelle.kiblet.core.ExceptionFixture.SAME_PLACE;
import static dev.ocelle.kiblet.core.ExceptionFixture.SAME_WORK;
import static dev.ocelle.kiblet.core.ExceptionFixture.WORK;
import static dev.ocelle.kiblet.core.ExceptionFixture.allowed;
import static dev.ocelle.kiblet.core.ExceptionFixture.ask;
import static dev.ocelle.kiblet.core.ExceptionFixture.assertAsked;
import static dev.ocelle.kiblet.core.ExceptionFixture.assertRequests;
import static dev.ocelle.kiblet.core.ExceptionFixture.inForce;
import static dev.ocelle.kiblet.core.ExceptionFixture.rejected;
import static dev.ocelle.kiblet.core.ExceptionFixture.states;
import static dev.ocelle.kiblet.core.ExceptionFixture.withdrawn;
import static dev.ocelle.kiblet.core.RequestState.APPROVED;
import static dev.ocelle.kiblet.core.RequestState.ENDED;
import static dev.ocelle.kiblet.core.RequestState.REJECTED;
import static dev.ocelle.kiblet.core.RequestState.WAITING;
import static dev.ocelle.kiblet.core.RequestState.WITHDRAWN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** What the owner sees of requests and drift reports, and the only way to an answer. */
class ExceptionsForTheOwnerTest {

    private static final Answer YES = new Answer(true, ALICE, NOW);
    private static final Answer NO = new Answer(false, ALICE, NOW);
    private static final ExceptionId NOBODYS = new ExceptionId(new UUID(9, 3));

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;
    private final ProjectDesk apple = desks.apple;
    private final Proposal rule = desks.inForce("Round down.", EVERYWHERE);

    private ExceptionRequest request(ExceptionId id) {
        return owner.exception(id).asked().request();
    }

    private RequestState state(ExceptionId id) {
        return owner.exception(id).asked().state();
    }

    /** The call is refused for this reason, and every request stays as it was. */
    private void assertRefused(Reason expected, Runnable call) {
        var before = owner.exceptions();
        assertEquals(expected, assertThrows(Refused.class, call::run).reason());
        assertEquals(before, owner.exceptions());
    }

    // Look

    @Test
    void theListHasEveryRequestOfAllProjectsAsItStands() {
        var no = rejected(desks, rule, CASE_1, "no");
        var yes = allowed(desks, rule, CASE_1, "yes");
        var withdrawn = withdrawn(desks, rule, CASE_1, "withdrawn");
        var waits = ask(desks.banana, rule, CASE_1, "waits");

        assertAsked(List.of(waits, withdrawn, yes, no), owner.exceptions());
        assertEquals(List.of(WAITING, WITHDRAWN, APPROVED, REJECTED), states(owner.exceptions()));
    }

    /** Issue 9, criterion 6: everything that a person needs before the answer. */
    @Test
    void oneRequestHasItsTextsAndTheCompleteVersion() {
        var second = desks.inForce(rule, "Round half up.", EVERYWHERE);
        var texts = new RequestTexts("reason", "side effects", Optional.of("refuted"));
        var id = ask(apple, second, CASE_1, "It rounds up.", texts);

        var shown = owner.exception(id);

        assertEquals(new Asked.ForOwner(new Asked(new ExceptionRequest(id, APPLE, second.version(), CASE_1,
                "It rounds up.", ROBOT, NOW, shown.asked().request().digest(), Optional.empty(), Optional.empty(),
                false), WAITING), texts, rule.rule(), desks.version(second), List.of(), 0), shown);
        assertRefused(new Reason.UnknownExceptionRequest(NOBODYS), () -> owner.exception(NOBODYS));
    }

    @Test
    void aRequestIsShownWithTheVersionThatItIsAboutAlsoWhenThereIsANewerOne() {
        var id = ask(apple, rule, CASE_1, "It rounds up.");
        desks.inForce(rule, "Round half up.", EVERYWHERE);

        assertEquals(desks.version(rule), owner.exception(id).version());
    }

    @Test
    void theOthersAreThoseForTheSameRuleAndCaseFirstTheApproved() {
        var early = allowed(desks, rule, CASE_1, "ended");
        var second = desks.inForce(rule, "Round half up.", EVERYWHERE);
        var no = rejected(desks, second, CASE_1, "no");
        var yes1 = allowed(desks, second, new Case(" " + WORK, PLACE), "yes 1");
        var id = ask(apple, second, CASE_1, "this one");
        var yes2 = allowed(desks, second, CASE_1, "yes 2");
        var waits = ask(apple, second, CASE_1, "waits");
        // None of these is for this case.
        ask(apple, second, SAME_PLACE, "x");
        ask(apple, second, SAME_WORK, "x");
        ask(desks.banana, second, CASE_1, "x");
        ask(apple, desks.inForce("Use tabs.", EVERYWHERE), CASE_1, "x");

        var five = owner.exception(id);
        assertAsked(List.of(yes2, yes1, waits, no, early), five.others());
        assertEquals(List.of(APPROVED, APPROVED, WAITING, REJECTED, ENDED), states(five.others()));
        assertEquals(0, five.more());

        rejected(desks, second, CASE_1, "one more");
        assertEquals(5, owner.exception(id).others().size());
        assertEquals(1, owner.exception(id).more());
    }

    @Test
    void theOthersCanBeFromBeforeTheProjectBecamePublic() {
        var before = allowed(desks, rule, CASE_1, "before");
        desks.released(rule);
        desks.setPublic(APPLE, true);
        var id = ask(apple, rule, CASE_1, "after");

        assertAsked(List.of(before), owner.exception(id).others());
        assertEquals(List.of(ENDED), states(owner.exception(id).others()));
    }

    // Answer

    /** Issue 9, criterion 9. */
    @Test
    void aYesANoAndAWithdrawalAreStoredWithWhoAndWhen() {
        var id = ask(apple, rule, CASE_1, "It rounds up.");
        owner.yes(id);
        assertEquals(Optional.of(YES), request(id).answer());
        assertEquals(APPROVED, state(id));
        owner.withdraw(id);
        assertEquals(Optional.of(YES), request(id).answer());
        assertEquals(Optional.of(new Signed(ALICE, NOW)), request(id).withdrawn());
        assertEquals(WITHDRAWN, state(id));

        var other = rejected(desks, rule, CASE_1, "It uses a float.");
        assertEquals(Optional.of(NO), request(other).answer());
        assertEquals(REJECTED, state(other));
    }

    @Test
    void anAnswerIsOnlyForItsRequest() {
        var one = ask(apple, rule, CASE_1, "one");
        var two = ask(apple, rule, CASE_1, "two");

        owner.yes(one);

        assertEquals(List.of(WAITING, APPROVED), states(owner.exceptions()));
        assertRequests(List.of(one), inForce(apple, rule, CASE_1).allowed());
        assertAsked(List.of(two), inForce(apple, rule, CASE_1).asked());
    }

    @Test
    void anAnswerIsGivenOnce() {
        var yes = allowed(desks, rule, CASE_1, "yes");
        var no = rejected(desks, rule, CASE_1, "no");
        var withdrawn = withdrawn(desks, rule, CASE_1, "withdrawn");

        for (var answer : List.<Consumer<ExceptionId>>of(owner::yes, owner::no)) {
            assertRefused(new Reason.UnknownExceptionRequest(NOBODYS), () -> answer.accept(NOBODYS));
            assertRefused(new Reason.ExceptionAnswered(YES, false), () -> answer.accept(yes));
            assertRefused(new Reason.ExceptionAnswered(NO, false), () -> answer.accept(no));
            assertRefused(new Reason.ExceptionAnswered(YES, true), () -> answer.accept(withdrawn));
        }
    }

    @Test
    void onlyAYesCanBeWithdrawnAndOnlyOnce() {
        var waits = ask(apple, rule, CASE_1, "waits");
        var no = rejected(desks, rule, CASE_1, "no");
        var withdrawn = withdrawn(desks, rule, CASE_1, "withdrawn");

        assertRefused(new Reason.UnknownExceptionRequest(NOBODYS), () -> owner.withdraw(NOBODYS));
        assertRefused(new Reason.ExceptionNotApproved(waits), () -> owner.withdraw(waits));
        assertRefused(new Reason.ExceptionNotApproved(no), () -> owner.withdraw(no));
        assertRefused(new Reason.ExceptionAnswered(YES, true), () -> owner.withdraw(withdrawn));
    }

    /** What was answered is said before what has ended. */
    @Test
    void whatHasEndedGetsNoAnswerAnyMore() {
        for (var end : List.<Consumer<Proposal>>of(old -> desks.inForce(old, "newer", EVERYWHERE),
                old -> owner.withdraw(old.version()), old -> desks.inForce("other", EVERYWHERE, whole(old)))) {
            var old = desks.inForce("old", EVERYWHERE);
            var waits = ask(apple, old, CASE_1, "waits");
            var yes = allowed(desks, old, CASE_1, "yes");
            var no = rejected(desks, old, CASE_1, "no");
            var withdrawn = withdrawn(desks, old, CASE_1, "withdrawn");

            end.accept(old);

            for (var id : List.of(waits, yes, no, withdrawn)) {
                assertEquals(ENDED, state(id));
            }
            assertRefused(new Reason.ExceptionEnded(waits), () -> owner.yes(waits));
            assertRefused(new Reason.ExceptionEnded(waits), () -> owner.no(waits));
            assertRefused(new Reason.ExceptionAnswered(YES, false), () -> owner.yes(yes));
            assertRefused(new Reason.ExceptionAnswered(NO, false), () -> owner.no(no));
            assertRefused(new Reason.ExceptionEnded(yes), () -> owner.withdraw(yes));
            assertRefused(new Reason.ExceptionNotApproved(waits), () -> owner.withdraw(waits));
            assertRefused(new Reason.ExceptionNotApproved(no), () -> owner.withdraw(no));
            assertRefused(new Reason.ExceptionAnswered(YES, true), () -> owner.withdraw(withdrawn));
        }
    }

    /** So an agent cannot stop a yes with a proposal. */
    @Test
    void aVersionThatOnlyWaitsStopsNoYes() {
        var own = desks.yes(apple.proposeRule(content("own", new Reach.OneProject(APPLE))));
        var id = ask(apple, own, CASE_1, "It rounds up.");
        apple.proposeVersion(own.rule(), content("newer", new Reach.OneProject(APPLE)));
        owner.proposeRule(content("other", EVERYWHERE, whole(own)));

        owner.yes(id);

        assertEquals(APPROVED, state(id));
    }

    @Test
    void aRequestFromBeforeItsProjectBecamePublicHasEndedForGood() {
        desks.released(rule);
        var waits = ask(apple, rule, CASE_1, "waits");
        var yes = allowed(desks, rule, CASE_1, "yes");
        var ofBanana = ask(desks.banana, rule, CASE_1, "waits");

        for (var isPublic : List.of(true, false)) {
            desks.setPublic(APPLE, isPublic);
            assertEquals(List.of(WAITING, ENDED, ENDED), states(owner.exceptions()));
            assertRefused(new Reason.ExceptionEnded(waits), () -> owner.yes(waits));
            assertRefused(new Reason.ExceptionEnded(waits), () -> owner.no(waits));
            assertRefused(new Reason.ExceptionEnded(yes), () -> owner.withdraw(yes));
        }
        owner.yes(ofBanana);
    }

    /** For the owner the public permission plays no part: the version is in force. */
    @Test
    void theOwnerCanAnswerAlsoWhereAPublicProjectWasGivenTheVersion() {
        desks.released(rule);
        desks.setPublic(APPLE, true);
        var id = ask(apple, rule, CASE_1, "It rounds up.");

        owner.yes(id);

        assertEquals(APPROVED, state(id));
        assertRequests(List.of(id), inForce(apple, rule, CASE_1).allowed());
    }

    @Test
    void onlyAPersonCanBeTheOwnerWhoAnswers() {
        var kiblet = new Kiblet(new MemoryStore(), () -> NOW, UUID::randomUUID);

        assertEquals(new Reason.NotAPerson(),
                assertThrows(Refused.class, () -> kiblet.forOwner(ROBOT)).reason());
    }

    // Drift reports

    @Test
    void driftIsReadInPagesForAllProjectsOrOne() {
        for (var i = 1; i <= 3; i++) {
            apple.reportDrift(rule.version(), CASE_1, "apple " + i, _ -> true);
            desks.banana.reportDrift(rule.version(), CASE_1, "banana " + i, _ -> true);
        }

        var all = owner.drift(Optional.empty(), Optional.empty(), 100);
        assertEquals(List.of("banana 3", "apple 3", "banana 2", "apple 2", "banana 1", "apple 1"), wrongs(all));
        assertEquals(all.subList(0, 2), owner.drift(Optional.empty(), Optional.empty(), 2));
        assertEquals(all.subList(2, 4), owner.drift(Optional.empty(), Optional.of(all.get(1).number()), 2));
        assertEquals(List.of("banana 2", "banana 1"),
                wrongs(owner.drift(Optional.of(BANANA), Optional.of(all.getFirst().number()), 100)));
    }

    private static List<String> wrongs(List<StoredDrift> drift) {
        return drift.stream().map(stored -> stored.report().wrong()).toList();
    }
}
