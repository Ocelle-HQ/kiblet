// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.ProposalRules.Known;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Store;
import java.time.Instant;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * What a person can do and read as the owner. Made by {@link Kiblet#forOwner}.
 *
 * <p>Each change checks and writes in one transaction. It either adds exactly one entry to the history, with the
 * time and this person, or throws {@link Refused} and leaves everything as it was. Each method lists its refusals
 * in the order in which they are checked; the first that applies is given. A method that takes text first checks
 * text, limits and the form of paths, before the store is called: field by field in the order of
 * {@link Reason.Field}, and within one field {@code TooMany}, {@code TooLong}, {@code BadCharacter},
 * {@code Blank}, {@code BadPath}.
 *
 * <p>A method that acts on a version takes the identifier of exactly the version that the person saw.
 *
 * <p>Rules are sorted by priority, then by the text of their identifier. An entry of a list has the priority of the
 * version it shows; if it shows several, of the one in force or, if there is none, of the newest. The versions of a
 * rule are sorted by number.
 */
public final class OwnerDesk {

    private static final Comparator<Rule> ORDER =
            Comparator.comparing(OwnerDesk::priority).thenComparing(rule -> rule.id().value().toString());

    private final Store store;
    private final InstantSource clock;
    private final Supplier<UUID> ids;
    private final Records records;
    private final Owner owner;

    OwnerDesk(Store store, InstantSource clock, Supplier<UUID> ids, Records records, Owner owner) {
        this.store = store;
        this.clock = clock;
        this.ids = ids;
        this.records = records;
        this.owner = owner;
    }

    /**
     * Makes a project. It is private until {@link #setPublic} makes it public.
     *
     * @throws Refused text and limits; {@code ProjectExists} if the identifier is taken
     */
    public void makeProject(ProjectId id, String name, Set<WorkKind> kinds) {
        var project = new Project(id, name, false, kinds);
        TextRules.check(project);
        change(changes -> {
            if (find(changes, id).isPresent()) {
                throw new Refused(new Reason.ProjectExists(id));
            }
            return new Act.ProjectMade(project);
        });
    }

    /**
     * Gives the project with this identifier this name and these kinds of work. Whether it is public stays as it
     * is, and rules stay as they are, also those that name a kind that is no longer on the list. Settings equal to
     * the present ones are accepted and make an entry too.
     *
     * @throws Refused text and limits; {@code UnknownProject}
     */
    public void changeProject(ProjectId id, String name, Set<WorkKind> kinds) {
        var wanted = new Project(id, name, false, kinds);
        TextRules.check(wanted);
        change(changes -> {
            var present = existing(changes, id);
            return new Act.ProjectChanged(new Project(id, name, present.isPublic(), kinds));
        });
    }

    /**
     * Makes the project public or private. Its name and kinds of work stay as they are. A public project gets only
     * versions with a public permission, from this moment on. The present setting is accepted and makes an entry too.
     *
     * @throws Refused {@code UnknownProject}
     */
    public void setPublic(ProjectId id, boolean isPublic) {
        change(changes -> {
            var present = existing(changes, id);
            return new Act.ProjectChanged(new Project(id, present.name(), isPublic, present.kinds()));
        });
    }

    /**
     * Proposes a new rule. Its version 1 waits; nothing is in force or replaced before the {@link #yes}.
     *
     * @throws Refused text and limits; {@code UnknownProject} if it is for a project that does not exist;
     *     {@code UnknownKinds} if it is for one project and names a kind that this project does not have;
     *     {@code UnknownRule} or {@code UnknownVersion} for the first link to something that does not exist; for the
     *     first whole replacement that is not possible {@code NotInForce} or, if the old version applies where the
     *     new rule does not, {@code ReachNotCovered}
     */
    public Proposal proposeRule(Content content) {
        TextRules.check(content);
        return propose(changes -> {
            var rules = ProposalRules.ofOwner(changes.rules());
            checkTargets(changes, rules, content);
            rules.replacedAsWhole(content, Set.of());
            return rules.next(new RuleId(ids.get()), new VersionId(ids.get()), content);
        });
    }

    /**
     * Proposes a new version of a rule, with the next number. A version of the rule that still waits becomes
     * outdated. The version in force stays in force until the {@link #yes}. A whole replacement that an approved
     * version of this rule already has may be kept: it is not checked again and has no new effect.
     *
     * @throws Refused text and limits; {@code UnknownRule} if there is no such rule; {@code Unchanged} if the
     *     content equals the waiting version or the one in force; {@code OwnRule} if a link names this rule or one
     *     of its versions; then as {@link #proposeRule}
     */
    public Proposal proposeVersion(RuleId rule, Content content) {
        TextRules.check(content);
        return propose(changes -> {
            var rules = ProposalRules.ofOwner(changes.rules());
            if (!rules.hasRule(rule)) {
                throw new Refused(new Reason.UnknownRule(rule));
            }
            for (var state : List.of(State.WAITING, State.IN_FORCE)) {
                if (rules.inState(state, rule).map(Known::content).equals(Optional.of(content))) {
                    throw new Refused(new Reason.Unchanged());
                }
            }
            rules.checkNoLinkToOwnRule(rule, content);
            checkTargets(changes, rules, content);
            rules.replacedAsWhole(content, rules.replacedSoFar(rule));
            return rules.next(rule, new VersionId(ids.get()), content);
        });
    }

    /**
     * Approves exactly this version: it is in force from now on. In the same change the version of its rule that
     * was in force is replaced, and so is each version that this one replaces as a whole. A version that waits in
     * a rule replaced in this way becomes outdated.
     *
     * @throws Refused {@code UnknownVersion}; if the version does not wait: {@code AlreadyAnswered} with that
     *     answer if it has one, {@code NotNewest} if there is a newer version, {@code RuleWithdrawn} or
     *     {@code RuleReplaced} if that happened to its rule while it waited; for the first whole replacement that
     *     is no longer possible {@code NotInForce} or {@code ReachNotCovered}. In the last case a {@link #no} is
     *     still possible.
     */
    public void yes(VersionId version) {
        change(changes -> {
            var stored = changes.rules();
            var rule = ruleOf(stored, version);
            var content = waiting(rule, version).content();
            var rules = ProposalRules.ofOwner(stored);
            var replaced = new HashSet<VersionId>();
            var outdated = new HashSet<VersionId>();
            for (var old : rules.replacedAsWhole(content, rules.replacedSoFar(rule.id()))) {
                replaced.add(old.id());
                rules.inState(State.WAITING, old.rule()).map(Known::id).ifPresent(outdated::add);
            }
            rules.inState(State.IN_FORCE, rule.id()).map(Known::id).ifPresent(replaced::add);
            return new Act.Approved(version, replaced, outdated);
        });
    }

    /**
     * Rejects exactly this version, for good. The version of the rule that is in force stays in force.
     *
     * @throws Refused {@code UnknownVersion}; if the version does not wait, as {@link #yes}
     */
    public void no(VersionId version) {
        change(changes -> {
            waiting(ruleOf(changes.rules(), version), version);
            return new Act.Rejected(version);
        });
    }

    /**
     * Takes this version out of force, so nothing of its rule is in force any more. A version of the rule that
     * waits becomes outdated.
     *
     * @throws Refused {@code UnknownVersion}; {@code NotTheVersionInForce} if this version is not in force, with
     *     the version of the rule that is, if there is one
     */
    public void withdraw(VersionId version) {
        change(changes -> {
            var rule = ruleOf(changes.rules(), version);
            var inForce = inState(rule, State.IN_FORCE);
            if (!inForce.equals(Optional.of(version))) {
                throw new Refused(new Reason.NotTheVersionInForce(inForce));
            }
            return new Act.Withdrawn(version, inState(rule, State.WAITING));
        });
    }

    /**
     * Gives this version a public permission, so that public projects where it applies get it too. A newer version
     * of the rule needs its own.
     *
     * @throws Refused {@code UnknownVersion}; {@code NotInForce} if this version is not in force;
     *     {@code AlreadyAllowed} if it has a permission
     */
    public void allowInPublic(VersionId version) {
        change(changes -> {
            var found = find(ruleOf(changes.rules(), version), version);
            if (found.state() != State.IN_FORCE) {
                throw new Refused(new Reason.NotInForce(version));
            }
            if (found.publicPermission().isPresent()) {
                throw new Refused(new Reason.AlreadyAllowed());
            }
            return new Act.AllowedInPublic(version);
        });
    }

    /** All projects, sorted by identifier. */
    public List<Project> projects() {
        return store.ask(owner, view -> view.projects().stream()
                .sorted(Comparator.comparing(project -> project.id().value())).toList());
    }

    /** The rules in force. Each holds only one version: the one in force. */
    public List<Rule> rulesInForce() {
        return rules(version -> version.state() == State.IN_FORCE);
    }

    /** The rules with a version that waits for an answer. Each holds only one version: the waiting one. */
    public List<Rule> waitingProposals() {
        return rules(version -> version.state() == State.WAITING);
    }

    /** Every rule with every version, also rules of which nothing is in force. */
    public List<Rule> rules() {
        return rules(_ -> true);
    }

    /**
     * One rule with every version.
     *
     * @throws Refused {@code UnknownRule} if there is no such rule
     */
    public Rule rule(RuleId id) {
        return store.ask(owner, view -> view.rules().stream().filter(rule -> rule.id().equals(id)).findFirst()
                .map(rule -> only(rule, _ -> true))
                .orElseThrow(() -> new Refused(new Reason.UnknownRule(id))));
    }

    /** Every change that was ever made, in the order in which it was made, which is not always that of the times. */
    public List<Entry> history() {
        return store.ask(owner, OwnerView::history);
    }

    private void change(Function<OwnerChanges, Act> decide) {
        store.change(owner, changes -> {
            var act = decide.apply(changes);
            changes.add(now(), act);
            return act;
        });
    }

    private Proposal propose(Function<OwnerChanges, Act.Proposed> decide) {
        return store.change(owner, changes -> {
            var act = decide.apply(changes);
            changes.add(now(), act);
            return new Proposal(act.rule(), act.version(), act.number());
        });
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    /** The project, its kinds, and that every rule and version named by a link exists. */
    private static void checkTargets(OwnerView view, ProposalRules rules, Content content) {
        if (content.reach() instanceof Reach.OneProject one) {
            ProposalRules.checkKinds(existing(view, one.project()), content);
        }
        for (var link : content.links()) {
            if (link instanceof Link.Contradicts contradicts && !rules.hasRule(contradicts.rule())) {
                throw new Refused(new Reason.UnknownRule(contradicts.rule()));
            }
            if (link instanceof Link.Replaces replaces && rules.version(replaces.version()).isEmpty()) {
                throw new Refused(new Reason.UnknownVersion(replaces.version()));
            }
        }
    }

    private static Optional<Project> find(OwnerView view, ProjectId id) {
        return view.projects().stream().filter(project -> project.id().equals(id)).findFirst();
    }

    private static Project existing(OwnerView view, ProjectId id) {
        return find(view, id).orElseThrow(() -> new Refused(new Reason.UnknownProject(id)));
    }

    private static Rule ruleOf(List<Rule> rules, VersionId version) {
        return rules.stream().filter(rule -> rule.versions().stream().anyMatch(v -> v.id().equals(version)))
                .findFirst().orElseThrow(() -> new Refused(new Reason.UnknownVersion(version)));
    }

    private static Version find(Rule rule, VersionId id) {
        return rule.versions().stream().filter(version -> version.id().equals(id)).findFirst().orElseThrow();
    }

    private static Optional<VersionId> inState(Rule rule, State state) {
        return rule.versions().stream().filter(version -> version.state() == state).map(Version::id).findFirst();
    }

    /** The version, if it waits for an answer; otherwise refuses with the first reason that applies. */
    private static Version waiting(Rule rule, VersionId id) {
        var version = find(rule, id);
        if (version.state() == State.WAITING) {
            return version;
        }
        var newer = Optional.of(newest(rule)).map(Version::id).filter(newest -> !newest.equals(id));
        if (version.answer().isPresent()) {
            throw new Refused(new Reason.AlreadyAnswered(version.answer().get(), newer));
        }
        if (newer.isPresent()) {
            throw new Refused(new Reason.NotNewest(newer.get()));
        }
        // Only a withdrawal or a replacement of the rule outdates its newest version.
        var last = newest(only(rule, other -> ProposalRules.isOrWasInForce(other.state())));
        throw new Refused(last.state() == State.WITHDRAWN ? new Reason.RuleWithdrawn() : new Reason.RuleReplaced());
    }

    private static Version newest(Rule rule) {
        return rule.versions().stream().max(Comparator.comparingInt(Version::number)).orElseThrow();
    }

    private static Priority priority(Rule rule) {
        return rule.versions().stream().filter(version -> version.state() == State.IN_FORCE).findFirst()
                .orElseGet(() -> newest(rule)).content().priority();
    }

    private List<Rule> rules(Predicate<Version> wanted) {
        return store.ask(owner, view -> view.rules().stream().map(rule -> only(rule, wanted))
                .filter(rule -> !rule.versions().isEmpty()).sorted(ORDER).toList());
    }

    /** The rule with only the wanted versions, sorted by number. */
    private static Rule only(Rule rule, Predicate<Version> wanted) {
        return new Rule(rule.id(), rule.versions().stream().filter(wanted)
                .sorted(Comparator.comparingInt(Version::number)).toList());
    }

    /**
     * The configured sources in the order of the settings, also one that was never read: how its last readings went,
     * the messages by path, the open questions and the waiting reports by the number of the record. A report is left
     * out if the owner has dealt with it, or the one project that the source is for.
     */
    public List<SourceView> sources() {
        return store.ask(owner, view -> records.sources(view.sources()));
    }

    /**
     * Marks a report as dealt with, so that it waits for no project any more, also not for a later one. Doing it
     * twice changes nothing. It adds nothing to the history.
     *
     * @throws Refused {@code UnknownReport} if it is not the last report of a record of a configured source, or if
     *     other decisions count now than in it
     */
    public void dealtWith(EntryId report) {
        store.change(owner, changes -> {
            records.dealtWith(changes, now(), report);
            return null;
        });
    }

    /**
     * Answers a question for good. Yes: what it is about counts, or, if there is no file, what counted in the last
     * report counts again. No: it is left out. A report that follows from it is stored in the same change. No rule
     * changes, and nothing is added to the history.
     *
     * @param seen the entry of the question that the person was shown; the answer counts only for that
     * @throws Refused {@code QuestionAnswered} with the answer if the question ever got one, also if it is closed;
     *     {@code UnknownQuestion} if no record of a configured source has it now, so also if another question took
     *     its place before an answer; {@code RecordChanged} if the record has a newer entry than the one seen,
     *     whatever changed
     */
    public void answer(QuestionId question, EntryId seen, boolean yes) {
        store.change(owner, changes -> {
            records.answer(changes, now(), ids, question, seen, yes);
            return null;
        });
    }
}
