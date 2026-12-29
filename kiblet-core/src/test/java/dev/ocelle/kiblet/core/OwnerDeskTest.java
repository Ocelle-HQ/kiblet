// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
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

import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class OwnerDeskTest {

    private static final Answer YES = new Answer(true, ALICE, NOW);
    private static final Answer NO = new Answer(false, ALICE, NOW);

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;

    // Projects

    @Test
    void aNewProjectIsPrivate() {
        var cherry = new ProjectId("cherry");

        owner.makeProject(cherry, "Cherry", kinds("build"));

        assertEquals(new Project(cherry, "Cherry", false, kinds("build")), owner.projects().getLast());
    }

    @Test
    void aProjectIsMadeOnce() {
        desks.assertRefused(new Reason.ProjectExists(APPLE), () -> owner.makeProject(APPLE, "Other", Set.of()));
    }

    @Test
    void nameAndKindsCanBeChangedAndAPublicProjectStaysPublic() {
        owner.setPublic(APPLE, true);

        owner.changeProject(APPLE, "Red apple", kinds("test"));

        assertEquals(new Project(APPLE, "Red apple", true, kinds("test")), owner.projects().getFirst());
    }

    @Test
    void aProjectCanBeMadePublicAndPrivateAgain() {
        owner.setPublic(APPLE, true);

        assertEquals(new Project(APPLE, "Apple", true, kinds("build", "docs")), owner.projects().getFirst());

        owner.setPublic(APPLE, false);

        assertEquals(new Project(APPLE, "Apple", false, kinds("build", "docs")), owner.projects().getFirst());
    }

    @Test
    void aProjectMadePublicAfterAReadStaysPublicWhenItsNameIsChanged() {
        var seen = owner.projects().getFirst();
        owner.setPublic(APPLE, true);

        owner.changeProject(seen.id(), "Red apple", seen.kinds());

        assertEquals(new Project(APPLE, "Red apple", true, seen.kinds()), owner.projects().getFirst());
    }

    @Test
    void settingsEqualToThePresentOnesMakeAnEntry() {
        var before = owner.history().size();

        owner.changeProject(APPLE, "Apple", kinds("build", "docs"));
        owner.setPublic(APPLE, false);

        var same = new Act.ProjectChanged(new Project(APPLE, "Apple", false, kinds("build", "docs")));
        assertEquals(List.of(same, same),
                owner.history().stream().skip(before).map(Entry::act).toList());
    }

    @Test
    void anUnknownProjectCannotBeChanged() {
        desks.assertRefused(new Reason.UnknownProject(NOWHERE),
                () -> owner.changeProject(NOWHERE, "Nowhere", Set.of()));
        desks.assertRefused(new Reason.UnknownProject(NOWHERE), () -> owner.setPublic(NOWHERE, true));
    }

    @Test
    void theNameOfAProjectIsCheckedBeforeTheProject() {
        desks.assertRefused(new Reason.Blank(Reason.Field.PROJECT_NAME),
                () -> owner.changeProject(NOWHERE, " ", Set.of()));
    }

    @Test
    void takingAKindOffTheListChangesNoRule() {
        var content = withKinds(content("a", IN_APPLE), "docs");
        var rule = desks.yes(owner.proposeRule(content));
        var waiting = owner.proposeRule(withKinds(content("b", IN_APPLE), "docs"));

        owner.changeProject(APPLE, "Apple", kinds("build"));

        assertEquals(List.of(new GivenRule(rule.rule(), rule.version(), 1, content)), desks.apple.rules());
        desks.yes(waiting);
        assertEquals(State.IN_FORCE, desks.state(waiting));
    }

    // Propose a new rule

    @Test
    void aProposedRuleWaits() {
        var content = content("a", IN_APPLE, new Link.ComesFrom("the handbook"));

        var proposal = owner.proposeRule(content);

        assertEquals(1, proposal.number());
        assertEquals(new Rule(proposal.rule(), List.of(new Version(proposal.version(), 1, content, ALICE, NOW,
                Optional.empty(), State.WAITING, Optional.empty(), Optional.empty()))), owner.rule(proposal.rule()));
        assertEquals(List.of(), desks.apple.rules());
    }

    @Test
    void aRuleForAnUnknownProjectIsRefusedBeforeItsKinds() {
        desks.assertRefused(new Reason.UnknownProject(NOWHERE), () -> owner.proposeRule(
                withKinds(content("a", new Reach.OneProject(NOWHERE)), "paint")));
    }

    @Test
    void aKindThatTheProjectDoesNotHaveIsRefusedBeforeTheLinks() {
        desks.assertRefused(new Reason.UnknownKinds(kinds("build")), () -> owner.proposeRule(
                withKinds(content("a", IN_BANANA, whole(NO_VERSION)), "build", "docs")));
    }

    @Test
    void aRuleForAllProjectsNamesAnyKind() {
        var proposal = owner.proposeRule(withKinds(content("a", EVERYWHERE), "paint"));

        assertEquals(State.WAITING, desks.state(proposal));
    }

    @Test
    void aLinkToSomethingUnknownIsRefused() {
        desks.assertRefused(new Reason.UnknownRule(NO_RULE),
                () -> owner.proposeRule(content("a", IN_APPLE, new Link.Contradicts(NO_RULE))));
        desks.assertRefused(new Reason.UnknownVersion(NO_VERSION),
                () -> owner.proposeRule(content("a", IN_APPLE, whole(NO_VERSION))));
        desks.assertRefused(new Reason.UnknownVersion(NO_VERSION),
                () -> owner.proposeRule(content("a", IN_APPLE, part(NO_VERSION))));
    }

    @Test
    void theFirstUnknownLinkIsNamedAndBeforeWhatIsNotInForce() {
        var waiting = owner.proposeRule(content("a", IN_APPLE));

        desks.assertRefused(new Reason.UnknownVersion(NO_VERSION), () -> owner.proposeRule(
                content("b", IN_APPLE, whole(waiting), part(NO_VERSION), new Link.Contradicts(NO_RULE))));
    }

    @Test
    void theOwnerMayLinkToAnyRuleAndVersion() {
        var waiting = owner.proposeRule(content("a", IN_BANANA));

        var proposal = owner.proposeRule(content("b", IN_APPLE, against(waiting), part(waiting)));

        assertEquals(List.of(against(waiting), part(waiting)), desks.version(proposal).content().links());
    }

    // Propose a new version

    @Test
    void aNewVersionHasTheNextNumberAndOutdatesTheWaitingOne() {
        var first = owner.proposeRule(content("a", IN_APPLE));

        var second = owner.proposeVersion(first.rule(), content("b", IN_APPLE));

        assertEquals(new Proposal(first.rule(), second.version(), 2), second);
        assertEquals(State.OUTDATED, desks.state(first));
        assertEquals(State.WAITING, desks.state(second));
    }

    @Test
    void aNewVersionLeavesTheOneInForceUntilTheYes() {
        var first = desks.inForce("a", IN_APPLE);

        var second = owner.proposeVersion(first.rule(), content("b", IN_APPLE));

        assertEquals(State.IN_FORCE, desks.state(first));
        desks.yes(second);
        assertEquals(State.REPLACED, desks.state(first));
        assertEquals(State.IN_FORCE, desks.state(second));
    }

    @Test
    void aNewVersionOfAnUnknownRuleIsRefused() {
        desks.assertRefused(new Reason.UnknownRule(NO_RULE),
                () -> owner.proposeVersion(NO_RULE, content("a", new Reach.OneProject(NOWHERE))));
    }

    @Test
    void theContentOfTheWaitingVersionOrTheOneInForceIsUnchanged() {
        var first = desks.inForce("a", IN_APPLE);
        var second = owner.proposeVersion(first.rule(), content("b", IN_APPLE));

        desks.assertRefused(new Reason.Unchanged(), () -> owner.proposeVersion(first.rule(), content("a", IN_APPLE)));
        desks.assertRefused(new Reason.Unchanged(), () -> owner.proposeVersion(first.rule(), content("b", IN_APPLE)));

        owner.no(second.version());
        assertEquals(3, owner.proposeVersion(first.rule(), content("b", IN_APPLE)).number());
    }

    static List<Content> oneFieldChanged() {
        return List.of(
                content("b", IN_APPLE),
                new Content("a", "other", Priority.P0, IN_APPLE, Set.of(), Set.of(), List.of()),
                new Content("a", "because", Priority.P2, IN_APPLE, Set.of(), Set.of(), List.of()),
                content("a", EVERYWHERE),
                withKinds(content("a", IN_APPLE), "docs"),
                new Content("a", "because", Priority.P0, IN_APPLE, Set.of(), Set.of("src/a"), List.of()),
                content("a", IN_APPLE, new Link.ComesFrom("the handbook")));
    }

    @ParameterizedTest
    @MethodSource("oneFieldChanged")
    void everyDifferenceIsANewVersion(Content changed) {
        var first = desks.inForce("a", IN_APPLE);

        assertEquals(2, owner.proposeVersion(first.rule(), changed).number());
        assertEquals(State.IN_FORCE, desks.state(first));
    }

    @Test
    void afterAWithdrawalTheSameContentCanBeProposedAgain() {
        var first = desks.inForce("a", IN_APPLE);
        owner.withdraw(first.version());

        var second = desks.yes(owner.proposeVersion(first.rule(), content("a", IN_APPLE)));

        assertEquals(State.IN_FORCE, desks.state(second));
        assertEquals(State.WITHDRAWN, desks.state(first));
    }

    @Test
    void aLinkToTheOwnRuleIsRefused() {
        var first = desks.inForce("a", IN_APPLE);

        for (var link : List.of(against(first), whole(first), part(first))) {
            desks.assertRefused(new Reason.OwnRule(),
                    () -> owner.proposeVersion(first.rule(), content("b", IN_APPLE, link)));
        }
    }

    @Test
    void theOwnRuleIsCheckedBeforeTheProjectAndTheOtherLinks() {
        var first = desks.inForce("a", IN_APPLE);

        desks.assertRefused(new Reason.OwnRule(), () -> owner.proposeVersion(first.rule(),
                content("b", new Reach.OneProject(NOWHERE), part(NO_VERSION), part(first))));
    }

    @Test
    void aNewVersionIsThenCheckedAsANewRule() {
        var first = desks.inForce("a", IN_APPLE);
        var waiting = owner.proposeRule(content("w", IN_APPLE));
        var rule = first.rule();

        desks.assertRefused(new Reason.UnknownProject(NOWHERE),
                () -> owner.proposeVersion(rule, content("b", new Reach.OneProject(NOWHERE))));
        desks.assertRefused(new Reason.UnknownKinds(kinds("build")),
                () -> owner.proposeVersion(rule, withKinds(content("b", IN_BANANA), "docs")));
        desks.assertRefused(new Reason.UnknownRule(NO_RULE),
                () -> owner.proposeVersion(rule, content("b", IN_APPLE, new Link.Contradicts(NO_RULE))));
        desks.assertRefused(new Reason.NotInForce(waiting.version()),
                () -> owner.proposeVersion(rule, content("b", IN_APPLE, whole(waiting))));
    }

    // Yes and no

    @Test
    void aYesPutsExactlyThatVersionInForce() {
        var proposal = desks.apple.proposeRule(content("a", IN_APPLE));

        owner.yes(proposal.version());

        assertEquals(new Version(proposal.version(), 1, content("a", IN_APPLE), ROBOT, NOW, Optional.of(APPLE),
                State.IN_FORCE, Optional.of(YES), Optional.empty()), desks.version(proposal));
        assertEquals(new Act.Approved(proposal.version(), Set.of(), Set.of()), owner.history().getLast().act());
    }

    @Test
    void afterANoTheVersionInForceStays() {
        var first = desks.inForce("a", IN_APPLE);
        var second = owner.proposeVersion(first.rule(), content("b", IN_APPLE));

        owner.no(second.version());

        assertEquals(State.IN_FORCE, desks.state(first));
        assertEquals(State.REJECTED, desks.state(second));
        assertEquals(Optional.of(NO), desks.version(second).answer());
    }

    @Test
    void anUnknownVersionIsRefused() {
        var unknown = new Reason.UnknownVersion(NO_VERSION);

        desks.assertRefused(unknown, () -> owner.yes(NO_VERSION));
        desks.assertRefused(unknown, () -> owner.no(NO_VERSION));
        desks.assertRefused(unknown, () -> owner.withdraw(NO_VERSION));
        desks.assertRefused(unknown, () -> owner.allowInPublic(NO_VERSION));
    }

    @Test
    void anAnsweredVersionNamesItsAnswer() {
        var yes = desks.inForce("a", IN_APPLE);
        var no = owner.proposeRule(content("b", IN_APPLE));
        owner.no(no.version());

        assertNotWaiting(new Reason.AlreadyAnswered(YES, Optional.empty()), yes);
        assertNotWaiting(new Reason.AlreadyAnswered(NO, Optional.empty()), no);
    }

    @Test
    void anAnsweredVersionAlsoNamesTheNewest() {
        var first = desks.inForce("a", IN_APPLE);
        owner.proposeVersion(first.rule(), content("b", IN_APPLE));
        var third = owner.proposeVersion(first.rule(), content("c", IN_APPLE));

        assertNotWaiting(new Reason.AlreadyAnswered(YES, Optional.of(third.version())), first);
    }

    @Test
    void anAnswerIsNamedBeforeTheWithdrawal() {
        var first = desks.inForce("a", IN_APPLE);
        owner.withdraw(first.version());

        assertNotWaiting(new Reason.AlreadyAnswered(YES, Optional.empty()), first);
    }

    @Test
    void anOutdatedVersionNamesTheNewest() {
        var first = owner.proposeRule(content("a", IN_APPLE));
        owner.proposeVersion(first.rule(), content("b", IN_APPLE));
        var third = owner.proposeVersion(first.rule(), content("c", IN_APPLE));

        assertNotWaiting(new Reason.NotNewest(third.version()), first);
    }

    @Test
    void aNewerVersionIsNamedBeforeTheWithdrawal() {
        var first = desks.inForce("a", IN_APPLE);
        var second = owner.proposeVersion(first.rule(), content("b", IN_APPLE));
        owner.withdraw(first.version());
        var third = owner.proposeVersion(first.rule(), content("c", IN_APPLE));

        assertNotWaiting(new Reason.NotNewest(third.version()), second);
    }

    @Test
    void aVersionThatWaitedDuringTheWithdrawalSaysSo() {
        var first = desks.inForce("a", IN_APPLE);
        var second = desks.inForce(first, "b", IN_APPLE);
        var third = owner.proposeVersion(first.rule(), content("c", IN_APPLE));
        owner.withdraw(second.version());

        assertEquals(State.OUTDATED, desks.state(third));
        assertNotWaiting(new Reason.RuleWithdrawn(), third);
    }

    @Test
    void aVersionThatWaitedWhileItsRuleWasReplacedSaysSo() {
        // The withdrawal of version 1 is history: what counts is the last version that was in force.
        var first = desks.inForce("a", IN_APPLE);
        owner.withdraw(first.version());
        var second = desks.inForce(first, "b", IN_APPLE);
        var third = owner.proposeVersion(first.rule(), content("c", IN_APPLE));
        desks.inForce("other", IN_APPLE, whole(second));

        assertEquals(State.OUTDATED, desks.state(third));
        assertNotWaiting(new Reason.RuleReplaced(), third);
    }

    private void assertNotWaiting(Reason expected, Proposal proposal) {
        desks.assertRefused(expected, () -> owner.yes(proposal.version()));
        desks.assertRefused(expected, () -> owner.no(proposal.version()));
    }

    // Withdraw

    @Test
    void aWithdrawalLeavesNothingOfTheRuleInForce() {
        var first = desks.inForce("a", IN_APPLE);

        owner.withdraw(first.version());

        assertEquals(State.WITHDRAWN, desks.state(first));
        assertEquals(List.of(), owner.rulesInForce());
        assertEquals(new Act.Withdrawn(first.version(), Optional.empty()), owner.history().getLast().act());
    }

    @Test
    void aWithdrawalOutdatesTheWaitingVersion() {
        var first = desks.inForce("a", IN_APPLE);
        var second = owner.proposeVersion(first.rule(), content("b", IN_APPLE));

        owner.withdraw(first.version());

        assertEquals(State.OUTDATED, desks.state(second));
        assertEquals(List.of(), owner.waitingProposals());
    }

    @Test
    void onlyTheVersionInForceCanBeWithdrawn() {
        var first = desks.inForce("a", IN_APPLE);
        var second = desks.inForce(first, "b", IN_APPLE);
        var waiting = owner.proposeRule(content("w", IN_APPLE));

        desks.assertRefused(new Reason.NotTheVersionInForce(Optional.of(second.version())),
                () -> owner.withdraw(first.version()));
        desks.assertRefused(new Reason.NotTheVersionInForce(Optional.empty()),
                () -> owner.withdraw(waiting.version()));
    }

    // Allow in public

    @Test
    void aPermissionIsForOneVersion() {
        var first = desks.released(desks.inForce("a", IN_APPLE));

        var second = desks.inForce(first, "b", IN_APPLE);

        assertEquals(Optional.of(new PublicPermission(ALICE, NOW)), desks.version(first).publicPermission());
        assertEquals(Optional.empty(), desks.version(second).publicPermission());
    }

    @Test
    void onlyAVersionInForceCanBeAllowedInPublic() {
        var waiting = owner.proposeRule(content("a", IN_APPLE));
        var withdrawn = desks.released(desks.inForce("b", IN_APPLE));
        owner.withdraw(withdrawn.version());

        desks.assertRefused(new Reason.NotInForce(waiting.version()), () -> owner.allowInPublic(waiting.version()));
        // Also when it was allowed before.
        desks.assertRefused(new Reason.NotInForce(withdrawn.version()),
                () -> owner.allowInPublic(withdrawn.version()));
    }

    @Test
    void aVersionIsAllowedInPublicOnce() {
        var rule = desks.released(desks.inForce("a", IN_APPLE));

        desks.assertRefused(new Reason.AlreadyAllowed(), () -> owner.allowInPublic(rule.version()));
    }

    // Questions

    @Test
    void theOwnerReadsRulesInForceWaitingProposalsAndAllVersionsApart() {
        var first = desks.inForce("a", IN_APPLE);
        var second = desks.inForce(first, "b", IN_APPLE);
        var third = owner.proposeVersion(first.rule(), content("c", IN_APPLE));
        var rejected = owner.proposeRule(content("r", IN_BANANA));
        owner.no(rejected.version());

        assertEquals(List.of(new Rule(first.rule(), List.of(desks.version(second)))), owner.rulesInForce());
        assertEquals(List.of(new Rule(first.rule(), List.of(desks.version(third)))), owner.waitingProposals());
        assertEquals(List.of(
                new Rule(first.rule(), List.of(desks.version(first), desks.version(second), desks.version(third))),
                new Rule(rejected.rule(), List.of(desks.version(rejected)))), owner.rules());
        assertEquals(owner.rules().getFirst(), owner.rule(first.rule()));
    }

    @Test
    void anUnknownRuleIsRefused() {
        desks.assertRefused(new Reason.UnknownRule(NO_RULE), () -> owner.rule(NO_RULE));
    }

    @Test
    void listsAreSortedByPriorityThenRule() {
        var low = owner.proposeRule(low("low"));
        var high = owner.proposeRule(content("high", IN_APPLE));
        var alsoHigh = owner.proposeRule(content("also high", IN_APPLE));
        var sorted = List.of(high.rule(), alsoHigh.rule(), low.rule());

        assertEquals(sorted, owner.waitingProposals().stream().map(Rule::id).toList());
        assertEquals(sorted, owner.rules().stream().map(Rule::id).toList());
        List.of(low, high, alsoHigh).forEach(desks::yes);
        assertEquals(sorted, owner.rulesInForce().stream().map(Rule::id).toList());
    }

    @Test
    void aRuleHasThePriorityOfItsVersionInForceOrElseOfItsNewest() {
        var inForce = desks.yes(owner.proposeRule(low("a")));
        owner.proposeVersion(inForce.rule(), content("a", IN_APPLE));
        var newest = owner.proposeRule(content("b", IN_APPLE));
        owner.proposeVersion(newest.rule(), low("b"));
        var high = owner.proposeRule(content("c", IN_APPLE));

        assertEquals(List.of(high.rule(), inForce.rule(), newest.rule()),
                owner.rules().stream().map(Rule::id).toList());
    }

    private static Content low(String text) {
        return new Content(text, "because", Priority.P2, IN_APPLE, Set.of(), Set.of(), List.of());
    }

    @Test
    void projectsAreSortedByIdentifier() {
        owner.makeProject(new ProjectId("aaa"), "Last", Set.of());

        assertEquals(List.of(new ProjectId("aaa"), APPLE, BANANA),
                owner.projects().stream().map(Project::id).toList());
    }

    @Test
    void theHistoryHoldsEveryChangeInOrder() {
        var first = desks.inForce("a", IN_APPLE);
        var second = desks.apple.proposeVersion(first.rule(), content("b", IN_APPLE));
        owner.allowInPublic(first.version());
        owner.no(second.version());
        var third = owner.proposeVersion(first.rule(), content("c", IN_APPLE));
        owner.withdraw(first.version());

        assertEquals(List.of(
                new Act.ProjectMade(new Project(APPLE, "Apple", false, kinds("build", "docs"))),
                new Act.ProjectMade(new Project(BANANA, "Banana", false, kinds("build"))),
                new Act.Proposed(first.rule(), first.version(), 1, content("a", IN_APPLE), Optional.empty()),
                new Act.Approved(first.version(), Set.of(), Set.of()),
                new Act.Proposed(first.rule(), second.version(), 2, content("b", IN_APPLE), Optional.empty()),
                new Act.AllowedInPublic(first.version()),
                new Act.Rejected(second.version()),
                new Act.Proposed(first.rule(), third.version(), 3, content("c", IN_APPLE), Optional.empty()),
                new Act.Withdrawn(first.version(), Optional.of(third.version()))),
                owner.history().stream().map(entry -> entry.act()).toList());
    }
}
