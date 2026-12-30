// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** What the project gets and may name, of the rules in its view. */
final class Sight {

    private final boolean isPublic;
    private final List<VisibleRule> rules;
    private final Set<RuleId> givenRules = new HashSet<>();
    /** The versions that are or were in force and that the project may know of; a link that it gets names one. */
    private final Set<VersionId> known = new HashSet<>();

    Sight(Project project, List<VisibleRule> rules) {
        this.isPublic = project.isPublic();
        this.rules = rules;
        for (var rule : rules) {
            if (inForce(rule).isPresent()) {
                givenRules.add(rule.id());
            }
            rule.versions().stream()
                    .filter(version -> ProposalRules.isOrWasInForce(version.state()) && isReleased(version))
                    .forEach(version -> known.add(version.id()));
        }
    }

    List<GivenRule> given() {
        return rules.stream().flatMap(rule -> given(rule).stream())
                .sorted(Comparator.comparing((GivenRule rule) -> rule.content().priority())
                        .thenComparing(rule -> rule.rule().value().toString()))
                .toList();
    }

    boolean mayName(VisibleRule rule) {
        return givenRules.contains(rule.id()) || rule.firstProposedByAsker() && !rule.everInForce();
    }

    /** True if the project has this content already: it gets it, or it waits and was proposed for it. */
    boolean has(VisibleRule rule, Content content) {
        return given(rule).map(GivenRule::content).equals(Optional.of(content))
                || rule.versions().stream().anyMatch(version -> version.state() == State.WAITING
                        && version.proposedByAsker() && version.content().equals(content));
    }

    /** What approved versions of the rule replaced as a whole, as far as the project may know of it. */
    Set<VersionId> kept(VisibleRule rule) {
        return rule.versions().stream().filter(version -> known.contains(version.id()))
                .flatMap(version -> ProposalRules.wholeReplacements(withoutHiddenLinks(version.content())))
                .collect(Collectors.toSet());
    }

    void checkLinks(Content content) {
        var nameableRules = new HashSet<RuleId>();
        var nameableVersions = new HashSet<VersionId>();
        for (var rule : rules) {
            if (mayName(rule)) {
                nameableRules.add(rule.id());
            }
            rule.versions().stream()
                    .filter(version -> version.proposedByAsker() && (!isPublic || mayName(rule)))
                    .forEach(version -> nameableVersions.add(version.id()));
            given(rule).ifPresent(given -> {
                nameableVersions.add(given.version());
                replaced(given.content()).forEach(nameableVersions::add);
            });
        }
        for (var link : content.links()) {
            if (link instanceof Link.Contradicts contradicts && !nameableRules.contains(contradicts.rule())) {
                throw new Refused(new Reason.UnknownRule(contradicts.rule()));
            }
        }
        for (var version : replaced(content)) {
            if (!nameableVersions.contains(version)) {
                throw new Refused(new Reason.UnknownVersion(version));
            }
        }
    }

    private static List<VersionId> replaced(Content content) {
        return content.links().stream().filter(Link.Replaces.class::isInstance).map(Link.Replaces.class::cast)
                .map(Link.Replaces::version).toList();
    }

    private boolean isReleased(VisibleVersion version) {
        return !isPublic || version.publicPermission();
    }

    private Optional<VisibleVersion> inForce(VisibleRule rule) {
        return rule.versions().stream()
                .filter(version -> version.state() == State.IN_FORCE && isReleased(version)).findFirst();
    }

    private Optional<GivenRule> given(VisibleRule rule) {
        return inForce(rule).map(version ->
                new GivenRule(rule.id(), version.id(), version.number(), withoutHiddenLinks(version.content())));
    }

    private Content withoutHiddenLinks(Content content) {
        var links = content.links().stream().filter(link -> switch (link) {
            case Link.ComesFrom _ -> !isPublic;
            case Link.Contradicts contradicts -> givenRules.contains(contradicts.rule());
            case Link.Replaces replaces -> known.contains(replaces.version());
        }).toList();
        return new Content(content.text(), content.reason(), content.priority(), content.reach(),
                content.kinds(), content.paths(), links);
    }
}
