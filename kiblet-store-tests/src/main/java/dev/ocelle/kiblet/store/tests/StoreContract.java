// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Samples.ALICE;
import static dev.ocelle.kiblet.store.tests.Samples.APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.BORIS;
import static dev.ocelle.kiblet.store.tests.Samples.EVERYWHERE;
import static dev.ocelle.kiblet.store.tests.Samples.IN_APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.IN_BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.ROBOT;
import static dev.ocelle.kiblet.store.tests.Samples.approved;
import static dev.ocelle.kiblet.store.tests.Samples.at;
import static dev.ocelle.kiblet.store.tests.Samples.byOwner;
import static dev.ocelle.kiblet.store.tests.Samples.byProject;
import static dev.ocelle.kiblet.store.tests.Samples.content;
import static dev.ocelle.kiblet.store.tests.Samples.kinds;
import static dev.ocelle.kiblet.store.tests.Samples.no;
import static dev.ocelle.kiblet.store.tests.Samples.project;
import static dev.ocelle.kiblet.store.tests.Samples.proposed;
import static dev.ocelle.kiblet.store.tests.Samples.rule;
import static dev.ocelle.kiblet.store.tests.Samples.version;
import static dev.ocelle.kiblet.store.tests.Samples.yes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.PublicPermission;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What every {@link Store} must do. To test an adapter, extend this class and say how to open a store.
 *
 * <p>It tests the sentences of the port that are marked "shared" in {@link Store}, {@link OwnerView} and
 * {@link ProjectView}, except those about sources, which {@link SourceRecordsContract} tests. An adapter's own tests
 * prove the others: what survives a killed process or a power cut,
 * and what happens when storage fails.
 *
 * <p>In every history written here, as in every history that the core makes, an entry names only projects, rules
 * and versions added before it, the versions of a rule are numbered 1, 2, 3, and a version gets at most one
 * answer and one public permission. A store may refuse a history that does not keep this. Text is the
 * exception: text that the core refuses today must come back as given, except an unpaired surrogate.
 */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
public abstract class StoreContract {

    /**
     * How long a call waits for a call on another thread that a correct store may hold back. A correct store
     * always passes, however slow the machine is.
     */
    static final long SHORT_MILLIS = 200;

    static final long LONG_SECONDS = 10;

    private Supplier<Store> place;
    private Store store;

    /**
     * A new, empty place. Each {@code get()} opens the store at that place, so a second {@code get()} after the
     * first store was closed finds the same data.
     */
    protected abstract Supplier<Store> newPlace();

    @BeforeEach
    void openAnEmptyStore() {
        place = newPlace();
        store = place.get();
    }

    @AfterEach
    void closeTheStore() {
        store.close();
    }

    @Test
    void everyKindOfActComesBackWithEveryFieldAfterOpeningAgain() {
        // Text at its limit: 10,000 characters, with tab, line feed, a joiner and a character outside the
        // basic plane.
        var start = " \ttext\n\u200D\uD83D\uDE00";
        var longest = start + "x".repeat(10_000 - start.codePointCount(0, start.length()));
        var full = new Content(longest, "why:\tline one\r\nline two ", Priority.P2, EVERYWHERE,
                kinds("java", "docs"), Set.of("src/a b.java", "docs/**/*.md"),
                List.of(new Link.ComesFrom("a meeting\n\u200D\uD83D\uDE00")));

        var made = byOwner(1, new Act.ProjectMade(project(APPLE, "Apple \uD83C\uDF4F", true, "java", "docs")));
        var other = byOwner(2, new Act.ProjectMade(project(BANANA, "Banana", false)));
        var changed = new Entry(at(3), BORIS, Optional.empty(),
                new Act.ProjectChanged(project(APPLE, "Green apple", false, "java")));
        var first = byOwner(4, proposed(1, 11, 1, full));
        var firstYes = byOwner(5, approved(11));
        var second = byOwner(6, proposed(2, 21, 1, content("two", IN_APPLE, new Link.Contradicts(rule(1)))));
        var secondNo = byOwner(7, new Act.Rejected(version(21)));
        var third = byProject(BANANA, 8, proposed(3, 31, 1,
                content("three", IN_BANANA, new Link.Replaces(version(11), Optional.of("the second half")))));
        var thirdYes = byOwner(9, approved(31));
        // Versions of rules 1 and 3 that wait while another rule replaces both.
        var waitingOfOne = byOwner(10, proposed(1, 12, 2, content("one again", EVERYWHERE)));
        var waitingOfThree = byProject(BANANA, 11, proposed(3, 32, 2, content("three again", IN_BANANA)));
        Link[] links = {new Link.Replaces(version(11), Optional.empty()),
                new Link.Replaces(version(31), Optional.empty()), new Link.ComesFrom("a note")};
        var overtaken = byOwner(12, proposed(2, 22, 2, content("two again", EVERYWHERE, links)));
        var fourth = byOwner(13, new Act.Proposed(rule(2), version(23), 3,
                content("two once more", EVERYWHERE, links), Optional.of(version(22))));
        var fourthYes = byOwner(14, new Act.Approved(version(23),
                Set.of(version(11), version(31)), Set.of(version(12), version(32))));
        // Another person than the one who proposed and approved.
        var allowed = new Entry(at(15), BORIS, Optional.empty(), new Act.AllowedInPublic(version(23)));
        var late = byOwner(16, proposed(2, 24, 4, content("two, later", EVERYWHERE)));
        // The clock goes back here. The order added counts, not the time.
        var withdrawn = byOwner(0, new Act.Withdrawn(version(23), Optional.of(version(24))));
        var stays = byOwner(17, proposed(4, 41, 1, content("four", EVERYWHERE)));
        var staysYes = byOwner(18, approved(41));
        var waits = byProject(APPLE, 19, proposed(5, 51, 1, content("five", IN_APPLE)));
        var history = List.of(made, other, changed, first, firstYes, second, secondNo, third, thirdYes,
                waitingOfOne, waitingOfThree, overtaken, fourth, fourthYes, allowed, late, withdrawn, stays, staysYes,
                waits);

        history.forEach(this::write);
        reopen();

        assertHistory(history);
        assertProjects(project(APPLE, "Green apple", false, "java"), project(BANANA, "Banana", false));
        assertRules(
                new Rule(rule(1), List.of(
                        seenByOwner(first, State.REPLACED, yes(firstYes), Optional.empty()),
                        seenByOwner(waitingOfOne, State.OUTDATED, Optional.empty(), Optional.empty()))),
                new Rule(rule(2), List.of(
                        seenByOwner(second, State.REJECTED, no(secondNo), Optional.empty()),
                        seenByOwner(overtaken, State.OUTDATED, Optional.empty(), Optional.empty()),
                        seenByOwner(fourth, State.WITHDRAWN, yes(fourthYes),
                                Optional.of(new PublicPermission(BORIS, at(15)))),
                        seenByOwner(late, State.OUTDATED, Optional.empty(), Optional.empty()))),
                new Rule(rule(3), List.of(
                        seenByOwner(third, State.REPLACED, yes(thirdYes), Optional.empty()),
                        seenByOwner(waitingOfThree, State.OUTDATED, Optional.empty(), Optional.empty()))),
                new Rule(rule(4), List.of(seenByOwner(stays, State.IN_FORCE, yes(staysYes), Optional.empty()))),
                new Rule(rule(5), List.of(seenByOwner(waits, State.WAITING, Optional.empty(), Optional.empty()))));
    }

    @Test
    void textThatTheCoreRefusesTodayComesBackAsGiven() {
        var text = "  zero\u200Bwidth, a lone\rreturn " + "x".repeat(10_001);
        var proposed = byOwner(1, proposed(1, 11, 1,
                new Content(text, "   ", Priority.P2, EVERYWHERE, Set.of(), Set.of("/a//../b "), List.of())));

        write(proposed);
        reopen();

        assertHistory(List.of(proposed));
        assertRules(new Rule(rule(1),
                List.of(seenByOwner(proposed, State.WAITING, Optional.empty(), Optional.empty()))));
    }

    @Test
    void aStoredChangeIsSeenByEveryLaterCallAlsoAfterOpeningAgain() {
        var made = byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false)));
        var proposed = byProject(APPLE, 2, proposed(1, 11, 1, content("one", IN_APPLE)));

        var fromTheOwner = store.change(new Owner(ALICE), changes -> {
            changes.add(made.at(), made.act());
            return "made";
        });
        var fromTheProject = store.change(APPLE, changes -> {
            changes.propose(proposed.at(), proposed.by(), (Act.Proposed) proposed.act());
            return "proposed";
        });

        assertEquals("made", fromTheOwner, "change must return what its function returned");
        assertEquals("proposed", fromTheProject, "change must return what its function returned");
        for (var opened = 0; opened < 2; opened++) {
            assertHistory(List.of(made, proposed));
            assertEquals(Optional.of(project(APPLE, "Apple", false)), store.ask(APPLE, ProjectView::project),
                    "a project does not see itself after its change was stored");
            assertEquals(1, store.ask(APPLE, view -> view.rules()).size(),
                    "a project does not see the rule that was stored");
            reopen();
        }
    }

    @Test
    void anOwnerChangeThatThrowsAfterSeveralActsStoresNothing() {
        var thrown = new Error("thrown by the function");
        var before = byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false)));
        write(before);

        var caught = assertThrows(Error.class, () -> store.change(new Owner(ALICE), changes -> {
            changes.add(at(2), new Act.ProjectChanged(project(APPLE, "Changed", true)));
            changes.add(at(3), proposed(1, 11, 1, content("one", EVERYWHERE)));
            changes.add(at(4), approved(11));
            throw thrown;
        }));

        assertSame(thrown, caught, "what the function threw must reach the caller unchanged");
        assertHistory(List.of(before));
        assertProjects(project(APPLE, "Apple", false));
        assertRules();
        // The next change, on the same open store.
        var after = byOwner(5, new Act.ProjectMade(project(BANANA, "Banana", false)));
        write(after);
        reopen();
        assertHistory(List.of(before, after));
        assertProjects(project(APPLE, "Apple", false), project(BANANA, "Banana", false));
        assertRules();
    }

    @Test
    void aProjectChangeThatThrowsStoresNothing() {
        var thrown = new IllegalArgumentException("thrown by the function");
        var before = byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false)));
        write(before);

        var caught = assertThrows(IllegalArgumentException.class, () -> store.change(APPLE, changes -> {
            changes.propose(at(2), ROBOT, proposed(1, 11, 1, content("one", IN_APPLE)));
            changes.propose(at(3), ROBOT, proposed(2, 21, 1, content("two", IN_APPLE)));
            throw thrown;
        }));

        assertSame(thrown, caught, "what the function threw must reach the caller unchanged");
        assertHistory(List.of(before));
        assertRules();
        var after = byProject(APPLE, 4, proposed(1, 11, 1, content("one", IN_APPLE)));
        write(after);
        assertHistory(List.of(before, after));
    }

    @Test
    void aChangeReadsWhatItHasAddedAndEachActBecomesOneEntry() {
        var made = byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false)));
        var first = byOwner(2, proposed(1, 11, 1, content("one", IN_APPLE)));
        var second = byProject(APPLE, 3, proposed(2, 21, 1, content("two", IN_APPLE)));
        var third = byProject(APPLE, 4, proposed(3, 31, 1, content("three", IN_APPLE)));
        var runs = new AtomicInteger();

        store.change(new Owner(ALICE), changes -> {
            runs.incrementAndGet();
            changes.add(made.at(), made.act());
            assertEquals(List.of(made), changes.history(), "a change does not see the act it added");
            assertEquals(1, changes.projects().size(), "a change does not see the project it made");
            changes.add(first.at(), first.act());
            assertEquals(1, changes.rules().size(), "a change does not see the rule it added");
            return null;
        });
        store.change(APPLE, changes -> {
            runs.incrementAndGet();
            assertEquals(1, changes.rules().size(), "a change does not see the state it builds on");
            changes.propose(second.at(), second.by(), (Act.Proposed) second.act());
            assertEquals(2, changes.rules().size(), "a change does not see the rule it proposed");
            changes.propose(third.at(), third.by(), (Act.Proposed) third.act());
            return null;
        });

        assertEquals(2, runs.get(), "the function of each change must run exactly once");
        assertHistory(List.of(made, first, second, third));
    }

    @Test
    void aChangeOfTheOwnerSeesStatesAndAnswersAlsoOfItsOwnApproval() {
        var first = byOwner(1, proposed(1, 11, 1, content("one", EVERYWHERE)));
        var firstYes = byOwner(2, approved(11));
        var next = byOwner(3, proposed(1, 12, 2, content("one again", EVERYWHERE)));
        var nextYes = byOwner(4, new Act.Approved(version(12), Set.of(version(11)), Set.of()));
        write(first);
        write(firstYes);
        write(next);

        store.change(new Owner(ALICE), changes -> {
            assertRules(changes.rules(), new Rule(rule(1), List.of(
                    seenByOwner(first, State.IN_FORCE, yes(firstYes), Optional.empty()),
                    seenByOwner(next, State.WAITING, Optional.empty(), Optional.empty()))));
            changes.add(nextYes.at(), nextYes.act());
            assertRules(changes.rules(), new Rule(rule(1), List.of(
                    seenByOwner(first, State.REPLACED, yes(firstYes), Optional.empty()),
                    seenByOwner(next, State.IN_FORCE, yes(nextYes), Optional.empty()))));
            return null;
        });
    }

    @Test
    void twoChangesOfTheOwnerRunOneAfterTheOther() {
        var first = byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false)));
        var second = byOwner(2, new Act.ProjectMade(project(BANANA, "Banana", false)));

        oneAfterTheOther(first, second);
    }

    @Test
    void aChangeOfAProjectAndOneOfTheOwnerRunOneAfterTheOther() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        var first = byProject(APPLE, 2, proposed(1, 11, 1, content("one", IN_APPLE)));
        var second = byOwner(3, approved(11));

        oneAfterTheOther(first, second);
    }

    @Test
    void everythingOneQuestionOfTheOwnerReadsIsFromOneMoment() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        write(byOwner(2, proposed(1, 11, 1, content("one", IN_APPLE))));
        var before = store.ask(new Owner(ALICE), view -> List.of(view.projects(), view.rules(), view.history()));

        var other = store.ask(new Owner(ALICE), view -> {
            assertEquals(before.get(0), view.projects(), "projects() changed without a change");
            var change = onAnotherThread(() -> store.change(new Owner(BORIS), changes -> {
                changes.add(at(3), new Act.ProjectChanged(project(APPLE, "Changed", true)));
                changes.add(at(4), approved(11));
                return null;
            }));
            waitAShortTimeFor(change);
            assertEquals(before, List.of(view.projects(), view.rules(), view.history()),
                    "one question of the owner read from two moments");
            return change;
        });
        resultOf(other);
    }

    @Test
    void everythingOneQuestionOfAProjectReadsIsFromOneMoment() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        write(byOwner(2, proposed(1, 11, 1, content("one", IN_APPLE))));
        var before = List.of(store.ask(APPLE, ProjectView::project), store.ask(APPLE, ProjectView::rules));

        var other = store.ask(APPLE, view -> {
            assertEquals(before.get(0), view.project(), "project() changed without a change");
            var change = onAnotherThread(() -> store.change(new Owner(ALICE), changes -> {
                changes.add(at(3), new Act.ProjectChanged(project(APPLE, "Changed", true)));
                changes.add(at(4), approved(11));
                return null;
            }));
            waitAShortTimeFor(change);
            assertEquals(before, List.of(view.project(), view.rules()),
                    "one question of a project read from two moments");
            return change;
        });
        resultOf(other);
    }

    @Test
    void aProjectSeesItselfAsItsNewestEntrySaysAndNothingIfThereIsNone() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false, "java"))));
        write(byOwner(2, new Act.ProjectMade(project(BANANA, "Banana", false))));
        write(byOwner(3, new Act.ProjectChanged(project(APPLE, "Green apple", true, "docs"))));

        assertEquals(Optional.of(project(APPLE, "Green apple", true, "docs")),
                store.ask(APPLE, ProjectView::project), "a project must see its newest entry");
        assertEquals(Optional.of(project(BANANA, "Banana", false)), store.ask(BANANA, ProjectView::project),
                "a project must see itself and no other");
        assertEquals(Optional.empty(), store.ask(new ProjectId("cherry"), ProjectView::project),
                "there is no such project");
    }

    @Test
    void aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", true))));
        write(byOwner(2, new Act.ProjectMade(project(BANANA, "Banana", false))));
        // Rule 1: proposed by apple for apple.
        var own = content("own", IN_APPLE);
        write(byProject(APPLE, 3, proposed(1, 11, 1, own)));
        // Rule 2: for all, in two versions; only the first may be shown in public.
        var all = content("all", EVERYWHERE);
        var allAgain = content("all again", EVERYWHERE);
        write(byOwner(4, proposed(2, 21, 1, all)));
        write(byOwner(5, approved(21)));
        write(byOwner(6, new Act.AllowedInPublic(version(21))));
        write(byOwner(7, proposed(2, 22, 2, allAgain)));
        write(byOwner(8, new Act.Approved(version(22), Set.of(version(21)), Set.of())));
        // Rule 3: for banana only.
        var theirs = content("banana only", IN_BANANA);
        write(byOwner(9, proposed(3, 31, 1, theirs)));
        write(byOwner(10, approved(31)));
        // Rule 4: proposed by banana for banana, then moved to apple.
        var there = content("moved, before", IN_BANANA);
        var here = content("moved, after", IN_APPLE);
        write(byProject(BANANA, 11, proposed(4, 41, 1, there)));
        write(byOwner(12, approved(41)));
        write(byOwner(13, proposed(4, 42, 2, here)));
        write(byOwner(14, new Act.Approved(version(42), Set.of(version(41)), Set.of())));
        // Rule 5: in force for banana, a version for apple waits.
        var inForceThere = content("in force there", IN_BANANA);
        var waitingHere = content("waiting here", IN_APPLE);
        write(byOwner(15, proposed(5, 51, 1, inForceThere)));
        write(byOwner(16, approved(51)));
        write(byOwner(17, proposed(5, 52, 2, waitingHere)));
        // Rule 6: proposed by apple, then the owner makes it banana's before any answer.
        var taken = content("taken", IN_APPLE);
        var given = content("given", IN_BANANA);
        write(byProject(APPLE, 18, proposed(6, 61, 1, taken)));
        write(byOwner(19, new Act.Proposed(rule(6), version(62), 2, given, Optional.of(version(61)))));
        // Rule 7: the owner's for apple, and apple proposes the next version.
        var owners = content("the owner's", IN_APPLE);
        var next = content("apple's next", IN_APPLE);
        write(byOwner(20, proposed(7, 71, 1, owners)));
        write(byOwner(21, approved(71)));
        write(byProject(APPLE, 22, proposed(7, 72, 2, next)));
        // Rule 8: was in force and is withdrawn.
        var gone = content("gone", IN_APPLE);
        write(byOwner(23, proposed(8, 81, 1, gone)));
        write(byOwner(24, approved(81)));
        write(byOwner(25, new Act.Withdrawn(version(81), Optional.empty())));
        reopen();

        var sharedRule = new VisibleRule(rule(2), List.of(
                new VisibleVersion(version(21), 1, all, State.REPLACED, false, true),
                new VisibleVersion(version(22), 2, allAgain, State.IN_FORCE, false, false)),
                false, false, true);
        assertSeenBy(project(APPLE, "Apple", true),
                new VisibleRule(rule(1), List.of(
                        new VisibleVersion(version(11), 1, own, State.WAITING, true, false)), false, true, false),
                sharedRule,
                new VisibleRule(rule(4), List.of(
                        new VisibleVersion(version(42), 2, here, State.IN_FORCE, false, false)), true, false, true),
                new VisibleRule(rule(5), List.of(
                        new VisibleVersion(version(52), 2, waitingHere, State.WAITING, false, false)),
                        true, false, true),
                new VisibleRule(rule(6), List.of(
                        new VisibleVersion(version(61), 1, taken, State.OUTDATED, true, false)), true, true, false),
                new VisibleRule(rule(7), List.of(
                        new VisibleVersion(version(71), 1, owners, State.IN_FORCE, false, false),
                        new VisibleVersion(version(72), 2, next, State.WAITING, true, false)), false, false, true),
                new VisibleRule(rule(8), List.of(
                        new VisibleVersion(version(81), 1, gone, State.WITHDRAWN, false, false)),
                        false, false, true));
        assertSeenBy(project(BANANA, "Banana", false),
                sharedRule,
                new VisibleRule(rule(3), List.of(
                        new VisibleVersion(version(31), 1, theirs, State.IN_FORCE, false, false)),
                        false, false, true),
                new VisibleRule(rule(4), List.of(
                        new VisibleVersion(version(41), 1, there, State.REPLACED, true, false)), true, true, true),
                new VisibleRule(rule(5), List.of(
                        new VisibleVersion(version(51), 1, inForceThere, State.IN_FORCE, false, false)),
                        true, false, true),
                new VisibleRule(rule(6), List.of(
                        new VisibleVersion(version(62), 2, given, State.WAITING, false, false)), true, false, false));
    }

    // Whose proposal. A project that becomes public starts afresh; one that is private has all of its proposals.

    @Test
    void aProposalOfAPrivateProjectIsItsOwn() {
        assertWhose(List.of(Move.PRIVATE, Move.PROPOSE), true);
    }

    @Test
    void aProposalFromBeforeTheProjectBecamePublicIsNotItsOwn() {
        assertWhose(List.of(Move.PRIVATE, Move.PROPOSE, Move.PUBLIC), false);
    }

    @Test
    void aProposalOfAPublicProjectIsItsOwn() {
        assertWhose(List.of(Move.PUBLIC, Move.PROPOSE), true);
        assertWhose(List.of(Move.PRIVATE, Move.PUBLIC, Move.PROPOSE), true);
    }

    @Test
    void aChangeThatLeavesTheProjectPublicIsNoNewBeginning() {
        assertWhose(List.of(Move.PUBLIC, Move.PROPOSE, Move.RENAMED, Move.PROPOSE), true, true);
        assertWhose(List.of(Move.PRIVATE, Move.PROPOSE, Move.PUBLIC, Move.PROPOSE, Move.RENAMED), false, true);
    }

    @Test
    void aProjectThatIsPrivateAgainHasAllItsProposals() {
        assertWhose(List.of(Move.PRIVATE, Move.PUBLIC, Move.PROPOSE, Move.PRIVATE, Move.PROPOSE), true, true);
        assertWhose(List.of(Move.PRIVATE, Move.PROPOSE, Move.PUBLIC, Move.PRIVATE), true);
    }

    @Test
    void onlyTheNewestTimeInPublicCounts() {
        assertWhose(List.of(Move.PRIVATE, Move.PUBLIC, Move.PROPOSE, Move.PRIVATE, Move.PUBLIC), false);
        assertWhose(List.of(Move.PUBLIC, Move.PROPOSE, Move.PRIVATE, Move.PROPOSE, Move.PUBLIC, Move.PROPOSE),
                false, false, true);
    }

    @Test
    void whoseARuleIsDependsOnItsFirstVersionAndOnNoOtherProject() {
        var early = content("early", IN_APPLE);
        var late = content("late", IN_APPLE);
        var owners = content("the owner's", IN_APPLE);
        var next = content("next", IN_APPLE);
        var moved = content("moved here", IN_APPLE);
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        write(byOwner(2, new Act.ProjectMade(project(BANANA, "Banana", false))));
        write(byProject(APPLE, 3, proposed(1, 11, 1, early)));
        // The first version of rule 3 is left out for apple.
        write(byProject(APPLE, 4, proposed(3, 31, 1, content("elsewhere", IN_BANANA))));
        write(byOwner(5, new Act.ProjectChanged(project(APPLE, "Apple", true))));
        write(byProject(APPLE, 6, proposed(1, 12, 2, late)));
        write(byOwner(7, proposed(2, 21, 1, owners)));
        write(byProject(APPLE, 8, proposed(2, 22, 2, next)));
        write(byProject(APPLE, 9, proposed(3, 32, 2, moved)));
        write(byOwner(10, new Act.ProjectChanged(project(BANANA, "Banana", true))));
        reopen();

        assertSeenBy(project(APPLE, "Apple", true),
                new VisibleRule(rule(1), List.of(
                        new VisibleVersion(version(11), 1, early, State.WAITING, false, false),
                        new VisibleVersion(version(12), 2, late, State.WAITING, true, false)), false, false, false),
                new VisibleRule(rule(2), List.of(
                        new VisibleVersion(version(21), 1, owners, State.WAITING, false, false),
                        new VisibleVersion(version(22), 2, next, State.WAITING, true, false)), false, false, false),
                new VisibleRule(rule(3), List.of(
                        new VisibleVersion(version(32), 2, moved, State.WAITING, true, false)), true, false, false));
    }

    private enum Move { PRIVATE, PUBLIC, RENAMED, PROPOSE }

    /**
     * Makes apple with the first move, stores the others as one entry each, and compares which of its proposals are
     * its own at the end. The order of the entries decides, so it does this with three clocks.
     */
    private void assertWhose(List<Move> moves, boolean... isByAsker) {
        assertWhose("the clock goes on", index -> index, moves, isByAsker);
        assertWhose("the clock stands still", _ -> 0, moves, isByAsker);
        assertWhose("the clock goes back", index -> -index, moves, isByAsker);
    }

    private void assertWhose(String clock, IntUnaryOperator minutes, List<Move> moves, boolean... isByAsker) {
        store.close();
        place = newPlace();
        store = place.get();
        var apple = project(APPLE, "Apple", moves.getFirst() == Move.PUBLIC, "java");
        write(byOwner(minutes.applyAsInt(0), new Act.ProjectMade(apple)));
        // The clock is in the text, so that a failure names it.
        var content = content(clock, IN_APPLE);
        var expected = new ArrayList<VisibleRule>();
        for (var index = 1; index < moves.size(); index++) {
            var minute = minutes.applyAsInt(index);
            if (moves.get(index) == Move.PROPOSE) {
                write(byProject(APPLE, minute, proposed(index, index, 1, content)));
                var isOwn = isByAsker[expected.size()];
                expected.add(new VisibleRule(rule(index), List.of(
                        new VisibleVersion(version(index), 1, content, State.WAITING, isOwn, false)),
                        false, isOwn, false));
            } else {
                apple = switch (moves.get(index)) {
                    case RENAMED -> project(APPLE, "Green apple", apple.isPublic(), "docs");
                    case PUBLIC -> project(APPLE, apple.name(), true, "java");
                    default -> project(APPLE, apple.name(), false, "java");
                };
                write(byOwner(minute, new Act.ProjectChanged(apple)));
            }
        }
        reopen();

        assertSeenBy(apple, expected.toArray(VisibleRule[]::new));
    }

    @Test
    void aCallFromInsideACallIsRefused() {
        var calls = fourCalls();
        for (var outer : calls) {
            outer.apply(() -> {
                for (var inner : calls) {
                    assertThrows(IllegalStateException.class, () -> inner.apply(() -> {}),
                            "a call from inside another call must throw IllegalStateException");
                }
            });
        }
        // The refusals leave the store usable.
        calls.forEach(call -> call.apply(() -> {}));
    }

    @Test
    void aCallAfterClosingIsRefused() {
        store.close();

        for (var call : fourCalls()) {
            assertThrows(IllegalStateException.class, () -> call.apply(() -> {}),
                    "a call after closing must throw IllegalStateException");
        }
        // The port does not say what a second close() does, so the test leaves an open store to close.
        store = place.get();
    }

    @Test
    void aCallFromAnotherThreadIsNotRefused() {
        var calls = fourCalls();
        var projectAsks = calls.get(0);
        var ownerAsks = calls.get(1);
        var ownerChanges = calls.get(3);
        // Changes from another thread are what the tests above are about. Here two questions come from
        // another thread, during a question and during a change. A store may hold them back.
        for (var first : List.of(ownerAsks, ownerChanges)) {
            var others = new FutureTask<>(() -> {
                projectAsks.apply(() -> {});
                ownerAsks.apply(() -> {});
            }, null);
            first.apply(() -> {
                start(others);
                waitAShortTimeFor(others);
            });
            resultOf(others);
        }
    }

    /** The two questions, then the two changes. Each runs the given action inside its function. */
    private List<Function<Runnable, Object>> fourCalls() {
        Function<Runnable, Object> projectAsks = inside -> store.ask(APPLE, view -> run(inside));
        Function<Runnable, Object> ownerAsks = inside -> store.ask(new Owner(ALICE), view -> run(inside));
        Function<Runnable, Object> projectChanges = inside -> store.change(APPLE, changes -> run(inside));
        Function<Runnable, Object> ownerChanges = inside -> store.change(new Owner(ALICE), changes -> run(inside));
        return List.of(projectAsks, ownerAsks, projectChanges, ownerChanges);
    }

    private static Object run(Runnable action) {
        action.run();
        return null;
    }

    private void reopen() {
        store.close();
        store = place.get();
    }

    /** Writes one entry in a change of its own, as the one who is named in it. */
    private void write(Entry entry) {
        entry.project().ifPresentOrElse(
                project -> store.change(project, changes -> {
                    changes.propose(entry.at(), entry.by(), (Act.Proposed) entry.act());
                    return null;
                }),
                () -> store.change(new Owner(entry.by()), changes -> {
                    changes.add(entry.at(), entry.act());
                    return null;
                }));
    }

    /**
     * The first change waits inside its function while the second starts. The second function must not run
     * before the first change is stored.
     */
    private void oneAfterTheOther(Entry first, Entry second) {
        var before = store.ask(new Owner(ALICE), OwnerView::history).size();
        var thingsBefore = store.ask(new Owner(ALICE), StoreContract::countProjectsAndRules);
        var secondStarts = new CountDownLatch(1);
        var secondRuns = new CountDownLatch(1);
        var firstRuns = new AtomicInteger();
        var secondRunCount = new AtomicInteger();
        var secondSaw = new AtomicInteger();
        var other = new FutureTask<>(() -> {
            secondStarts.countDown();
            change(second, things -> {
                secondRunCount.incrementAndGet();
                secondSaw.set(things);
                secondRuns.countDown();
            });
        }, null);

        change(first, things -> {
            firstRuns.incrementAndGet();
            start(other);
            await(secondStarts, TimeUnit.SECONDS.toMillis(LONG_SECONDS));
            await(secondRuns, SHORT_MILLIS);
        });
        resultOf(other);

        assertEquals(1, firstRuns.get(), "the function of the first change must run exactly once");
        assertEquals(1, secondRunCount.get(), "the function of the second change must run exactly once");
        // The first change makes a project or a rule. The second is the owner's, who can see either.
        assertEquals(thingsBefore + 1, secondSaw.get(),
                "the second change ran its function before the first change was stored");
        var history = store.ask(new Owner(ALICE), OwnerView::history);
        assertEquals(List.of(first, second), history.subList(before, history.size()),
                "both changes must be stored, in the order they ran");
    }

    /**
     * A change that runs the action inside its function, with the number of projects and rules it sees (zero
     * for a project's change), and then adds the entry.
     */
    private void change(Entry entry, IntConsumer inside) {
        entry.project().ifPresentOrElse(
                project -> store.change(project, changes -> {
                    inside.accept(0);
                    changes.propose(entry.at(), entry.by(), (Act.Proposed) entry.act());
                    return null;
                }),
                () -> store.change(new Owner(entry.by()), changes -> {
                    inside.accept(countProjectsAndRules(changes));
                    changes.add(entry.at(), entry.act());
                    return null;
                }));
    }

    private static int countProjectsAndRules(OwnerView view) {
        return view.projects().size() + view.rules().size();
    }

    static void start(Runnable task) {
        var thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    static <T> Future<T> onAnotherThread(Callable<T> call) {
        var task = new FutureTask<>(call);
        start(task);
        return task;
    }

    static void await(CountDownLatch latch, long millis) {
        try {
            latch.await(millis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("the test was interrupted while it waited", e);
        }
    }

    /** A store may hold the other call back, so running out of time is fine. */
    static void waitAShortTimeFor(Future<?> other) {
        try {
            other.get(SHORT_MILLIS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException | ExecutionException e) {
            // resultOf reports what happened.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("the test was interrupted while it waited", e);
        }
    }

    static void resultOf(Future<?> other) {
        try {
            other.get(LONG_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            throw new AssertionError("a call from another thread failed: " + e.getCause(), e.getCause());
        } catch (TimeoutException e) {
            throw new AssertionError("a call from another thread did not end", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("the test was interrupted while it waited", e);
        }
    }

    private static Version seenByOwner(Entry entry, State state, Optional<Answer> answer,
            Optional<PublicPermission> permission) {
        var act = (Act.Proposed) entry.act();
        return new Version(act.version(), act.number(), act.content(), entry.by(), entry.at(), entry.project(),
                state, answer, permission);
    }

    private void assertHistory(List<Entry> expected) {
        var history = store.ask(new Owner(ALICE), OwnerView::history);
        for (var index = 0; index < Math.min(expected.size(), history.size()); index++) {
            assertEquals(expected.get(index), history.get(index), "history() differs at entry " + (index + 1));
        }
        assertEquals(expected.size(), history.size(), "history() has the wrong number of entries");
    }

    private void assertProjects(Project... expected) {
        var projects = store.ask(new Owner(ALICE), OwnerView::projects);
        assertEquals(expected.length, projects.size(), () -> "projects() has the wrong number: " + projects);
        assertEquals(Set.of(expected), new HashSet<>(projects), "projects() differs");
    }

    private void assertRules(Rule... expected) {
        assertRules(store.ask(new Owner(ALICE), OwnerView::rules), expected);
    }

    private static void assertRules(List<Rule> rules, Rule... expected) {
        assertEquals(expected.length, rules.size(), () -> "rules() has the wrong number: " + rules);
        for (var rule : expected) {
            var found = rules.stream().filter(other -> other.id().equals(rule.id()))
                    .map(other -> new Rule(other.id(),
                            other.versions().stream().sorted(Comparator.comparingInt(Version::number)).toList()))
                    .collect(Collectors.toList());
            assertEquals(List.of(rule), found, "rules() differs for rule " + rule.id().value());
        }
    }

    /** A project sees the same in a question and in a change. */
    private void assertSeenBy(Project project, VisibleRule... expected) {
        var id = project.id();
        assertEquals(Optional.of(project), store.ask(id, ProjectView::project),
                "project() of " + id.value() + " differs in a question");
        assertViewOf(id, "in a question", store.ask(id, ProjectView::rules), expected);
        assertEquals(Optional.of(project), store.change(id, ProjectView::project),
                "project() of " + id.value() + " differs in a change");
        assertViewOf(id, "in a change", store.change(id, ProjectView::rules), expected);
    }

    private static void assertViewOf(ProjectId project, String where, List<VisibleRule> rules,
            VisibleRule... expected) {
        var view = "the view of project " + project.value() + " " + where;
        var ids = rules.stream().map(VisibleRule::id).collect(Collectors.toSet());
        assertEquals(Set.of(expected).stream().map(VisibleRule::id).collect(Collectors.toSet()), ids,
                view + " has the wrong rules");
        assertEquals(expected.length, rules.size(), view + " lists a rule twice");
        for (var rule : expected) {
            var found = rules.stream().filter(other -> other.id().equals(rule.id()))
                    .map(other -> new VisibleRule(other.id(),
                            other.versions().stream()
                                    .sorted(Comparator.comparingInt(VisibleVersion::number)).toList(),
                            other.versionsLeftOut(), other.firstProposedByAsker(), other.everInForce()))
                    .findFirst().orElseThrow();
            assertEquals(rule, found, view + " differs for rule " + rule.id().value());
        }
    }
}
