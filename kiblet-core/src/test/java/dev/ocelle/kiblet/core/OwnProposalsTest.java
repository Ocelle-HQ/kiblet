// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.NO_RULE;
import static dev.ocelle.kiblet.core.DeskFixture.NO_VERSION;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.against;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.kinds;
import static dev.ocelle.kiblet.core.DeskFixture.part;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static dev.ocelle.kiblet.core.DeskFixture.withKinds;
import static dev.ocelle.kiblet.core.ProposalState.APPROVED;
import static dev.ocelle.kiblet.core.ProposalState.ENDED;
import static dev.ocelle.kiblet.core.ProposalState.REJECTED;
import static dev.ocelle.kiblet.core.ProposalState.WAITING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Sections 2 and 3 of the contract {@code kitty-specs/kiblet-agents-01MB0V5J/contracts/proposals.md}. */
class OwnProposalsTest {

    private static final Link SOURCE = new Link.ComesFrom("the handbook");
    private static final Content X = content("x", IN_APPLE);
    private static final Content Y = content("y", IN_APPLE);

    /** What the limit was asked. */
    private final List<Object> asked = new ArrayList<>();
    private final Limit limit = (by, rule) -> asked.add(List.of(by, rule));

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;
    private final ProjectDesk apple = desks.apple;

    // Section 2: the state

    @Test
    void aPrivateProjectSeesHowItsProposalsStand() {
        apple.proposeRule(content("waits", IN_APPLE));
        desks.yes(apple.proposeRule(content("in force", EVERYWHERE)));
        owner.no(apple.proposeRule(content("rejected", IN_APPLE)).version());
        owner.proposeVersion(apple.proposeRule(content("outdated", IN_APPLE)).rule(), Y);
        desks.inForce(desks.yes(apple.proposeRule(content("replaced", IN_APPLE))), "newer", IN_APPLE);
        owner.withdraw(desks.yes(apple.proposeRule(content("withdrawn", IN_APPLE))).version());

        assertEquals(List.of("waits WAITING", "in force APPROVED", "rejected REJECTED", "outdated ENDED",
                "replaced ENDED", "withdrawn ENDED"), states(desks));
    }

    @Test
    void aPublicProjectCannotTellAHiddenYesOrAHiddenWithdrawalFromWaiting() {
        var waits = learned(_ -> { });

        assertEquals(List.of("x WAITING", "links to x WAITING"), states(waits));
        assertEquals(List.of(List.of(), List.of()), apple(waits).stream().map(own -> own.content().links()).toList());
        assertSameLearned(waits, learned(twin -> twin.yes(first(twin))));
        assertSameLearned(waits, learned(twin -> twin.owner.withdraw(twin.yes(first(twin)).version())));
        assertSameLearned(waits, learned(twin -> twin.inForce(twin.yes(first(twin)), "newer", IN_APPLE)));
    }

    /** A public project with two proposals, of which the second links to the first, after something hidden. */
    private static DeskFixture learned(Consumer<DeskFixture> hidden) {
        var twin = new DeskFixture();
        var secret = twin.inForce("secret", IN_APPLE);
        twin.setPublic(APPLE, true);
        var first = twin.apple.proposeRule(content("x", IN_APPLE, SOURCE));
        twin.apple.proposeRule(content("links to x", IN_APPLE, against(first), part(first)));
        hidden.accept(twin);
        assertEquals(State.IN_FORCE, twin.state(secret));
        return twin;
    }

    private static Proposal first(DeskFixture twin) {
        var first = twin.apple.proposals().getFirst();
        return new Proposal(first.rule(), first.version(), first.number());
    }

    private static List<OwnProposal> apple(DeskFixture twin) {
        return twin.apple.proposals();
    }

    private static void assertSameLearned(DeskFixture one, DeskFixture other) {
        assertEquals(apple(one), apple(other));
        assertEquals(one.apple.proposeRule(X), other.apple.proposeRule(X));
        for (var twin : List.of(one, other)) {
            var again = twin.apple.proposeRule(content(" x ", IN_APPLE), (_, _) -> { });
            assertEquals(apple(twin).getFirst(), again);
            assertEquals(again, twin.apple.proposeVersion(again.rule(), content("x", IN_APPLE, SOURCE), (_, _) -> { }));
        }
    }

    @Test
    void aPublicProjectSeesAYesWithThePermission() {
        desks.setPublic(APPLE, true);
        var rule = desks.yes(apple.proposeRule(X));
        assertEquals(List.of("x WAITING"), states(desks));

        desks.released(rule);
        assertEquals(List.of("x APPROVED"), states(desks));

        owner.withdraw(rule.version());
        assertEquals(List.of("x ENDED"), states(desks));
    }

    @Test
    void aPublicProposalHasEndedOnceTheProjectCanKnowOfAVersionInForce() {
        desks.setPublic(APPLE, true);
        var rule = desks.yes(apple.proposeRule(X));
        var newer = desks.inForce(rule, "newer", IN_APPLE);
        assertEquals(List.of("x WAITING"), states(desks));

        desks.released(newer);
        assertEquals(List.of("x ENDED"), states(desks));
        owner.withdraw(newer.version());
        assertEquals(List.of("x ENDED"), states(desks));

        // The project knew an older version of this rule before the hidden yes.
        var given = desks.released(desks.inForce("given", IN_APPLE));
        desks.yes(apple.proposeVersion(given.rule(), Y));
        assertEquals(List.of("x ENDED", "y ENDED"), states(desks));
    }

    // The list

    @Test
    void theListHasTheNewestProposalOfTheProjectForEachRule() {
        var given = desks.inForce("given", IN_APPLE);
        apple.proposeVersion(given.rule(), content("2 by apple", IN_APPLE));
        var newest = apple.proposeVersion(given.rule(), content("3 by apple", IN_APPLE));
        owner.proposeVersion(given.rule(), content("4 by the owner", IN_APPLE));
        owner.proposeRule(X);
        desks.banana.proposeRule(content("by banana", EVERYWHERE));

        assertEquals(List.of(new OwnProposal(given.rule(), newest.version(), 3, content("3 by apple", IN_APPLE),
                ENDED, false)), apple.proposals());
    }

    @Test
    void theListIsSortedByStateThenPriorityThenRule() {
        owner.no(apple.proposeRule(content("rejected", IN_APPLE)).version());
        owner.withdraw(desks.yes(apple.proposeRule(content("ended", IN_APPLE))).version());
        desks.yes(apple.proposeRule(content("approved", IN_APPLE)));
        apple.proposeRule(new Content("low", "because", Priority.P2, IN_APPLE, Set.of(), Set.of(), List.of()));
        apple.proposeRule(content("high", IN_APPLE));
        apple.proposeRule(content("also high", IN_APPLE));

        assertEquals(List.of("high WAITING", "also high WAITING", "low WAITING", "approved APPROVED",
                "rejected REJECTED", "ended ENDED"), states(desks));
    }

    /** The one with the hidden yes is older, so an order by the stored state would show it. */
    @Test
    void theOrderOfAPublicProjectFollowsTheStateAsShown() {
        desks.setPublic(APPLE, true);
        var older = apple.proposeRule(X);
        apple.proposeRule(Y);
        desks.yes(older);

        assertEquals(List.of("x WAITING", "y WAITING"), states(desks));
    }

    @Test
    void aPublicProjectGetsNoSourceAndNoHiddenLink() {
        var released = desks.released(desks.inForce("released", IN_APPLE));
        var other = desks.released(desks.inForce("other", IN_APPLE));
        desks.setPublic(APPLE, true);
        var linked = content("linked", IN_APPLE, SOURCE, against(released), part(other), against(other));
        var stored = apple.proposeRule(linked, limit);

        assertEquals(List.of(against(released), part(other), against(other)), stored.content().links());
        owner.withdraw(other.version());
        assertEquals(List.of(against(released), part(other)), onlyLinks());
        assertEquals(onlyLinks(), apple.proposeRule(linked, limit).content().links());
        assertEquals(onlyLinks(), apple.proposeVersion(stored.rule(), linked, limit).content().links());

        desks.setPublic(APPLE, false);
        assertEquals(List.of(SOURCE, against(released), part(other)), onlyLinks());
    }

    private List<Link> onlyLinks() {
        var all = apple.proposals();
        assertEquals(1, all.size());
        return all.getFirst().content().links();
    }

    @Test
    void whatWasProposedInPrivateIsNotListedInPublic() {
        apple.proposeRule(X);
        desks.setPublic(APPLE, true);
        assertEquals(List.of(), apple.proposals());
        apple.proposeRule(Y);
        assertEquals(List.of("y WAITING"), states(desks));

        desks.setPublic(APPLE, false);
        assertEquals(List.of("x WAITING", "y WAITING"), states(desks));
    }

    // Section 3: the table of sequences

    @Test
    void theSameAgainIsStoredOnce() {
        var first = apple.proposeRule(X, limit);

        assertEquals(new OwnProposal(first.rule(), first.version(), 1, X, WAITING, true), first);
        assertRepeat(first, WAITING, X);
        assertRepeat(first, WAITING, new Content("x", "another reason", Priority.P2, IN_APPLE, Set.of(), Set.of(),
                List.of(SOURCE, new Link.Contradicts(NO_RULE))));
        assertVersionRepeat(first, WAITING, first.rule(), X);
        assertEquals(new Proposal(first.rule(), first.version(), 1), apple.proposeRule(X));
        assertEquals(new Proposal(first.rule(), first.version(), 1), apple.proposeVersion(first.rule(), X));
        assertEquals(1, asked.size());
    }

    @Test
    void whatAPersonRejectedStaysRejected() {
        var first = apple.proposeRule(X, limit);
        owner.no(first.version());

        assertRepeat(first, REJECTED, X);
        assertVersionRepeat(first, REJECTED, first.rule(), X);
    }

    @Test
    void whatGotAYesIsTheRuleThatTheProjectGets() {
        var first = apple.proposeRule(X, limit);
        owner.yes(first.version());

        assertRepeat(first, APPROVED, X);
        assertVersionRepeat(first, APPROVED, first.rule(), X);
    }

    @Test
    void aRuleOfTheOwnerThatTheProjectGetsIsTheSameToo() {
        var given = desks.inForce("x", IN_APPLE, SOURCE);
        var asSeen = content("x", IN_APPLE, SOURCE);

        var again = assertStoresNothing(() -> apple.proposeRule(X, limit));
        assertEquals(new OwnProposal(given.rule(), given.version(), 1, asSeen, APPROVED, false), again);
        assertEquals(again, assertStoresNothing(() -> apple.proposeVersion(given.rule(), asSeen, limit)));
        assertEquals(List.of(), apple.proposals());
    }

    @Test
    void whatTheOwnerChangedHasEnded() {
        var first = apple.proposeRule(X, limit);
        var changed = desks.yes(owner.proposeVersion(first.rule(), Y));

        assertRepeat(first, ENDED, X);
        assertVersionRepeat(first, ENDED, first.rule(), X);
        assertEquals(State.IN_FORCE, desks.state(changed));
    }

    @Test
    void whatTheProjectItselfChangedHasEnded() {
        var first = apple.proposeRule(X, limit);
        apple.proposeVersion(first.rule(), Y, limit);

        assertRepeat(first, ENDED, X);
    }

    /** The project may no longer name the rule, but this is its own. */
    @Test
    void whatWasWithdrawnHasEnded() {
        var first = apple.proposeRule(X, limit);
        owner.yes(first.version());
        owner.withdraw(first.version());

        assertRepeat(first, ENDED, X);
        assertVersionRepeat(first, ENDED, first.rule(), X);
        desks.assertRefused(new Reason.UnknownRule(first.rule()), () -> apple.proposeVersion(first.rule(), Y, limit));
    }

    @Test
    void whatSomebodyElseProposedIsNotTheSame() {
        owner.proposeRule(X);
        owner.no(owner.proposeRule(X).version());
        assertStored(apple.proposeRule(X, limit), X);

        var everywhere = content("x", EVERYWHERE);
        desks.banana.proposeRule(everywhere);
        assertStored(apple.proposeRule(everywhere, limit), everywhere);

        var given = desks.inForce("given", IN_APPLE);
        owner.proposeVersion(given.rule(), Y);
        assertEquals(3, apple.proposeVersion(given.rule(), Y, limit).number());
        assertEquals(3, asked.size());
    }

    @Test
    void whatWasProposedInPrivateIsNotTheSameInPublic() {
        var given = desks.released(desks.inForce("given", IN_APPLE));
        var first = apple.proposeRule(X, limit);
        apple.proposeVersion(given.rule(), Y, limit);
        desks.setPublic(APPLE, true);

        assertStored(apple.proposeRule(X, limit), X);
        assertEquals(3, apple.proposeVersion(given.rule(), Y, limit).number());
        desks.assertUnknownRule(first.rule(), rule -> () -> apple.proposeVersion(rule, X, limit));
    }

    @Test
    void aRuleThatAPublicProjectDoesNotGetIsNotTheSame() {
        var hidden = desks.inForce("x", IN_APPLE);
        desks.setPublic(APPLE, true);

        desks.assertUnknownRule(hidden.rule(), rule -> () -> apple.proposeVersion(rule, X, limit));
        assertStored(apple.proposeRule(X, limit), X);
    }

    /** The answer says neither that there is a source nor that there is another link. */
    @Test
    void aRepeatDoesNotConfirmAGuessOfWhatWasLeftOut() {
        var secret = desks.inForce("secret", IN_APPLE);
        var rule = desks.released(desks.inForce("x", IN_APPLE, SOURCE, against(secret)));
        desks.setPublic(APPLE, true);

        for (var guess : List.of(X, content("x", IN_APPLE, SOURCE), content("x", IN_APPLE, against(secret)))) {
            assertEquals(new OwnProposal(rule.rule(), rule.version(), 1, X, APPROVED, false),
                    assertStoresNothing(() -> apple.proposeRule(guess, limit)));
        }
        desks.assertRefused(new Reason.UnknownRule(secret.rule()),
                () -> apple.proposeVersion(rule.rule(), content("x", IN_APPLE, SOURCE, against(secret)), limit));
        assertEquals(2, apple.proposeVersion(rule.rule(), content("x", IN_APPLE, SOURCE), limit).number());
    }

    @Test
    void twentyAtOnceAreStoredOnce() throws Exception {
        var before = owner.history().size();
        List<OwnProposal> answers = new ArrayList<>();
        try (var threads = Executors.newFixedThreadPool(20)) {
            Callable<OwnProposal> propose = () -> apple.proposeRule(X, limit);
            for (var answer : threads.invokeAll(IntStream.range(0, 20).mapToObj(_ -> propose).toList())) {
                answers.add(answer.get());
            }
        }

        assertEquals(before + 1, owner.history().size());
        assertEquals(1, asked.size());
        assertEquals(1, answers.stream().filter(OwnProposal::stored).count());
        assertEquals(1, answers.stream().map(OwnProposal::version).distinct().count());
    }

    // What is compared

    @Test
    void lineEndsAndSpaceAroundTextAndReasonDoNotCount() {
        var plain = withReason("one\ntwo", "why\nnot");
        var written = withReason(" \tone\r\ntwo\r\n", "\nwhy\r\nnot ");

        var first = apple.proposeRule(plain, limit);
        assertRepeat(first, WAITING, written);
        assertVersionRepeat(first, WAITING, first.rule(), written);

        var second = apple.proposeVersion(first.rule(), withReason(" y\r\nz ", " a\r\nb "), limit);
        assertEquals(" y\r\nz ", second.content().text());
        assertVersionRepeat(second, WAITING, first.rule(), withReason("y\nz", "a\nb"));
        assertRepeat(second, WAITING, withReason("y\nz", "other"));
    }

    @Test
    void everythingElseCounts() {
        var paths = List.of("a", "b", "c");
        var base = new Content("one two", "why not", Priority.P0, IN_APPLE, kinds("build"), Set.of("a", "b"),
                List.of(SOURCE));
        var rule = apple.proposeRule(base, limit).rule();
        assertFalse(apple.proposeVersion(rule, new Content("one two", "why not", Priority.P0, IN_APPLE,
                kinds("build"), Set.copyOf(List.of("b", "a")), List.of(SOURCE)), limit).stored());

        var number = 1;
        for (var other : List.of(
                new Content("one  two", "why not", Priority.P0, IN_APPLE, base.kinds(), base.paths(), base.links()),
                new Content("one two", "why  not", Priority.P0, IN_APPLE, base.kinds(), base.paths(), base.links()),
                new Content("one two", "why not", Priority.P2, IN_APPLE, base.kinds(), base.paths(), base.links()),
                withKinds(base, "docs"),
                new Content("one two", "why not", Priority.P0, IN_APPLE, base.kinds(), Set.copyOf(paths),
                        base.links()),
                new Content("one two", "why not", Priority.P0, IN_APPLE, base.kinds(), base.paths(), List.of()))) {
            number++;
            assertEquals(number, apple.proposeVersion(rule, other, limit).number());
        }

        for (var other : List.of(
                new Content("One two", "why not", Priority.P0, IN_APPLE, base.kinds(), base.paths(), List.of()),
                new Content("one two", "why not", Priority.P0, EVERYWHERE, base.kinds(), base.paths(), List.of()),
                withKinds(base),
                new Content("one two", "why not", Priority.P0, IN_APPLE, base.kinds(), Set.of(), List.of()))) {
            assertTrue(apple.proposeRule(other, limit).stored(), other.toString());
        }
    }

    @Test
    void ofSeveralThatAreTheSameTheMostUsefulIsGiven() {
        // Each new rule has a smaller identifier than the one before.
        var last = new long[] {1_000};
        var desk = new Kiblet(new MemoryStore(), () -> NOW, () -> new UUID(1, --last[0]));
        var person = desk.forOwner(DeskFixture.ALICE);
        person.makeProject(APPLE, "Apple", Set.of());
        var project = desk.forProject(APPLE, ROBOT);

        var ended = project.proposeRule(withReason("x", "1"));
        var alsoEnded = project.proposeVersion(ended.rule(), withReason("x", "2"));
        project.proposeVersion(ended.rule(), Y);
        assertEquals(alsoEnded, project.proposeRule(X));

        var laterEnded = asSecondVersion(project, "p");
        project.proposeVersion(laterEnded.rule(), content("q", IN_APPLE));
        assertEquals(laterEnded, project.proposeRule(X));

        var rejected = asSecondVersion(project, "r");
        person.no(rejected.version());
        assertEquals(rejected, project.proposeRule(X));

        var waiting = asSecondVersion(project, "s");
        assertEquals(waiting, project.proposeRule(X));

        var given = person.proposeRule(X);
        person.yes(given.version());
        assertEquals(given, project.proposeRule(X));
    }

    /** So the same text waits although a rule with it is there already. */
    private static Proposal asSecondVersion(ProjectDesk project, String firstText) {
        return project.proposeVersion(project.proposeRule(content(firstText, IN_APPLE)).rule(), X);
    }

    // The limit

    @Test
    void theLimitIsAskedOnceForWhatIsStored() {
        var rule = apple.proposeRule(X, limit).rule();
        apple.proposeVersion(rule, Y, limit);

        assertEquals(List.of(List.of(ROBOT, Optional.empty()), List.of(ROBOT, Optional.of(rule))), asked);
    }

    @Test
    void theLimitIsNotAskedForARefusal() {
        var own = apple.proposeRule(X).rule();
        var everywhere = desks.inForce("everywhere", EVERYWHERE);
        var waiting = apple.proposeRule(Y);

        desks.assertRefused(new Reason.Blank(Reason.Field.TEXT),
                () -> apple.proposeRule(content(" ", IN_APPLE), limit));
        desks.assertRefused(new Reason.ReachNotAllowed(), () -> apple.proposeRule(content("a", IN_BANANA), limit));
        desks.assertRefused(new Reason.ReachNotAllowed(),
                () -> apple.proposeVersion(own, content("a", EVERYWHERE), limit));
        desks.assertUnknownRule(NO_RULE, rule -> () -> apple.proposeVersion(rule, X, limit));
        desks.assertRefused(new Reason.NewVersionsFromOwner(),
                () -> apple.proposeVersion(everywhere.rule(), X, limit));
        desks.assertUnknownVersion(NO_VERSION,
                version -> () -> apple.proposeRule(content("a", IN_APPLE, whole(version)), limit));
        desks.assertRefused(new Reason.UnknownKinds(kinds("build", "docs")),
                () -> apple.proposeRule(withKinds(content("a", IN_APPLE), "paint"), limit));
        desks.assertRefused(new Reason.NotInForce(waiting.version()),
                () -> apple.proposeVersion(own, content("a", IN_APPLE, whole(waiting)), limit));
        assertEquals(List.of(), asked);
    }

    @Test
    void whatTheLimitThrowsStopsTheProposal() {
        var ids = new int[1];
        var store = new MemoryStore();
        var known = new DeskFixture(store);
        var own = known.apple.proposeRule(X);
        var desk = new Kiblet(store, () -> NOW, () -> new UUID(2, ++ids[0])).forProject(APPLE, ROBOT);
        var full = new IllegalStateException("full");
        Limit reached = (_, _) -> {
            throw full;
        };
        var before = known.owner.history();
        var rule = own.rule();

        assertSame(full, assertThrows(IllegalStateException.class, () -> desk.proposeRule(Y, reached)));
        assertSame(full, assertThrows(IllegalStateException.class,
                () -> desk.proposeVersion(rule, Y, reached)));

        assertEquals(before, known.owner.history());
        assertEquals(0, ids[0], "identifiers taken");
        assertEquals(own.version(), desk.proposeRule(X, reached).version(), "a repeat");
        assertEquals(own.version(), desk.proposeVersion(own.rule(), X, reached).version(), "a repeat");
    }

    // What is not approved

    private static final int MOST = 5_000_000;
    private static final Reason FULL = new Reason.TooMuchNotApproved(MOST);

    /** Stores one long proposal as if the project had stored many. */
    private static Proposal fill(MemoryStore store, ProjectId project, int chars, Reach reach) {
        var act = new Act.Proposed(new RuleId(UUID.randomUUID()), new VersionId(UUID.randomUUID()), 1,
                content("x".repeat(chars - "because".length()), reach), Optional.empty());
        store.change(project, changes -> {
            changes.propose(NOW, ROBOT, act);
            return null;
        });
        return new Proposal(act.rule(), act.version(), 1);
    }

    @Test
    void aProjectStoresOnlySoMuchThatIsNotApproved() {
        var store = new MemoryStore();
        var full = new DeskFixture(store);
        var emoji = "\uD83D\uDE00";
        var last = new Content("a", "b", Priority.P0, IN_APPLE, kinds("docs"), Set.of("src"),
                List.of(new Link.ComesFrom(emoji)));
        var longer = new Content("a", "b", Priority.P0, IN_APPLE, kinds("docs"), Set.of("src"),
                List.of(new Link.ComesFrom(emoji + "c")));
        fill(store, APPLE, MOST - 11, EVERYWHERE);

        full.assertRefused(FULL, () -> full.apple.proposeRule(longer, limit));
        assertEquals(List.of(), asked);
        var stored = full.apple.proposeRule(last, limit);
        assertTrue(stored.stored());

        full.assertRefused(FULL, () -> full.apple.proposeRule(X));
        full.assertRefused(FULL, () -> full.apple.proposeVersion(stored.rule(), X, limit));
        assertEquals(1, asked.size());
        assertEquals(stored.version(), full.apple.proposeRule(last).version(), "a repeat");
        full.assertRefused(new Reason.UnknownKinds(kinds("build", "docs")),
                () -> full.apple.proposeRule(withKinds(X, "paint")));
        full.assertUnknownVersion(NO_VERSION, id -> () -> full.apple.proposeVersion(stored.rule(),
                content("x", IN_APPLE, whole(id))));
    }

    @Test
    void onlyAnApprovalMakesRoom() {
        var store = new MemoryStore();
        var full = new DeskFixture(store);
        var proposal = fill(store, APPLE, MOST, IN_APPLE);
        full.assertRefused(FULL, () -> full.apple.proposeRule(X));

        full.yes(proposal);
        var version = full.apple.proposeVersion(proposal.rule(), X);
        full.inForce(proposal, "newer", IN_APPLE);
        assertEquals(State.OUTDATED, full.state(version));
        full.assertRefused(FULL, () -> full.apple.proposeRule(Y));

        full.owner.withdraw(full.owner.rule(proposal.rule()).versions().getLast().id());
        full.assertRefused(FULL, () -> full.apple.proposeRule(Y));
    }

    @Test
    void aRejectionOrANewerVersionMakesNoRoom() {
        for (var next : List.<BiConsumer<DeskFixture, Proposal>>of((full, own) -> full.owner.no(own.version()),
                (full, own) -> full.owner.proposeVersion(own.rule(), Y))) {
            var store = new MemoryStore();
            var full = new DeskFixture(store);
            next.accept(full, fill(store, APPLE, MOST, IN_APPLE));

            full.assertRefused(FULL, () -> full.apple.proposeRule(X));
        }
    }

    @Test
    void theOwnerIsNotLimited() {
        var store = new MemoryStore();
        var full = new DeskFixture(store);
        var proposal = fill(store, APPLE, MOST, IN_APPLE);

        full.yes(full.owner.proposeRule(X));
        full.inForce(proposal, "newer", IN_APPLE);
    }

    /** Each pair: whether the project has room is the same with something hidden and without it. */
    @Test
    void theRoomOfAProjectTellsNothingHidden() {
        for (var isPublic : List.of(false, true)) {
            assertSameRoom(isPublic, (full, store) -> fill(store, BANANA, MOST, EVERYWHERE));
            assertSameRoom(isPublic, (full, store) -> full.owner.no(fill(store, BANANA, MOST, IN_BANANA).version()));
            assertSameRoom(isPublic, (full, store) -> full.owner.proposeRule(content("a person's", IN_APPLE)));
        }
        assertSameRoom(true, (full, store) -> full.yes(first(full)));
        assertSameRoom(true, (full, store) -> full.owner.withdraw(full.yes(first(full)).version()));
    }

    private static void assertSameRoom(boolean isPublic, BiConsumer<DeskFixture, MemoryStore> hidden) {
        var store = new MemoryStore();
        var twin = new DeskFixture(store);
        twin.setPublic(APPLE, isPublic);
        fill(store, APPLE, MOST - 9, EVERYWHERE);
        hidden.accept(twin, store);

        twin.assertRefused(FULL, () -> twin.apple.proposeRule(content("abc", IN_APPLE)));
        twin.apple.proposeRule(content("ab", IN_APPLE));
        twin.assertRefused(FULL, () -> twin.apple.proposeRule(X));
    }

    /** It starts afresh: what it proposed before is not its own as long as it is public. */
    @Test
    void whatWasProposedInPrivateTakesNoRoomInPublic() {
        var store = new MemoryStore();
        var full = new DeskFixture(store);
        fill(store, APPLE, MOST, IN_APPLE);

        full.setPublic(APPLE, true);
        full.apple.proposeRule(X);
        full.setPublic(APPLE, false);
        full.assertRefused(FULL, () -> full.apple.proposeRule(Y));
    }

    @Test
    void nothingMayBeMissing() {
        assertThrows(NullPointerException.class, () -> apple.proposeRule(X, null));
        assertThrows(NullPointerException.class, () -> apple.proposeVersion(NO_RULE, X, null));
    }

    // Small parts

    private static List<String> states(DeskFixture of) {
        return of.apple.proposals().stream().map(own -> own.content().text() + " " + own.state()).toList();
    }

    private static Content withReason(String text, String reason) {
        return new Content(text, reason, Priority.P0, IN_APPLE, Set.of(), Set.of(), List.of());
    }

    private void assertRepeat(OwnProposal first, ProposalState state, Content again) {
        assertEquals(new OwnProposal(first.rule(), first.version(), first.number(), first.content(), state, false),
                assertStoresNothing(() -> apple.proposeRule(again, limit)));
    }

    private void assertVersionRepeat(OwnProposal first, ProposalState state, RuleId rule, Content again) {
        assertEquals(new OwnProposal(first.rule(), first.version(), first.number(), first.content(), state, false),
                assertStoresNothing(() -> apple.proposeVersion(rule, again, limit)));
    }

    private OwnProposal assertStoresNothing(Supplier<OwnProposal> call) {
        var before = owner.history();
        var wasAsked = List.copyOf(asked);
        var answer = call.get();
        assertEquals(before, owner.history());
        assertEquals(wasAsked, asked, "the limit was asked");
        return answer;
    }

    private void assertStored(OwnProposal answer, Content content) {
        assertEquals(new OwnProposal(answer.rule(), answer.version(), 1, content, WAITING, true), answer);
        assertEquals(State.WAITING, desks.state(new Proposal(answer.rule(), answer.version(), 1)));
    }
}
