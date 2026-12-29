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
import static dev.ocelle.kiblet.store.tests.Samples.at;
import static dev.ocelle.kiblet.store.tests.Samples.content;
import static dev.ocelle.kiblet.store.tests.Samples.kinds;
import static dev.ocelle.kiblet.store.tests.Samples.project;
import static dev.ocelle.kiblet.store.tests.Step.DONE;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.PublicPermission;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The examples of the contract "checks and replies" that a reader of {@link Model} would want to see. */
class ModelTest {

    private static final Optional<ProjectId> OWNER = Optional.empty();
    private static final Link SOURCE = new Link.ComesFrom("a meeting");

    private final Model model = new Model();
    private int minute;
    private int id;

    @BeforeEach
    void makeTwoProjects() {
        assertEquals(DONE, play(new Step.MakeProject(ALICE, BANANA, "Banana", Set.of())));
        assertEquals(DONE, play(new Step.MakeProject(ALICE, APPLE, "Apple", kinds("java"))));
    }

    @Test
    void onlyTheOwnerChangesProjectsAndOnlyWhatExists() {
        assertEquals(new Reason.NotAPerson(), play(new Step.MakeProject(ROBOT, APPLE, " ", Set.of())));
        assertEquals(new Reason.ProjectExists(APPLE), play(new Step.MakeProject(ALICE, APPLE, "Apple", Set.of())));
        assertEquals(new Reason.Blank(Reason.Field.PROJECT_NAME),
                play(new Step.MakeProject(ALICE, APPLE, " ", Set.of())));
        assertEquals(new Reason.Blank(Reason.Field.IDENTITY_NAME),
                play(new Step.AllowInPublic(new Identity(" ", Identity.Kind.PERSON), new VersionId(new UUID(9, 9)))));
        var nowhere = new ProjectId("nowhere");
        assertEquals(new Reason.UnknownProject(nowhere),
                play(new Step.ChangeProject(ALICE, project(nowhere, "Nowhere", true))));
        assertEquals(new Reason.UnknownProject(nowhere), model.rulesFor(nowhere));

        assertEquals(DONE, play(new Step.ChangeProject(ALICE, project(BANANA, "Banana", true))));
        assertEquals(List.of(project(APPLE, "Apple", false, "java"), project(BANANA, "Banana", true)),
                model.projects());
        assertEquals(3, model.history().size());
    }

    @Test
    void theOwnerReadsWhoProposedAnsweredAndAllowed() {
        var content = content("one", IN_APPLE);
        var proposal = propose(APPLE, content);
        var proposed = at(minute);
        yes(proposal);
        var answered = at(minute);
        assertEquals(DONE, play(new Step.AllowInPublic(BORIS, proposal.version())));

        var version = new Version(proposal.version(), 1, content, ROBOT, proposed, Optional.of(APPLE),
                State.IN_FORCE, Optional.of(new Answer(true, ALICE, answered)),
                Optional.of(new PublicPermission(BORIS, at(minute))));
        assertEquals(List.of(version), model.rules().getFirst().versions());
        assertEquals(new Entry(at(minute), BORIS, Optional.empty(), new Act.AllowedInPublic(proposal.version())),
                model.history().getLast());
        assertEquals(new Reason.AlreadyAllowed(), play(new Step.AllowInPublic(BORIS, proposal.version())));
    }

    @Test
    void aNewVersionCountsOnlyFromItsYes() {
        var first = proposeForOwner(content("one", IN_APPLE));
        assertEquals(List.of(), model.rulesFor(APPLE));
        yes(first);
        var second = version(first, content("two", IN_APPLE));
        assertEquals(List.of(given(first, content("one", IN_APPLE))), model.rulesFor(APPLE));
        assertEquals(List.of(), model.rulesFor(BANANA));
        assertEquals(State.WAITING, model.waitingProposals().getFirst().versions().getFirst().state());

        yes(second);
        assertEquals(List.of(given(second, content("two", IN_APPLE))), model.rulesFor(APPLE));
        assertEquals(List.of(State.REPLACED, State.IN_FORCE), states(first));
        assertEquals(second.version(), model.rulesInForce().getFirst().versions().getFirst().id());
        assertEquals(new Act.Approved(second.version(), Set.of(first.version()), Set.of()),
                model.history().getLast().act());
    }

    @Test
    void anAnswerIsRefusedWithTheFirstReasonThatApplies() {
        var first = proposeForOwner(content("one", IN_APPLE));
        var second = version(first, content("two", IN_APPLE));
        assertEquals(new Reason.NotNewest(second.version()), answer(first, true));
        assertEquals(DONE, answer(second, false));
        var no = new Answer(false, ALICE, at(minute));
        assertEquals(new Reason.AlreadyAnswered(no, Optional.empty()), answer(second, true));
        var third = version(first, content("three", IN_APPLE));
        assertEquals(new Reason.AlreadyAnswered(no, Optional.of(third.version())), answer(second, true));
        yes(third);

        var fourth = version(first, content("four", IN_APPLE));
        assertEquals(new Reason.NotTheVersionInForce(Optional.of(third.version())),
                play(new Step.Withdraw(ALICE, fourth.version())));
        assertEquals(new Reason.NotInForce(fourth.version()),
                play(new Step.AllowInPublic(ALICE, fourth.version())));
        assertEquals(DONE, play(new Step.Withdraw(ALICE, third.version())));
        assertEquals(new Reason.RuleWithdrawn(), answer(fourth, true));
        assertEquals(new Reason.NotTheVersionInForce(Optional.empty()),
                play(new Step.Withdraw(ALICE, third.version())));

        var unknown = new VersionId(new UUID(9, 9));
        assertEquals(new Reason.UnknownVersion(unknown), play(new Step.AnswerVersion(ALICE, unknown, false)));
    }

    @Test
    void aRuleReplacesAnotherAsAWholeAndMayKeepTheLink() {
        var old = proposeForOwner(content("old", IN_APPLE));
        var replaces = new Link.Replaces(old.version(), Optional.empty());
        assertEquals(new Reason.NotInForce(old.version()),
                play(new Step.ProposeRule(ALICE, OWNER, content("new", EVERYWHERE, replaces))));
        yes(old);
        var waiting = version(old, content("old, again", IN_APPLE));
        assertEquals(new Reason.ReachNotCovered(old.version()),
                play(new Step.ProposeRule(ALICE, OWNER, content("new", IN_BANANA, replaces))));
        var one = proposeForOwner(content("new", EVERYWHERE, replaces));
        var other = proposeForOwner(content("other", IN_APPLE, replaces));
        yes(one);
        assertEquals(List.of(State.REPLACED, State.OUTDATED), states(old));
        assertEquals(new Reason.RuleReplaced(), answer(waiting, true));
        assertEquals(new Reason.NotInForce(old.version()), answer(other, true));

        // The old version is not in force, and the link is still accepted.
        yes(version(one, content("newer", EVERYWHERE, replaces)));
        assertEquals(new Reason.NotInForce(old.version()),
                play(new Step.ProposeVersion(ALICE, OWNER, other.rule(), content("other one", IN_APPLE, replaces))));
    }

    @Test
    void theOwnerNamesOnlyWhatExistsAndNeverTheRuleItself() {
        var rule = proposeForOwner(content("one", IN_APPLE));
        var unknownRule = new RuleId(new UUID(9, 9));
        var unknownVersion = new VersionId(new UUID(9, 9));
        assertEquals(new Reason.UnknownRule(unknownRule),
                play(new Step.ProposeVersion(ALICE, OWNER, unknownRule, content("two", IN_APPLE))));
        assertEquals(new Reason.Unchanged(),
                play(new Step.ProposeVersion(ALICE, OWNER, rule.rule(), content("one", IN_APPLE))));
        assertEquals(new Reason.OwnRule(), play(new Step.ProposeVersion(ALICE, OWNER, rule.rule(),
                content("two", IN_APPLE, new Link.Contradicts(rule.rule())))));
        assertEquals(new Reason.OwnRule(), play(new Step.ProposeVersion(ALICE, OWNER, rule.rule(),
                content("two", IN_APPLE, new Link.Replaces(rule.version(), Optional.of("a part"))))));
        // One check for both kinds of links, in the order of the links.
        assertEquals(new Reason.UnknownVersion(unknownVersion), play(new Step.ProposeRule(ALICE, OWNER,
                content("two", IN_APPLE, new Link.Replaces(unknownVersion, Optional.empty()),
                        new Link.Contradicts(unknownRule)))));
        assertEquals(new Reason.UnknownRule(unknownRule), play(new Step.ProposeRule(ALICE, OWNER,
                content("two", IN_APPLE, new Link.Contradicts(unknownRule)))));
        assertEquals(new Reason.UnknownKinds(kinds("java")), play(new Step.ProposeRule(ALICE, OWNER,
                new Content("two", "because", Priority.P0, IN_APPLE, kinds("docs"), Set.of(), List.of()))));
    }

    @Test
    void aProjectNamesOnlyWhatItGetsOrProposed() {
        var hidden = proposeForOwner(content("of banana", IN_BANANA));
        assertEquals(new Reason.ReachNotAllowed(),
                play(new Step.ProposeRule(ROBOT, Optional.of(APPLE), content("one", IN_BANANA))));
        assertEquals(new Reason.UnknownRule(hidden.rule()),
                play(new Step.ProposeVersion(ROBOT, Optional.of(APPLE), hidden.rule(), content("one", IN_APPLE))));
        assertEquals(new Reason.UnknownVersion(hidden.version()), play(new Step.ProposeRule(ROBOT,
                Optional.of(APPLE), content("one", IN_APPLE, new Link.Replaces(hidden.version(), Optional.empty())))));
        // All rules first, then all versions.
        assertEquals(new Reason.UnknownRule(hidden.rule()), play(new Step.ProposeRule(ROBOT, Optional.of(APPLE),
                content("one", IN_APPLE, new Link.Replaces(hidden.version(), Optional.empty()),
                        new Link.Contradicts(hidden.rule())))));

        var own = propose(APPLE, content("one", IN_APPLE));
        assertEquals(new Reason.ReachNotAllowed(),
                play(new Step.ProposeVersion(ROBOT, Optional.of(APPLE), own.rule(), content("two", EVERYWHERE))));
        assertEquals(new Proposal(own.rule(), nextVersion(), 2),
                play(new Step.ProposeVersion(ROBOT, Optional.of(APPLE), own.rule(), content("two", IN_APPLE))));

        var everywhere = propose(APPLE, content("everywhere", EVERYWHERE));
        assertEquals(new Reason.NewVersionsFromOwner(),
                play(new Step.ProposeVersion(ROBOT, Optional.of(APPLE), everywhere.rule(), content("x", IN_APPLE))));
    }

    @Test
    void aPublicProjectGetsOnlyWhatWasAllowed() {
        var contradicted = proposeForOwner(content("contradicted", IN_APPLE));
        var changed = proposeForOwner(content("changed", IN_APPLE));
        yes(contradicted);
        yes(changed);
        Link[] links = {SOURCE, new Link.Contradicts(contradicted.rule()),
                new Link.Replaces(changed.version(), Optional.of("a part"))};
        var content = content("one", IN_APPLE, links);
        var rule = propose(APPLE, content);
        yes(rule);
        assertEquals(3, ((List<?>) model.rulesFor(APPLE)).size());

        play(new Step.ChangeProject(ALICE, project(APPLE, "Apple", true, "java")));
        assertEquals(List.of(), model.rulesFor(APPLE));
        assertEquals(new Reason.UnknownRule(rule.rule()),
                play(new Step.ProposeVersion(ROBOT, Optional.of(APPLE), rule.rule(), content)));
        play(new Step.AllowInPublic(ALICE, rule.version()));
        assertEquals(List.of(given(rule, content("one", IN_APPLE))), model.rulesFor(APPLE));
        play(new Step.AllowInPublic(ALICE, changed.version()));
        assertEquals(content("one", IN_APPLE, links[2]),
                ((GivenRule) ((List<?>) model.rulesFor(APPLE)).stream()
                        .filter(given -> ((GivenRule) given).rule().equals(rule.rule())).findFirst().orElseThrow())
                        .content());

        // It knows only what it was given: a guess of the source is something new.
        assertEquals(new Reason.Unchanged(), play(new Step.ProposeVersion(ROBOT, Optional.of(APPLE), rule.rule(),
                content("one", IN_APPLE, links[2]))));
        assertEquals(new Proposal(rule.rule(), nextVersion(), 2), play(new Step.ProposeVersion(ROBOT,
                Optional.of(APPLE), rule.rule(), content("one", IN_APPLE, SOURCE, links[2]))));
    }

    @Test
    void aPublicProjectMayNotNameItsOldVersionOnceItsRuleIsHidden() {
        var old = propose(APPLE, content("old", IN_APPLE));
        yes(old);
        var replaces = new Link.Replaces(old.version(), Optional.empty());
        var rule = propose(APPLE, content("new", IN_APPLE, replaces));
        yes(rule);
        assertEquals(new Proposal(rule.rule(), nextVersion(), 2), play(new Step.ProposeVersion(ROBOT,
                Optional.of(APPLE), rule.rule(), content("newer", IN_APPLE, replaces))));

        play(new Step.AllowInPublic(ALICE, rule.version()));
        play(new Step.ChangeProject(ALICE, project(APPLE, "Apple", true, "java")));
        // The old version was replaced before it was allowed, and its rule was in force: unknown.
        assertEquals(new Reason.UnknownVersion(old.version()), play(new Step.ProposeVersion(ROBOT,
                Optional.of(APPLE), rule.rule(), content("newest", IN_APPLE, replaces))));
    }

    @Test
    void aLinkIsNotKeptForAPublicProjectIfTheOldVersionWasNeverAllowed() {
        var old = propose(APPLE, content("old", IN_APPLE));
        yes(old);
        var replaces = new Link.Replaces(old.version(), Optional.empty());
        var rule = proposeForOwner(content("new", IN_APPLE, replaces));
        yes(rule);
        play(new Step.AllowInPublic(ALICE, rule.version()));
        // A later version makes the rule of the old one known again, so the project may name its old proposal.
        var later = version(old, content("old, again", IN_APPLE));
        yes(later);
        play(new Step.AllowInPublic(ALICE, later.version()));
        play(new Step.ChangeProject(ALICE, project(APPLE, "Apple", true, "java")));

        assertEquals(new Reason.NotInForce(old.version()), play(new Step.ProposeVersion(ROBOT,
                Optional.of(APPLE), rule.rule(), content("newer", IN_APPLE, replaces))));
    }

    @Test
    void aLinkIsNotKeptForAPublicProjectIfTheVersionThatHadItWasNeverAllowed() {
        var old = proposeForOwner(content("old", IN_APPLE));
        yes(old);
        play(new Step.AllowInPublic(ALICE, old.version()));
        var replaces = new Link.Replaces(old.version(), Optional.empty());
        var rule = proposeForOwner(content("new", IN_APPLE, replaces));
        yes(rule);
        // The project gets only this version. Its link names the old one, but replaces only a part of it.
        var second = version(rule, content("newer", IN_APPLE,
                new Link.Replaces(old.version(), Optional.of("a part"))));
        yes(second);
        play(new Step.AllowInPublic(ALICE, second.version()));
        play(new Step.ChangeProject(ALICE, project(APPLE, "Apple", true, "java")));

        assertEquals(new Reason.NotInForce(old.version()), play(new Step.ProposeVersion(ROBOT,
                Optional.of(APPLE), rule.rule(), content("newest", IN_APPLE, replaces))));
    }

    @Test
    void rulesAreSortedByPriorityThenByTheTextOfTheIdentifier() {
        var low = proposeForOwner(new Content("low", "because", Priority.P2, IN_APPLE, Set.of(), Set.of(), List.of()));
        // Java compares identifiers as signed numbers, so this one would come first.
        id = -1;
        var last = proposeForOwner(content("last", IN_APPLE));
        id = 40;
        var first = proposeForOwner(content("first", IN_APPLE));
        assertEquals(List.of(first.rule(), last.rule(), low.rule()),
                model.rules().stream().map(rule -> rule.id()).toList());
        yes(last);
        yes(low);
        yes(first);
        assertEquals(List.of(first.rule(), last.rule(), low.rule()),
                ((List<?>) model.rulesFor(APPLE)).stream().map(given -> ((GivenRule) given).rule()).toList());

        // A proposal is sorted by what it says itself, not by what its rule says so far.
        var waiting = version(low, content("low no more", IN_APPLE));
        version(first, new Content("first no more", "because", Priority.P2, IN_APPLE, Set.of(), Set.of(), List.of()));
        assertEquals(List.of(waiting.rule(), first.rule()),
                model.waitingProposals().stream().map(rule -> rule.id()).toList());
        assertEquals(List.of(first.rule(), last.rule(), low.rule()),
                model.rules().stream().map(rule -> rule.id()).toList());
    }

    private Object play(Step step) {
        minute++;
        return model.play(step, () -> at(minute).plusNanos(999), this::nextId);
    }

    /** Negative numbers give identifiers that begin with f. */
    private UUID nextId() {
        return new UUID(id < 0 ? id-- : ++id, 0);
    }

    private VersionId nextVersion() {
        return new VersionId(new UUID(id + 1, 0));
    }

    private Proposal proposeForOwner(Content content) {
        return (Proposal) play(new Step.ProposeRule(ALICE, OWNER, content));
    }

    private Proposal propose(ProjectId asker, Content content) {
        return (Proposal) play(new Step.ProposeRule(ROBOT, Optional.of(asker), content));
    }

    private Proposal version(Proposal rule, Content content) {
        return (Proposal) play(new Step.ProposeVersion(ALICE, OWNER, rule.rule(), content));
    }

    private Object answer(Proposal proposal, boolean yes) {
        return play(new Step.AnswerVersion(ALICE, proposal.version(), yes));
    }

    private void yes(Proposal proposal) {
        assertEquals(DONE, answer(proposal, true));
    }

    private List<State> states(Proposal rule) {
        return model.rules().stream().filter(other -> other.id().equals(rule.rule())).findFirst().orElseThrow()
                .versions().stream().map(Version::state).toList();
    }

    private static GivenRule given(Proposal proposal, Content content) {
        return new GivenRule(proposal.rule(), proposal.version(), proposal.number(), content);
    }
}
