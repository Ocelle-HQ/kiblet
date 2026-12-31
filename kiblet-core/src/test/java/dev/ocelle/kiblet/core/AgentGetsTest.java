// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static dev.ocelle.kiblet.core.DeskFixture.withKinds;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Applying.NotNamed;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class AgentGetsTest {

    private final DeskFixture desks = new DeskFixture();

    private void assertGets(List<String> texts, int leftOutForKinds, int leftOutAsPublic, String... kinds) {
        var gets = desks.owner.whatAgentsGet(APPLE, List.of(kinds));

        assertEquals(texts, gets.applying().rules().stream().map(rule -> rule.content().text()).toList());
        assertEquals(leftOutForKinds + " and " + leftOutAsPublic,
                gets.leftOutForKinds() + " and " + gets.leftOutAsPublic());
    }

    @Test
    void aHiddenVersionOverAPermittedOneIsLeftOut() {
        desks.setPublic(APPLE, true);
        var rule = desks.released(desks.inForce("a", IN_APPLE));
        assertGets(List.of("a"), 0, 0);

        desks.inForce(rule, "b", IN_APPLE);

        assertGets(List.of(), 0, 1);
    }

    @Test
    void ofARuleAndTheHiddenOneThatReplacedItOnlyTheHiddenOneIsLeftOut() {
        desks.setPublic(APPLE, true);
        var old = desks.released(desks.inForce("a", IN_APPLE));

        desks.inForce("b", IN_APPLE, whole(old));

        assertGets(List.of(), 0, 1);
    }

    @Test
    void whatIsNotInForceHereIsNotLeftOut() {
        desks.setPublic(APPLE, true);
        desks.inForce("of another project", IN_BANANA);
        desks.owner.proposeRule(content("waiting", IN_APPLE));
        desks.owner.withdraw(desks.inForce("withdrawn", IN_APPLE).version());

        assertGets(List.of(), 0, 0);
    }

    /** A rule that is left out for both reasons counts once. */
    @Test
    void aHiddenRuleForOtherKindsIsLeftOutAsPublic() {
        desks.yes(desks.owner.proposeRule(withKinds(content("hidden", IN_APPLE), "docs")));
        desks.released(desks.yes(desks.owner.proposeRule(withKinds(content("docs", IN_APPLE), "docs"))));
        desks.released(desks.inForce("always", EVERYWHERE));
        desks.setPublic(APPLE, true);

        assertGets(List.of("always"), 1, 1, "build");
    }

    @Test
    void kindsThatCannotBeUsedLeaveNothingOut() {
        desks.yes(desks.owner.proposeRule(withKinds(content("docs", IN_APPLE), "docs")));
        var fifty = Collections.nCopies(50, "build").toArray(String[]::new);
        var more = Collections.nCopies(51, "build").toArray(String[]::new);

        assertGets(List.of("docs"), 0, 0, "build", "unknown");
        assertGets(List.of(), 1, 0, fifty);
        assertGets(List.of("docs"), 0, 0, more);
        assertEquals(Optional.of(new NotNamed.TooMany(50)),
                desks.owner.whatAgentsGet(APPLE, List.of(more)).applying().kindsNotNamed());
    }

    @Test
    void exceptionsAreNotRead() {
        ExceptionFixture.allowed(desks, desks.inForce("a", IN_APPLE), ExceptionFixture.CASE_1, "b");

        assertEquals(Map.of(), desks.owner.whatAgentsGet(APPLE, List.of()).applying().exceptions());
    }

    @Test
    void anUnknownProjectIsRefused() {
        desks.assertRefused(new Reason.UnknownProject(NOWHERE), () -> desks.owner.whatAgentsGet(NOWHERE, List.of()));
    }

    /** Issue 24, criterion 8. The seeds are fixed, and a failure names its seed and step. */
    @Test
    void itIsWhatTheProjectGetsAndWithBothNumbersEveryRuleInForce() {
        var seen = new HashSet<String>();
        for (var seed = 1; seed <= 20; seed++) {
            new History(seed, seen).run();
        }
        assertEquals(Set.of("left out for both reasons", "a hidden version over a permitted one", "kinds not used"),
                seen);
    }

    private static final class History {

        private static final List<Reach> REACHES = List.of(EVERYWHERE, IN_APPLE, IN_BANANA);
        private static final List<List<String>> KINDS = List.of(List.of(), List.of("build"), List.of("docs"),
                List.of("build", "docs"), List.of("test"));

        private final int seed;
        private final Set<String> seen;
        private final SplittableRandom random;
        private final DeskFixture desks = new DeskFixture();
        private final OwnerDesk owner = desks.owner;
        private int step;

        History(int seed, Set<String> seen) {
            this.seed = seed;
            this.seen = seen;
            this.random = new SplittableRandom(seed);
        }

        void run() {
            try {
                for (step = 1; step <= 40; step++) {
                    act();
                    check(APPLE, desks.apple);
                    check(BANANA, desks.banana);
                }
            } catch (RuntimeException | AssertionError failure) {
                throw new AssertionError("seed " + seed + ", step " + step + ": " + failure.getMessage(), failure);
            }
        }

        private <T> T any(List<T> among) {
            return among.get(random.nextInt(among.size()));
        }

        private void act() {
            var inForce = owner.rulesInForce();
            var what = random.nextInt(12);
            try {
                if (inForce.isEmpty() || what < 3) {
                    answered(owner.proposeRule(written()));
                } else if (what < 4) {
                    answered(owner.proposeRule(written(whole(inForceIn(any(inForce)).id()))));
                } else if (what < 6) {
                    answered(owner.proposeVersion(any(owner.rules()).id(), written()));
                } else if (what < 9) {
                    owner.allowInPublic(inForceIn(any(inForce)).id());
                } else if (what < 10) {
                    owner.withdraw(inForceIn(any(inForce)).id());
                } else {
                    var project = any(owner.projects());
                    owner.setPublic(project.id(), !project.isPublic());
                }
            } catch (Refused _) {
                // Which rules there can be is not the matter here.
            }
        }

        private Content written(Link... links) {
            return withKinds(content("text " + step, any(REACHES), links), any(KINDS).toArray(String[]::new));
        }

        private void answered(Proposal proposal) {
            if (random.nextInt(5) > 0) {
                owner.yes(proposal.version());
            }
        }

        private static Version inForceIn(Rule rule) {
            return rule.versions().getFirst();
        }

        private void check(ProjectId id, ProjectDesk agent) {
            var inForce = owner.rulesInForce().stream()
                    .filter(rule -> !(inForceIn(rule).content().reach() instanceof Reach.OneProject(var other))
                            || other.equals(id)).toList();
            var all = agent.rulesFor(new Work(List.of(), List.of())).rules();
            for (var kinds : KINDS) {
                var expected = agent.rulesFor(new Work(kinds, List.of()));

                var gets = owner.whatAgentsGet(id, kinds);

                assertEquals(expected, gets.applying(), "for " + kinds);
                assertEquals(all.stream().filter(rule -> !expected.rules().contains(rule)).count(),
                        gets.leftOutForKinds(), "left out for " + kinds);
                assertEquals(inForce.size(),
                        gets.applying().rules().size() + gets.leftOutForKinds() + gets.leftOutAsPublic(), "in all");
                note(agent.project(), gets);
            }
        }

        private void note(Project project, AgentGets gets) {
            if (gets.leftOutForKinds() > 0 && gets.leftOutAsPublic() > 0) {
                seen.add("left out for both reasons");
            }
            if (gets.applying().kindsNotNamed().isPresent()) {
                seen.add("kinds not used");
            }
            if (project.isPublic() && owner.rules().stream().anyMatch(rule -> rule.versions().stream().anyMatch(
                    version -> version.state() == State.IN_FORCE && version.publicPermission().isEmpty()
                            && version.content().reach() instanceof Reach.AllProjects)
                    && rule.versions().stream().anyMatch(version -> version.state() == State.REPLACED
                            && version.publicPermission().isPresent()))) {
                seen.add("a hidden version over a permitted one");
            }
        }
    }
}
