// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What the project gets and may name, of the parts of rules that were read for the call. */
final class Sight {

    /** So many rejected and ended proposals together are in the list. */
    static final int MOST_CLOSED = 100;
    private static final int MAX_CHARS_NOT_APPROVED = 5_000_000;
    private static final Comparator<OwnProposal> BY_RULE =
            Comparator.comparing(own -> own.rule().value().toString());

    private final boolean isPublic;
    private final List<VisibleRule> rules;
    private final Set<RuleId> givenRules = new HashSet<>();
    private final Set<VersionId> givenVersions = new HashSet<>();
    /** The versions that are or were in force and that the project may know of; a link that it gets names one. */
    private final Set<VersionId> known = new HashSet<>();

    Sight(Project project, List<VisibleRule> rules) {
        this.isPublic = project.isPublic();
        this.rules = rules;
        for (var rule : rules) {
            inForce(rule).ifPresent(version -> {
                givenRules.add(rule.id());
                givenVersions.add(version.id());
            });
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

    /** How many rules have a version in force that the project does not get. Only for the owner. */
    int notGiven() {
        return (int) rules.stream().filter(rule -> !givenRules.contains(rule.id())
                && rule.versions().stream().anyMatch(version -> version.state() == State.IN_FORCE)).count();
    }

    boolean gets(VersionId version) {
        return givenVersions.contains(version);
    }

    /** Whether this version is or was in force and the project may know of it. */
    boolean knows(VersionId version) {
        return known.contains(version);
    }

    /**
     * What the project gets in place of a version that it knows: the version of its rule, or else that of the first
     * rule along the replacements. Only links that the project may see lead on.
     */
    Optional<DriftAnswer.Current> insteadOf(VersionId version) {
        var seen = new HashSet<RuleId>();
        var step = rules.stream().filter(rule -> has(rule, version)).toList();
        while (!step.isEmpty()) {
            var current = step.stream().flatMap(rule -> current(rule).stream())
                    .min(Comparator.comparing(found -> found.rule().value().toString()));
            if (current.isPresent()) {
                return current;
            }
            step.forEach(rule -> seen.add(rule.id()));
            step = replacing(step).filter(rule -> !seen.contains(rule.id())).toList();
        }
        return Optional.empty();
    }

    /** The state as {@link #proposals} shows it, for any version that the project proposed. */
    Optional<DriftAnswer.OwnProposal> ownProposal(VersionId id) {
        return rules.stream().flatMap(rule -> rule.versions().stream()
                        .filter(version -> version.id().equals(id) && version.proposedByAsker())
                        .map(version -> new DriftAnswer.OwnProposal(state(rule, version), current(rule))))
                .findFirst();
    }

    private Stream<VisibleRule> replacing(List<VisibleRule> old) {
        var versions = old.stream().flatMap(rule -> rule.versions().stream()).map(VisibleVersion::id)
                .collect(Collectors.toSet());
        return rules.stream().filter(rule -> kept(rule).stream().anyMatch(versions::contains));
    }

    private Optional<DriftAnswer.Current> current(VisibleRule rule) {
        return inForce(rule).map(version -> new DriftAnswer.Current(rule.id(), version.id(), version.number()));
    }

    private static boolean has(VisibleRule rule, VersionId id) {
        return rule.versions().stream().anyMatch(version -> version.id().equals(id));
    }

    boolean mayName(VisibleRule rule) {
        return givenRules.contains(rule.id()) || rule.firstProposedByAsker() && !rule.everInForce();
    }

    /**
     * The newest proposal of the project for each rule. What is closed is judged by the state that the project sees,
     * so that the cut does not tell of a hidden yes.
     *
     * @param settled as the store gives them, the last one stored first, more of them closed than are listed if there
     *     are so many
     */
    OwnProposals proposals(List<VisibleRule> settled) {
        // A rule whose newest proposal was not read has no line, also if an older one was.
        var newest = rules.stream().flatMap(rule -> rule.versions().stream()
                .filter(version -> version.proposedByAsker()
                        && rule.newestOfAsker().equals(Optional.of(version.number())))
                .map(version -> own(rule, version))).toList();
        var closed = newest.stream().filter(own -> isClosed(own.state())).map(OwnProposal::version)
                .collect(Collectors.toSet());
        var listed = settled.stream().flatMap(rule -> rule.versions().stream()).map(VisibleVersion::id)
                .filter(closed::contains).limit(MOST_CLOSED).collect(Collectors.toSet());
        return new OwnProposals(newest.stream()
                .filter(own -> !closed.contains(own.version()) || listed.contains(own.version()))
                .sorted(Comparator.comparing(OwnProposal::state).thenComparing(own -> own.content().priority())
                        .thenComparing(BY_RULE))
                .toList(), listed.size() < closed.size());
    }

    private static boolean isClosed(ProposalState state) {
        return state == ProposalState.REJECTED || state == ProposalState.ENDED;
    }

    /** The rule that the project gets or proposed, with the same text for the same work. */
    Optional<OwnProposal> sameRule(Content content) {
        var wanted = plain(content);
        return same(rules.stream(), other -> Content.plain(other.text()).equals(wanted.text())
                && other.reach().equals(wanted.reach()) && other.kinds().equals(wanted.kinds())
                && other.paths().equals(wanted.paths()));
    }

    /** This rule as the project gets it, or a proposal of the project for it, with the same content. */
    Optional<OwnProposal> sameVersion(RuleId id, Content content) {
        var wanted = plain(content);
        return same(rules.stream().filter(rule -> rule.id().equals(id)), other -> plain(other).equals(wanted));
    }

    /** What it gets is compared as it gets it, and what it proposed as it sent it. Nothing else is looked at. */
    private Optional<OwnProposal> same(Stream<VisibleRule> among, Predicate<Content> isSame) {
        return among.flatMap(rule -> rule.versions().stream()
                        .filter(version -> version.proposedByAsker() && isSame.test(version.content())
                                || isGiven(version) && isSame.test(withoutHiddenLinks(version.content())))
                        .map(version -> own(rule, version)))
                .min(Comparator.comparing((OwnProposal own) -> own.state() != ProposalState.APPROVED)
                        .thenComparing(OwnProposal::state).thenComparing(BY_RULE)
                        .thenComparing(OwnProposal::number, Comparator.reverseOrder()));
    }

    /** These rules, each with the one version that is given, as {@link #proposals} shows it. */
    List<OwnProposal> alike(List<VisibleRule> found) {
        return found.stream().flatMap(one -> rules.stream().filter(rule -> rule.id().equals(one.id()))
                .map(rule -> own(rule, one.versions().getFirst()))).toList();
    }

    private OwnProposal own(VisibleRule rule, VisibleVersion version) {
        return new OwnProposal(rule.id(), version.id(), version.number(), withoutHiddenLinks(version.content()),
                state(rule, version), false);
    }

    /**
     * The state as the project may know it. A private project knows of every version in its view that had a yes. A
     * yes that is hidden from a public project looks like none.
     */
    private ProposalState state(VisibleRule rule, VisibleVersion version) {
        return switch (version.state()) {
            case WAITING -> ProposalState.WAITING;
            case REJECTED -> ProposalState.REJECTED;
            case OUTDATED -> ProposalState.ENDED;
            case IN_FORCE, REPLACED, WITHDRAWN -> {
                if (isGiven(version)) {
                    yield ProposalState.APPROVED;
                }
                var knowsOfOne = rule.versions().stream().anyMatch(other -> known.contains(other.id()));
                yield knowsOfOne ? ProposalState.ENDED : ProposalState.WAITING;
            }
        };
    }

    /** So that proposals that nobody answers cannot fill the memory. Judged only by what the project may know. */
    void checkRoom(Content content) {
        var stored = rules.stream().flatMap(rule -> rule.versions().stream()
                        .filter(version -> version.proposedByAsker() && state(rule, version) == ProposalState.WAITING))
                .mapToLong(version -> TextRules.charsIn(version.content())).sum();
        if (stored + TextRules.charsIn(content) > MAX_CHARS_NOT_APPROVED) {
            throw new Refused(new Reason.TooMuchNotApproved(MAX_CHARS_NOT_APPROVED));
        }
    }

    private static Content plain(Content content) {
        return new Content(Content.plain(content.text()), Content.plain(content.reason()), content.priority(),
                content.reach(), content.kinds(), content.paths(), content.links());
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
            if (link instanceof Link.Contradicts(var rule) && !nameableRules.contains(rule)) {
                throw new Refused(new Reason.UnknownRule(rule));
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

    private boolean isGiven(VisibleVersion version) {
        return version.state() == State.IN_FORCE && isReleased(version);
    }

    private Optional<VisibleVersion> inForce(VisibleRule rule) {
        return rule.versions().stream().filter(this::isGiven).findFirst();
    }

    private Optional<GivenRule> given(VisibleRule rule) {
        return inForce(rule).map(version ->
                new GivenRule(rule.id(), version.id(), version.number(), withoutHiddenLinks(version.content())));
    }

    Content withoutHiddenLinks(Content content) {
        var links = content.links().stream().filter(link -> switch (link) {
            case Link.ComesFrom _ -> !isPublic;
            case Link.Contradicts(var rule) -> givenRules.contains(rule);
            case Link.Replaces replaces -> known.contains(replaces.version());
        }).toList();
        return new Content(content.text(), content.reason(), content.priority(), content.reach(),
                content.kinds(), content.paths(), links);
    }
}
