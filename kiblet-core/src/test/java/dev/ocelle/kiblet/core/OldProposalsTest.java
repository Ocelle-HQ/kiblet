// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.NO_RULE;
import static dev.ocelle.kiblet.core.DeskFixture.NO_VERSION;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.against;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.part;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** FR-001 to FR-005 of {@code kitty-specs/kiblet-old-proposals-01MB4SC5/spec.md}, and what each call asks the store. */
class OldProposalsTest {

    private static final Content X = content("x", IN_APPLE);
    private static final Content Y = content("y", IN_APPLE);

    private final MemoryStore store = new MemoryStore();
    private final DeskFixture desks = new DeskFixture(store);
    private final OwnerDesk owner = desks.owner;
    private final ProjectDesk apple = desks.apple;

    // What a call reads

    private static final Set<String> ABOUT_RULES =
            Set.of("rules", "approved", "waiting", "settled", "closedLike", "rule", "version", "alike",
                    "report");

    /** What the desk of the project asks about rules and about the report, whether the call is refused or not. */
    private List<String> asked(Consumer<ProjectDesk> call) {
        return asked(call, new RuleId(UUID.randomUUID()));
    }

    /** @param next what a rule gets that the call makes */
    private List<String> asked(Consumer<ProjectDesk> call, RuleId next) {
        var asked = new ArrayList<String>();
        var watched = WatchedStore.of(store, (question, arguments) -> {
            if (ABOUT_RULES.contains(question)) {
                asked.add(question + Arrays.toString(arguments));
            }
        });
        var ids = Stream.concat(Stream.of(next.value()), Stream.generate(UUID::randomUUID)).iterator();
        var desk = new Kiblet(watched, () -> NOW, ids::next).forProject(APPLE, ROBOT);
        try {
            call.accept(desk);
        } catch (Refused refused) {
            asked.add(refused.reason().getClass().getSimpleName());
        }
        return asked;
    }

    private static ProjectDesk desk(Store store) {
        return new Kiblet(store, () -> NOW, UUID::randomUUID).forProject(APPLE, ROBOT);
    }

    /** issue 18, criterion 1: nothing here can read a proposal of another project that nobody approved. */
    @Test
    void eachCallAsksOnlyForWhatItsAnswerNeeds() {
        var given = desks.inForce("given", IN_APPLE);
        var own = desks.yes(apple.proposeRule(content("own", IN_APPLE)));
        var waits = apple.proposeRule(content("waits", IN_APPLE));
        var theirs = desks.banana.proposeRule(content("theirs", EVERYWHERE));
        var request = ExceptionFixture.ask(apple, given, ExceptionFixture.CASE_1, "a");
        var approved = "approved[]";
        var waiting = "waiting[]";

        assertAsks(Set.of(approved), asked(ProjectDesk::rules));
        assertAsks(Set.of(approved), asked(desk -> desk.rulesFor(new Work(List.of(), List.of()))));
        assertAsks(Set.of(approved), asked(ProjectDesk::exceptions));
        assertAsks(Set.of(approved), asked(desk -> desk.exception(request)));
        for (var version : List.of(given.version(), waits.version(), theirs.version(), NO_VERSION)) {
            assertAsks(Set.of(approved, "version[" + version + "]"),
                    asked(desk -> ExceptionFixture.drift(desk, version, ExceptionFixture.SAME_PLACE)));
            assertAsks(Set.of(approved, "version[" + version + "]"), asked(desk -> desk.askException(version,
                    ExceptionFixture.SAME_PLACE, "b", ExceptionFixture.TEXTS, ExceptionFixture.NO_LIMIT)));
        }
        // One of the own versions had a yes.
        assertAsks(Set.of(approved, waiting, "settled[102]"), asked(ProjectDesk::proposals));

        var like = "closedLike[" + X.digest() + "]";
        // Only a proposal that is stored asks what may look alike.
        var rule = new RuleId(new UUID(0, 77));
        assertAsks(Set.of(approved, waiting, like, alike("x", rule)), asked(desk -> desk.proposeRule(X), rule));
        assertAsks(Set.of(approved, waiting, like), asked(desk -> desk.proposeRule(X)));
        var report = new EntryId(new UUID(9, 3));
        assertAsks(Set.of(approved, waiting, "closedLike[" + Y.digest() + "]", "report[[], " + report + "]",
                "UnknownReport"), asked(desk -> desk.proposeRule(Y, List.of(), (_, _) -> { }, Optional.of(report))));
        assertAsks(Set.of(approved, waiting, like),
                asked(desk -> desk.proposeRule(X, List.of(), (_, _) -> { }, Optional.of(report))));
        var linked = content("linked", IN_APPLE, against(given), new Link.Contradicts(NO_RULE), whole(own),
                part(given));
        assertAsks(Set.of(approved, waiting, "closedLike[" + linked.digest() + "]", "rule[" + NO_RULE + "]",
                "version[" + own.version() + "]", "version[" + given.version() + "]", "UnknownRule"),
                asked(desk -> desk.proposeRule(linked)));
        assertAsks(Set.of(approved, waiting, "rule[" + given.rule() + "]", "version[" + own.version() + "]",
                alike("next", given.rule())),
                asked(desk -> desk.proposeVersion(given.rule(), content("next", IN_APPLE, whole(own)))));
        assertAsks(Set.of(approved, waiting, "rule[" + theirs.rule() + "]", "UnknownRule"),
                asked(desk -> desk.proposeVersion(theirs.rule(), X)));
    }

    private static String alike(String question, RuleId without) {
        return "alike[" + question + ", " + without + ", 10]";
    }

    /** In any order, and each question once. */
    private static void assertAsks(Set<String> expected, List<String> asked) {
        assertEquals(expected, Set.copyOf(asked));
        assertEquals(expected.size(), asked.size(), asked::toString);
    }

    /** A store finds a closed proposal by a short digest, and two contents can have the same. */
    @Test
    void aClosedProposalWithTheSameDigestAndAnotherContentIsNoRepeat() {
        var closed = apple.proposeRule(Y);
        owner.no(closed.version());
        var confused = desk(WatchedStore.of(store, (question, arguments) -> {
            if (question.equals("closedLike")) {
                arguments[0] = Y.digest();
            }
        }));

        assertEquals(closed.version(), confused.proposeRule(Y).version());
        assertTrue(confused.proposeRule(X, List.of(), (_, _) -> { }).own().stored());
    }

    // Repeats of what is not loaded for any other call

    /** issue 18, criterion 2: one that waits, else one that was rejected, else one that has ended. */
    @Test
    void aRepeatOfAClosedProposalNamesTheSameOneAsBefore() {
        var ended = apple.proposeRule(X, List.of(), (_, _) -> { }).own();
        apple.proposeVersion(ended.rule(), Y);
        assertRepeat(ended, ProposalState.ENDED);

        var rejected = secondVersion("other", X);
        assertRepeat(rejected, ProposalState.WAITING);
        owner.no(rejected.version());
        assertRepeat(rejected, ProposalState.REJECTED);

        apple.proposeVersion(secondVersion("a third", X).rule(), Y);
        assertRepeat(rejected, ProposalState.REJECTED);
    }

    private OwnProposal secondVersion(String first, Content second) {
        return apple.proposeVersion(apple.proposeRule(content(first, IN_APPLE)).rule(), second, List.of(),
                (_, _) -> { }).own();
    }

    private void assertRepeat(OwnProposal first, ProposalState state) {
        var before = owner.history();
        var again = apple.proposeRule(content(" x\r\n", IN_APPLE), List.of(), (_, _) -> { }).own();
        assertEquals(new OwnProposal(first.rule(), first.version(), first.number(), X, state, false), again);
        assertEquals(before, owner.history());
    }

    @Test
    void aRejectedRuleForThisProjectGetsAnotherVersionAndOneForAllProjectsDoesNot() {
        var here = apple.proposeRule(X);
        var everywhere = apple.proposeRule(content("x", EVERYWHERE));
        owner.no(List.of(here.version(), everywhere.version()));

        assertEquals(2, apple.proposeVersion(here.rule(), Y).number());
        desks.assertRefused(new Reason.NewVersionsFromOwner(), () -> apple.proposeVersion(everywhere.rule(), Y));
    }

    // Room

    private static final int MOST = 5_000_000;
    private static final Reason FULL = new Reason.TooMuchNotApproved(MOST);

    /** Stores one long proposal, as if the project had stored many. */
    private Proposal fill(int chars, Reach reach) {
        var act = new Act.Proposed(new RuleId(UUID.randomUUID()), new VersionId(UUID.randomUUID()), 1,
                content("x".repeat(chars - "because".length()), reach), Optional.empty());
        store.change(APPLE, changes -> {
            changes.propose(NOW, ROBOT, act);
            return null;
        });
        return new Proposal(act.rule(), act.version(), 1);
    }

    /** With its reason, so many characters. */
    private static Content sized(int chars, Link... links) {
        return content("n".repeat(chars - "because".length()), IN_APPLE, links);
    }

    /** issue 18, criterion 3. */
    @Test
    void aFullProjectCanProposeAgainAfterANoToEverything() {
        var half = fill(MOST / 2, IN_APPLE);
        var other = fill(MOST / 2, EVERYWHERE);
        desks.assertRefused(FULL, () -> apple.proposeRule(X));

        owner.no(List.of(half.version(), other.version()));

        apple.proposeRule(X);
    }

    @Test
    void aWaitingVersionThatTheNewOneEndsCountsOnceAndStillCounts() {
        var waits = fill(MOST - 10, IN_APPLE);

        desks.assertRefused(FULL, () -> apple.proposeRule(sized(11, against(waits))));
        desks.assertRefused(FULL, () -> apple.proposeVersion(waits.rule(), sized(11)));
        assertEquals(2, apple.proposeVersion(waits.rule(), sized(10)).number());
        assertEquals(State.OUTDATED, desks.state(waits));
        apple.proposeRule(sized(MOST / 1_000));
    }

    @Test
    void aLinkToAWaitingRuleDoesNotCountItAgain() {
        var waits = fill(MOST - 10, IN_APPLE);

        apple.proposeRule(sized(10, against(waits)));
        desks.assertRefused(FULL, () -> apple.proposeRule(X));
    }

    /** The project is told that it waits, so it must not notice the room either. */
    @Test
    void aHiddenYesThatLooksWaitingTakesRoom() {
        desks.setPublic(APPLE, true);
        var hidden = desks.yes(fill(MOST - 10, EVERYWHERE));
        desks.assertRefused(FULL, () -> apple.proposeRule(sized(11)));
        apple.proposeRule(sized(10));

        owner.withdraw(hidden.version());
        desks.assertRefused(FULL, () -> apple.proposeRule(X));
        owner.setPublic(APPLE, false);
        apple.proposeRule(X);
    }

    // The list

    private int lastText;

    private List<OwnProposal> rejected(int count) {
        var all = IntStream.range(lastText, lastText += count).mapToObj(number ->
                apple.proposeRule(content("rejected " + number, IN_APPLE), List.of(), (_, _) -> { }).own()).toList();
        owner.no(all.stream().map(OwnProposal::version).toList());
        return all;
    }

    private static Set<RuleId> listed(OwnProposals list) {
        return Set.copyOf(list.newest().stream().map(OwnProposal::rule).toList());
    }

    private static Set<RuleId> rules(List<OwnProposal> proposals) {
        return Set.copyOf(proposals.stream().map(OwnProposal::rule).toList());
    }

    @Test
    void theListHasAHundredClosedOnesAndLeavesOutTheOneStoredFirst() {
        var first = rejected(1);
        var others = rejected(99);
        assertEquals(100, apple.proposals().newest().size());
        assertFalse(apple.proposals().someLeftOut());

        rejected(1);

        var cut = apple.proposals();
        assertTrue(cut.someLeftOut());
        assertEquals(100, cut.newest().size());
        assertFalse(listed(cut).contains(first.getFirst().rule()));
        assertTrue(listed(cut).containsAll(rules(others)));
    }

    @Test
    void whenAProposalWasAnsweredPlaysNoPartInTheCut() {
        var early = apple.proposeRule(X);
        var others = rejected(100);
        assertEquals(101, apple.proposals().newest().size());

        owner.no(early.version());

        assertEquals(rules(others), listed(apple.proposals()));
        assertTrue(apple.proposals().someLeftOut());
    }

    @Test
    void waitingAndApprovedOnesAreAlwaysListedAndDoNotCount() {
        var kept = new ArrayList<OwnProposal>();
        for (var time = 0; time < 2; time++) {
            kept.add(apple.proposeRule(content("waits " + time, IN_APPLE), List.of(), (_, _) -> { }).own());
            for (var number = 0; number < 3; number++) {
                kept.add(apple.proposeRule(content("approved " + time + number, IN_APPLE), List.of(),
                        (_, _) -> { }).own());
                owner.yes(kept.getLast().version());
            }
            if (time == 0) {
                kept.addAll(rejected(100));
            }
        }
        assertEquals(rules(kept), listed(apple.proposals()));
        assertFalse(apple.proposals().someLeftOut());

        var last = rejected(1);

        assertEquals(108, apple.proposals().newest().size());
        assertTrue(listed(apple.proposals()).containsAll(rules(last)));
        assertTrue(apple.proposals().someLeftOut());
    }

    /** What was approved once and has ended counts too, by when it was stored. */
    @Test
    void whatWasWithdrawnIsAmongTheClosedOnes() {
        var early = apple.proposeRule(X);
        desks.yes(new Proposal(early.rule(), early.version(), 1));
        owner.withdraw(early.version());
        rejected(99);
        assertEquals(100, apple.proposals().newest().size());

        rejected(1);

        assertFalse(listed(apple.proposals()).contains(early.rule()));
    }

    /** The two projects are told the same, so the list must be the same, whatever the order of the answers. */
    @Test
    void aHiddenYesThatShowsAsEndedIsCutAsOneWithoutAYes() {
        var lists = Stream.of(true, false).map(isApproved -> {
            var twin = new DeskFixture();
            twin.setPublic(APPLE, true);
            var given = twin.released(twin.inForce("given", IN_APPLE));
            var ended = twin.apple.proposeVersion(given.rule(), X);
            if (isApproved) {
                twin.yes(ended);
            } else {
                twin.owner.proposeVersion(given.rule(), Y);
            }
            assertEquals(List.of(ProposalState.ENDED),
                    twin.apple.proposals().newest().stream().map(OwnProposal::state).toList());
            var texts = new ArrayList<List<String>>();
            for (var number = 0; number < 101; number++) {
                twin.owner.no(twin.apple.proposeRule(content("rejected " + number, IN_APPLE)).version());
                var list = twin.apple.proposals();
                texts.add(Stream.concat(Stream.of("" + list.someLeftOut()),
                        list.newest().stream().map(own -> own.content().text() + own.state()).sorted()).toList());
            }
            return texts;
        }).toList();

        assertEquals(lists.getFirst(), lists.getLast());
        assertTrue(lists.getFirst().get(98).contains("xENDED"));
        assertFalse(lists.getFirst().get(99).contains("xENDED"));
    }

    /** Its older proposal is approved, and would else look like the newest one. */
    @Test
    void aRuleWhoseNewestProposalIsCutHasNoLine() {
        var rule = desks.yes(apple.proposeRule(X));
        owner.no(apple.proposeVersion(rule.rule(), Y).version());
        rejected(99);
        assertTrue(listed(apple.proposals()).contains(rule.rule()));

        rejected(1);

        assertFalse(listed(apple.proposals()).contains(rule.rule()));

        // From here on the store does not give the newest one at all.
        rejected(3);

        assertFalse(listed(apple.proposals()).contains(rule.rule()));
        assertEquals(1, apple.rules().size());
    }

    // The versions of a rule

    private static final Reason TOO_MANY = new Reason.TooManyVersions();

    /** Versions from the given number up to 199, by turns of the project and of the owner, the last one waiting. */
    private void upTo199(RuleId rule, int from) {
        for (var number = from; number < 200; number++) {
            var next = content("version " + number, IN_APPLE);
            var version = number % 2 == 0 ? apple.proposeVersion(rule, next) : owner.proposeVersion(rule, next);
            assertEquals(number, version.number());
            if (number % 5 == 0) {
                owner.no(version.version());
            }
        }
    }

    @Test
    void anAgentAddsVersionsUpToTheTwoHundredthAndTheOwnerMore() {
        var rule = apple.proposeRule(X).rule();
        upTo199(rule, 2);
        assertEquals(200, apple.proposeVersion(rule, Y).number());

        desks.assertRefused(TOO_MANY, () -> apple.proposeVersion(rule, content("z", IN_APPLE)));
        // The repeat of one that waits, of one that has ended, and what comes before the check.
        assertEquals(200, apple.proposeVersion(rule, Y).number());
        assertEquals(1, apple.proposeVersion(rule, X).number());
        desks.assertUnknownRule(NO_RULE, id -> () -> apple.proposeVersion(id, content("z", IN_APPLE)));
        // It comes before the links.
        desks.assertRefused(TOO_MANY, () -> apple.proposeVersion(rule, content("z", IN_APPLE, whole(NO_VERSION))));
        assertEquals(1, apple.proposeRule(content("z", IN_APPLE)).number());

        assertEquals(201, owner.proposeVersion(rule, content("z", IN_APPLE)).number());
        desks.assertRefused(TOO_MANY, () -> apple.proposeVersion(rule, content("zz", IN_APPLE)));
    }

    /** The project cannot see any of the others, and is told no more than of its own. */
    @Test
    void aRuleThatThePersonWroteCountsTheSame() {
        var rule = desks.inForce("given", IN_APPLE).rule();
        for (var number = 2; number <= 200; number++) {
            owner.proposeVersion(rule, content("version " + number, IN_APPLE));
        }

        desks.assertRefused(TOO_MANY, () -> apple.proposeVersion(rule, X));
    }

    @Test
    void aRuleThatIsNotOnlyForTheProjectIsRefusedAsBeforeWithTwoHundredVersions() {
        var everywhere = desks.inForce("given", EVERYWHERE).rule();
        var theirs = owner.proposeRule(content("theirs", IN_BANANA)).rule();
        for (var number = 2; number <= 200; number++) {
            owner.proposeVersion(everywhere, content("version " + number, IN_APPLE));
            owner.proposeVersion(theirs, content("version " + number, IN_BANANA));
        }

        desks.assertRefused(new Reason.NewVersionsFromOwner(), () -> apple.proposeVersion(everywhere, X));
        desks.assertUnknownRule(theirs, id -> () -> apple.proposeVersion(id, X));
    }
}
