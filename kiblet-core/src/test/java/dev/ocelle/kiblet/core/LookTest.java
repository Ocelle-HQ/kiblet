// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NO_VERSION;
import static dev.ocelle.kiblet.core.DeskFixture.against;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.part;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What the owner is shown before a yes. */
class LookTest {

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;

    private List<Look.Named> named(Proposal... proposals) {
        return Stream.of(proposals).map(proposal -> new Look.Named(proposal.rule(), desks.version(proposal))).toList();
    }

    private Look look(Proposal proposal, Optional<Proposal> inForce, List<Look.Named> ends,
            List<Look.Named> outdates, List<Look.Named> linked) {
        return new Look(proposal.rule(), desks.version(proposal), inForce.map(desks::version), ends, outdates, linked);
    }

    @Test
    void aNewRuleEndsNothing() {
        var waiting = owner.proposeRule(content("a", IN_APPLE, new Link.ComesFrom("the handbook")));

        assertEquals(look(waiting, Optional.empty(), List.of(), List.of(), List.of()), owner.look(waiting.version()));
    }

    /** What the look says is what the yes then does. */
    @Test
    void aNewVersionShowsTheOneInForceAndWhatEndsWithItsWaitingVersion() {
        var old = desks.inForce("old", IN_APPLE);
        var other = desks.inForce("other", IN_BANANA);
        var oldWaiting = owner.proposeVersion(old.rule(), content("old, better", IN_APPLE));
        var first = desks.inForce("a", EVERYWHERE);
        var second = owner.proposeVersion(first.rule(), content("b", EVERYWHERE, whole(old), whole(other), whole(old)));

        assertEquals(look(second, Optional.of(first), named(old, other), named(oldWaiting), named(old, other)),
                owner.look(second.version()));

        desks.yes(second);
        assertEquals(List.of(State.REPLACED, State.REPLACED, State.OUTDATED, State.REPLACED),
                Stream.of(old, other, oldWaiting, first).map(desks::state).toList());
    }

    @Test
    void theWaitingVersionsOfEveryRuleThatEndsAreShown() {
        var old = desks.inForce("old", IN_APPLE);
        var other = desks.inForce("other", IN_APPLE);
        var oldWaiting = owner.proposeVersion(old.rule(), content("old, better", IN_APPLE));
        var otherWaiting = owner.proposeVersion(other.rule(), content("other, better", IN_APPLE));
        var waiting = owner.proposeRule(content("both", IN_APPLE, whole(old), whole(other)));

        assertEquals(look(waiting, Optional.empty(), named(old, other), named(oldWaiting, otherWaiting),
                named(old, other)), owner.look(waiting.version()));

        desks.yes(waiting);
        assertEquals(List.of(State.OUTDATED, State.OUTDATED),
                Stream.of(oldWaiting, otherWaiting).map(desks::state).toList());
    }

    @Test
    void aPartAndAContradictionEndNothingButAreShown() {
        var partly = desks.inForce("partly", IN_APPLE);
        var inForce = desks.inForce("in force", IN_APPLE);
        owner.proposeVersion(inForce.rule(), content("newer", IN_APPLE));
        var ended = desks.inForce("ended", IN_APPLE);
        var newest = desks.inForce(ended, "newest", IN_APPLE);
        owner.withdraw(newest.version());
        var waiting = owner.proposeRule(content("a", IN_APPLE, part(partly), against(inForce), against(ended)));

        assertEquals(look(waiting, Optional.empty(), List.of(), List.of(), named(partly, inForce, newest)),
                owner.look(waiting.version()));
    }

    @Test
    void aReplacementThatIsNoLongerPossibleEndsNothing() {
        var gone = desks.inForce("gone", IN_APPLE);
        var still = desks.inForce("still", IN_APPLE);
        var waiting = owner.proposeRule(content("a", IN_APPLE, whole(gone), whole(still)));
        desks.inForce(gone, "newer", IN_APPLE);

        assertEquals(look(waiting, Optional.empty(), named(still), List.of(), named(gone, still)),
                owner.look(waiting.version()));
        desks.assertRefused(new Reason.NotInForce(gone.version()), () -> owner.yes(waiting.version()));
    }

    @Test
    void aVersionThatDoesNotWaitEndsNothing() {
        var old = desks.inForce("old", IN_APPLE);
        var rejected = owner.proposeRule(content("a", IN_APPLE, whole(old)));
        owner.no(rejected.version());
        var inForce = desks.inForce("b", IN_APPLE, part(old));

        assertEquals(look(rejected, Optional.empty(), List.of(), List.of(), named(old)),
                owner.look(rejected.version()));
        assertEquals(look(inForce, Optional.of(inForce), List.of(), List.of(), named(old)),
                owner.look(inForce.version()));
    }

    @Test
    void anUnknownVersionIsRefused() {
        desks.assertRefused(new Reason.UnknownVersion(NO_VERSION), () -> owner.look(NO_VERSION));
    }
}
