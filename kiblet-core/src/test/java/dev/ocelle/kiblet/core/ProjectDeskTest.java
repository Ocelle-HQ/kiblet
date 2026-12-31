// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.NOWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.NO_RULE;
import static dev.ocelle.kiblet.core.DeskFixture.NO_VERSION;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.against;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.kinds;
import static dev.ocelle.kiblet.core.DeskFixture.part;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static dev.ocelle.kiblet.core.DeskFixture.withKinds;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Reason.Field;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class ProjectDeskTest {

    private static final Reach IN_NOWHERE = new Reach.OneProject(NOWHERE);
    private static final Link SOURCE = new Link.ComesFrom("the handbook");

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;
    private final ProjectDesk apple = desks.apple;
    private int texts;

    // Questions

    @Test
    void aProjectReadsItself() {
        assertEquals(new Project(APPLE, "Apple", false, kinds("build", "docs")), apple.project());
    }

    @Test
    void anUnknownProjectGetsNothingAndProposesNothing() {
        // Rules for all projects and a reach that is refused too: that the project is unknown comes first.
        var store = new MemoryStore();
        var known = new DeskFixture(store);
        var rule = known.released(known.inForce("everywhere", EVERYWHERE));
        var nowhere = new Kiblet(store, () -> NOW, UUID::randomUUID).forProject(NOWHERE, ROBOT);
        var unknown = new Reason.UnknownProject(NOWHERE);

        known.assertRefused(unknown, nowhere::project);
        known.assertRefused(unknown, nowhere::rules);
        known.assertRefused(unknown, () -> nowhere.proposeRule(content("a", IN_APPLE)));
        known.assertRefused(unknown, () -> nowhere.proposeVersion(rule.rule(), content("a", IN_APPLE)));
        known.assertRefused(new Reason.Blank(Field.TEXT), () -> nowhere.proposeRule(content(" ", IN_APPLE)));
    }

    @Test
    void aProjectGetsItsRulesInForceAndThoseForAllProjects() {
        var own = desks.inForce("own", IN_APPLE);
        var everywhere = desks.inForce("everywhere", EVERYWHERE);
        desks.inForce("other", IN_BANANA);
        owner.proposeVersion(own.rule(), content("waiting", IN_APPLE));
        owner.no(owner.proposeRule(content("rejected", IN_APPLE)).version());
        owner.withdraw(desks.inForce("withdrawn", IN_APPLE).version());

        assertEquals(List.of(
                given(own, content("own", IN_APPLE)), given(everywhere, content("everywhere", EVERYWHERE))),
                apple.rules());
    }

    @Test
    void aRuleThatMovedAwayIsNoLongerGiven() {
        var first = desks.inForce("a", IN_APPLE);
        var second = desks.inForce(first, "a", IN_BANANA);

        assertEquals(List.of(), apple.rules());
        assertEquals(List.of(given(second, content("a", IN_BANANA))), desks.banana.rules());
    }

    @Test
    void rulesAreSortedByPriorityThenRule() {
        var low = desks.yes(owner.proposeRule(
                new Content("low", "because", Priority.P2, IN_APPLE, Set.of(), Set.of(), List.of())));
        var high = desks.inForce("high", IN_APPLE);
        var alsoHigh = desks.inForce("also high", EVERYWHERE);

        assertEquals(List.of(high.rule(), alsoHigh.rule(), low.rule()),
                apple.rules().stream().map(GivenRule::rule).toList());
    }

    @Test
    void aPublicProjectGetsOnlyWhatAPersonReleased() {
        var released = desks.released(desks.inForce("released", IN_APPLE));
        var everywhere = desks.released(desks.inForce("everywhere", EVERYWHERE));
        desks.inForce("not released", IN_APPLE);
        desks.inForce("not released", EVERYWHERE);
        desks.setPublic(APPLE, true);

        assertEquals(List.of(released.version(), everywhere.version()), givenVersions());

        var next = desks.inForce(released, "newer", IN_APPLE);
        assertEquals(List.of(everywhere.version()), givenVersions());
        desks.released(next);
        assertEquals(List.of(next.version(), everywhere.version()), givenVersions());

        desks.setPublic(APPLE, false);
        assertEquals(4, apple.rules().size());
    }

    private List<VersionId> givenVersions() {
        return apple.rules().stream().map(GivenRule::version).toList();
    }

    // Table 2: links

    @Test
    void onlyAPrivateProjectGetsTheSource() {
        var rule = desks.released(desks.inForce("a", IN_APPLE, SOURCE));

        assertEquals(List.of(SOURCE), linksOf(rule));
        desks.setPublic(APPLE, true);
        assertEquals(List.of(), linksOf(rule));
    }

    @Test
    void aContradictionIsGivenOnlyWithTheOtherRule() {
        var released = desks.released(desks.inForce("released", IN_APPLE));
        var notReleased = desks.inForce("not released", IN_APPLE);
        var waiting = owner.proposeRule(content("waiting", IN_APPLE));
        var withdrawn = desks.released(desks.inForce("withdrawn", IN_APPLE));
        owner.withdraw(withdrawn.version());
        var other = desks.released(desks.inForce("other", IN_BANANA));
        var rule = desks.released(desks.inForce("a", IN_APPLE,
                against(other), against(notReleased), against(withdrawn), against(released), against(waiting)));

        assertEquals(List.of(against(notReleased), against(released)), linksOf(rule));
        desks.setPublic(APPLE, true);
        assertEquals(List.of(against(released)), linksOf(rule));
    }

    @Test
    void aReplacedVersionIsGivenOnlyIfItIsOrWasInForceForTheProject() {
        var inForce = desks.inForce("in force", IN_APPLE);
        var released = desks.released(desks.inForce("released", IN_APPLE));
        var replaced = desks.released(desks.inForce("replaced", IN_APPLE));
        desks.inForce(replaced, "replaced, newer", IN_APPLE);
        var withdrawn = desks.inForce("withdrawn", EVERYWHERE);
        owner.withdraw(withdrawn.version());
        var rejected = owner.proposeRule(content("rejected", IN_APPLE));
        owner.no(rejected.version());
        var outdated = owner.proposeRule(content("outdated", IN_APPLE));
        var waiting = owner.proposeVersion(outdated.rule(), content("waiting", IN_APPLE));
        var other = desks.released(desks.inForce("other", IN_BANANA));
        var rule = desks.released(desks.inForce("a", IN_APPLE,
                part(inForce), part(released), part(replaced), part(withdrawn),
                part(rejected), part(outdated), part(waiting), part(other)));

        assertEquals(List.of(part(inForce), part(released), part(replaced), part(withdrawn)), linksOf(rule));
        desks.setPublic(APPLE, true);
        assertEquals(List.of(part(released), part(replaced)), linksOf(rule));
    }

    @Test
    void aWholeReplacementFollowsTheSameRule() {
        var old = desks.inForce("old", IN_APPLE);
        var released = desks.released(desks.inForce("released", IN_APPLE));
        var other = desks.released(desks.inForce("other", IN_BANANA));
        var rule = desks.released(desks.inForce("a", EVERYWHERE, whole(old), whole(other), whole(released)));

        assertEquals(List.of(whole(old), whole(released)), linksOf(rule));
        desks.setPublic(APPLE, true);
        assertEquals(List.of(whole(released)), linksOf(rule));
    }

    private List<Link> linksOf(Proposal rule) {
        return apple.rules().stream().filter(given -> given.version().equals(rule.version()))
                .findFirst().orElseThrow().content().links();
    }

    // Proposals: what the reply holds

    @Test
    void aProposalWaitsForTheOwner() {
        var first = apple.proposeRule(content("a", IN_APPLE, SOURCE));
        var second = apple.proposeVersion(first.rule(), content("b", IN_APPLE));

        assertEquals(new Proposal(first.rule(), first.version(), 1), first);
        assertEquals(new Proposal(first.rule(), second.version(), 2), second);
        assertEquals(new Version(second.version(), 2, content("b", IN_APPLE), ROBOT, NOW, Optional.of(APPLE),
                State.WAITING, Optional.empty(), Optional.empty()), desks.version(second));
        assertEquals(State.OUTDATED, desks.state(first));
        assertEquals(List.of(), apple.rules());
    }

    // Table 1, rows 3 and 4

    @Test
    void aNewRuleIsForThisProjectOrForAll() {
        // The other project exists or not, and other mistakes in the proposal: always the same refusal.
        for (var reach : List.of(IN_BANANA, IN_NOWHERE)) {
            desks.assertRefused(new Reason.ReachNotAllowed(), () -> apple.proposeRule(
                    withKinds(content("a", reach, whole(NO_VERSION)), "paint")));
        }
        assertEquals(1, apple.proposeRule(content("a", EVERYWHERE)).number());
        assertEquals(1, apple.proposeRule(content("a", IN_APPLE)).number());
    }

    @Test
    void aNewVersionIsForThisProjectAlone() {
        var own = apple.proposeRule(content("a", IN_APPLE));

        for (var reach : List.of(IN_BANANA, IN_NOWHERE, EVERYWHERE)) {
            for (var rule : List.of(own.rule(), NO_RULE)) {
                desks.assertRefused(new Reason.ReachNotAllowed(),
                        () -> apple.proposeVersion(rule, content("a", reach)));
            }
        }
    }

    // Table 1, rows 5 and 7a: which rules a project may name

    @Test
    void aRuleOfAnotherProjectIsUnknown() {
        assertRuleHidden(desks.inForce("other", IN_BANANA));
        assertRuleHidden(desks.banana.proposeRule(content("other", IN_BANANA)));
    }

    @Test
    void aRuleThatOnlySomeoneElseProposedIsUnknown() {
        assertRuleHidden(owner.proposeRule(content("waiting", IN_APPLE)));
        assertRuleHidden(owner.proposeRule(content("waiting", EVERYWHERE)));
        assertRuleHidden(desks.banana.proposeRule(content("waiting", EVERYWHERE)));
    }

    @Test
    void aRuleThatWasInForceAndIsNoLongerGivenIsUnknown() {
        var withdrawn = desks.yes(apple.proposeRule(content("withdrawn", IN_APPLE)));
        owner.withdraw(withdrawn.version());
        assertRuleHidden(withdrawn);

        var moved = desks.yes(apple.proposeRule(content("moved", IN_APPLE)));
        desks.inForce(moved, "moved", IN_BANANA);
        assertRuleHidden(moved);

        // In force only for the other project, but first proposed here.
        var movedBefore = apple.proposeRule(content("moved before", IN_APPLE));
        desks.inForce(movedBefore, "moved before", IN_BANANA);
        assertRuleHidden(movedBefore);
    }

    @Test
    void aPublicProjectMayNotNameItsOwnRuleWithoutAPermission() {
        var rule = desks.yes(apple.proposeRule(content("a", IN_APPLE)));
        desks.setPublic(APPLE, true);

        assertRuleHidden(rule);
        desks.released(rule);
        assertRuleKnown(rule);
    }

    @Test
    void aProjectMayNameARuleThatItGetsOrProposedFirst() {
        assertRuleKnown(desks.inForce("given", IN_APPLE));
        assertRuleKnown(apple.proposeRule(content("proposed", IN_APPLE)));

        var rejected = apple.proposeRule(content("rejected", IN_APPLE));
        owner.no(rejected.version());
        assertRuleKnown(rejected);

        desks.setPublic(APPLE, true);
        assertRuleKnown(apple.proposeRule(content("proposed in public", IN_APPLE)));
    }

    private void assertRuleHidden(Proposal hidden) {
        desks.assertUnknownRule(hidden.rule(), rule -> () -> apple.proposeVersion(rule, content(newText(), IN_APPLE)));
        desks.assertUnknownRule(hidden.rule(),
                rule -> () -> apple.proposeRule(content(newText(), IN_APPLE, new Link.Contradicts(rule))));
    }

    private void assertRuleKnown(Proposal known) {
        assertAccepted(1, () -> apple.proposeRule(content(newText(), IN_APPLE, against(known))));
        assertAccepted(known.number() + 1, () -> apple.proposeVersion(known.rule(), content(newText(), IN_APPLE)));
    }

    /** It is stored, so what it names was looked at. A repeat would be answered before that. */
    private void assertAccepted(int number, Supplier<Proposal> call) {
        var before = owner.history().size();
        assertEquals(number, call.get().number());
        assertEquals(before + 1, owner.history().size());
    }

    private String newText() {
        return "text " + ++texts;
    }

    /** The answer names this version, and nothing is stored. */
    private void assertRepeat(Proposal expected, Supplier<Proposal> call) {
        var before = owner.history();
        assertEquals(expected, call.get());
        assertEquals(before, owner.history());
    }

    // Table 1, row 6

    @Test
    void newVersionsOfARuleForAllProjectsComeFromTheOwner() {
        assertVersionsFromOwner(desks.inForce("given", EVERYWHERE));
        assertVersionsFromOwner(apple.proposeRule(content("proposed", EVERYWHERE)));
    }

    @Test
    void newVersionsOfARuleThatAppliedElsewhereComeFromTheOwner() {
        var fromBanana = desks.inForce("a", IN_BANANA);
        assertVersionsFromOwner(desks.inForce(fromBanana, "a", IN_APPLE));

        var fromEverywhere = desks.inForce("b", EVERYWHERE);
        assertVersionsFromOwner(desks.inForce(fromEverywhere, "b", IN_APPLE));

        var proposed = apple.proposeRule(content("c", IN_APPLE));
        owner.proposeVersion(proposed.rule(), content("c", IN_BANANA));
        assertVersionsFromOwner(proposed);
    }

    private void assertVersionsFromOwner(Proposal rule) {
        // Every later check would fail too.
        desks.assertRefused(new Reason.NewVersionsFromOwner(), () -> apple.proposeVersion(rule.rule(),
                withKinds(content("newer", IN_APPLE, new Link.Contradicts(NO_RULE), against(rule)), "paint")));
    }

    // Table 1, row 7b: which versions a project may name

    @Test
    void aVersionThatTheProjectDoesNotGetIsUnknown() {
        assertVersionHidden(desks.inForce("other", IN_BANANA));
        assertVersionHidden(owner.proposeRule(content("waiting", IN_APPLE)));

        var first = desks.inForce("a", IN_APPLE);
        desks.inForce(first, "b", IN_APPLE);
        var third = owner.proposeVersion(first.rule(), content("c", IN_APPLE));
        assertVersionHidden(first);
        assertVersionHidden(third);
    }

    @Test
    void aProjectMayNameAVersionThatItGets() {
        var rule = desks.inForce("a", EVERYWHERE);
        assertVersionKnown(rule);

        desks.setPublic(APPLE, true);
        assertVersionHidden(rule);
        desks.released(rule);
        assertVersionKnown(rule);
    }

    @Test
    void aProjectMayNameAVersionThatALinkItGetsNames() {
        var whole = desks.inForce("old", IN_APPLE);
        var part = desks.inForce("old in part", IN_APPLE);
        var other = desks.inForce("other", IN_BANANA);
        var rule = desks.released(desks.inForce("new", EVERYWHERE, whole(whole), part(part), whole(other)));
        owner.withdraw(part.version());

        assertVersionKnown(whole);
        assertVersionKnown(part);
        assertVersionHidden(other);

        // In public the links are gone, and so are their versions.
        desks.setPublic(APPLE, true);
        assertVersionHidden(whole);
        assertVersionHidden(part);
        assertVersionKnown(rule);

        desks.setPublic(APPLE, false);
        owner.withdraw(rule.version());
        assertVersionHidden(whole);
    }

    @Test
    void aProjectMayNameAVersionThatItProposed() {
        var first = apple.proposeRule(content("a", IN_APPLE));
        apple.proposeVersion(first.rule(), content("b", IN_APPLE));
        assertVersionKnown(first);

        var withdrawn = desks.yes(apple.proposeRule(content("withdrawn", IN_APPLE)));
        owner.withdraw(withdrawn.version());
        assertVersionKnown(withdrawn);

        // A project that becomes public starts afresh, and names a version only while it may name the rule.
        desks.setPublic(APPLE, true);
        assertVersionHidden(first);
        assertVersionHidden(withdrawn);
        var inPublic = apple.proposeRule(content("in public", IN_APPLE));
        assertVersionKnown(inPublic);
        desks.yes(inPublic);
        assertVersionHidden(inPublic);

        desks.setPublic(APPLE, false);
        for (var own : List.of(first, withdrawn, inPublic)) {
            assertVersionKnown(own);
        }
    }

    @Test
    void aProjectThatBecomesPublicStartsAfresh() {
        var waiting = apple.proposeRule(content("waiting", IN_APPLE));
        var rejected = apple.proposeRule(content("rejected", IN_APPLE));
        owner.no(rejected.version());
        var given = desks.released(desks.inForce("given", IN_APPLE));
        apple.proposeVersion(given.rule(), content("private plan", IN_APPLE));
        desks.setPublic(APPLE, true);

        assertRuleHidden(waiting);
        assertRuleHidden(rejected);
        // The waiting text from the private time is not confirmed; the one from now is.
        var again = apple.proposeVersion(given.rule(), content("private plan", IN_APPLE));
        assertEquals(3, again.number());
        assertRepeat(again, () -> apple.proposeVersion(given.rule(), content("private plan", IN_APPLE)));

        var inPublic = apple.proposeRule(content("in public", IN_APPLE));
        owner.changeProject(APPLE, "Green apple", kinds("docs"));
        assertRuleKnown(inPublic);

        // What it proposed in an earlier time in public is not its own either.
        desks.setPublic(APPLE, false);
        assertRuleKnown(waiting);
        desks.setPublic(APPLE, true);
        assertRuleHidden(inPublic);
        assertRuleHidden(waiting);
    }

    private void assertVersionHidden(Proposal hidden) {
        desks.assertUnknownVersion(hidden.version(),
                version -> () -> apple.proposeRule(content(newText(), IN_APPLE, part(version))));
        desks.assertUnknownVersion(hidden.version(),
                version -> () -> apple.proposeRule(content(newText(), EVERYWHERE, whole(version))));
    }

    private void assertVersionKnown(Proposal known) {
        assertAccepted(1, () -> apple.proposeRule(content(newText(), IN_APPLE, part(known))));
    }

    @Test
    void contradictionsAreCheckedBeforeReplacementsAndBothBeforeTheRest() {
        var own = desks.inForce("own", IN_APPLE);
        var links = List.of(whole(NO_VERSION), new Link.Contradicts(NO_RULE), against(own));

        desks.assertRefused(new Reason.UnknownRule(NO_RULE), () -> apple.proposeVersion(own.rule(),
                withKinds(content("a", IN_APPLE, links.toArray(Link[]::new)), "paint")));
        desks.assertRefused(new Reason.UnknownVersion(NO_VERSION), () -> apple.proposeVersion(own.rule(),
                withKinds(content("a", IN_APPLE, against(own), whole(NO_VERSION)), "paint")));
    }

    // Table 4 for a project

    @Test
    void theChecksForEveryoneFollowInTheirOrder() {
        var own = desks.inForce("own", IN_APPLE);
        var waiting = apple.proposeRule(content("waiting", IN_APPLE));

        desks.assertRefused(new Reason.OwnRule(), () -> apple.proposeVersion(own.rule(),
                withKinds(content("a", IN_APPLE, whole(waiting), part(own)), "paint")));
        desks.assertRefused(new Reason.UnknownKinds(kinds("build", "docs")), () -> apple.proposeVersion(own.rule(),
                withKinds(content("a", IN_APPLE, whole(waiting)), "paint")));
        desks.assertRefused(new Reason.NotInForce(waiting.version()), () -> apple.proposeVersion(own.rule(),
                withKinds(content("a", IN_APPLE, whole(waiting)), "docs")));
        desks.assertRefused(new Reason.UnknownKinds(kinds("build", "docs")), () -> apple.proposeRule(
                withKinds(content("a", IN_APPLE, whole(waiting)), "paint")));
        assertEquals(1, apple.proposeRule(withKinds(content("a", EVERYWHERE), "paint")).number());
    }

    @Test
    void whatTheProjectWasGivenOrProposedItselfIsARepeat() {
        var rule = desks.inForce("a", IN_APPLE, SOURCE);
        var own = apple.proposeVersion(rule.rule(), content("b", IN_APPLE));

        assertRepeat(rule, () -> apple.proposeVersion(rule.rule(), content("a", IN_APPLE, SOURCE)));
        assertRepeat(own, () -> apple.proposeVersion(rule.rule(), content("b", IN_APPLE)));
    }

    @Test
    void aRepeatIsAnsweredBeforeItsLinksAndKindsAreChecked() {
        var other = desks.inForce("other", IN_APPLE);
        var linked = content("a", IN_APPLE, against(other));
        var withLink = apple.proposeRule(linked);
        var withKind = apple.proposeRule(withKinds(content("b", IN_APPLE), "docs"));
        owner.withdraw(other.version());
        owner.changeProject(APPLE, "Apple", kinds("build"));

        assertRepeat(withLink, () -> apple.proposeVersion(withLink.rule(), linked));
        assertEquals(List.of(), apple.proposals().newest().getFirst().content().links());
        assertRepeat(withKind, () -> apple.proposeVersion(withKind.rule(), withKinds(content("b", IN_APPLE), "docs")));
        desks.assertRefused(new Reason.UnknownRule(other.rule()), () -> apple.proposeVersion(withLink.rule(),
                content("not proposed before", IN_APPLE, against(other))));
    }

    @Test
    void aRepeatDoesNotConfirmAGuessOfAWaitingText() {
        var rule = desks.inForce("a", IN_APPLE);
        owner.proposeVersion(rule.rule(), content("secret plan", IN_APPLE));

        assertEquals(3, apple.proposeVersion(rule.rule(), content("secret plan", IN_APPLE)).number());
    }

    @Test
    void aRepeatDoesNotConfirmAGuessOfAHiddenSource() {
        var rule = desks.released(desks.inForce("a", IN_APPLE, SOURCE));
        desks.setPublic(APPLE, true);

        assertRepeat(rule, () -> apple.proposeVersion(rule.rule(), content("a", IN_APPLE)));
        assertEquals(2, apple.proposeVersion(rule.rule(), content("a", IN_APPLE, SOURCE)).number());
    }

    @Test
    void aRepeatDoesNotConfirmAGuessOfADroppedLink() {
        // The project may name its own waiting version, but is not told that the rule links to it.
        var proposed = apple.proposeRule(content("proposed", IN_APPLE));
        var rule = desks.inForce("a", IN_APPLE, part(proposed));

        assertRepeat(rule, () -> apple.proposeVersion(rule.rule(), content("a", IN_APPLE)));
        assertEquals(2, apple.proposeVersion(rule.rule(), content("a", IN_APPLE, part(proposed))).number());
    }

    // The size of the whole, and text that was stored before a check was there

    @Test
    void aProposalOfAnyoneHasALargestSize() {
        var emoji = "\uD83D\uDE00".repeat(10_000);
        var longest = new Content(emoji, emoji, Priority.P0, IN_APPLE, Set.of(), Set.of(), List.of());
        var tooLong = new Content(emoji, emoji, Priority.P0, IN_APPLE, Set.of(), Set.of("a"), List.of());
        var ofApple = apple.proposeRule(longest);
        var ofTheOwner = owner.proposeRule(longest);

        for (var call : List.<Runnable>of(() -> apple.proposeRule(tooLong), () -> owner.proposeRule(tooLong),
                () -> apple.proposeVersion(ofApple.rule(), tooLong),
                () -> owner.proposeVersion(ofTheOwner.rule(), tooLong))) {
            desks.assertRefused(new Reason.ProposalTooLong(40_000), call);
        }
    }

    @Test
    void whatIsStoredIsNotCheckedAgain() {
        var store = new MemoryStore();
        var old = new DeskFixture(store);
        var stored = List.of("x".repeat(40_001), "Use tabs." + "\u200C\u200D".repeat(72));
        var proposals = stored.stream().map(text -> {
            var act = new Act.Proposed(new RuleId(UUID.randomUUID()), new VersionId(UUID.randomUUID()), 1,
                    content(text, IN_APPLE), Optional.empty());
            store.change(APPLE, changes -> {
                changes.propose(NOW, ROBOT, act);
                return null;
            });
            return new Proposal(act.rule(), act.version(), 1);
        }).toList();

        for (var i = 0; i < stored.size(); i++) {
            var proposal = proposals.get(i);
            assertEquals(stored.get(i), old.version(proposal).content().text());
            old.released(old.yes(proposal));
            old.setPublic(APPLE, true);
            assertEquals(List.of(given(proposal, content(stored.get(i), IN_APPLE))), old.apple.rules());
            old.setPublic(APPLE, false);
            old.owner.withdraw(proposal.version());
            assertEquals(State.WITHDRAWN, old.state(proposal));
        }
    }

    private static GivenRule given(Proposal proposal, Content content) {
        return new GivenRule(proposal.rule(), proposal.version(), proposal.number(), content);
    }
}
