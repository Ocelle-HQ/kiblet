// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A version with what a yes would do now; {@link OwnerDesk#look} says what it cannot show.
 *
 * @param inForce the version of the same rule that is in force, which can be this one
 * @param ends the versions in force of other rules that a yes would end; empty if this version does not wait
 * @param outdates the waiting versions of those rules
 * @param linked every version that a link names, also those that end; for a contradicted rule the one in force, or
 *     else the newest
 */
public record Look(RuleId rule, Version version, Optional<Version> inForce, List<Named> ends, List<Named> outdates,
        List<Named> linked) {

    /** A version and the rule it belongs to. */
    public record Named(RuleId rule, Version version) {
        public Named {
            Objects.requireNonNull(rule, "rule");
            Objects.requireNonNull(version, "version");
        }
    }

    public Look {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(inForce, "inForce");
        ends = List.copyOf(ends);
        outdates = List.copyOf(outdates);
        linked = List.copyOf(linked);
    }

    static Look of(List<Rule> rules, VersionId id) {
        var rule = OwnerDesk.ruleOf(rules, id);
        var version = OwnerDesk.find(rule, id);
        var ends = version.state() == State.WAITING ? ends(rules, version.content()) : List.<Named>of();
        var outdates = ends.stream().flatMap(end -> rules.stream().filter(other -> other.id().equals(end.rule())))
                .flatMap(other -> inState(other, State.WAITING).stream()).toList();
        var linked = version.content().links().stream().flatMap(link -> linked(rules, link)).distinct().toList();
        return new Look(rule.id(), version, inState(rule, State.IN_FORCE).map(Named::version), ends, outdates, linked);
    }

    /**
     * A whole replacement that is no longer possible ends nothing; only the yes refuses it. Where the two apply was
     * compared when this content was proposed, and neither has changed since.
     */
    private static List<Named> ends(List<Rule> rules, Content content) {
        return ProposalRules.wholeReplacements(content).distinct().map(old -> named(rules, old))
                .filter(old -> old.version().state() == State.IN_FORCE).toList();
    }

    private static Stream<Named> linked(List<Rule> rules, Link link) {
        return switch (link) {
            case Link.ComesFrom _ -> Stream.empty();
            case Link.Replaces replaces -> Stream.of(named(rules, replaces.version()));
            case Link.Contradicts contradicts -> rules.stream().filter(rule -> rule.id().equals(contradicts.rule()))
                    .map(rule -> inState(rule, State.IN_FORCE)
                            .orElseGet(() -> new Named(rule.id(), OwnerDesk.newest(rule))));
        };
    }

    private static Named named(List<Rule> rules, VersionId id) {
        var rule = OwnerDesk.ruleOf(rules, id);
        return new Named(rule.id(), OwnerDesk.find(rule, id));
    }

    private static Optional<Named> inState(Rule rule, State state) {
        return OwnerDesk.inState(rule, state).map(id -> new Named(rule.id(), OwnerDesk.find(rule, id)));
    }
}
