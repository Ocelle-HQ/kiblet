// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * What can be asked and proposed for one project. Made by {@link Kiblet#forProject}.
 *
 * <p>Something hidden is refused exactly as something that does not exist. No answer or refusal tells anything
 * about another project or about a rule that this project does not get, with four exceptions. The number of a
 * version shows that its rule had others. {@code NewVersionsFromOwner} can show that one of them applied elsewhere,
 * never where. A rule that was first proposed for this project becomes unknown to it once a version was in force
 * and the project does not get the rule, which differs from a rule that still waits. And the time of a reply grows
 * with what the store reads for it. That includes rules for all projects that this project does not get, and every
 * version of a rule that has one for this project or for all projects. It does not include other rules. In the same
 * way it includes the last reports of sources for this project or for all projects, also those that it cannot list,
 * and of no other source. A reply can also wait while the store does other work, such as the reading of a large
 * source of another project. That shows that Kiblet is busy, not for whom.
 *
 * <p>The checks and replies are in the contract {@code kitty-specs/kiblet-core-01MAZD6S/contracts/rules.md}. The
 * tables and rows that tests of this class name are in it.
 *
 * <p>A project <em>gets</em> a version that is in force and applies to it or to all projects; a public project only
 * if that version has a public permission. It gets a rule if it gets one of its versions.
 *
 * <p>Every method refuses with {@code UnknownProject} if this project does not exist. Each proposal checks and
 * writes in one transaction. It either adds exactly one entry to the history, or throws {@link Refused} and leaves
 * everything as it was. Refusals are listed in the order in which they are checked; the first that applies is
 * given. A proposal first checks text, limits and the form of paths, before the store is called: field by field in
 * the order of {@link Reason.Field}, and within one field {@code TooMany}, {@code TooLong}, {@code BadCharacter},
 * {@code Blank}, {@code BadPath}. Then comes {@code UnknownProject}.
 */
public final class ProjectDesk {

    private final Store store;
    private final InstantSource clock;
    private final Supplier<UUID> ids;
    private final Records records;
    private final ProjectId asker;
    private final Identity by;

    ProjectDesk(Store store, InstantSource clock, Supplier<UUID> ids, Records records, ProjectId asker,
            Identity by) {
        this.store = store;
        this.clock = clock;
        this.ids = ids;
        this.records = records;
        this.asker = asker;
        this.by = by;
    }

    /**
     * This project itself: its name, whether it is public, and its kinds of work.
     *
     * @throws Refused {@code UnknownProject}
     */
    public Project project() {
        return store.ask(asker, this::existing);
    }

    /**
     * The rules that this project gets, sorted by priority, then by the text of the identifier of the rule.
     *
     * <p>A link that the project may not see is left out without a trace. It sees the source only if it is
     * private; a link to a rule only if it gets that rule; a link to a version only if that version applies to it
     * or to all projects and is or was in force, and for a public project also has a public permission.
     *
     * @throws Refused {@code UnknownProject}
     */
    public List<GivenRule> rules() {
        return store.ask(asker, view -> new Sight(existing(view), view.rules()).given());
    }

    /**
     * Proposes a new rule for this project or for all projects. Its version 1 waits until the owner answers.
     *
     * @throws Refused text and limits; {@code UnknownProject}; {@code ReachNotAllowed} if it is for another
     *     project, whether that exists or not; {@code UnknownRule} for the first {@code contradicts} link to a rule
     *     that the project may not name; {@code UnknownVersion} for the first {@code replaces} link to a version
     *     that it may not name; {@code UnknownKinds} if the rule is for this project and names a kind that the
     *     project does not have; for the first whole replacement that is not possible {@code NotInForce} or, if the
     *     old version applies where the new rule does not, {@code ReachNotCovered}.
     *     <p>The project may name a rule that it gets, or that was first proposed for it and was never in force. It
     *     may name a version that it gets, that a link it gets names, or that was proposed for it; the last holds
     *     for a public project only while it may name the rule.
     */
    public Proposal proposeRule(Content content) {
        TextRules.check(content);
        return propose((project, changes) -> {
            if (!content.reach().equals(new Reach.AllProjects()) && !isForAsker(content)) {
                throw new Refused(new Reason.ReachNotAllowed());
            }
            var visible = changes.rules();
            new Sight(project, visible).checkLinks(content);
            var rules = ProposalRules.ofProject(visible);
            ProposalRules.checkKinds(project, content);
            rules.replacedAsWhole(content, Set.of());
            return rules.next(new RuleId(ids.get()), new VersionId(ids.get()), content);
        });
    }

    /**
     * Proposes a new version of a rule, for this project. A version of the rule that still waits becomes outdated;
     * the reply does not say so. The version in force stays in force until the owner says yes. A whole replacement
     * that an approved version of this rule already has may be kept: it is not checked further and has no new
     * effect. This holds only for a link that the project may see, as {@link #rules} says, and for a public project
     * only if that approved version has a public permission. Any other is checked like a new link, so that the reply
     * does not tell that it exists. The project must still be allowed to name the old version.
     *
     * @throws Refused text and limits; {@code UnknownProject}; {@code ReachNotAllowed} if it is for anything but
     *     this project alone; {@code UnknownRule} if the project may not name the rule;
     *     {@code NewVersionsFromOwner} if any version of the rule applies to another project or to all projects;
     *     {@code UnknownRule} and {@code UnknownVersion} for links, as {@link #proposeRule}; {@code Unchanged} if
     *     the content equals the rule as {@link #rules} gives it, or the waiting version if that was proposed for
     *     this project; {@code OwnRule} if a link names this rule or one of its versions; then {@code UnknownKinds},
     *     {@code NotInForce} and {@code ReachNotCovered}, as {@link #proposeRule}
     */
    public Proposal proposeVersion(RuleId rule, Content content) {
        TextRules.check(content);
        return propose((project, changes) -> {
            if (!isForAsker(content)) {
                throw new Refused(new Reason.ReachNotAllowed());
            }
            var visible = changes.rules();
            var sight = new Sight(project, visible);
            var known = visible.stream().filter(other -> other.id().equals(rule)).filter(sight::mayName).findFirst()
                    .orElseThrow(() -> new Refused(new Reason.UnknownRule(rule)));
            if (known.versionsLeftOut() || !known.versions().stream().allMatch(v -> isForAsker(v.content()))) {
                throw new Refused(new Reason.NewVersionsFromOwner());
            }
            sight.checkLinks(content);
            if (sight.has(known, content)) {
                throw new Refused(new Reason.Unchanged());
            }
            var rules = ProposalRules.ofProject(visible);
            rules.checkNoLinkToOwnRule(rule, content);
            ProposalRules.checkKinds(project, content);
            rules.replacedAsWhole(content, sight.kept(known));
            return rules.next(rule, new VersionId(ids.get()), content);
        });
    }

    /**
     * The reports that wait for this project, sorted by the order of the sources in the settings, then by the number
     * of the record. They come from its own sources and from those for all projects; a public project gets only
     * those of sources that the operator opened to public projects.
     *
     * <p>Of each record only the last report can wait. It waits until this project or the owner has dealt with it,
     * and only while exactly those decisions count that counted in it.
     *
     * @throws Refused {@code UnknownProject}
     */
    public List<WaitingReport> reports() {
        return store.ask(asker, view -> records.reports(existing(view), view.reports()));
    }

    /**
     * Marks a report as dealt with, so that it no longer waits for this project. Doing it twice changes nothing. It
     * adds nothing to the history.
     *
     * @throws Refused {@code UnknownProject}; {@code UnknownReport} if {@link #reports} would not give this report
     *     even if nobody had dealt with it, whatever the cause
     */
    public void dealtWith(EntryId report) {
        store.change(asker, changes -> {
            records.dealtWith(existing(changes), changes, clock.instant().truncatedTo(ChronoUnit.MILLIS), by, report);
            return null;
        });
    }

    private Proposal propose(BiFunction<Project, ProjectChanges, Act.Proposed> decide) {
        return store.change(asker, changes -> {
            var act = decide.apply(existing(changes), changes);
            changes.propose(clock.instant().truncatedTo(ChronoUnit.MILLIS), by, act);
            return new Proposal(act.rule(), act.version(), act.number());
        });
    }

    private Project existing(ProjectView view) {
        return view.project().orElseThrow(() -> new Refused(new Reason.UnknownProject(asker)));
    }

    private boolean isForAsker(Content content) {
        return content.reach().equals(new Reach.OneProject(asker));
    }

    /** What the project gets and may name, of the rules in its view. */
    private static final class Sight {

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
}
