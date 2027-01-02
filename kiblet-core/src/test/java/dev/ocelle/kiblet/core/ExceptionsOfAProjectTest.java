// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.ExceptionFixture.CASE_1;
import static dev.ocelle.kiblet.core.ExceptionFixture.PLACE;
import static dev.ocelle.kiblet.core.ExceptionFixture.SAME_PLACE;
import static dev.ocelle.kiblet.core.ExceptionFixture.SAME_WORK;
import static dev.ocelle.kiblet.core.ExceptionFixture.TEXTS;
import static dev.ocelle.kiblet.core.ExceptionFixture.WORK;
import static dev.ocelle.kiblet.core.ExceptionFixture.allowed;
import static dev.ocelle.kiblet.core.ExceptionFixture.ask;
import static dev.ocelle.kiblet.core.ExceptionFixture.askInOtherWork;
import static dev.ocelle.kiblet.core.ExceptionFixture.assertAsked;
import static dev.ocelle.kiblet.core.ExceptionFixture.assertRequests;
import static dev.ocelle.kiblet.core.ExceptionFixture.inForce;
import static dev.ocelle.kiblet.core.ExceptionFixture.rejected;
import static dev.ocelle.kiblet.core.ExceptionFixture.states;
import static dev.ocelle.kiblet.core.ExceptionFixture.withdrawn;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.DriftAnswer.InForce;
import dev.ocelle.kiblet.core.DriftAnswer.Stored;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** What a project stores and reads of its drift reports and requests, and what it does not learn of others. */
class ExceptionsOfAProjectTest {

    private static final Work ANY = new Work(List.of(), List.of());

    private final MemoryStore store = new MemoryStore();
    private final DeskFixture desks = new DeskFixture(store);
    private final OwnerDesk owner = desks.owner;
    private final ProjectDesk apple = desks.apple;
    private final Proposal rule = desks.inForce("Round down.", EVERYWHERE);

    // Drift reports

    private Stored report(ProjectDesk desk, Proposal of, Case about, String wrong) {
        return assertInstanceOf(InForce.class, desk.reportDrift(of.version(), about, wrong, _ -> true)).stored();
    }

    private List<StoredDrift> drift() {
        return owner.drift(Optional.empty(), Optional.empty(), 100);
    }

    /** Issue 9, criterion 1. */
    @Test
    void aReportIsStoredAsWrittenWithTheKeyAndTheTime() {
        var written = new Case(" " + WORK, PLACE + "\t");

        assertEquals(Stored.NEW, report(apple, rule, written, " It rounds\r\nup. "));

        assertEquals(List.of(new StoredDrift(1, APPLE, new DriftReport(rule.version(), written, " It rounds\r\nup. "),
                ROBOT, NOW)), drift());
    }

    @Test
    void theSameReportIsStoredOnce() {
        report(apple, rule, CASE_1, "It rounds\nup.");
        var otherKey = new Kiblet(store, () -> NOW, UUID::randomUUID)
                .forProject(APPLE, new Identity("another robot", Identity.Kind.AGENT));

        assertEquals(Stored.ALREADY, report(apple, rule, CASE_1, "It rounds\nup."));
        assertEquals(Stored.ALREADY, report(otherKey, rule, CASE_1, "It rounds\nup."));
        assertEquals(Stored.ALREADY, report(apple, rule, CASE_1, "\t It rounds\r\nup.\u00A0\r\n"));
        assertEquals(Stored.ALREADY,
                report(apple, rule, new Case("\u3000" + WORK + " ", "\t" + PLACE), "It rounds\nup."));
        assertEquals(1, drift().size());

        assertEquals(Stored.NEW, report(apple, rule, new Case("pull  request 42", "commit  message"), "x"));
        assertEquals(Stored.ALREADY, report(apple, rule, new Case("pull\trequest 42", "commit  message"), "x"));
        assertEquals(Stored.NEW, report(apple, rule, new Case("pull request 42", "commit message"), "x"));
    }

    @Test
    void anotherVersionWorkPlaceOrBreakIsAnotherReport() {
        var otherRule = desks.inForce("Use tabs.", IN_APPLE);
        report(apple, rule, CASE_1, "It rounds up.");

        assertEquals(Stored.NEW, report(apple, otherRule, CASE_1, "It rounds up."));
        assertEquals(Stored.NEW, report(apple, rule, SAME_PLACE, "It rounds up."));
        assertEquals(Stored.NEW, report(apple, rule, SAME_WORK, "It rounds up."));
        assertEquals(Stored.NEW, report(apple, rule, CASE_1, "It rounds  up."));
        assertEquals(Stored.NEW, report(desks.banana, rule, CASE_1, "It rounds up."));
        assertEquals(6, drift().size());
    }

    @Test
    void aReportOverTheLimitIsAnsweredAndNotStored() {
        var yes = allowed(desks, rule, CASE_1, "It rounds up.");
        var asked = new ArrayList<Identity>();

        var answer = assertInstanceOf(InForce.class, apple.reportDrift(rule.version(), CASE_1, "x", by -> {
            asked.add(by);
            return false;
        }));

        assertEquals(Stored.NOT_LIMIT, answer.stored());
        assertRequests(List.of(yes), answer.allowed());
        assertEquals(List.of(ROBOT), asked);
        assertEquals(List.of(), drift());
        report(apple, rule, CASE_1, "x");
        assertEquals(Stored.ALREADY, assertInstanceOf(InForce.class, apple.reportDrift(rule.version(), CASE_1, "x",
                _ -> {
                    throw new AssertionError("asked for a repeat");
                })).stored());
    }

    /** FR-010. */
    @Test
    void noReportRequestOrAnswerChangesARule() {
        var history = owner.history();
        var rules = owner.rules();
        var given = apple.rules();

        report(apple, rule, CASE_1, "It rounds up.");
        withdrawn(desks, rule, CASE_1, "It rounds up.");
        rejected(desks, rule, CASE_1, "It uses a float.");

        assertEquals(history, owner.history());
        assertEquals(rules, owner.rules());
        assertEquals(given, apple.rules());
    }

    // A new version

    /** Issue 9, criterion 8. */
    @Test
    void anExceptionEndsWithItsVersion() {
        var id = allowed(desks, rule, CASE_1, "It rounds up.");
        assertEquals(Map.of(rule.version(), 1), apple.rulesFor(ANY).exceptions());
        assertRequests(List.of(id), thatCount(apple, rule));

        var second = desks.inForce(rule, "Round half up.", EVERYWHERE);

        assertEquals(new InForce(List.of(), 0, List.of(), 0, List.of(), 0, 0, Stored.NEW),
                apple.reportDrift(second.version(), CASE_1, "It rounds up.", _ -> true));
        assertEquals(List.of(), inForce(apple, second, SAME_PLACE).elsewhere());
        assertEquals(Map.of(), apple.rulesFor(ANY).exceptions());
        assertEquals(List.of(), thatCount(apple, rule));
        assertEquals(RequestState.ENDED, apple.exception(id).asked().state());
        assertEquals(List.of(RequestState.ENDED), states(apple.exceptions()));
        ask(apple, second, CASE_1, "It rounds up.");
    }

    // Exceptions with the rules

    @Test
    void rulesComeWithTheirExceptionsAndNothingElse() {
        var other = desks.inForce("Use tabs.", IN_APPLE);
        ask(apple, rule, CASE_1, "waits");
        rejected(desks, rule, CASE_1, "no");
        withdrawn(desks, rule, CASE_1, "withdrawn");
        assertEquals(Map.of(), apple.rulesFor(ANY).exceptions());

        var first = allowed(desks, rule, CASE_1, "yes");
        var second = allowed(desks, rule, SAME_WORK, "yes");
        var third = allowed(desks, other, CASE_1, "yes");
        assertEquals(Map.of(rule.version(), 2, other.version(), 1), apple.rulesFor(ANY).exceptions());
        assertRequests(List.of(second, first), thatCount(apple, rule));
        assertRequests(List.of(third), thatCount(apple, other));
    }

    private static List<ExceptionRequest> thatCount(ProjectDesk desk, Optional<VersionId> version, Optional<String> work,
            Optional<String> place) {
        var asked = desk.exceptionsThatCount(version, work, place);
        asked.forEach(one -> assertEquals(RequestState.APPROVED, one.state()));
        return asked.stream().map(Asked::request).toList();
    }

    private static List<ExceptionRequest> thatCount(ProjectDesk desk, Proposal of) {
        return thatCount(desk, Optional.of(of.version()), Optional.empty(), Optional.empty());
    }

    /** Issue 25: however many there are, each is counted and each can be read. */
    @Test
    void moreThanAHundredExceptionsAreCountedAndGivenTheNewestFirst() {
        var all = new ArrayList<ExceptionId>();
        IntStream.range(0, 105).forEach(i -> all.addFirst(allowed(desks, rule, new Case("shop " + i, PLACE), "yes")));

        assertEquals(Map.of(rule.version(), 105), apple.rulesFor(ANY).exceptions());
        assertRequests(all, thatCount(apple, rule));
        assertRequests(all, thatCount(apple, Optional.empty(), Optional.empty(), Optional.of(PLACE)));
        assertRequests(all.subList(104, 105),
                thatCount(apple, Optional.of(rule.version()), Optional.of("shop 0"), Optional.empty()));
    }

    @Test
    void theExceptionsThatCountFitAllThatIsGiven() {
        var other = desks.inForce("Use tabs.", IN_APPLE);
        var exact = allowed(desks, rule, CASE_1, "yes");
        var samePlace = allowed(desks, rule, SAME_PLACE, "yes");
        var sameWork = allowed(desks, rule, SAME_WORK, "yes");
        var ofOther = allowed(desks, other, CASE_1, "yes");
        ask(apple, rule, CASE_1, "waits");
        rejected(desks, rule, CASE_1, "no");
        withdrawn(desks, rule, CASE_1, "withdrawn");
        var version = Optional.of(rule.version());
        var none = Optional.<VersionId>empty();
        var work = Optional.of(" " + WORK + "\t");
        var place = Optional.of("\u00A0" + PLACE);
        var empty = Optional.<String>empty();

        assertRequests(List.of(ofOther, sameWork, samePlace, exact), thatCount(apple, none, empty, empty));
        assertRequests(List.of(sameWork, samePlace, exact), thatCount(apple, version, empty, empty));
        assertRequests(List.of(ofOther, sameWork, exact), thatCount(apple, none, work, empty));
        assertRequests(List.of(ofOther, samePlace, exact), thatCount(apple, none, empty, place));
        assertRequests(List.of(sameWork, exact), thatCount(apple, version, work, empty));
        assertRequests(List.of(samePlace, exact), thatCount(apple, version, empty, place));
        assertRequests(List.of(ofOther, exact), thatCount(apple, none, work, place));
        assertRequests(List.of(exact), thatCount(apple, version, work, place));
        // Another spelling is another work or place, and a version that the project does not get has nothing.
        assertRequests(List.of(), thatCount(apple, none, Optional.of(WORK + "/"), empty));
        assertRequests(List.of(), thatCount(apple, none, empty, Optional.of(PLACE.toLowerCase(Locale.ROOT))));
        assertRequests(List.of(), thatCount(apple, none, Optional.of(""), empty));
        assertRequests(List.of(), thatCount(apple, Optional.of(DeskFixture.NO_VERSION), empty, empty));
        assertRequests(List.of(), thatCount(desks.banana, none, empty, empty));

        desks.inForce(rule, "Round half up.", EVERYWHERE);
        assertRequests(List.of(), thatCount(apple, version, empty, empty));
    }

    /** A call can bring tens of thousands of characters: they are compared as a few are. */
    @Test
    void aVeryLongWorkAndPlaceAreComparedAsShortOnesAre() {
        var spaced = new Case("shop pull request 7", "the place  of two spaces");
        var id = allowed(desks, rule, spaced, "yes");
        var row = " \t\u00A0".repeat(5_000);
        var work = Optional.of(row + String.join(row, "shop", "pull", "request", "7") + row);
        var place = Optional.of(row + spaced.place() + row);
        var none = Optional.<VersionId>empty();

        assertRequests(List.of(id), thatCount(apple, none, work, place));
        // Inside a place, a row of white space stays as it is.
        assertRequests(List.of(), thatCount(apple, none, work,
                Optional.of(spaced.place().replace("  ", row))));
    }

    @Test
    void onlyAProjectThatIsThereCanAskForWhatCounts() {
        var nowhere = new Kiblet(store, () -> NOW, UUID::randomUUID).forProject(DeskFixture.NOWHERE, ROBOT);

        assertEquals(new Reason.UnknownProject(DeskFixture.NOWHERE), assertThrows(Refused.class,
                () -> nowhere.exceptionsThatCount(Optional.empty(), Optional.empty(), Optional.empty())).reason());
    }

    @Test
    void theExceptionsOfARuleThatDoesNotApplyAreLeftOut() {
        var docs = desks.yes(owner.proposeRule(DeskFixture.withKinds(content("docs only", IN_APPLE), "docs")));
        allowed(desks, docs, CASE_1, "yes");

        assertEquals(Set.of(docs.version()), apple.rulesFor(ANY).exceptions().keySet());
        assertEquals(Map.of(), apple.rulesFor(new Work(List.of("build"), List.of())).exceptions());
    }

    // What was asked

    @Test
    void theNewestHundredAreListedAndEachCanBeRead() {
        var texts = new RequestTexts("reason", "side effects", Optional.of("refuted"));
        var oldest = ask(apple, rule, CASE_1, "oldest", texts);
        owner.no(oldest);
        var all = new ArrayList<ExceptionId>();
        IntStream.range(0, 100).forEach(i -> all.addFirst(rejected(desks, rule, new Case("shop " + i, PLACE), "x")));

        assertAsked(all, apple.exceptions());
        var asked = apple.exception(oldest);
        assertEquals(texts, asked.texts());
        assertEquals(RequestState.REJECTED, asked.asked().state());
        assertEquals("oldest", asked.asked().request().wrong());
    }

    // Projects apart

    /** Issue 9, criterion 10, for a rule of all projects. */
    @Test
    void anotherProjectLearnsNothing() {
        var id = allowed(desks, rule, CASE_1, "It rounds up.");
        report(apple, rule, CASE_1, "It rounds up.");
        rejected(desks, rule, CASE_1, "It uses a float.");
        askInOtherWork(apple, rule, 20);

        for (var about : List.of(CASE_1, SAME_PLACE)) {
            assertEquals(new InForce(List.of(), 0, List.of(), 0, List.of(), 0, 0, Stored.NEW),
                    desks.banana.reportDrift(rule.version(), about, "It rounds up.", _ -> true));
        }
        assertEquals(List.of(), desks.banana.exceptions());
        assertEquals(Map.of(), desks.banana.rulesFor(ANY).exceptions());
        assertEquals(List.of(), thatCount(desks.banana, rule));
        assertUnknown(desks.banana, id);
        ask(desks.banana, rule, CASE_1, "It uses a float.");
        ask(desks.banana, rule, CASE_1, "It rounds up.");
    }

    private void assertUnknown(ProjectDesk desk, ExceptionId hidden) {
        for (var id : List.of(hidden, new ExceptionId(new UUID(9, 3)), new ExceptionId(rule.version().value()))) {
            assertEquals(new Reason.UnknownExceptionRequest(id),
                    assertThrows(Refused.class, () -> desk.exception(id)).reason());
        }
    }

    @Test
    void whatWasBeforeTheProjectBecamePublicIsNotThereForGood() {
        desks.released(rule);
        var yes = allowed(desks, rule, CASE_1, "It rounds up.");
        rejected(desks, rule, CASE_1, "It uses a float.");
        report(apple, rule, CASE_1, "It rounds up.");
        askInOtherWork(apple, rule, 20);

        for (var isPublic : List.of(true, false)) {
            desks.setPublic(APPLE, isPublic);
            var answer = inForce(apple, rule, CASE_1);
            assertEquals(new InForce(List.of(), 0, List.of(), 0, List.of(), 0, 0, answer.stored()), answer);
            assertEquals(isPublic ? Stored.NEW : Stored.ALREADY, answer.stored());
            assertEquals(List.of(), inForce(apple, rule, SAME_PLACE).elsewhere());
            assertEquals(List.of(), apple.exceptions());
            assertEquals(Map.of(), apple.rulesFor(ANY).exceptions());
            assertEquals(List.of(), thatCount(apple, rule));
            assertUnknown(apple, yes);
        }
        ask(apple, rule, CASE_1, "It rounds up.");
        rejected(desks, rule, CASE_1, "It uses a float.");
    }

    @Test
    void whatWasAskedInPublicStaysWhenTheProjectIsPrivateAgain() {
        desks.released(rule);
        desks.setPublic(APPLE, true);
        var yes = allowed(desks, rule, CASE_1, "It rounds up.");

        desks.setPublic(APPLE, false);

        assertRequests(List.of(yes), inForce(apple, rule, CASE_1).allowed());
    }

    /** The version counts, but this project is not shown it: like a version that it does not get. */
    @Test
    void aRequestForAVersionThatAPublicProjectDoesNotGetAllowsNothing() {
        desks.released(rule);
        desks.setPublic(APPLE, true);
        var yes = allowed(desks, rule, CASE_1, "It rounds up.");
        desks.inForce(rule, "hidden", EVERYWHERE);

        assertEquals(RequestState.ENDED, apple.exception(yes).asked().state());
        assertEquals(new DriftAnswer.CountedBefore(Optional.empty()),
                apple.reportDrift(rule.version(), CASE_1, "It rounds up.", _ -> true));
    }

    @Test
    void aProjectThatDoesNotExistIsRefused() {
        var nowhere = new Kiblet(store, () -> NOW, UUID::randomUUID).forProject(DeskFixture.NOWHERE, ROBOT);

        for (Runnable call : List.<Runnable>of(
                () -> nowhere.reportDrift(rule.version(), CASE_1, "x", _ -> true), nowhere::exceptions,
                () -> nowhere.askException(rule.version(), CASE_1, "x", TEXTS, _ -> { }),
                () -> nowhere.exception(new ExceptionId(new UUID(9, 3))), () -> nowhere.rulesFor(ANY))) {
            assertEquals(new Reason.UnknownProject(DeskFixture.NOWHERE),
                    assertThrows(Refused.class, call::run).reason());
        }
    }
}
