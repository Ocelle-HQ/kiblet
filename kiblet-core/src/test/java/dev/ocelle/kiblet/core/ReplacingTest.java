// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.part;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.store.Act;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** One rule replaces another. */
class ReplacingTest {

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;

    @Test
    void theOldRuleIsReplacedOnlyAtTheYes() {
        var old = desks.inForce("old", IN_APPLE);

        var next = owner.proposeRule(content("new", IN_APPLE, whole(old)));

        assertEquals(State.IN_FORCE, desks.state(old));
        desks.yes(next);
        assertEquals(State.REPLACED, desks.state(old));
        assertEquals(State.IN_FORCE, desks.state(next));
    }

    @Test
    void aNoReplacesNothing() {
        var old = desks.inForce("old", IN_APPLE);

        owner.no(owner.proposeRule(content("new", IN_APPLE, whole(old))).version());

        assertEquals(State.IN_FORCE, desks.state(old));
    }

    @Test
    void aYesWritesEverythingThatFollowsInOneEntry() {
        var old = desks.inForce("old", IN_APPLE);
        var oldWaiting = owner.proposeVersion(old.rule(), content("old, better", IN_APPLE));
        var other = desks.inForce("other", IN_BANANA);
        var first = desks.inForce("new", IN_APPLE);
        var second = owner.proposeVersion(first.rule(), content("all", EVERYWHERE, whole(old), whole(other)));

        desks.yes(second);

        assertEquals(new Act.Approved(second.version(),
                Set.of(first.version(), old.version(), other.version()), Set.of(oldWaiting.version())),
                owner.history().getLast().act());
        assertEquals(State.OUTDATED, desks.state(oldWaiting));
    }

    @Test
    void replacingAPartLeavesBothInForce() {
        var old = desks.inForce("old", EVERYWHERE);
        var oldWaiting = owner.proposeVersion(old.rule(), content("old, better", EVERYWHERE));

        // Neither the state nor where it applies matters for a part.
        desks.inForce("new", IN_APPLE, part(old), part(oldWaiting));

        assertEquals(State.IN_FORCE, desks.state(old));
        assertEquals(State.WAITING, desks.state(oldWaiting));
    }

    @Test
    void onlyAVersionInForceCanBeReplaced() {
        var waiting = owner.proposeRule(content("waiting", IN_APPLE));
        var withdrawn = desks.inForce("withdrawn", IN_APPLE);
        owner.withdraw(withdrawn.version());

        for (var old : Set.of(waiting, withdrawn)) {
            desks.assertRefused(new Reason.NotInForce(old.version()),
                    () -> owner.proposeRule(content("new", IN_APPLE, whole(old))));
        }
    }

    @Test
    void theSameHoldsForAProject() {
        var own = desks.apple.proposeRule(content("own", IN_APPLE));

        desks.assertRefused(new Reason.NotInForce(own.version()),
                () -> desks.apple.proposeRule(content("new", IN_APPLE, whole(own))));
        desks.yes(own);
        assertEquals(1, desks.apple.proposeRule(content("new", IN_APPLE, whole(own))).number());
    }

    @Test
    void aReplacementAppliesWhereverTheOldRuleDoes() {
        var everywhere = desks.inForce("everywhere", EVERYWHERE);
        var banana = desks.inForce("banana", IN_BANANA);

        desks.assertRefused(new Reason.ReachNotCovered(everywhere.version()),
                () -> owner.proposeRule(content("new", IN_APPLE, whole(everywhere))));
        desks.assertRefused(new Reason.ReachNotCovered(banana.version()),
                () -> owner.proposeRule(content("new", IN_APPLE, whole(banana))));
        desks.assertRefused(new Reason.ReachNotCovered(everywhere.version()),
                () -> desks.apple.proposeRule(content("new", IN_APPLE, whole(everywhere))));
        assertEquals(1, desks.apple.proposeRule(content("new", EVERYWHERE, whole(everywhere))).number());
        assertEquals(1, owner.proposeRule(content("new", EVERYWHERE, whole(banana))).number());
    }

    @Test
    void eachLinkIsCheckedForBothBeforeTheNext() {
        var everywhere = desks.inForce("everywhere", EVERYWHERE);
        var waiting = owner.proposeRule(content("waiting", EVERYWHERE));

        desks.assertRefused(new Reason.ReachNotCovered(everywhere.version()),
                () -> owner.proposeRule(content("new", IN_APPLE, whole(everywhere), whole(waiting))));
        desks.assertRefused(new Reason.NotInForce(waiting.version()),
                () -> owner.proposeRule(content("new", IN_APPLE, whole(waiting), whole(everywhere))));
    }

    @Test
    void theLimitsAreCheckedAgainAtTheYes() {
        var old = desks.inForce("old", IN_APPLE);
        var next = owner.proposeRule(content("new", IN_APPLE, whole(old)));
        var newer = desks.inForce(old, "old, better", IN_APPLE);

        desks.assertRefused(new Reason.NotInForce(old.version()), () -> owner.yes(next.version()));
        assertEquals(State.IN_FORCE, desks.state(newer));

        owner.no(next.version());
        assertEquals(State.REJECTED, desks.state(next));
    }

    @Test
    void ofTwoReplacementsOfOneVersionOnlyTheFirstGetsAYes() {
        var old = desks.inForce("old", IN_APPLE);
        var one = owner.proposeRule(content("one", IN_APPLE, whole(old)));
        var two = owner.proposeRule(content("two", IN_APPLE, whole(old)));
        desks.yes(one);

        desks.assertRefused(new Reason.NotInForce(old.version()), () -> owner.yes(two.version()));
    }

    // A link that is kept

    @Test
    void aNewVersionMayKeepTheLinkWithoutANewEffect() {
        var old = desks.inForce("old", EVERYWHERE);
        var first = desks.inForce("new", EVERYWHERE, whole(old));

        // The old version is no longer in force, and the new one no longer applies everywhere.
        var second = desks.inForce(first, "newer", IN_APPLE, whole(old));

        assertEquals(new Act.Approved(second.version(), Set.of(first.version()), Set.of()),
                owner.history().getLast().act());
    }

    @Test
    void theLinkOfAnyEarlierApprovedVersionIsKept() {
        var old = desks.inForce("old", IN_APPLE);
        var first = desks.inForce("new", IN_APPLE, whole(old));
        desks.inForce(first, "without the link", IN_APPLE);
        var third = desks.inForce(first, "third", IN_APPLE);
        owner.withdraw(third.version());

        var fourth = desks.inForce(first, "again", IN_APPLE, whole(old));

        assertEquals(State.IN_FORCE, desks.state(fourth));
    }

    @Test
    void aKeptLinkLeavesALaterVersionOfTheOldRuleAlone() {
        var old = desks.inForce("old", IN_APPLE);
        var first = desks.inForce("new", IN_APPLE, whole(old));
        var back = desks.inForce(old, "old, back again", IN_APPLE);
        var backWaiting = owner.proposeVersion(old.rule(), content("old, better", IN_APPLE));

        desks.inForce(first, "newer", IN_APPLE, whole(old));

        assertEquals(State.IN_FORCE, desks.state(back));
        assertEquals(State.WAITING, desks.state(backWaiting));
    }

    @Test
    void aRejectedOrOutdatedVersionKeepsNoLink() {
        var old = desks.inForce("old", IN_APPLE);
        var first = desks.inForce("new", IN_APPLE);
        var rejected = owner.proposeVersion(first.rule(), content("rejected", IN_APPLE, whole(old)));
        owner.no(rejected.version());
        owner.proposeVersion(first.rule(), content("outdated", IN_APPLE, whole(old)));
        owner.proposeVersion(first.rule(), content("waiting", IN_APPLE));
        owner.withdraw(old.version());

        desks.assertRefused(new Reason.NotInForce(old.version()),
                () -> owner.proposeVersion(first.rule(), content("newer", IN_APPLE, whole(old))));
    }

    @Test
    void aLinkToAPartIsNotAReplacementThatCanBeKept() {
        var old = desks.inForce("old", IN_APPLE);
        var first = desks.inForce("new", IN_APPLE, part(old));
        owner.withdraw(old.version());

        desks.assertRefused(new Reason.NotInForce(old.version()),
                () -> owner.proposeVersion(first.rule(), content("newer", IN_APPLE, whole(old))));
    }

    @Test
    void aProjectMayKeepALinkThatItGets() {
        var old = desks.inForce("old", IN_APPLE);
        var first = desks.inForce("new", IN_APPLE, whole(old));

        var second = desks.apple.proposeVersion(first.rule(), content("newer", IN_APPLE, whole(old)));

        assertEquals(2, second.number());
        desks.yes(second);
        assertEquals(State.IN_FORCE, desks.state(second));
    }

    @Test
    void aProjectMayNotKeepALinkThatItDoesNotGet() {
        var old = desks.inForce("old", IN_APPLE);
        var own = desks.inForce("own", IN_APPLE, whole(old));
        desks.setPublic(APPLE, true);
        desks.released(own);

        desks.assertUnknownVersion(old.version(), version ->
                () -> desks.apple.proposeVersion(own.rule(), content("newer", IN_APPLE, whole(version))));
    }

    @Test
    void aPublicProjectMayKeepALinkThatItGets() {
        var old = desks.released(desks.inForce("old", IN_APPLE));
        var first = desks.released(desks.inForce("new", IN_APPLE, whole(old)));
        desks.setPublic(APPLE, true);

        assertEquals(2, desks.apple.proposeVersion(first.rule(), content("newer", IN_APPLE, whole(old))).number());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aPublicProjectGetsTheSameAnswerWithAndWithoutALinkToAVersionThatIsNotReleased(boolean linked) {
        // Proposed before the project became public, so it is unknown now.
        var old = desks.yes(desks.apple.proposeRule(content("old", IN_APPLE)));
        var rule = releasedWithNewerOld(old, linked);
        desks.setPublic(APPLE, true);

        assertRefusedWithoutATraceOfTheLink(new Reason.UnknownVersion(old.version()), old, rule);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void theSameHoldsForAVersionThatItProposedInPublic(boolean linked) {
        desks.setPublic(APPLE, true);
        var old = desks.yes(desks.apple.proposeRule(content("old", IN_APPLE)));
        var rule = releasedWithNewerOld(old, linked);

        assertRefusedWithoutATraceOfTheLink(new Reason.NotInForce(old.version()), old, rule);
    }

    private Proposal releasedWithNewerOld(Proposal old, boolean linked) {
        var rule = desks.released(linked
                ? desks.inForce("new", IN_APPLE, whole(old))
                : desks.inForce("new", IN_APPLE));
        // So the project may name the rule of the old version.
        desks.released(desks.inForce(old, "old, better", IN_APPLE));
        return rule;
    }

    private void assertRefusedWithoutATraceOfTheLink(Reason expected, Proposal old, Proposal rule) {
        var newer = owner.rule(old.rule()).versions().getLast();
        assertEquals(List.of(
                new GivenRule(old.rule(), newer.id(), 2, content("old, better", IN_APPLE)),
                new GivenRule(rule.rule(), rule.version(), 1, content("new", IN_APPLE))), desks.apple.rules());
        desks.assertRefused(expected,
                () -> desks.apple.proposeVersion(rule.rule(), content("newer", IN_APPLE, whole(old))));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aPublicProjectGetsTheSameAnswerWithAndWithoutALinkOfAVersionThatWasNotReleased(boolean linked) {
        var old = desks.released(desks.inForce("old", IN_APPLE));
        var first = linked ? desks.inForce("new", IN_APPLE, whole(old)) : desks.inForce("new", IN_APPLE);
        if (!linked) {
            owner.withdraw(old.version());
        }
        var second = desks.released(desks.inForce(first, "newer", IN_APPLE, part(old)));
        desks.setPublic(APPLE, true);

        assertEquals(List.of(new GivenRule(first.rule(), second.version(), 2,
                content("newer", IN_APPLE, part(old)))), desks.apple.rules());
        desks.assertRefused(new Reason.NotInForce(old.version()),
                () -> desks.apple.proposeVersion(first.rule(), content("newest", IN_APPLE, whole(old))));
    }
}
