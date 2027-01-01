// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Parts.NO_RULE;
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
import static dev.ocelle.kiblet.store.tests.Samples.entry;
import static dev.ocelle.kiblet.store.tests.Samples.kinds;
import static dev.ocelle.kiblet.store.tests.Samples.no;
import static dev.ocelle.kiblet.store.tests.Samples.project;
import static dev.ocelle.kiblet.store.tests.Samples.proposed;
import static dev.ocelle.kiblet.store.tests.Samples.record;
import static dev.ocelle.kiblet.store.tests.Samples.rule;
import static dev.ocelle.kiblet.store.tests.Samples.version;
import static dev.ocelle.kiblet.store.tests.Samples.yes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.util.ArrayList;
import java.util.Collections;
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
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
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
        assertParts();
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
            assertEquals(1, store.ask(APPLE, view -> view.waiting()).size(),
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
            assertTrue(changes.rule(rule(1)).isPresent(), "a change does not see the state it builds on");
            assertEquals(0, changes.waiting().size(), "the owner's proposal is not its own");
            changes.propose(second.at(), second.by(), (Act.Proposed) second.act());
            assertEquals(1, changes.waiting().size(), "a change does not see the rule it proposed");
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
        Function<OwnerView, List<Object>> everything =
                view -> List.of(view.projects(), view.rules(), view.history(), view.find("one"),
                view.map(List.of()).position(),
                view.map(List.of()).groups(Choice.EVERYTHING, MapView.By.REACH, Optional.empty(), 10));
        var before = store.ask(new Owner(ALICE), everything);

        var other = store.ask(new Owner(ALICE), view -> {
            assertEquals(before.get(0), view.projects(), "projects() changed without a change");
            var change = onAnotherThread(() -> store.change(new Owner(BORIS), changes -> {
                changes.add(at(3), new Act.ProjectChanged(project(APPLE, "Changed", true)));
                changes.add(at(4), approved(11));
                changes.add(at(5), proposed(2, 21, 1, content("one", IN_APPLE)));
                return null;
            }));
            waitAShortTimeFor(change);
            assertEquals(before, everything.apply(view),
                    "one question of the owner read from two moments");
            return change;
        });
        resultOf(other);
    }

    @Test
    void everythingOneQuestionOfAProjectReadsIsFromOneMoment() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        var content = content("one", IN_APPLE);
        write(byProject(APPLE, 2, proposed(1, 11, 1, content)));
        Function<ProjectView, List<Object>> everything = view -> List.of(view.project(), view.approved(),
                view.waiting(), view.settled(1), view.closedLike(content.digest()), view.rule(rule(1)),
                view.version(version(11)), view.alike("one", NO_RULE, 10));
        var before = store.ask(APPLE, everything);

        var other = store.ask(APPLE, view -> {
            assertEquals(before.get(0), view.project(), "project() changed without a change");
            var change = onAnotherThread(() -> store.change(new Owner(ALICE), changes -> {
                changes.add(at(3), new Act.ProjectChanged(project(APPLE, "Changed", true)));
                changes.add(at(4), approved(11));
                return null;
            }));
            waitAShortTimeFor(change);
            assertEquals(before, everything.apply(view),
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
                false, false, true, Optional.empty());
        assertSeenBy(project(APPLE, "Apple", true),
                new VisibleRule(rule(1), List.of(
                        new VisibleVersion(version(11), 1, own, State.WAITING, true, false)),
                        true, true, false, Optional.of(1)),
                sharedRule,
                new VisibleRule(rule(4), List.of(
                        new VisibleVersion(version(42), 2, here, State.IN_FORCE, false, false)),
                        false, false, true, Optional.empty()),
                new VisibleRule(rule(5), List.of(
                        new VisibleVersion(version(52), 2, waitingHere, State.WAITING, false, false)),
                        false, false, true, Optional.empty()),
                new VisibleRule(rule(6), List.of(
                        new VisibleVersion(version(61), 1, taken, State.OUTDATED, true, false)),
                        false, true, false, Optional.of(1)),
                new VisibleRule(rule(7), List.of(
                        new VisibleVersion(version(71), 1, owners, State.IN_FORCE, false, false),
                        new VisibleVersion(version(72), 2, next, State.WAITING, true, false)),
                        true, false, true, Optional.of(2)),
                new VisibleRule(rule(8), List.of(
                        new VisibleVersion(version(81), 1, gone, State.WITHDRAWN, false, false)),
                        true, false, true, Optional.empty()));
        assertSeenBy(project(BANANA, "Banana", false),
                sharedRule,
                new VisibleRule(rule(3), List.of(
                        new VisibleVersion(version(31), 1, theirs, State.IN_FORCE, false, false)),
                        true, false, true, Optional.empty()),
                new VisibleRule(rule(4), List.of(
                        new VisibleVersion(version(41), 1, there, State.REPLACED, true, false)),
                        false, true, true, Optional.of(1)),
                new VisibleRule(rule(5), List.of(
                        new VisibleVersion(version(51), 1, inForceThere, State.IN_FORCE, false, false)),
                        false, false, true, Optional.empty()),
                new VisibleRule(rule(6), List.of(
                        new VisibleVersion(version(62), 2, given, State.WAITING, false, false)),
                        false, false, false, Optional.empty()));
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
                        new VisibleVersion(version(12), 2, late, State.WAITING, true, false)),
                        true, false, false, Optional.of(2)),
                new VisibleRule(rule(2), List.of(
                        new VisibleVersion(version(21), 1, owners, State.WAITING, false, false),
                        new VisibleVersion(version(22), 2, next, State.WAITING, true, false)),
                        true, false, false, Optional.of(2)),
                new VisibleRule(rule(3), List.of(
                        new VisibleVersion(version(32), 2, moved, State.WAITING, true, false)),
                        false, false, false, Optional.of(2)));
    }

    // Some of the versions. Parts says what each question gives. Here are the cases where it is easy to be wrong.

    /** In every one of these the order of storing is not that of the times, of the answers or of the identifiers. */
    @Test
    void theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        // Closed before the project became public, so it is not its own.
        reject(byProject(APPLE, 40, proposed(5, 51, 1, content("five", IN_APPLE))));
        write(byOwner(2, new Act.ProjectChanged(project(APPLE, "Apple", true))));
        write(byProject(APPLE, 30, proposed(2, 21, 1, content("two", EVERYWHERE))));
        write(byProject(APPLE, 20, proposed(3, 31, 1, content("three", IN_APPLE))));
        write(byProject(APPLE, 10, proposed(1, 11, 1, content("one", IN_APPLE))));
        // Its newest version waits, so the older one is not in its place.
        write(byProject(APPLE, 5, proposed(4, 41, 1, content("four", IN_APPLE))));
        write(byOwner(31, new Act.Rejected(version(41))));
        write(byProject(APPLE, 6, proposed(4, 42, 2, content("four again", IN_APPLE))));
        write(byOwner(32, new Act.Rejected(version(11))));
        // A yes without a public permission: the core shows it to the public project as ended.
        write(byOwner(33, approved(31)));
        write(byOwner(34, new Act.Rejected(version(21))));
        reopen();

        var settled = store.ask(APPLE, view -> view.settled(4));
        assertEquals(List.of(version(11), version(31), version(21)),
                settled.stream().map(rule -> rule.versions().getFirst().id()).toList(), "the last one stored is first");
        assertEquals(settled.subList(0, 2), store.ask(APPLE, view -> view.settled(2)), "at most so many");
        assertFalse(settled.get(1).versions().getFirst().publicPermission(), "a hidden yes");
        assertEquals(Optional.empty(), closedLike(content("five", IN_APPLE)), "closed before the project was public");
        assertParts();
    }

    @Test
    void ofClosedProposalsWithOneDigestARejectedOneComesFirst() {
        var same = content("the same", IN_APPLE);
        var onlyEnded = content("only ended", IN_APPLE);
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        write(byOwner(2, new Act.ProjectMade(project(BANANA, "Banana", false))));
        // In the text of an identifier -1 is the greatest of these.
        reject(byProject(APPLE, 3, proposed(-1, 91, 1, same)));
        reject(byProject(APPLE, 4, proposed(5, 51, 1, same)));
        reject(byProject(APPLE, 5, proposed(4, 41, 1, same)));
        reject(byProject(APPLE, 6, proposed(4, 42, 2, same)));
        write(byProject(APPLE, 7, proposed(3, 31, 1, same)));
        write(byProject(APPLE, 8, new Act.Proposed(rule(3), version(32), 2, onlyEnded, Optional.of(version(31)))));
        write(byProject(APPLE, 9, new Act.Proposed(rule(3), version(33), 3, onlyEnded, Optional.of(version(32)))));
        write(byOwner(10, new Act.Proposed(rule(3), version(34), 4, onlyEnded, Optional.of(version(33)))));
        // None of these is a closed proposal of apple, although each comes before rule 4.
        reject(byOwner(11, proposed(1, 11, 1, same)));
        reject(byProject(BANANA, 12, proposed(2, 22, 1, same)));
        write(byProject(APPLE, 13, proposed(0, 1, 1, same)));
        // Its own and waiting, but for another project.
        write(byProject(APPLE, 14, proposed(6, 61, 1, content("for banana", IN_BANANA))));
        reopen();

        assertEquals(Optional.of(version(42)), closedLike(same), "rejected, then the rule, then the number");
        assertEquals(Optional.of(version(33)), closedLike(onlyEnded), "the highest number that is its own");
        assertEquals(Optional.of(version(42)), closedLike(content(" the same\r\n", IN_APPLE)), "white space");
        assertEquals(Optional.empty(), closedLike(content("the same", EVERYWHERE)), "another reach");
        assertParts();
    }

    private void reject(Entry proposal) {
        write(proposal);
        write(byOwner(60, new Act.Rejected(((Act.Proposed) proposal.act()).version())));
    }

    private Optional<VersionId> closedLike(Content content) {
        return store.ask(APPLE, view -> view.closedLike(content.digest()))
                .map(rule -> rule.versions().getFirst().id());
    }

    /** Beside an approved version for all projects, another project has others for all of them. */
    @Test
    void whatAnotherProjectProposedForAllIsNotGivenWithoutAYes() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        write(byOwner(2, new Act.ProjectMade(project(BANANA, "Banana", false))));
        write(byProject(BANANA, 3, proposed(1, 11, 1, content("approved", EVERYWHERE))));
        write(byOwner(4, approved(11)));
        reject(byProject(BANANA, 5, proposed(1, 12, 2, content("rejected", EVERYWHERE))));
        write(byProject(BANANA, 6, proposed(1, 13, 3, content("ended", EVERYWHERE))));
        write(byProject(BANANA, 7, new Act.Proposed(rule(1), version(14), 4, content("waiting", EVERYWHERE),
                Optional.of(version(13)))));
        // A rule of banana without a yes.
        write(byProject(BANANA, 8, proposed(2, 21, 1, content("waiting too", EVERYWHERE))));
        reopen();

        var approved = new VisibleRule(rule(1), List.of(new VisibleVersion(version(11), 1,
                content("approved", EVERYWHERE), State.IN_FORCE, false, false)), false, false, true, Optional.empty());
        store.ask(APPLE, view -> {
            assertEquals(List.of(approved), view.approved(), "approved() with proposals of another project");
            assertEquals(Optional.of(approved), view.rule(rule(1)), "rule() with proposals of another project");
            assertEquals(Optional.of(approved), view.version(version(11)), "version() of another project");
            for (var hidden : List.of(12, 13, 14, 21)) {
                assertEquals(Optional.empty(), view.version(version(hidden)),
                        "version " + hidden + " is not for apple");
            }
            assertEquals(Optional.empty(), view.rule(rule(2)), "a rule that apple may not know of");
            return null;
        });
        assertParts();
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
                        true, isOwn, false, isOwn ? Optional.of(1) : Optional.empty()));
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

    // Search. The order, and how much of what fits less is left out, is up to the store. So the stories ask
    // only that the right rule is found, that nothing is found that shares no word, and that nothing hidden shows.
    // The stories with the tag are those that a store fails if only its search is wrong.

    private static final String SPICES = "Sort the kurkuma lists first.";
    private static final String PEPPERS = "Keep every paprika table short.";

    /**
     * issue 28: what each act does to what a private and a public project and the owner find. The acts that a project
     * may not see change nothing for it.
     */
    @Test
    @Tag("search")
    void whatIsFoundFollowsEachAct() {
        makeApplePrivateAndBananaPublic();
        write(byOwner(3, proposed(1, 11, 1, content(SPICES, EVERYWHERE))));
        assertFound(SPICES, List.of(), List.of(), rule(1));
        write(byOwner(4, approved(11)));
        assertFound(SPICES, List.of(11), List.of(), rule(1));
        write(byOwner(5, new Act.AllowedInPublic(version(11))));
        assertFound(SPICES, List.of(11), List.of(11), rule(1));

        // A newer version, as long as it waits, is found by nobody but the owner.
        write(byOwner(6, proposed(1, 12, 2, content(PEPPERS, EVERYWHERE))));
        assertFound(SPICES, List.of(11), List.of(11), rule(1));
        assertFound(PEPPERS, List.of(), List.of(), rule(1));
        // The yes replaces the first version, and with it ends the permission.
        write(byOwner(7, new Act.Approved(version(12), Set.of(version(11)), Set.of())));
        assertFound(SPICES, List.of(), List.of(), rule(1));
        assertFound(PEPPERS, List.of(12), List.of(), rule(1));
        write(byOwner(8, new Act.AllowedInPublic(version(12))));
        assertFound(PEPPERS, List.of(12), List.of(12), rule(1));
        write(byOwner(9, new Act.Withdrawn(version(12), Optional.empty())));
        assertFound(SPICES, List.of(), List.of(), rule(1));
        assertFound(PEPPERS, List.of(), List.of(), rule(1));
    }

    @Test
    @Tag("search")
    void anOwnProposalIsFoundInEveryStateByItsProjectAlone() {
        makeApplePrivateAndBananaPublic();
        write(byProject(APPLE, 3, proposed(1, 11, 1, content(SPICES, EVERYWHERE))));
        write(byProject(BANANA, 4, proposed(2, 21, 1, content(PEPPERS, IN_BANANA))));
        assertFound(SPICES, List.of(11), List.of(), rule(1));
        assertFound(PEPPERS, List.of(), List.of(21), rule(2));
        write(byOwner(5, new Act.Rejected(version(11))));
        write(byOwner(6, new Act.Rejected(version(21))));
        assertFound(SPICES, List.of(11), List.of(), rule(1));
        assertFound(PEPPERS, List.of(), List.of(21), rule(2));

        // One line for a rule: its newest own version, also if only an older one has the words.
        write(byProject(BANANA, 7, proposed(2, 22, 2, content("Nothing of that.", IN_BANANA))));
        assertFound(PEPPERS, List.of(), List.of(22), rule(2));
        write(byOwner(8, new Act.Proposed(rule(2), version(23), 3, content(SPICES, IN_BANANA),
                Optional.of(version(22)))));
        assertFound(PEPPERS, List.of(), List.of(22), rule(2));
        assertFound(SPICES, List.of(11), List.of(), rule(1), rule(2));
        // The given one stands before a newer own one.
        write(byOwner(9, new Act.Approved(version(23), Set.of(), Set.of())));
        write(byOwner(10, new Act.AllowedInPublic(version(23))));
        write(byProject(BANANA, 11, proposed(2, 24, 4, content("Nothing of that either.", IN_BANANA))));
        assertFound(PEPPERS, List.of(), List.of(23), rule(2));
        // A rule for another project.
        assertFound(SPICES, List.of(11), List.of(23), rule(1), rule(2));
        write(byOwner(12, new Act.ProjectMade(project(new ProjectId("cherry"), "Cherry", false))));
        assertEquals(List.of(), alike(new ProjectId("cherry"), SPICES), "a new project");
    }

    /** The core refuses such a proposal today. A store finds it for the owner alone. */
    @Test
    @Tag("search")
    void anOwnProposalForAnotherProjectIsNotFoundByIt() {
        makeApplePrivateAndBananaPublic();
        write(byProject(APPLE, 3, proposed(1, 11, 1, content(SPICES, IN_BANANA), List.of("geel"))));
        assertFound(SPICES, List.of(), List.of(), rule(1));
        assertFound("geel", List.of(), List.of(), rule(1));

        write(byOwner(4, approved(11)));
        write(byOwner(5, new Act.AllowedInPublic(version(11))));
        assertFound(SPICES, List.of(), List.of(11), rule(1));
    }

    /** A word that is only in the reason finds a rule, and so does a search word that its newest version lacks. */
    @Test
    @Tag("search")
    void theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule() {
        makeApplePrivateAndBananaPublic();
        write(byOwner(3, proposed(1, 11, 1, new Content("one", SPICES, Priority.P0, EVERYWHERE, Set.of(), Set.of(),
                List.of()))));
        write(byOwner(4, approved(11)));
        assertFound(SPICES, List.of(11), List.of(), rule(1));

        write(byProject(APPLE, 5, proposed(2, 21, 1, content("two", IN_APPLE), List.of("geel"))));
        write(byProject(APPLE, 6, proposed(2, 22, 2, content("three", IN_APPLE))));
        assertFound("geel", List.of(22), List.of(), rule(2));
    }

    /** issue 28: agents do not get search words, so those of others never make a hit. */
    @Test
    @Tag("search")
    void searchWordsFindARuleOnlyForTheOwnerAndTheProjectThatSentThem() {
        makeApplePrivateAndBananaPublic();
        write(byProject(BANANA, 3, proposed(1, 11, 1, content(SPICES, EVERYWHERE), List.of("paprika table", "geel"))));
        assertFound(PEPPERS, List.of(), List.of(11), rule(1));
        write(byOwner(4, approved(11)));
        write(byOwner(5, new Act.AllowedInPublic(version(11))));

        assertFound(PEPPERS, List.of(), List.of(11), rule(1));
        assertFound(SPICES, List.of(11), List.of(11), rule(1));
        assertEquals(List.of(rule(1)), find("Geel?"), "one search word");
        // As the only word of a question.
        assertEquals(List.of(), alike(APPLE, "geel"), "a search word of another project");
        assertEquals(List.of(version(11)), alike(BANANA, "geel"), "its own search word");
    }

    @Test
    @Tag("search")
    void whatOnlyASourceOrALinkSaysFindsNothing() {
        makeApplePrivateAndBananaPublic();
        write(byOwner(3, proposed(1, 11, 1, content("one", EVERYWHERE))));
        write(byOwner(4, approved(11)));
        write(byProject(APPLE, 5, proposed(2, 21, 1, content("two", EVERYWHERE, new Link.ComesFrom(SPICES),
                new Link.Replaces(version(11), Optional.of(PEPPERS))))));
        write(byOwner(6, approved(21)));
        write(byOwner(7, new Act.AllowedInPublic(version(21))));

        assertFound(SPICES, List.of(), List.of());
        assertFound(PEPPERS, List.of(), List.of());
        assertFound("two", List.of(21), List.of(21), rule(2));
    }

    /** issue 28: no trace of what was proposed before the project became public, and all of it when it is private. */
    @Test
    @Tag("search")
    void eachTimeInPublicStartsAfreshAlsoForTheSearch() {
        var times = List.of("kurkuma recipe", "paprika recipe", "saffraan recipe", "komijn recipe");
        var expected = List.of(List.of(1), List.of(2), List.of(1, 2, 3), List.of(4));
        for (var time = 0; time < times.size(); time++) {
            var apple = project(APPLE, "Apple", time % 2 == 1);
            write(byOwner(1, time == 0 ? new Act.ProjectMade(apple) : new Act.ProjectChanged(apple)));
            write(byProject(APPLE, 2, proposed(time + 1, time + 1, 1, content(times.get(time), IN_APPLE))));
            for (var asked = 0; asked <= time; asked++) {
                assertEquals(expected.get(time).contains(asked + 1) ? List.of(version(asked + 1)) : List.of(),
                        alike(APPLE, times.get(asked).replace("recipe", "")), times.get(asked) + " at time " + time);
            }
        }
        assertParts();
    }

    /**
     * issue 28: a public project is not told of a yes without a permission. Neither the list nor the order shows it,
     * nor what follows from it.
     */
    @Test
    @Tag("search")
    void aHiddenYesChangesNothingInTheList() {
        makeApplePrivateAndBananaPublic();
        for (var number = 1; number <= 4; number++) {
            write(byProject(BANANA, 3, proposed(number, number * 10 + 1, 1, content(SPICES, IN_BANANA))));
        }
        var before = alike(BANANA, SPICES);
        assertGives(before, 10, versions(List.of(11, 21, 31, 41)), "its own proposals");

        // The last one: only there does it show if the yes moves its rule up.
        var last = IntStream.rangeClosed(1, 4).filter(number -> version(number * 10 + 1).equals(before.getLast()))
                .findFirst().orElseThrow();
        var first = last * 10 + 1;
        var second = last * 10 + 2;
        write(byOwner(4, approved(first)));
        assertEquals(before, alike(BANANA, SPICES), "after a hidden yes");
        write(byOwner(5, proposed(last, second, 2, content(SPICES + " " + PEPPERS, IN_BANANA))));
        write(byOwner(6, new Act.Approved(version(second), Set.of(version(first)), Set.of())));
        assertEquals(before, alike(BANANA, SPICES), "after a second one");
        write(byOwner(7, new Act.Withdrawn(version(second), Optional.empty())));
        assertEquals(before, alike(BANANA, SPICES), "after a withdrawal");
        assertEquals(List.of(), alike(BANANA, PEPPERS), "the text of a hidden version");

        // And the first one: only there does it show if the yes or its end moves its rule down.
        write(byOwner(8, new Act.Approved(before.getFirst(), Set.of(), Set.of())));
        assertEquals(before, alike(BANANA, SPICES), "after a hidden yes to the first");
        write(byOwner(9, new Act.Withdrawn(before.getFirst(), Optional.empty())));
        assertEquals(before, alike(BANANA, SPICES), "after the withdrawal of the first");
    }

    /**
     * issue 28: a version for another project only is not for this one, also if it is allowed in public. So a yes to it
     * moves nothing.
     */
    @Test
    @Tag("search")
    void aYesForAnotherProjectChangesNothingInTheList() {
        makeApplePrivateAndBananaPublic();
        for (var number = 1; number <= 4; number++) {
            write(byProject(BANANA, 3, proposed(number, number * 10 + 1, 1, content(SPICES, IN_BANANA))));
        }
        var before = alike(BANANA, SPICES);
        assertGives(before, 10, versions(List.of(11, 21, 31, 41)), "its own proposals");

        // The last one: only there does it show if the yes moves its rule up.
        var last = IntStream.rangeClosed(1, 4).filter(number -> version(number * 10 + 1).equals(before.getLast()))
                .findFirst().orElseThrow();
        var first = last * 10 + 1;
        var second = last * 10 + 2;
        write(byOwner(4, approved(first)));
        write(byOwner(5, proposed(last, second, 2, content(SPICES, IN_APPLE))));
        write(byOwner(6, new Act.Approved(version(second), Set.of(version(first)), Set.of())));
        write(byOwner(7, new Act.AllowedInPublic(version(second))));
        assertEquals(before, alike(BANANA, SPICES), "after a public yes for another project");
    }

    /** What a question about {@link #QUESTION} depends on: how rare a word is, what the best one has, and the end. */
    private static final List<String> SHOWN = List.of("vlinder trompet", "walnoot perzik", "kapstok zeilboot",
            "kapstok perzik", "kapstok perzik", "zeilboot perzik", "zeilboot perzik", "perzik lantaarn",
            "perzik lantaarn", "perzik lantaarn", "perzik lantaarn", "perzik lantaarn");
    private static final String QUESTION = "walnoot perzik kapstok zeilboot lantaarn vlinder trompet";
    /** One that is better than all, some that make a rare word a common one, and many like the last ones. */
    private static final List<String> HIDDEN = Stream.of(List.of("vlinder trompet kapstok"),
            Collections.nCopies(4, "walnoot"), Collections.nCopies(60, "perzik lantaarn")).flatMap(List::stream).toList();

    /** issue 28, criterion 5: two stores that differ only in what a project may not see give it the same list. */
    @Test
    @Tag("search")
    void whatIsHiddenChangesNothingInTheList() {
        var cherry = new ProjectId("cherry");
        var forCherry = new Reach.OneProject(cherry);
        for (var isPublic : List.of(false, true)) {
            var expected = listBeside(isPublic, _ -> { });
            assertTrue(alike(APPLE, SHOWN.getFirst()).contains(version(1)), "the rule that has the whole question");
            var shown = versions(IntStream.rangeClosed(1, SHOWN.size()).boxed().toList());
            assertGives(expected.getFirst(), 10, shown, "at most ten");
            assertGives(expected.getLast(), 100, shown, "at most a hundred");
            assertEquals(expected, listBeside(isPublic, hidden -> propose(cherry, hidden, EVERYWHERE)),
                    "beside proposals of others for all, public: " + isPublic);
            assertEquals(expected, listBeside(isPublic, hidden -> {
                propose(cherry, hidden, forCherry);
                approve(hidden, true);
            }), "beside rules of another project, public: " + isPublic);
            assertEquals(expected, listBeside(isPublic, hidden -> {
                propose(cherry, hidden, EVERYWHERE);
                approve(hidden, true);
                withdraw(hidden);
            }), "beside rules that are no longer in force, public: " + isPublic);
        }
        var expected = listBeside(true, _ -> { });
        assertEquals(expected, listBeside(true, hidden -> {
            propose(cherry, hidden, EVERYWHERE);
            approve(hidden, false);
        }), "beside rules without a permission");
        assertEquals(expected, listBeside(true, hidden -> {
            change(APPLE, false);
            propose(APPLE, hidden, IN_APPLE);
            change(APPLE, true);
        }), "beside its own from before it was public");
    }

    /** The port promises no more about a list: some of these, at most {@code most}, each once. */
    private static void assertGives(List<VersionId> list, int most, Set<VersionId> allowed, String what) {
        assertFalse(list.isEmpty(), what + ": nothing");
        assertTrue(list.size() <= most, () -> what + ": too many: " + list);
        assertEquals(list.size(), Set.copyOf(list).size(), () -> what + ": one twice: " + list);
        assertTrue(allowed.containsAll(list), () -> what + ": one that it may not find: " + list);
    }

    /** The two lists of apple in a new store with the rules of {@link #SHOWN}, half of them after the hidden ones. */
    private List<List<VersionId>> listBeside(boolean isPublic, Consumer<List<Integer>> hide) {
        store.close();
        place = newPlace();
        store = place.get();
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", isPublic))));
        write(byOwner(1, new Act.ProjectMade(project(new ProjectId("cherry"), "Cherry", false))));
        var numbers = IntStream.rangeClosed(1, SHOWN.size()).boxed().toList();
        var half = numbers.subList(0, SHOWN.size() / 2);
        var rest = numbers.subList(SHOWN.size() / 2, SHOWN.size());
        show(half);
        hide.accept(IntStream.rangeClosed(101, 100 + HIDDEN.size()).boxed().toList());
        show(rest);
        reopen();
        return List.of(alike(APPLE, QUESTION, NO_RULE, 10), alike(APPLE, QUESTION, NO_RULE, 100));
    }

    private void show(List<Integer> numbers) {
        propose(BANANA, numbers, EVERYWHERE);
        approve(numbers, true);
    }

    /** One rule for each number, all in one change. */
    private void propose(ProjectId project, List<Integer> numbers, Reach reach) {
        store.change(project, changes -> {
            numbers.forEach(number -> changes.propose(at(2), ROBOT, proposed(number, number, 1, content(
                    number > 100 ? HIDDEN.get(number - 101) : SHOWN.get(number - 1), reach))));
            return null;
        });
    }

    private void approve(List<Integer> numbers, boolean inPublic) {
        store.change(new Owner(ALICE), changes -> {
            numbers.forEach(number -> {
                changes.add(at(3), approved(number));
                if (inPublic) {
                    changes.add(at(3), new Act.AllowedInPublic(version(number)));
                }
            });
            return null;
        });
    }

    private void withdraw(List<Integer> numbers) {
        store.change(new Owner(ALICE), changes -> {
            numbers.forEach(number -> changes.add(at(4), new Act.Withdrawn(version(number), Optional.empty())));
            return null;
        });
    }

    private void change(ProjectId project, boolean isPublic) {
        write(byOwner(4, new Act.ProjectChanged(project(project, "Apple", isPublic))));
    }

    /** The rule of the proposal itself would be the best one, and so push others out. */
    @Test
    @Tag("search")
    void theRuleThatIsLeftOutCountsForNothing() {
        var expected = listBeside(false, _ -> { });
        listBeside(false, _ -> propose(APPLE, List.of(101), EVERYWHERE));
        assertTrue(alike(APPLE, HIDDEN.getFirst()).contains(version(101)), "it is there");
        assertEquals(expected, List.of(alike(APPLE, QUESTION, rule(101), 10), alike(APPLE, QUESTION, rule(101), 100)),
                "without the rule that is left out");
    }

    @Test
    @Tag("search")
    void theRightRuleIsAmongTheFirstTenAlsoForALongProposal() {
        makeApplePrivateAndBananaPublic();
        store.change(new Owner(ALICE), changes -> {
            for (var number = 1; number <= 40; number++) {
                changes.add(at(3), proposed(number, number, 1, content(
                        number == 7 ? "Close the walnoot vlinder with a trompet, a zeilboot and a kapstok."
                                : "Write the lantaarn before the perzik, number" + number + ".", EVERYWHERE)));
                changes.add(at(3), approved(number));
            }
            return null;
        });
        var sent = IntStream.rangeClosed(1, 20).mapToObj(number -> "zoekwoord" + number)
                .collect(Collectors.joining("\n"));
        assertTrue(alike(APPLE, "walnoot vlinder").contains(version(7)), "two words of the text");
        assertTrue(find("walnoot vlinder").stream().limit(10).toList().contains(rule(7)),
                "two words of the text, for the owner");
        assertTrue(alike(APPLE, sent + "\nA walnoot, a vlinder, a trompet, a zeilboot and a kapstok, and then "
                + "x".repeat(9_000)).contains(version(7)), "five words beside twenty search words");
        for (var nothing : List.of("", " \n", "?!", "\"", "*", "NEAR(", "-", "\0", "\uD83D")) {
            assertEquals(List.of(), alike(APPLE, nothing), "a question without a word");
            assertEquals(List.of(), find(nothing), "a question without a word");
        }
    }

    /** issue 28: every answer to the owner that has a version has its search words too. */
    @Test
    void searchWordsComeBackAsGivenWithEveryVersion() {
        var words = List.of("zuivel", " Kaas\t", "zuivel", "", "\uD83E\uDDC0 'a' \"b\"", "ключ");
        var waits = byProject(APPLE, 2, proposed(1, 11, 1, content("one", IN_APPLE), words));
        var inForce = byOwner(3, proposed(2, 21, 1, content("two", EVERYWHERE), words.reversed()));
        var yes = byOwner(4, approved(21));
        var history = List.of(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))), waits, inForce, yes);
        history.forEach(this::write);
        reopen();

        assertHistory(history);
        assertRules(new Rule(rule(1), List.of(seenByOwner(waits, State.WAITING, Optional.empty(), Optional.empty()))),
                new Rule(rule(2), List.of(seenByOwner(inForce, State.IN_FORCE, yes(yes), Optional.empty()))));
        store.ask(new Owner(ALICE), view -> {
            var waiting = new ArrayList<Rule>();
            view.waiting(waiting::add);
            for (var rules : List.of(waiting, view.rule(rule(1)).stream().toList(),
                    view.now(rule(1)).stream().toList(), view.version(version(11)).stream().toList())) {
                assertEquals(words, rules.getFirst().versions().getFirst().searchWords(), "the words of rule 1");
            }
            assertEquals(words.reversed(), view.approved().getFirst().versions().getFirst().searchWords(),
                    "the words of rule 2");
            return null;
        });
        assertParts();
    }

    private static final SourceKey NOTES =
            new SourceKey("notes", "https://example.org/notes.git", "main", "docs", Optional.empty());

    /** issue 32, criterion 1: every answer to the owner that has a version says what it was made from. */
    @Test
    void whatAVersionWasMadeFromComesBackWithItInEveryState() {
        var renamed = new SourceKey("renamed", NOTES.address(), NOTES.branch(), NOTES.folder(), NOTES.project());
        store.change(NOTES, changes -> {
            changes.noticed(at(1), entry(1, 7));
            changes.noticed(at(1), entry(2, 7));
            return null;
        });
        store.change(renamed, changes -> {
            changes.noticed(at(1), entry(3, 7));
            changes.noticed(at(1), entry(4, 8));
            return null;
        });
        var seven = record(renamed, 7);
        var eight = record(NOTES, 8);
        var inForce = byProject(APPLE, 2, proposed(1, 11, 1, content("one", IN_APPLE), seven));
        var yes = byOwner(3, approved(11));
        var ended = byOwner(4, proposed(1, 12, 2, content("one again", IN_APPLE), eight));
        var waits = byOwner(5, new Act.Proposed(rule(1), version(13), 3, content("one, later", IN_APPLE),
                Optional.of(version(12)), List.of("first"), List.of(seven)));
        var rejected = byProject(APPLE, 6, proposed(2, 21, 1, content("two", EVERYWHERE), eight));
        var no = byOwner(7, new Act.Rejected(version(21)));
        var without = byProject(APPLE, 8, proposed(3, 31, 1, content("three", IN_APPLE)));
        var history = List.of(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))), inForce, yes, ended,
                waits, rejected, no, without);
        history.forEach(this::write);
        reopen();

        assertHistory(history);
        assertRules(
                new Rule(rule(1), List.of(seenByOwner(inForce, State.IN_FORCE, yes(yes), Optional.empty()),
                        seenByOwner(ended, State.OUTDATED, Optional.empty(), Optional.empty()),
                        seenByOwner(waits, State.WAITING, Optional.empty(), Optional.empty()))),
                new Rule(rule(2), List.of(seenByOwner(rejected, State.REJECTED, no(no), Optional.empty()))),
                new Rule(rule(3), List.of(seenByOwner(without, State.WAITING, Optional.empty(), Optional.empty()))));
        assertParts();
    }

    @Test
    void aVersionMadeFromSeveralRecordsNamesEach() {
        var items = new Item[] {record(NOTES, 3), record(NOTES, 1), record(NOTES, 2)};
        store.change(NOTES, changes -> {
            List.of(1, 2, 3).forEach(number -> changes.noticed(at(1), entry(number, number)));
            return null;
        });
        write(byOwner(1, proposed(1, 11, 1, content("one", EVERYWHERE), items)));
        reopen();

        var rule = store.ask(new Owner(ALICE), view -> view.rule(rule(1))).orElseThrow();
        var madeFrom = rule.versions().getFirst().madeFrom();
        assertEquals(Set.of(items), Set.copyOf(madeFrom), "what the version was made from, in any order");
        assertEquals(items.length, madeFrom.size(), "each record once");
    }

    @Test
    @Tag("search")
    void aChangeFindsWhatItHasAddedAndAChangeThatThrowsLeavesNothingToFind() {
        makeApplePrivateAndBananaPublic();
        var thrown = new Error("thrown by the function");
        assertSame(thrown, assertThrows(Error.class, () -> store.change(APPLE, changes -> {
            changes.propose(at(3), ROBOT, proposed(1, 11, 1, content(SPICES, IN_APPLE)));
            assertEquals(1, changes.alike(SPICES, NO_RULE, 10).size(), "a change does not find what it added");
            throw thrown;
        })));
        assertFound(SPICES, List.of(), List.of());
        write(byProject(APPLE, 4, proposed(1, 11, 1, content(SPICES, IN_APPLE))));
        assertFound(SPICES, List.of(11), List.of(), rule(1));
        store.close();
        store = place.get();
        assertFound(SPICES, List.of(11), List.of(), rule(1));
    }

    private void makeApplePrivateAndBananaPublic() {
        write(byOwner(1, new Act.ProjectMade(project(APPLE, "Apple", false))));
        write(byOwner(2, new Act.ProjectMade(project(BANANA, "Banana", true))));
    }

    /** The versions that apple and banana find, and the rules that the owner finds, in any order. */
    private void assertFound(String question, List<Integer> apple, List<Integer> banana, RuleId... owner) {
        assertEquals(versions(apple), Set.copyOf(alike(APPLE, question)), "what apple finds by: " + question);
        assertEquals(versions(banana), Set.copyOf(alike(BANANA, question)), "what banana finds by: " + question);
        assertEquals(Set.of(owner), Set.copyOf(find(question)), "what the owner finds by: " + question);
        assertParts();
    }

    private static Set<VersionId> versions(List<Integer> numbers) {
        return numbers.stream().map(Samples::version).collect(Collectors.toSet());
    }

    private List<VersionId> alike(ProjectId asker, String question) {
        return alike(asker, question, NO_RULE, 10);
    }

    private List<VersionId> alike(ProjectId asker, String question, RuleId without, int most) {
        return store.ask(asker, view -> view.alike(question, without, most)).stream()
                .map(rule -> rule.versions().getFirst().id()).toList();
    }

    private List<RuleId> find(String question) {
        return store.ask(new Owner(ALICE), view -> view.find(question));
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
                state, answer, permission, act.searchWords(), act.madeFrom());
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
        var rules = store.ask(new Owner(ALICE), OwnerView::rules).stream().map(Rule::id).toList();
        Function<ProjectView, List<VisibleRule>> all =
                view -> rules.stream().flatMap(rule -> view.rule(rule).stream()).toList();
        assertViewOf(id, "in a question", store.ask(id, all), expected);
        assertEquals(Optional.of(project), store.change(id, ProjectView::project),
                "project() of " + id.value() + " differs in a change");
        assertViewOf(id, "in a change", store.change(id, all::apply), expected);
        assertParts();
    }

    /** Every question about some of the versions, in a question and in a change. */
    private void assertParts() {
        var parts = store.ask(new Owner(ALICE), view -> new Parts(view.rules(), view.history()));
        Function<OwnerView, Object> ofTheOwner = view -> {
            parts.assertOwner(view);
            return null;
        };
        store.ask(new Owner(ALICE), ofTheOwner);
        store.change(new Owner(ALICE), ofTheOwner::apply);
        for (var project : List.of(APPLE, BANANA, new ProjectId("cherry"))) {
            Function<ProjectView, Object> ofAProject = view -> {
                parts.assertProject(project, view);
                return null;
            };
            store.ask(project, ofAProject);
            store.change(project, ofAProject::apply);
        }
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
                            other.onlyForAsker(), other.firstProposedByAsker(), other.everInForce(),
                            other.newestOfAsker()))
                    .findFirst().orElseThrow();
            assertEquals(rule, found, view + " differs for rule " + rule.id().value());
        }
    }
}
