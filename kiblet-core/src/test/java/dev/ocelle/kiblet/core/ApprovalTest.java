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
import static dev.ocelle.kiblet.core.DeskFixture.against;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.kinds;
import static dev.ocelle.kiblet.core.DeskFixture.part;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static dev.ocelle.kiblet.core.DeskFixture.withKinds;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Writing and approving in one step, the yes for a public project, and a no to many. */
class ApprovalTest {

    private static final VersionId MINE = new VersionId(new UUID(8, 1));
    private static final Answer YES = new Answer(true, ALICE, NOW);

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;

    private Proposal write(Content content, boolean shownPublic) {
        return owner.writeAndApprove(MINE, Optional.empty(), Optional.empty(), content, shownPublic);
    }

    private Proposal write(Proposal seen, Content content) {
        return owner.writeAndApprove(MINE, Optional.of(seen.rule()), Optional.of(seen.version()), content, false);
    }

    private List<Act> lastActs(int count) {
        var history = owner.history();
        return history.subList(history.size() - count, history.size()).stream().map(Entry::act).toList();
    }

    // Write and approve

    @Test
    void aNewRuleIsStoredWithItsYes() {
        var before = owner.history().size();

        var written = write(content("a", IN_APPLE), false);

        assertEquals(new Proposal(written.rule(), MINE, 1), written);
        assertEquals(new Version(MINE, 1, content("a", IN_APPLE), ALICE, NOW, Optional.empty(), State.IN_FORCE,
                Optional.of(YES), Optional.empty()), desks.version(written));
        assertEquals(before + 2, owner.history().size());
        assertEquals(List.of(
                new Act.Proposed(written.rule(), MINE, 1, content("a", IN_APPLE), Optional.empty()),
                new Act.Approved(MINE, Set.of(), Set.of())), lastActs(2));
    }

    @Test
    void aNewVersionReplacesWhatAYesWouldReplace() {
        var first = desks.inForce("a", IN_APPLE);
        var old = desks.inForce("old", IN_APPLE);
        var oldWaiting = owner.proposeVersion(old.rule(), content("old, better", IN_APPLE));

        var written = write(first, content("b", IN_APPLE, whole(old)));

        assertEquals(new Proposal(first.rule(), MINE, 2), written);
        assertEquals(new Act.Approved(MINE, Set.of(first.version(), old.version()), Set.of(oldWaiting.version())),
                owner.history().getLast().act());
    }

    @ParameterizedTest
    @ValueSource(strings = {"b", "from an agent"})
    void aWaitingVersionAlsoWithTheSameTextDoesNotStopTheOwner(String proposed) {
        var first = desks.inForce("a", IN_APPLE);
        var waiting = desks.apple.proposeVersion(first.rule(), content(proposed, IN_APPLE));

        var written = write(first, content("b", IN_APPLE));

        assertEquals(3, written.number());
        assertEquals(State.IN_FORCE, desks.state(written));
        assertEquals(content("b", IN_APPLE), desks.version(written).content());
        assertEquals(State.OUTDATED, desks.state(waiting));
    }

    @Test
    void aRuleOfWhichNothingIsInForceIsWrittenWithoutASeenVersion() {
        var withdrawn = desks.inForce("a", IN_APPLE);
        owner.withdraw(withdrawn.version());

        var written = owner.writeAndApprove(MINE, Optional.of(withdrawn.rule()), Optional.empty(),
                content("a", IN_APPLE), false);

        assertEquals(State.IN_FORCE, desks.state(written));
    }

    @Test
    void aReplacementThatAnApprovedVersionHasIsKept() {
        var old = desks.inForce("old", IN_APPLE);
        var first = desks.inForce("a", IN_APPLE, whole(old));

        assertEquals(State.IN_FORCE, desks.state(write(first, content("b", IN_APPLE, whole(old)))));
    }

    /** Each content has every later mistake too, so that the order shows. */
    @Test
    void theRefusalsComeInTheOrderOfTheContract() {
        var other = desks.inForce("other", IN_BANANA);
        var rule = desks.inForce("a", IN_APPLE);
        var taken = other.version();
        var allWrong = withKinds(content("b", new Reach.OneProject(NOWHERE), part(rule), part(NO_VERSION)), "paint");

        refused(new Reason.Blank(Reason.Field.TEXT), taken, NO_RULE, Optional.of(NO_VERSION), content(" ", IN_APPLE));
        refused(new Reason.VersionExists(taken), taken, NO_RULE, Optional.of(NO_VERSION), allWrong);
        refused(new Reason.UnknownRule(NO_RULE), MINE, NO_RULE, Optional.of(NO_VERSION), allWrong);
        refused(new Reason.NotTheVersionInForce(Optional.of(rule.version())), MINE, rule.rule(),
                Optional.of(NO_VERSION), content("a", IN_APPLE));
        refused(new Reason.NotTheVersionInForce(Optional.of(rule.version())), MINE, rule.rule(), Optional.empty(),
                allWrong);
        var seen = Optional.of(rule.version());
        refused(new Reason.Unchanged(), MINE, rule.rule(), seen, content("a", IN_APPLE));
        refused(new Reason.OwnRule(), MINE, rule.rule(), seen, allWrong);
        refused(new Reason.UnknownProject(NOWHERE), MINE, rule.rule(), seen,
                withKinds(content("b", new Reach.OneProject(NOWHERE), part(NO_VERSION)), "paint"));
        refused(new Reason.UnknownKinds(kinds("build")), MINE, rule.rule(), seen,
                withKinds(content("b", IN_BANANA, part(NO_VERSION)), "paint"));
        refused(new Reason.UnknownVersion(NO_VERSION), MINE, rule.rule(), seen,
                content("b", IN_APPLE, whole(other), part(NO_VERSION)));
        refused(new Reason.ReachNotCovered(taken), MINE, rule.rule(), seen, content("b", IN_APPLE, whole(other)));
        owner.withdraw(taken);
        refused(new Reason.NotInForce(taken), MINE, rule.rule(), seen, content("b", IN_APPLE, whole(other)));
        refused(new Reason.NeedsSeparateYes(), MINE, rule.rule(), seen, content("b", IN_APPLE));
    }

    /** With the words about the public project, which is private here: the last refusal of all. */
    private void refused(Reason expected, VersionId id, RuleId rule, Optional<VersionId> seen, Content content) {
        desks.assertRefused(expected, () -> owner.writeAndApprove(id, Optional.of(rule), seen, content, true));
    }

    @Test
    void ofANewRuleNoVersionCanHaveBeenSeen() {
        desks.assertRefused(new Reason.NotTheVersionInForce(Optional.empty()), () -> owner.writeAndApprove(
                MINE, Optional.empty(), Optional.of(NO_VERSION), content("a", IN_APPLE), false));
    }

    @Test
    void anIdentifierOfTheSameRuleIsTakenToo() {
        var first = desks.inForce("a", IN_APPLE);

        desks.assertRefused(new Reason.VersionExists(first.version()), () -> owner.writeAndApprove(first.version(),
                Optional.of(first.rule()), Optional.of(first.version()), content("b", IN_APPLE), false));
    }

    /** What the owner looked at is what counts: the plain yes fails, and the own text does not. */
    @Test
    void anAgentProposesBetweenTheLookAndTheYes() {
        var first = desks.inForce("a", IN_APPLE);
        var shown = desks.apple.proposeVersion(first.rule(), content("b", IN_APPLE));
        var look = owner.look(shown.version());

        var newer = desks.apple.proposeVersion(first.rule(), content("not seen", IN_APPLE));

        desks.assertRefused(new Reason.NotNewest(newer.version()), () -> owner.yes(shown.version(), false));
        var written = owner.writeAndApprove(MINE, Optional.of(look.rule()), look.inForce().map(Version::id),
                look.version().content(), false);
        assertEquals(content("b", IN_APPLE), desks.version(written).content());
        assertEquals(State.OUTDATED, desks.state(newer));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void aStoreThatFailsAtAnyActLeavesNothing(int failing) {
        var store = new MemoryStore();
        var before = new DeskFixture(store);
        before.setPublic(APPLE, true);
        var history = before.owner.history();
        var failure = new StoreFailed("full", false, null);
        var broken = new Kiblet(new FailsAtAct(store, failing, failure), () -> NOW, UUID::randomUUID)
                .forOwner(ALICE);
        var content = content("a", IN_APPLE);
        Optional<RuleId> aNewRule = Optional.empty();
        Optional<VersionId> nothingSeen = Optional.empty();

        assertSame(failure, assertThrows(StoreFailed.class,
                () -> broken.writeAndApprove(MINE, aNewRule, nothingSeen, content, true)));

        assertEquals(history, before.owner.history());
    }

    // The yes for a public project

    @Test
    void aYesToARuleOfAPublicProjectCanAllowItInPublicToo() {
        desks.setPublic(APPLE, true);
        var proposal = desks.apple.proposeRule(content("a", IN_APPLE));

        owner.yes(proposal.version(), true);

        assertEquals(List.of(new Act.Approved(proposal.version(), Set.of(), Set.of()),
                new Act.AllowedInPublic(proposal.version())), lastActs(2));
        assertEquals(List.of(new GivenRule(proposal.rule(), proposal.version(), 1, content("a", IN_APPLE))),
                desks.apple.rules());
    }

    @Test
    void anOwnTextForAPublicProjectCanBeAllowedInPublicToo() {
        desks.setPublic(APPLE, true);

        var written = write(content("a", IN_APPLE), true);

        assertEquals(List.of(
                new Act.Proposed(written.rule(), MINE, 1, content("a", IN_APPLE), Optional.empty()),
                new Act.Approved(MINE, Set.of(), Set.of()), new Act.AllowedInPublic(MINE)), lastActs(3));
    }

    @Test
    void withoutTheWordsNothingIsAllowedInPublic() {
        desks.setPublic(APPLE, true);
        var proposal = owner.proposeRule(content("a", IN_APPLE));

        owner.yes(proposal.version(), false);
        var written = write(content("b", IN_APPLE), false);

        assertEquals(Optional.empty(), desks.version(proposal).publicPermission());
        assertEquals(Optional.empty(), desks.version(written).publicPermission());
        assertEquals(List.of(), desks.apple.rules());
    }

    @Test
    void aPrivateProjectAndAllProjectsNeedASeparateYes() {
        desks.setPublic(BANANA, true);
        for (var reach : List.of(IN_APPLE, EVERYWHERE)) {
            var waiting = owner.proposeRule(content("a", reach));

            desks.assertRefused(new Reason.NeedsSeparateYes(), () -> owner.yes(waiting.version(), true));
            desks.assertRefused(new Reason.NeedsSeparateYes(), () -> write(content("b", reach), true));
        }
    }

    /** Also when that other version was never in force, and whatever its place among the versions. */
    @Test
    void aRuleWithAVersionForSomethingElseNeedsASeparateYes() {
        desks.setPublic(APPLE, true);
        for (var reach : List.of(IN_BANANA, EVERYWHERE)) {
            var first = owner.proposeRule(content("a", reach));
            var second = owner.proposeVersion(first.rule(), content("b", IN_APPLE));

            desks.assertRefused(new Reason.NeedsSeparateYes(), () -> owner.yes(second.version(), true));
            desks.assertRefused(new Reason.NeedsSeparateYes(), () -> owner.writeAndApprove(MINE,
                    Optional.of(first.rule()), Optional.empty(), content("c", IN_APPLE), true));
        }
    }

    @Test
    void aSeparateYesIsNamedAfterEveryRefusalOfAYes() {
        var old = desks.inForce("old", IN_APPLE);
        var waiting = owner.proposeRule(content("a", IN_APPLE, whole(old)));
        owner.withdraw(old.version());

        desks.assertRefused(new Reason.UnknownVersion(NO_VERSION), () -> owner.yes(NO_VERSION, true));
        desks.assertRefused(new Reason.AlreadyAnswered(YES, Optional.empty()), () -> owner.yes(old.version(), true));
        desks.assertRefused(new Reason.NotInForce(old.version()), () -> owner.yes(waiting.version(), true));
    }

    // A no to many

    @Test
    void eachVersionThatWaitsIsRejectedAndTheOthersHaveTheirReason() {
        var one = owner.proposeRule(content("one", IN_APPLE));
        var answered = desks.inForce("answered", IN_APPLE);
        var outdated = owner.proposeRule(content("outdated", IN_APPLE));
        var newest = owner.proposeVersion(outdated.rule(), content("newest", IN_APPLE));
        var untouched = owner.proposeRule(content("untouched", IN_APPLE, against(one)));
        var before = owner.history().size();

        var notRejected = owner.no(List.of(one.version(), NO_VERSION, answered.version(), one.version(),
                outdated.version(), newest.version()));

        assertEquals(Map.of(NO_VERSION, new Reason.UnknownVersion(NO_VERSION),
                answered.version(), new Reason.AlreadyAnswered(YES, Optional.empty()),
                outdated.version(), new Reason.NotNewest(newest.version())), notRejected);
        assertEquals(before + 2, owner.history().size());
        assertEquals(List.of(new Act.Rejected(one.version()), new Act.Rejected(newest.version())), lastActs(2));
        assertEquals(State.WAITING, desks.state(untouched));
    }

    @Test
    void ifNothingIsRejectedNothingIsAdded() {
        var before = owner.history();

        assertEquals(Map.of(), owner.no(List.of()));
        assertEquals(Set.of(NO_VERSION), owner.no(List.of(NO_VERSION)).keySet());

        assertEquals(before, owner.history());
    }

    /** Hands on the changes of the owner, but adding the given act fails, counted over all changes. */
    private static final class FailsAtAct implements Store {

        private final Store inner;
        private final int failing;
        private final StoreFailed failure;
        private int acts;

        FailsAtAct(Store inner, int failing, StoreFailed failure) {
            this.inner = inner;
            this.failing = failing;
            this.failure = failure;
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return inner.change(asker, changes -> change.apply(new OwnerChanges() {
                @Override
                public void add(Instant at, Act act) {
                    acts++;
                    if (acts == failing) {
                        throw failure;
                    }
                    changes.add(at, act);
                }

                @Override
                public List<Project> projects() {
                    return changes.projects();
                }

                @Override
                public List<Rule> rules() {
                    return changes.rules();
                }

                @Override
                public List<Rule> approved() {
                    return changes.approved();
                }

                @Override
                public Optional<Rule> rule(RuleId rule) {
                    return changes.rule(rule);
                }

                @Override
                public Optional<Rule> now(RuleId rule) {
                    return changes.now(rule);
                }

                @Override
                public Optional<Rule> version(VersionId version) {
                    return changes.version(version);
                }

                @Override
                public void waiting(Consumer<Rule> each) {
                    changes.waiting(each);
                }

                @Override
                public List<RuleId> find(String question) {
                    return changes.find(question);
                }

                @Override
                public List<KnownSource> sources() {
                    return changes.sources();
                }

                @Override
                public Optional<Noticed> newest(SourceKey source, int number) {
                    return changes.newest(source, number);
                }

                @Override
                public MapView map(List<SourceKey> configured) {
                    return changes.map(configured);
                }

                @Override
                public Part since(List<SourceKey> configured, FeedPosition after, int most) {
                    return changes.since(configured, after, most);
                }

                @Override
                public List<Entry> history() {
                    return changes.history();
                }

                @Override
                public void dealtWith(Instant at, EntryId report) {
                    changes.dealtWith(at, report);
                }

                @Override
                public void answer(Instant at, SourceKey source, Noticed now, boolean yes) {
                    changes.answer(at, source, now, yes);
                }

                @Override
                public List<ExceptionRequest> exceptions() {
                    return changes.exceptions();
                }

                @Override
                public Optional<RequestTexts> texts(ExceptionId request) {
                    return changes.texts(request);
                }

                @Override
                public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
                    return changes.drift(project, before, most);
                }

                @Override
                public void answer(Instant at, ExceptionId request, boolean yes) {
                    changes.answer(at, request, yes);
                }

                @Override
                public void withdraw(Instant at, ExceptionId request) {
                    changes.withdraw(at, request);
                }
            }));
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return inner.ask(asker, question);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return inner.ask(asker, question);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return inner.change(asker, change);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return inner.change(reader, change);
        }

        @Override
        public void close() {
            inner.close();
        }
    }
}
