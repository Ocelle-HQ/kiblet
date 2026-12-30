// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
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
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What public projects would get. That it is what they then do get is also tested by the random histories. */
class PreviewTest {

    private static final Link SOURCE = new Link.ComesFrom("the handbook");

    private final DeskFixture desks = new DeskFixture();
    private final OwnerDesk owner = desks.owner;

    private static GivenRule given(Proposal proposal, Content content) {
        return new GivenRule(proposal.rule(), proposal.version(), proposal.number(), content);
    }

    private static Preview.LeftOut never(Link link) {
        return new Preview.LeftOut(link, false);
    }

    private static Preview.LeftOut later(Link link) {
        return new Preview.LeftOut(link, true);
    }

    /** What the preview of a rule for the project apple leaves out. */
    private List<Preview.LeftOut> leftOut(Proposal proposal) {
        var previews = owner.preview(proposal.version());
        assertEquals(1, previews.size());
        assertEquals(Set.of(APPLE), previews.getFirst().projects());
        return previews.getFirst().leftOut();
    }

    @Test
    void aRuleForAPrivateProjectIsShownAsIfItWerePublic() {
        var old = desks.released(desks.inForce("old", IN_APPLE));
        var waiting = owner.proposeRule(content("a", IN_APPLE, SOURCE, part(old)));

        var expected = given(waiting, content("a", IN_APPLE, part(old)));
        assertEquals(List.of(new Preview(Set.of(APPLE), expected, List.of(never(SOURCE)))),
                owner.preview(waiting.version()));

        desks.released(desks.yes(waiting));
        desks.setPublic(APPLE, true);
        assertEquals(expected, desks.apple.rules().getLast());
    }

    @Test
    void theVersionInForceIsShownWithoutAYes() {
        var rule = desks.inForce("a", IN_APPLE, SOURCE);
        var expected = List.of(new Preview(Set.of(APPLE), given(rule, content("a", IN_APPLE)),
                List.of(never(SOURCE))));

        assertEquals(expected, owner.preview(rule.version()));
        desks.released(rule);
        assertEquals(expected, owner.preview(rule.version()));
    }

    /** Public projects that get the same share an entry; one made later gets only what is for all projects. */
    @Test
    void projectsWithTheSameResultShareOneEntry() {
        var cherry = new ProjectId("cherry");
        owner.makeProject(cherry, "Cherry", Set.of());
        owner.makeProject(new ProjectId("private"), "Private", Set.of());
        List.of(APPLE, BANANA, cherry).forEach(project -> desks.setPublic(project, true));
        var inApple = desks.released(desks.inForce("only there", IN_APPLE));
        var waiting = owner.proposeRule(content("a", EVERYWHERE, part(inApple)));

        assertEquals(List.of(
                new Preview(Set.of(APPLE), given(waiting, content("a", EVERYWHERE, part(inApple))), List.of()),
                new Preview(Set.of(BANANA, cherry), given(waiting, content("a", EVERYWHERE)),
                        List.of(never(part(inApple))))),
                owner.preview(waiting.version()));
    }

    @Test
    void aProjectMadeLaterHasAnEntryOfItsOwnIfNoneGetsTheSame() {
        var waiting = owner.proposeRule(content("a", EVERYWHERE));
        var later = new Preview(Set.of(), given(waiting, content("a", EVERYWHERE)), List.of());

        assertEquals(List.of(later), owner.preview(waiting.version()));

        desks.setPublic(APPLE, true);
        var inApple = desks.released(desks.inForce("only there", IN_APPLE));
        var linked = owner.proposeRule(content("b", EVERYWHERE, against(inApple)));
        assertEquals(List.of(
                new Preview(Set.of(APPLE), given(linked, content("b", EVERYWHERE, against(inApple))), List.of()),
                new Preview(Set.of(), given(linked, content("b", EVERYWHERE)), List.of(later(against(inApple))))),
                owner.preview(linked.version()));
    }

    /** It gets a link that no other project gets once it becomes public, so the owner has to see it before the yes. */
    @Test
    void aPrivateProjectThatWouldGetSomethingElseIsNamedInARuleForAllProjects() {
        desks.setPublic(BANANA, true);
        var inApple = desks.released(desks.inForce("only there", IN_APPLE));
        var waiting = owner.proposeRule(content("a", EVERYWHERE, part(inApple)));

        var expected = given(waiting, content("a", EVERYWHERE, part(inApple)));
        assertEquals(List.of(new Preview(Set.of(APPLE), expected, List.of()),
                new Preview(Set.of(BANANA), given(waiting, content("a", EVERYWHERE)),
                        List.of(never(part(inApple))))),
                owner.preview(waiting.version()));

        desks.released(desks.yes(waiting));
        desks.setPublic(APPLE, true);
        assertEquals(expected, desks.apple.rules().getLast());
    }

    @Test
    void aPrivateProjectIsAlsoNamedIfALinkCanAppearOnlyThere() {
        var inApple = desks.inForce("only there", IN_APPLE);
        var waiting = owner.proposeRule(content("a", EVERYWHERE, part(inApple)));

        var expected = given(waiting, content("a", EVERYWHERE));
        assertEquals(List.of(new Preview(Set.of(APPLE), expected, List.of(later(part(inApple)))),
                new Preview(Set.of(), expected, List.of(never(part(inApple))))),
                owner.preview(waiting.version()));
    }

    // Links that are left out

    @Test
    void aContradictedRuleCanAlwaysAppear() {
        var elsewhere = desks.released(desks.inForce("elsewhere", IN_BANANA));
        var waits = owner.proposeRule(content("waits", IN_APPLE));
        var notReleased = desks.inForce("not released", IN_APPLE);
        var ended = desks.released(desks.inForce("ended", IN_APPLE));
        owner.withdraw(ended.version());

        var links = new Link[] {against(elsewhere), against(waits), against(notReleased), against(ended)};
        assertEquals(List.of(later(links[0]), later(links[1]), later(links[2]), later(links[3])),
                leftOut(owner.proposeRule(content("a", IN_APPLE, links))));
    }

    @Test
    void aVersionCanAppearIfItAppliesThereAndWaitsOrIsInForce() {
        var elsewhere = desks.released(desks.inForce("elsewhere", IN_BANANA));
        var waits = owner.proposeRule(content("waits", IN_APPLE));
        var notReleased = desks.inForce("not released", IN_APPLE);
        var replaced = desks.inForce("replaced", IN_APPLE);
        desks.inForce(replaced, "newer", IN_APPLE);
        var rejected = owner.proposeRule(content("rejected", IN_APPLE));
        owner.no(rejected.version());

        assertEquals(List.of(never(part(elsewhere)), later(part(waits)), later(part(notReleased)),
                never(part(replaced)), never(part(rejected))),
                leftOut(owner.proposeRule(content("a", IN_APPLE, part(elsewhere), part(waits), part(notReleased),
                        part(replaced), part(rejected)))));
    }

    /** The yes itself ends the old version, so it cannot be approved for public projects any more. */
    @Test
    void theVersionThatTheYesReplacesCannotAppearAndNeitherCanItsWaitingOne() {
        var old = desks.inForce("old", IN_APPLE);
        var oldWaiting = owner.proposeVersion(old.rule(), content("old, better", IN_APPLE));
        var waiting = owner.proposeRule(content("a", IN_APPLE, whole(old), part(oldWaiting)));

        assertEquals(List.of(never(whole(old)), never(part(oldWaiting))), leftOut(waiting));
    }

    @Test
    void aReplacedVersionThatWasReleasedIsGiven() {
        var old = desks.released(desks.inForce("old", IN_APPLE));
        var waiting = owner.proposeRule(content("a", IN_APPLE, whole(old), against(old)));

        // The rule itself is no longer given, because the yes ends it.
        assertEquals(List.of(new Preview(Set.of(APPLE), given(waiting, content("a", IN_APPLE, whole(old))),
                List.of(later(against(old))))), owner.preview(waiting.version()));
    }

    @Test
    void aReplacementThatIsNoLongerPossibleIsShownAndNotRefused() {
        var old = desks.inForce("old", IN_APPLE);
        var waiting = owner.proposeRule(content("a", IN_APPLE, whole(old)));
        owner.withdraw(old.version());

        assertEquals(List.of(never(whole(old))), leftOut(waiting));
        desks.assertRefused(new Reason.NotInForce(old.version()), () -> owner.yes(waiting.version()));
    }

    // Refusals

    @Test
    void onlyAVersionThatWaitsOrIsInForceHasAPreview() {
        var first = desks.inForce("a", IN_APPLE);
        desks.inForce(first, "b", IN_APPLE);
        var rejected = owner.proposeRule(content("c", IN_APPLE));
        owner.no(rejected.version());

        desks.assertRefused(new Reason.UnknownVersion(NO_VERSION), () -> owner.preview(NO_VERSION));
        for (var ended : List.of(first, rejected)) {
            desks.assertRefused(new Reason.NotInForce(ended.version()), () -> owner.preview(ended.version()));
        }
    }
}
