// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Two private projects, their desks and the owner's, with fixed times and ids. */
final class DeskFixture {

    static final Identity ALICE = new Identity("Alice", Identity.Kind.PERSON);
    static final Identity ROBOT = new Identity("robot", Identity.Kind.AGENT);

    static final ProjectId APPLE = new ProjectId("apple");
    static final ProjectId BANANA = new ProjectId("banana");
    static final ProjectId NOWHERE = new ProjectId("nowhere");

    static final Reach EVERYWHERE = new Reach.AllProjects();
    static final Reach IN_APPLE = new Reach.OneProject(APPLE);
    static final Reach IN_BANANA = new Reach.OneProject(BANANA);

    static final RuleId NO_RULE = new RuleId(new UUID(9, 1));
    static final VersionId NO_VERSION = new VersionId(new UUID(9, 2));

    static final Instant NOW = Instant.parse("2026-01-02T03:04:05.123Z");

    final OwnerDesk owner;
    final ProjectDesk apple;
    final ProjectDesk banana;

    private int lastId;

    DeskFixture() {
        this(new MemoryStore());
    }

    DeskFixture(Store store) {
        // The clock is finer than what is stored.
        var kiblet = new Kiblet(store, () -> NOW.plusNanos(456_789), () -> new UUID(0, ++lastId));
        owner = kiblet.forOwner(ALICE);
        apple = kiblet.forProject(APPLE, ROBOT);
        banana = kiblet.forProject(BANANA, ROBOT);
        owner.makeProject(APPLE, "Apple", kinds("build", "docs"));
        owner.makeProject(BANANA, "Banana", kinds("build"));
    }

    static Set<WorkKind> kinds(String... kinds) {
        return Stream.of(kinds).map(WorkKind::new).collect(Collectors.toSet());
    }

    static Content content(String text, Reach reach, Link... links) {
        return new Content(text, "because", Priority.P0, reach, Set.of(), Set.of(), List.of(links));
    }

    static Content withKinds(Content content, String... kinds) {
        return new Content(content.text(), content.reason(), content.priority(), content.reach(), kinds(kinds),
                content.paths(), content.links());
    }

    static Link whole(Proposal proposal) {
        return whole(proposal.version());
    }

    static Link whole(VersionId version) {
        return new Link.Replaces(version, Optional.empty());
    }

    static Link part(Proposal proposal) {
        return part(proposal.version());
    }

    static Link part(VersionId version) {
        return new Link.Replaces(version, Optional.of("the second sentence"));
    }

    static Link against(Proposal proposal) {
        return new Link.Contradicts(proposal.rule());
    }

    /** Proposes a rule as the owner and says yes. */
    Proposal inForce(String text, Reach reach, Link... links) {
        return yes(owner.proposeRule(content(text, reach, links)));
    }

    /** Proposes a new version as the owner and says yes. */
    Proposal inForce(Proposal earlier, String text, Reach reach, Link... links) {
        return yes(owner.proposeVersion(earlier.rule(), content(text, reach, links)));
    }

    Proposal yes(Proposal proposal) {
        owner.yes(proposal.version());
        return proposal;
    }

    Proposal released(Proposal inForce) {
        owner.allowInPublic(inForce.version());
        return inForce;
    }

    void setPublic(ProjectId id, boolean isPublic) {
        var project = owner.projects().stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow();
        owner.changeProject(new Project(id, project.name(), isPublic, project.kinds()));
    }

    Version version(Proposal proposal) {
        return owner.rule(proposal.rule()).versions().stream()
                .filter(version -> version.id().equals(proposal.version())).findFirst().orElseThrow();
    }

    State state(Proposal proposal) {
        return version(proposal).state();
    }

    /** The call is refused for this reason and leaves no entry. */
    void assertRefused(Reason expected, Runnable call) {
        var before = owner.history();

        var refused = assertThrows(Refused.class, call::run);

        assertEquals(expected, refused.reason());
        assertEquals(before, owner.history());
    }

    /** A hidden rule is refused as a made-up one is; only the id that was sent differs. */
    void assertUnknownRule(RuleId hidden, Function<RuleId, Runnable> call) {
        assertRefused(new Reason.UnknownRule(NO_RULE), call.apply(NO_RULE));
        assertRefused(new Reason.UnknownRule(hidden), call.apply(hidden));
    }

    /** A hidden version is refused as a made-up one is; only the id that was sent differs. */
    void assertUnknownVersion(VersionId hidden, Function<VersionId, Runnable> call) {
        assertRefused(new Reason.UnknownVersion(NO_VERSION), call.apply(NO_VERSION));
        assertRefused(new Reason.UnknownVersion(hidden), call.apply(hidden));
    }
}
