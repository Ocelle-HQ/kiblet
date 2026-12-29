// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import static dev.ocelle.kiblet.core.State.IN_FORCE;
import static dev.ocelle.kiblet.core.State.OUTDATED;
import static dev.ocelle.kiblet.core.State.REJECTED;
import static dev.ocelle.kiblet.core.State.REPLACED;
import static dev.ocelle.kiblet.core.State.WAITING;
import static dev.ocelle.kiblet.core.State.WITHDRAWN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PortTest {

    private static final VersionId ONE = new VersionId(new UUID(0, 1));
    private static final VersionId TWO = new VersionId(new UUID(0, 2));
    private static final VersionId THREE = new VersionId(new UUID(0, 3));
    private static final RuleId RULE = new RuleId(new UUID(0, 4));
    private static final Project PROJECT = new Project(new ProjectId("demo"), "Demo", false, Set.of());
    private static final Content CONTENT =
            new Content("a", "b", null, new Reach.AllProjects(), Set.of(), Set.of(), List.of());
    private static final Identity PERSON = new Identity("Ada Example", Identity.Kind.PERSON);

    @Test
    void theEffectsFollowFromTheFields() {
        assertEquals(Set.of(), new Act.ProjectMade(PROJECT).effects());
        assertEquals(Set.of(), new Act.ProjectChanged(PROJECT).effects());
        assertEquals(Set.of(), new Act.AllowedInPublic(ONE).effects());
        assertEquals(effects(ONE, WAITING), proposed(ONE, Optional.empty()).effects());
        assertEquals(effects(ONE, WAITING, TWO, OUTDATED), proposed(ONE, Optional.of(TWO)).effects());
        assertEquals(effects(ONE, IN_FORCE), new Act.Approved(ONE, Set.of(), Set.of()).effects());
        assertEquals(effects(ONE, IN_FORCE, TWO, REPLACED, THREE, OUTDATED),
                new Act.Approved(ONE, Set.of(TWO), Set.of(THREE)).effects());
        assertEquals(effects(ONE, REJECTED), new Act.Rejected(ONE).effects());
        assertEquals(effects(ONE, WITHDRAWN), new Act.Withdrawn(ONE, Optional.empty()).effects());
        assertEquals(effects(ONE, WITHDRAWN, TWO, OUTDATED), new Act.Withdrawn(ONE, Optional.of(TWO)).effects());
    }

    @Test
    void anActCannotGiveOneVersionTwoStates() {
        assertThrows(IllegalArgumentException.class, () -> proposed(ONE, Optional.of(ONE)));
        assertThrows(IllegalArgumentException.class, () -> new Act.Approved(ONE, Set.of(ONE), Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new Act.Approved(ONE, Set.of(), Set.of(ONE)));
        assertThrows(IllegalArgumentException.class, () -> new Act.Approved(ONE, Set.of(TWO), Set.of(TWO)));
        assertThrows(IllegalArgumentException.class, () -> new Act.Withdrawn(ONE, Optional.of(ONE)));
    }

    @Test
    void listsAndSetsAreCopied() {
        var replaced = new HashSet<VersionId>();
        var versions = new ArrayList<VisibleVersion>();
        var approved = new Act.Approved(ONE, replaced, replaced);
        var rule = new VisibleRule(RULE, versions, false, false, false);

        replaced.add(TWO);
        versions.add(new VisibleVersion(ONE, 1, CONTENT, WAITING, true, false));

        assertEquals(Set.of(), approved.replaced());
        assertEquals(Set.of(), approved.outdated());
        assertEquals(List.of(), rule.versions());
    }

    @Test
    void nothingMayBeMissing() {
        var at = Instant.EPOCH;
        var act = new Act.Rejected(ONE);
        var none = Optional.<ProjectId>empty();
        List<Runnable> constructors = List.of(
                () -> new Entry(null, PERSON, none, act), () -> new Entry(at, null, none, act),
                () -> new Entry(at, PERSON, null, act), () -> new Entry(at, PERSON, none, null),
                () -> new Effect(null, WAITING), () -> new Effect(ONE, null),
                () -> new Act.ProjectMade(null), () -> new Act.ProjectChanged(null),
                () -> new Act.Proposed(null, ONE, 1, CONTENT, Optional.empty()),
                () -> new Act.Proposed(RULE, null, 1, CONTENT, Optional.empty()),
                () -> new Act.Proposed(RULE, ONE, 1, null, Optional.empty()),
                () -> new Act.Proposed(RULE, ONE, 1, CONTENT, null),
                () -> new Act.Approved(null, Set.of(), Set.of()), () -> new Act.Approved(ONE, null, Set.of()),
                () -> new Act.Approved(ONE, Set.of(), null), () -> new Act.Rejected(null),
                () -> new Act.Withdrawn(null, Optional.empty()), () -> new Act.Withdrawn(ONE, null),
                () -> new Act.AllowedInPublic(null),
                () -> new VisibleRule(null, List.of(), false, false, false),
                () -> new VisibleRule(RULE, null, false, false, false),
                () -> new VisibleVersion(null, 1, CONTENT, WAITING, false, false),
                () -> new VisibleVersion(ONE, 1, null, WAITING, false, false),
                () -> new VisibleVersion(ONE, 1, CONTENT, null, false, false));

        for (var i = 0; i < constructors.size(); i++) {
            var constructor = constructors.get(i);
            assertThrows(NullPointerException.class, constructor::run, "constructor " + i);
        }
    }

    @Test
    void anEntryOfTheOwnerNamesNoProject() {
        var entry = new Entry(Instant.EPOCH, PERSON, Optional.empty(), new Act.Rejected(ONE));

        assertEquals(Optional.empty(), entry.project());
        assertEquals(PERSON, entry.by());
    }

    @Test
    void aFailureSaysWhetherTheOutcomeIsKnown() {
        var cause = new IllegalStateException("disk");

        assertTrue(new StoreFailed("lost", true, cause).outcomeUnknown());
        assertFalse(new StoreFailed("not stored", false, cause).outcomeUnknown());
        assertSame(cause, new StoreFailed("not stored", false, cause).getCause());
    }

    private static Act.Proposed proposed(VersionId version, Optional<VersionId> outdated) {
        return new Act.Proposed(RULE, version, 1, CONTENT, outdated);
    }

    private static Set<Effect> effects(Object... pairs) {
        var effects = new HashSet<Effect>();
        for (var i = 0; i < pairs.length; i += 2) {
            effects.add(new Effect((VersionId) pairs[i], (State) pairs[i + 1]));
        }
        return effects;
    }
}
