// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.VisibleRule;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The checks of a proposal that both desks share, over the versions that were read for the call. */
final class ProposalRules {

    /** What both views know of a version. */
    record Known(RuleId rule, VersionId id, int number, Content content, State state) {}

    private final List<Known> versions;

    private ProposalRules(Stream<Known> versions) {
        this.versions = versions.toList();
    }

    static ProposalRules ofOwner(List<Rule> rules) {
        return new ProposalRules(rules.stream().flatMap(rule -> rule.versions().stream().map(version ->
                new Known(rule.id(), version.id(), version.number(), version.content(), version.state()))));
    }

    static ProposalRules ofProject(List<VisibleRule> rules) {
        return new ProposalRules(rules.stream().flatMap(rule -> rule.versions().stream().map(version ->
                new Known(rule.id(), version.id(), version.number(), version.content(), version.state()))));
    }

    /** True for the states that only a version with a yes can have. */
    static boolean isOrWasInForce(State state) {
        return switch (state) {
            case IN_FORCE, REPLACED, WITHDRAWN -> true;
            case WAITING, OUTDATED, REJECTED -> false;
        };
    }

    Optional<Known> version(VersionId id) {
        return versions.stream().filter(version -> version.id().equals(id)).findFirst();
    }

    /** The version of the rule in this state; for {@code IN_FORCE} and {@code WAITING} there is at most one. */
    Optional<Known> inState(State state, RuleId rule) {
        return ofRule(rule).filter(version -> version.state() == state).findFirst();
    }

    boolean hasRule(RuleId rule) {
        return ofRule(rule).findAny().isPresent();
    }

    void checkNoLinkToOwnRule(RuleId rule, Content content) {
        for (var link : content.links()) {
            var isOwn = switch (link) {
                case Link.ComesFrom _ -> false;
                case Link.Contradicts contradicts -> contradicts.rule().equals(rule);
                case Link.Replaces replaces -> version(replaces.version()).map(Known::rule).equals(Optional.of(rule));
            };
            if (isOwn) {
                throw new Refused(new Reason.OwnRule());
            }
        }
    }

    /** A rule for all projects may name any kind. */
    static void checkKinds(Project project, Content content) {
        if (content.reach() instanceof Reach.OneProject && !project.kinds().containsAll(content.kinds())) {
            throw new Refused(new Reason.UnknownKinds(project.kinds()));
        }
    }

    /**
     * The versions that this content replaces as a whole, each checked. One that is in {@code kept} is left out:
     * an approved version of the same rule already replaced it, so the link has no new effect.
     */
    List<Known> replacedAsWhole(Content content, Set<VersionId> kept) {
        return wholeReplacements(content).filter(id -> !kept.contains(id))
                .map(id -> replaceable(id, content.reach())).toList();
    }

    /** What the approved versions of the rule replaced as a whole. Only for the owner: it includes every link. */
    Set<VersionId> replacedSoFar(RuleId rule) {
        return ofRule(rule).filter(version -> isOrWasInForce(version.state()))
                .flatMap(version -> wholeReplacements(version.content())).collect(Collectors.toSet());
    }

    /** The next version of the rule, or the first one of a new rule. */
    Act.Proposed next(RuleId rule, VersionId version, Content content, List<String> searchWords) {
        return next(rule, version, content, searchWords, List.of());
    }

    Act.Proposed next(RuleId rule, VersionId version, Content content, List<String> searchWords,
            List<Item> madeFrom) {
        var number = 1 + ofRule(rule).mapToInt(Known::number).max().orElse(0);
        return new Act.Proposed(rule, version, number, content, inState(State.WAITING, rule).map(Known::id),
                searchWords, madeFrom);
    }

    private Stream<Known> ofRule(RuleId rule) {
        return versions.stream().filter(version -> version.rule().equals(rule));
    }

    static Stream<VersionId> wholeReplacements(Content content) {
        return content.links().stream()
                .filter(Link.Replaces.class::isInstance).map(Link.Replaces.class::cast)
                .filter(replaces -> replaces.part().isEmpty()).map(Link.Replaces::version);
    }

    private Known replaceable(VersionId id, Reach reach) {
        var old = version(id).filter(version -> version.state() == State.IN_FORCE)
                .orElseThrow(() -> new Refused(new Reason.NotInForce(id)));
        if (!reach.equals(new Reach.AllProjects()) && !reach.equals(old.content().reach())) {
            throw new Refused(new Reason.ReachNotCovered(id));
        }
        return old;
    }
}
