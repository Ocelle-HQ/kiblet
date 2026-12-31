// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Samples.ALICE;
import static dev.ocelle.kiblet.store.tests.Samples.APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.BORIS;
import static dev.ocelle.kiblet.store.tests.Samples.EVERYWHERE;
import static dev.ocelle.kiblet.store.tests.Samples.ROBOT;
import static dev.ocelle.kiblet.store.tests.Samples.approved;
import static dev.ocelle.kiblet.store.tests.Samples.at;
import static dev.ocelle.kiblet.store.tests.Samples.content;
import static dev.ocelle.kiblet.store.tests.Samples.proposed;
import static dev.ocelle.kiblet.store.tests.Samples.version;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Signed;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.Store;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What every {@link Store} must do with requests for an exception and with drift reports. To test an adapter, extend
 * this class and say how to open a store, as for {@link StoreContract}.
 *
 * <p>It tests the sentences of the port that are marked "shared" for them. As the core does, the tests here name only
 * versions that are stored, give every request an identifier of its own, and answer or withdraw it once.
 */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
public abstract class ExceptionsContract {

    /** Line breaks, quotes and characters outside the first plane; not the form of the core. */
    private static final String AWKWARD = " line\nline\r\n\t'single' \"double\" `back` \\ % _ ; -- \uD83D\uDE00\u200D\0\n";

    private static final RequestTexts TEXTS = new RequestTexts("reason", "side effects", Optional.empty());

    private Supplier<Store> place;
    private Store store;

    /**
     * A new, empty place. Each {@code get()} opens the store at that place, so a second {@code get()} after the
     * first store was closed finds the same data.
     */
    protected abstract Supplier<Store> newPlace();

    @BeforeEach
    void openAStoreWithTwoProjectsAndARule() {
        place = newPlace();
        store = place.get();
        byOwner(changes -> {
            changes.add(at(0), new Act.ProjectMade(Samples.project(APPLE, "Apple", false)));
            changes.add(at(0), new Act.ProjectMade(Samples.project(BANANA, "Banana", false)));
            changes.add(at(0), proposed(1, 11, 1, content("one", EVERYWHERE)));
            changes.add(at(0), approved(11));
            changes.add(at(0), proposed(2, 21, 1, content("two", EVERYWHERE)));
        });
    }

    @AfterEach
    void closeTheStore() {
        store.close();
    }

    @Test
    void whereNothingIsStoredNothingIsGiven() {
        assertRequests("a new store has requests");
        assertExceptions(APPLE, "a project that asked for nothing has requests");
        assertEquals(List.of(), drift(Optional.empty(), Optional.empty(), 10), "a new store has drift reports");
        assertEquals(Optional.empty(), store.ask(owner(), view -> view.texts(id(1))), "texts() of no request");
        assertNoTexts(APPLE, 1);
        assertHasDrift(APPLE, "a", false);
    }

    @Test
    void everythingComesBackAsGivenAlsoAfterOpeningAgain() {
        var longest = AWKWARD + "x".repeat(70_000);
        var about = new DriftReport(version(21), new Case(AWKWARD + "work", AWKWARD + "place"), AWKWARD + "wrong");
        var plain = new DriftReport(version(11), new Case("w", "p"), "x");
        // None is not blank, and blank is not none.
        var refuted = new RequestTexts(longest + "1", longest + "2", Optional.of(longest + "3"));
        var blank = new RequestTexts("", "", Optional.of(""));
        store.change(APPLE, changes -> {
            changes.ask(at(1), ROBOT, id(1), about, refuted, AWKWARD + "digest");
            changes.ask(at(2), ALICE, id(2), plain, blank, "");
            changes.ask(at(3), ROBOT, id(3), plain, TEXTS, "same");
            changes.ask(at(3), ROBOT, id(4), plain, TEXTS, "same");
            changes.drift(at(4), ROBOT, about, AWKWARD + "digest");
            changes.drift(at(5), ALICE, plain, "");
            return null;
        });

        for (var opened = 0; opened < 2; opened++) {
            var expected = List.of(waiting(4, APPLE, plain, ROBOT, at(3), "same"),
                    waiting(3, APPLE, plain, ROBOT, at(3), "same"), waiting(2, APPLE, plain, ALICE, at(2), ""),
                    waiting(1, APPLE, about, ROBOT, at(1), AWKWARD + "digest"));
            assertEquals(expected, store.ask(owner(), OwnerView::exceptions),
                    "exceptions() of the owner differs from what was stored");
            assertEquals(expected, store.ask(APPLE, ProjectView::exceptions),
                    "exceptions() of the project differs from what was stored");
            var texts = List.of(refuted, blank, TEXTS, TEXTS);
            for (var number = 1; number <= texts.size(); number++) {
                var request = id(number);
                assertEquals(Optional.of(texts.get(number - 1)), store.ask(owner(), view -> view.texts(request)),
                        "texts() of the owner differs from what was stored");
                assertEquals(Optional.of(texts.get(number - 1)), store.ask(APPLE, view -> view.texts(request)),
                        "texts() of the project differs from what was stored");
            }
            var reports = drift(Optional.empty(), Optional.empty(), 10);
            assertDrift("drift() differs from what was stored", reports, 5, 4);
            assertEquals(List.of(new StoredDrift(reports.getFirst().number(), APPLE, plain, ALICE, at(5)),
                    new StoredDrift(reports.getLast().number(), APPLE, about, ROBOT, at(4))), reports,
                    "drift() differs from what was stored");
            assertHasDrift(APPLE, AWKWARD + "digest", true);
            assertHasDrift(APPLE, "", true);
            assertHasDrift(APPLE, "digest", false);
            reopen();
        }
    }

    /** Issue 9, criterion 10. */
    @Test
    void aProjectGetsOnlyItsOwnAlsoForARuleOfAllProjects() {
        ask(APPLE, 1, at(1));
        ask(BANANA, 2, at(1));
        ask(APPLE, 3, at(1));
        drift(APPLE, at(1), "a");
        drift(BANANA, at(1), "b");

        assertExceptions(APPLE, "a project gets another one's request", 3, 1);
        assertExceptions(BANANA, "a project gets another one's request", 2);
        assertExceptions(new ProjectId("cherry"), "a project gets another one's request");
        assertRequests("the owner must get those of all projects", 3, 2, 1);
        assertNoTexts(APPLE, 2);
        assertNoTexts(BANANA, 1);
        assertNoTexts(BANANA, 3);
        assertEquals(Optional.of(TEXTS), store.ask(owner(), view -> view.texts(id(2))), "texts() of any request");
        assertHasDrift(APPLE, "a", true);
        assertHasDrift(APPLE, "b", false);
        assertHasDrift(BANANA, "b", true);
        assertHasDrift(BANANA, "a", false);
    }

    /** The clock can go back, and an identifier says nothing about the order. */
    @Test
    void theNewestIsTheOneStoredLastWhateverItsTimeAndId() {
        ask(APPLE, 5, at(9));
        ask(APPLE, 9, at(2));
        ask(APPLE, 1, at(5));
        byOwner(changes -> changes.answer(at(1), id(5), true));
        drift(APPLE, at(9), "a");
        drift(BANANA, at(2), "b");
        drift(APPLE, at(5), "c");
        reopen();

        assertExceptions(APPLE, "the order of storing decides", 1, 9, 5);
        assertRequests("the order of storing decides", 1, 9, 5);
        assertDrift("the order of storing decides", drift(Optional.empty(), Optional.empty(), 10), 5, 2, 9);
    }

    @Test
    void theOwnerReadsDriftInPages() {
        for (var minute = 1; minute <= 6; minute++) {
            drift(minute % 3 == 0 ? BANANA : APPLE, at(minute), "digest " + minute);
        }
        var all = drift(Optional.empty(), Optional.empty(), 10);
        assertDrift("all reports", all, 6, 5, 4, 3, 2, 1);
        for (var place = 1; place < all.size(); place++) {
            assertTrue(all.get(place).number() < all.get(place - 1).number(), "an earlier report has a smaller number");
        }

        assertEquals(all.subList(0, 2), drift(Optional.empty(), Optional.empty(), 2), "at most so many, the newest");
        assertEquals(all.subList(2, 4), drift(Optional.empty(), Optional.of(all.get(1).number()), 2),
                "only those before the number");
        assertEquals(all.subList(4, 6), drift(Optional.empty(), Optional.of(all.get(3).number()), 10),
                "only those before the number");
        assertEquals(List.of(), drift(Optional.empty(), Optional.of(all.getLast().number()), 10), "after the last page");

        var ofApple = Stream.of(1, 2, 4, 5).map(all::get).toList();
        assertDrift("the reports of one project", ofApple, 5, 4, 2, 1);
        assertEquals(ofApple, drift(Optional.of(APPLE), Optional.empty(), 10), "the reports of one project");
        assertEquals(ofApple.subList(0, 2), drift(Optional.of(APPLE), Optional.empty(), 2),
                "at most so many of one project");
        // The number of a report of another project is a mark too.
        assertEquals(ofApple.subList(2, 4), drift(Optional.of(APPLE), Optional.of(all.get(3).number()), 10),
                "only those of one project before the number");

        drift(APPLE, at(7), "digest 7");
        reopen();
        assertEquals(all, drift(Optional.empty(), Optional.empty(), 10).subList(1, 7), "a number has changed");
    }

    @Test
    void anAnswerAndAWithdrawalAreGivenWithWhoAndWhen() {
        for (var number = 1; number <= 4; number++) {
            ask(APPLE, number, at(number));
        }
        ask(BANANA, 5, at(5));
        store.change(owner(), changes -> {
            changes.answer(at(6), id(1), true);
            assertEquals(Optional.of(new Answer(true, ALICE, at(6))), changes.exceptions().getLast().answer(),
                    "a change does not see its own answer");
            return null;
        });
        store.change(new Owner(BORIS), changes -> {
            changes.answer(at(7), id(2), false);
            changes.answer(at(7), id(3), true);
            return null;
        });
        // Taken back by another person, at a time before the yes.
        store.change(owner(), changes -> {
            changes.withdraw(at(3), id(3));
            assertEquals(Optional.of(new Signed(ALICE, at(3))), changes.exceptions().get(2).withdrawn(),
                    "a change does not see its own withdrawal");
            return null;
        });
        reopen();

        var none = Optional.<Signed>empty();
        var ofApple = List.of(request(4, at(4), Optional.empty(), none),
                request(3, at(3), Optional.of(new Answer(true, BORIS, at(7))), Optional.of(new Signed(ALICE, at(3)))),
                request(2, at(2), Optional.of(new Answer(false, BORIS, at(7))), none),
                request(1, at(1), Optional.of(new Answer(true, ALICE, at(6))), none));
        assertEquals(ofApple, store.ask(APPLE, ProjectView::exceptions),
                "an answer or a withdrawal is lost or at the wrong request");
        assertEquals(ofApple, store.ask(owner(), OwnerView::exceptions).subList(1, 5),
                "an answer or a withdrawal is lost or at the wrong request");
        assertEquals(Optional.empty(), store.ask(BANANA, ProjectView::exceptions).getFirst().answer(),
                "an answer is at the request of another project");
        assertEquals(Optional.of(TEXTS), store.ask(APPLE, view -> view.texts(id(3))), "the texts must stay");
    }

    // Last became public

    /** Issue 9, criterion 10: what was there before is there for nobody but the owner. */
    @Test
    void whatWasStoredBeforeTheProjectBecamePublicIsNotThere() {
        ask(APPLE, 1, at(9));
        byOwner(changes -> changes.answer(at(9), id(1), true));
        drift(APPLE, at(9), "a");
        ask(BANANA, 2, at(9));
        isPublic(APPLE, true);

        assertSince(APPLE, List.of(1), List.of());
        assertHasDrift(APPLE, "a", false);

        ask(APPLE, 3, at(1));
        drift(APPLE, at(1), "b");
        reopen();
        assertSince(APPLE, List.of(1), List.of(3));
        assertHasDrift(APPLE, "a", false);
        assertHasDrift(APPLE, "b", true);
        assertSince(BANANA, List.of(), List.of(2));
        assertDrift("the owner still gets both", drift(Optional.of(APPLE), Optional.empty(), 10), 1, 9);
        drift(APPLE, at(2), "a");
        assertHasDrift(APPLE, "a", true);
    }

    @Test
    void privateAgainBringsNothingBack() {
        ask(APPLE, 1, at(1));
        drift(APPLE, at(1), "a");
        isPublic(APPLE, true);
        ask(APPLE, 2, at(1));
        drift(APPLE, at(1), "b");
        isPublic(APPLE, false);
        ask(APPLE, 3, at(1));
        drift(APPLE, at(1), "c");
        isPublic(APPLE, false);
        reopen();

        assertSince(APPLE, List.of(1), List.of(3, 2));
        assertHasDrift(APPLE, "a", false);
        assertHasDrift(APPLE, "b", true);
        assertHasDrift(APPLE, "c", true);
    }

    @Test
    void publicTwiceCountsFromTheSecondTime() {
        ask(APPLE, 1, at(1));
        isPublic(APPLE, true);
        ask(APPLE, 2, at(1));
        drift(APPLE, at(1), "b");
        isPublic(APPLE, false);
        ask(APPLE, 3, at(1));
        drift(APPLE, at(1), "c");
        isPublic(APPLE, true);
        ask(APPLE, 4, at(1));
        drift(APPLE, at(1), "d");
        reopen();

        assertSince(APPLE, List.of(3, 2, 1), List.of(4));
        assertHasDrift(APPLE, "b", false);
        assertHasDrift(APPLE, "c", false);
        assertHasDrift(APPLE, "d", true);
    }

    @Test
    void publicFromTheStartHasNoBefore() {
        var cherry = new ProjectId("cherry");
        byOwner(changes -> changes.add(at(1), new Act.ProjectMade(Samples.project(cherry, "Cherry", true))));
        ask(cherry, 1, at(1));
        drift(cherry, at(1), "a");
        isPublic(cherry, false);
        ask(cherry, 2, at(1));
        reopen();

        assertSince(cherry, List.of(), List.of(2, 1));
        assertHasDrift(cherry, "a", true);
    }

    @Test
    void aChangeThatLeavesTheProjectPublicIsNoNewBeginning() {
        ask(APPLE, 1, at(1));
        isPublic(APPLE, true);
        ask(APPLE, 2, at(1));
        drift(APPLE, at(1), "a");
        byOwner(changes -> changes.add(at(2), new Act.ProjectChanged(Samples.project(APPLE, "Red apple", true))));
        isPublic(BANANA, true);
        reopen();

        assertSince(APPLE, List.of(1), List.of(2));
        assertHasDrift(APPLE, "a", true);
    }

    // A change as a whole

    /** Issue 9: an exception never changes the rule. */
    @Test
    void nothingHereAddsToTheHistoryOrChangesARule() {
        var history = store.ask(owner(), OwnerView::history);
        var rules = store.ask(owner(), OwnerView::rules);
        var seen = store.ask(APPLE, ProjectView::approved);

        ask(APPLE, 1, at(1));
        drift(APPLE, at(2), "a");
        byOwner(changes -> changes.answer(at(3), id(1), true));
        byOwner(changes -> changes.withdraw(at(4), id(1)));

        assertEquals(history, store.ask(owner(), OwnerView::history), "history() has changed");
        assertEquals(rules, store.ask(owner(), OwnerView::rules), "rules() has changed");
        assertEquals(seen, store.ask(APPLE, ProjectView::approved), "approved() of a project has changed");
    }

    @Test
    void aChangeThatThrowsStoresNothing() {
        ask(APPLE, 1, at(1));
        ask(APPLE, 2, at(1));
        byOwner(changes -> changes.answer(at(2), id(2), true));
        var before = store.ask(owner(), OwnerView::exceptions);
        var thrown = new IllegalArgumentException("thrown by the function");

        assertSame(thrown, assertThrows(IllegalArgumentException.class, () -> store.change(APPLE, changes -> {
            changes.ask(at(3), ROBOT, id(3), about(3), TEXTS, "digest 3");
            changes.drift(at(3), ROBOT, about(3), "a");
            throw thrown;
        })));
        assertSame(thrown, assertThrows(IllegalArgumentException.class, () -> byOwner(changes -> {
            changes.answer(at(3), id(1), true);
            changes.withdraw(at(3), id(2));
            throw thrown;
        })));
        reopen();

        assertEquals(before, store.ask(owner(), OwnerView::exceptions), "a change that threw has stored something");
        assertEquals(List.of(), drift(Optional.empty(), Optional.empty(), 10),
                "a change that threw has stored something");
        assertHasDrift(APPLE, "a", false);
        ask(APPLE, 3, at(4));
        assertExceptions(APPLE, "the next change must be stored", 3, 2, 1);
    }

    /** So the core can count and compare in the same change that stores. */
    @Test
    void aChangeSeesWhatItHasAdded() {
        store.change(APPLE, changes -> {
            changes.ask(at(1), ROBOT, id(1), about(1), TEXTS, "digest 1");
            changes.drift(at(1), ROBOT, about(1), "a");
            assertEquals(List.of(waiting(1, APPLE, about(1), ROBOT, at(1), "digest 1")), changes.exceptions(),
                    "a change does not see its own request");
            assertEquals(Optional.of(TEXTS), changes.texts(id(1)), "a change does not see its own texts");
            assertTrue(changes.hasDrift("a"), "a change does not see its own drift report");
            return null;
        });
    }

    /** The first read says which moment it is. What is stored after it is in none of the three. */
    @Test
    void everythingOneQuestionOfTheOwnerReadsIsFromOneMoment() {
        ask(APPLE, 1, at(1));

        var other = store.ask(owner(), view -> {
            var before = view.exceptions();
            var change = askAndReportOnAnotherThread();
            assertEquals(before, view.exceptions(), "one question of the owner read exceptions() from two moments");
            assertEquals(Optional.empty(), view.texts(id(2)),
                    "one question of the owner read texts() from another moment");
            assertEquals(List.of(), view.drift(Optional.empty(), Optional.empty(), 10),
                    "one question of the owner read drift() from another moment");
            return change;
        });
        StoreContract.resultOf(other);
        assertRequests("the change must be stored after the question", 2, 1);
    }

    @Test
    void everythingOneQuestionOfAProjectReadsIsFromOneMoment() {
        ask(APPLE, 1, at(1));

        var other = store.ask(APPLE, view -> {
            var before = view.exceptions();
            var change = askAndReportOnAnotherThread();
            assertEquals(before, view.exceptions(), "one question of a project read exceptions() from two moments");
            assertEquals(Optional.empty(), view.texts(id(2)),
                    "one question of a project read texts() from another moment");
            assertFalse(view.hasDrift("later"), "one question of a project read hasDrift() from another moment");
            return change;
        });
        StoreContract.resultOf(other);
        assertExceptions(APPLE, "the change must be stored after the question", 2, 1);
    }

    /** Request 2 and a drift report of apple. A store may let this wait until the question has ended. */
    private Future<Void> askAndReportOnAnotherThread() {
        var change = StoreContract.<Void>onAnotherThread(() -> {
            ask(APPLE, 2, at(2));
            drift(APPLE, at(3), "later");
            return null;
        });
        StoreContract.waitAShortTimeFor(change);
        return change;
    }

    private void reopen() {
        store.close();
        store = place.get();
    }

    private static Owner owner() {
        return new Owner(ALICE);
    }

    private void byOwner(Consumer<OwnerChanges> change) {
        store.change(owner(), changes -> {
            change.accept(changes);
            return null;
        });
    }

    private void isPublic(ProjectId project, boolean isPublic) {
        byOwner(changes -> changes.add(at(2), new Act.ProjectChanged(Samples.project(project, "name", isPublic))));
    }

    private static ExceptionId id(int number) {
        return new ExceptionId(new UUID(5, number));
    }

    private static DriftReport about(int number) {
        return new DriftReport(version(11), new Case("work " + number, "place " + number), "wrong " + number);
    }

    private void ask(ProjectId project, int number, Instant at) {
        store.change(project, changes -> {
            changes.ask(at, ROBOT, id(number), about(number), TEXTS, "digest " + number);
            return null;
        });
    }

    private void drift(ProjectId project, Instant at, String digest) {
        store.change(project, changes -> {
            changes.drift(at, ROBOT, about(1), digest);
            return null;
        });
    }

    private List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
        return store.ask(owner(), view -> view.drift(project, before, most));
    }

    private static ExceptionRequest waiting(int number, ProjectId project, DriftReport about, Identity by, Instant at,
            String digest) {
        return new ExceptionRequest(id(number), project, about.version(), about.about(), about.wrong(), by, at, digest,
                Optional.empty(), Optional.empty(), false);
    }

    /** One of apple, as {@link #ask} makes it. */
    private static ExceptionRequest request(int number, Instant at, Optional<Answer> answer,
            Optional<Signed> withdrawn) {
        var about = about(number);
        return new ExceptionRequest(id(number), APPLE, about.version(), about.about(), about.wrong(), ROBOT, at,
                "digest " + number, answer, withdrawn, false);
    }

    private static List<ExceptionId> ids(List<ExceptionRequest> requests) {
        return requests.stream().map(ExceptionRequest::id).toList();
    }

    private static List<ExceptionId> ids(Integer... numbers) {
        return Stream.of(numbers).map(ExceptionsContract::id).toList();
    }

    private void assertRequests(String message, Integer... expected) {
        assertEquals(ids(expected), ids(store.ask(owner(), OwnerView::exceptions)), message);
    }

    /** A project gets the same in a question and in a change. */
    private void assertExceptions(ProjectId project, String message, Integer... expected) {
        assertEquals(ids(expected), ids(store.ask(project, ProjectView::exceptions)), message);
        assertEquals(ids(expected), ids(store.change(project, ProjectChanges::exceptions)), message + " in a change");
    }

    private void assertNoTexts(ProjectId project, int request) {
        assertEquals(Optional.empty(), store.ask(project, view -> view.texts(id(request))),
                "texts() of a request that the project does not get");
    }

    private void assertHasDrift(ProjectId project, String digest, boolean expected) {
        var message = "hasDrift(" + digest + ") of project " + project.value();
        assertEquals(expected, store.ask(project, view -> view.hasDrift(digest)), message);
        assertEquals(expected, store.change(project, changes -> changes.hasDrift(digest)), message + " in a change");
    }

    /** By the minutes of their times. */
    private static void assertDrift(String message, List<StoredDrift> reports, Integer... minutes) {
        assertEquals(Stream.of(minutes).map(Samples::at).toList(), reports.stream().map(StoredDrift::at).toList(),
                message);
    }

    /** What the project gets and what it does not get, both newest first; the owner gets all and is told which is which. */
    private void assertSince(ProjectId project, List<Integer> before, List<Integer> since) {
        assertExceptions(project, "since the project last became public", since.toArray(Integer[]::new));
        for (var request : store.ask(project, ProjectView::exceptions)) {
            assertFalse(request.fromBefore(), "a project gets no request from before");
            assertEquals(Optional.of(TEXTS), store.ask(project, view -> view.texts(request.id())), "texts() since then");
        }
        before.forEach(number -> assertNoTexts(project, number));
        var all = store.ask(owner(), OwnerView::exceptions).stream()
                .filter(request -> request.project().equals(project)).toList();
        assertEquals(ids(since.toArray(Integer[]::new)),
                ids(all.stream().filter(request -> !request.fromBefore()).toList()), "fromBefore() is not right");
        assertEquals(ids(before.toArray(Integer[]::new)),
                ids(all.stream().filter(ExceptionRequest::fromBefore).toList()), "fromBefore() is not right");
        assertEquals(before.size() + since.size(), all.size(), "the owner must get both");
    }
}
