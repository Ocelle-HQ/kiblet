// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static java.util.stream.Collectors.toSet;

import dev.ocelle.kiblet.core.ProposalRules.Known;
import dev.ocelle.kiblet.core.graph.Beside;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.MapView.ItemRow;
import dev.ocelle.kiblet.core.map.MapView.PairKey;
import dev.ocelle.kiblet.core.map.MapView.RuleCounts;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * What a person can do and read as the owner. Made by {@link Kiblet#forOwner}.
 *
 * <p>Each change checks and writes in one transaction. It either adds all its entries to the history, with the time
 * and this person, or throws {@link Refused} and leaves everything as it was. That is exactly one entry, unless the
 * method says something else. Each method lists its refusals in the order in which they are checked; the first that
 * applies is given. A method that takes text first checks text, limits and the form of paths, before the store is
 * called: field by field in the order of {@link Reason.Field}, and within one field {@code TooMany},
 * {@code TooLong}, {@code BadCharacter}, {@code Blank}, {@code BadPath}.
 *
 * <p>A method that acts on a version takes the identifier of exactly the version that the person saw.
 *
 * <p>Rules are sorted by priority, then by the text of their identifier. An entry of a list has the priority of the
 * version it shows; if it shows several, of the one in force or, if there is none, of the newest. The versions of a
 * rule are sorted by number.
 */
public final class OwnerDesk {

    private static final int MAX_OTHERS = 5;
    private static final Comparator<Rule> ORDER =
            Comparator.comparing(OwnerDesk::priority).thenComparing(rule -> rule.id().value().toString());

    private final Store store;
    private final InstantSource clock;
    private final Supplier<UUID> ids;
    private final Records records;
    private final Lock overviews;
    private final Beside beside;
    private final Owner owner;
    private final Runnable allowed;

    OwnerDesk(Store store, InstantSource clock, Supplier<UUID> ids, Records records, Lock overviews,
            Beside beside, Owner owner, Runnable allowed) {
        this.store = store;
        this.clock = clock;
        this.ids = ids;
        this.records = records;
        this.overviews = overviews;
        this.beside = beside;
        this.owner = owner;
        this.allowed = allowed;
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
            var rules = ProposalRules.ofOwner(withLinked(changes, Optional.empty(), content));
            checkTargets(changes, rules, content);
            rules.replacedAsWhole(content, Set.of());
            return rules.next(new RuleId(ids.get()), new VersionId(ids.get()), content, List.of());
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
            var rules = ProposalRules.ofOwner(withLinked(changes, changes.rule(rule), content));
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
            return rules.next(rule, new VersionId(ids.get()), content, List.of());
        });
    }

    /**
     * Stores a version that the owner wrote together with its yes: entries for the proposal, for the approval and,
     * with {@code shownPublic}, for the approval for public projects. A version of the rule that waits becomes
     * outdated and is no reason to refuse, also if it has the same content: an agent could otherwise stop the owner.
     *
     * @param id a new identifier for the version, never used before
     * @param rule empty for a new rule
     * @param seenInForce the version of the rule in force that the person saw; empty if none was
     * @param shownPublic as in {@link #yes(VersionId, boolean)}
     * @throws Refused text and limits; {@code VersionExists} if the identifier is taken; {@code UnknownRule} if there
     *     is no such rule; {@code NotTheVersionInForce} if another version is in force than the one seen;
     *     {@code Unchanged} if the content equals the version in force; {@code OwnRule}, and then all others, as
     *     {@link #proposeVersion}; {@code NeedsSeparateYes} as {@link #yes(VersionId, boolean)}
     */
    public Proposal writeAndApprove(VersionId id, Optional<RuleId> rule, Optional<VersionId> seenInForce,
            Content content, boolean shownPublic) {
        TextRules.check(content);
        return inChange(changes -> {
            var act = written(changes, id, rule, seenInForce, content);
            changes.add(now(), act);
            // What is left to check is what every yes checks.
            approve(changes, id, shownPublic);
            return new Proposal(act.rule(), id, act.number());
        });
    }

    /** On its own, so that what it reads is free again before the approval reads it once more. */
    private Act.Proposed written(OwnerChanges changes, VersionId id, Optional<RuleId> rule,
            Optional<VersionId> seenInForce, Content content) {
        if (changes.version(id).isPresent()) {
            throw new Refused(new Reason.VersionExists(id));
        }
        var rules = ProposalRules.ofOwner(withLinked(changes, rule.flatMap(changes::rule), content));
        if (rule.isPresent() && !rules.hasRule(rule.get())) {
            throw new Refused(new Reason.UnknownRule(rule.get()));
        }
        var inForce = rule.flatMap(existing -> rules.inState(State.IN_FORCE, existing));
        if (!inForce.map(Known::id).equals(seenInForce)) {
            throw new Refused(new Reason.NotTheVersionInForce(inForce.map(Known::id)));
        }
        if (inForce.map(Known::content).equals(Optional.of(content))) {
            throw new Refused(new Reason.Unchanged());
        }
        rule.ifPresent(existing -> rules.checkNoLinkToOwnRule(existing, content));
        checkTargets(changes, rules, content);
        return rules.next(rule.orElseGet(() -> new RuleId(ids.get())), id, content, List.of());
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
        yes(version, false);
    }

    /**
     * As {@link #yes(VersionId)}. With {@code shownPublic} the version is also approved for public projects, in the
     * same change and with an entry of its own.
     *
     * @param shownPublic the person was shown that the rule is for one project and that this project is public
     * @throws Refused as {@link #yes(VersionId)}; then, only with {@code shownPublic}, {@code NeedsSeparateYes}
     *     unless every version of the rule is for the same one project and that project is public now
     */
    public void yes(VersionId version, boolean shownPublic) {
        inChange(changes -> {
            approve(changes, version, shownPublic);
            return null;
        });
    }

    /** The one way in which a version comes into force. */
    private void approve(OwnerChanges changes, VersionId version, boolean shownPublic) {
        var stored = withLinked(changes, version);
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
        if (shownPublic && !isForOnePublicProject(changes, rule)) {
            throw new Refused(new Reason.NeedsSeparateYes());
        }
        changes.add(now(), new Act.Approved(version, replaced, outdated));
        if (shownPublic) {
            changes.add(now(), new Act.AllowedInPublic(version));
        }
    }

    /** Looks at every version, so that a rule that was ever for something else needs its own yes for the public. */
    private static boolean isForOnePublicProject(OwnerView view, Rule rule) {
        var reaches = rule.versions().stream().map(version -> version.content().reach()).distinct().toList();
        return reaches.size() == 1 && reaches.getFirst() instanceof Reach.OneProject one
                && existing(view, one.project()).isPublic();
    }

    /**
     * Rejects exactly this version, for good. The version of the rule that is in force stays in force.
     *
     * @throws Refused {@code UnknownVersion}; if the version does not wait, as {@link #yes}
     */
    public void no(VersionId version) {
        change(changes -> {
            waiting(ruleOf(changes, version), version);
            return new Act.Rejected(version);
        });
    }

    /**
     * Rejects each of these versions that waits, for good, all in one change and with one entry for each. One that
     * cannot be rejected does not stop the others, so nothing may be added at all.
     *
     * @param versions one that is named twice counts once
     * @return why a version was not rejected, for each such version: the reasons of {@link #no(VersionId)}
     */
    public Map<VersionId, Reason> no(List<VersionId> versions) {
        return inChange(changes -> {
            var notRejected = new LinkedHashMap<VersionId, Reason>();
            for (var version : new LinkedHashSet<>(versions)) {
                try {
                    waiting(ruleOf(changes, version), version);
                    changes.add(now(), new Act.Rejected(version));
                } catch (Refused refused) {
                    notRejected.put(version, refused.reason());
                }
            }
            return notRejected;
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
            var rule = ruleOf(changes, version);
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
            var found = find(ruleOf(changes, version), version);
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
        return store.ask(owner, view -> sorted(view.approved(), version -> version.state() == State.IN_FORCE));
    }

    /**
     * What an agent of this project gets for these kinds of work and no files, with how many rules in force it does not
     * get. The rules are picked as {@link ProjectDesk#rulesFor} says, after the store was asked once.
     *
     * @throws Refused {@code UnknownProject}
     */
    public AgentGets whatAgentsGet(ProjectId id, List<String> kinds) {
        var work = new Work(kinds, List.of());
        var seen = store.ask(id, view -> {
            var project = view.project().orElseThrow(() -> new Refused(new Reason.UnknownProject(id)));
            return Map.entry(project, new Sight(project, view.approved()));
        });
        var project = seen.getKey();
        var given = seen.getValue().given();
        var applying = Applying.of(work, project.kinds(), given);
        return new AgentGets(applying, given.size() - applying.rules().size(), seen.getValue().notGiven());
    }

    /** The rules with a version that waits for an answer. Each holds only one version: the waiting one. */
    public List<Rule> waitingProposals() {
        return waitingProposals(_ -> true, ORDER, Integer.MAX_VALUE);
    }

    /**
     * As {@link #waitingProposals()}, but only the first of those that are wanted. The others are not kept while it
     * looks, so it needs no more memory if many wait.
     *
     * @param wanted is asked about each rule, with the waiting version alone
     * @param order no two rules may be equal in it
     * @param most how many at most
     */
    public List<Rule> waitingProposals(Predicate<Rule> wanted, Comparator<Rule> order, int most) {
        return store.ask(owner, view -> {
            var first = new PriorityQueue<>(order.reversed());
            view.waiting(rule -> {
                if (wanted.test(rule)) {
                    first.add(rule);
                    if (first.size() > most) {
                        first.remove();
                    }
                }
            });
            return first.stream().sorted(order).toList();
        });
    }

    /** The rules of which a version was in force and none is. Each holds only one version: the last that was. */
    public List<Rule> endedRules() {
        return store.ask(owner, view -> view.approved().stream().filter(rule -> inState(rule, State.IN_FORCE).isEmpty())
                .map(rule -> new Rule(rule.id(), List.of(newest(rule)))).sorted(ORDER).toList());
    }

    /**
     * A part of the rules that these words find, best first: by the text, the reason and the search words of every
     * version that a rule ever had, in every state. Each has its versions that wait or are in force or, if there is
     * none, the newest. Only the rules of this part are read.
     *
     * @param words any text; without a word in it nothing is found
     * @param passed how many of the best are left out, because an earlier part had them
     * @param most how many at most
     */
    public List<Rule> search(String words, long passed, int most) {
        return store.ask(owner, view -> view.find(words).stream().skip(passed).limit(most)
                .flatMap(rule -> view.now(rule).stream()).map(rule -> only(rule, _ -> true)).toList());
    }

    /** Every rule with every version, also rules of which nothing is in force. */
    public List<Rule> rules() {
        return store.ask(owner, view -> sorted(view.rules(), _ -> true));
    }

    /**
     * One rule with every version.
     *
     * @throws Refused {@code UnknownRule} if there is no such rule
     */
    public Rule rule(RuleId id) {
        return store.ask(owner, view -> view.rule(id).map(rule -> only(rule, _ -> true))
                .orElseThrow(() -> new Refused(new Reason.UnknownRule(id))));
    }

    /**
     * A version, whatever its state, with what a yes to it would do now. A whole replacement that is no longer
     * possible is not refused here: it ends nothing.
     *
     * <p>All of it is as things are now. A waiting version of another rule that wants to replace a version that this
     * yes ends is not named: it stays waiting, but a yes to it is refused from then on. And a proposal for a rule in
     * {@code ends} that is made after this look becomes outdated with the yes without having been shown.
     *
     * @throws Refused {@code UnknownVersion}
     */
    public Look look(VersionId version) {
        return store.ask(owner, view -> Look.of(withLinked(view, version), version));
    }

    /**
     * What public projects get of this version right after a yes and the approval for public projects, or after the
     * approval alone if it is in force. Projects that get the same share one entry. A rule for all projects also has
     * what a public project gets that is made later, and names a private project that would get something else than
     * that if it became public. A whole replacement that is no longer possible is not refused
     * here.
     *
     * @throws Refused {@code UnknownVersion}; {@code NotInForce} if the version neither waits nor is in force
     */
    public List<Preview> preview(VersionId version) {
        return store.ask(owner, view -> Preview.of(view.projects(), withLinked(view, version), version));
    }

    /** Every change that was ever made, in the order in which it was made, which is not always that of the times. */
    public List<Entry> history() {
        return store.ask(owner, OwnerView::history);
    }

    /** The only way to the store for a change, so that none forgets to ask whether it is still allowed. */
    private <T> T inChange(Function<OwnerChanges, T> change) {
        return store.change(owner, changes -> {
            allowed.run();
            return change.apply(changes);
        });
    }

    private void change(Function<OwnerChanges, Act> decide) {
        inChange(changes -> {
            var act = decide.apply(changes);
            changes.add(now(), act);
            return act;
        });
    }

    private Proposal propose(Function<OwnerChanges, Act.Proposed> decide) {
        return inChange(changes -> {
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

    /** The rule of this version, with every version. */
    private static Rule ruleOf(OwnerView view, VersionId version) {
        return view.version(version).flatMap(found -> view.rule(found.id()))
                .orElseThrow(() -> new Refused(new Reason.UnknownVersion(version)));
    }

    /** The rule of this version, with every version, and what the links of this version name. */
    private static List<Rule> withLinked(OwnerView view, VersionId version) {
        var rule = ruleOf(view, version);
        return withLinked(view, Optional.of(rule), find(rule, version).content());
    }

    /**
     * This rule and what the links name: a replaced version, and of its rule and of a contradicted one what waits or
     * is in force, or else the newest version.
     */
    private static List<Rule> withLinked(OwnerView view, Optional<Rule> rule, Content content) {
        return joined(Stream.concat(rule.stream(), content.links().stream().distinct().flatMap(link -> switch (link) {
            case Link.ComesFrom _ -> Stream.<Rule>empty();
            case Link.Contradicts contradicts -> view.now(contradicts.rule()).stream();
            case Link.Replaces replaces -> view.version(replaces.version()).stream()
                    .flatMap(old -> Stream.concat(Stream.of(old), view.now(old.id()).stream()));
        })));
    }

    /** Each rule once, and in it each version once. */
    private static List<Rule> joined(Stream<Rule> parts) {
        var versions = new LinkedHashMap<RuleId, Map<VersionId, Version>>();
        parts.forEach(part -> {
            var ofRule = versions.computeIfAbsent(part.id(), _ -> new LinkedHashMap<>());
            part.versions().forEach(version -> ofRule.putIfAbsent(version.id(), version));
        });
        return versions.entrySet().stream()
                .map(rule -> new Rule(rule.getKey(), List.copyOf(rule.getValue().values()))).toList();
    }

    static Rule ruleOf(List<Rule> rules, VersionId version) {
        return rules.stream().filter(rule -> rule.versions().stream().anyMatch(v -> v.id().equals(version)))
                .findFirst().orElseThrow(() -> new Refused(new Reason.UnknownVersion(version)));
    }

    static Version find(Rule rule, VersionId id) {
        return rule.versions().stream().filter(version -> version.id().equals(id)).findFirst().orElseThrow();
    }

    static Optional<VersionId> inState(Rule rule, State state) {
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

    static Version newest(Rule rule) {
        return rule.versions().stream().max(Comparator.comparingInt(Version::number)).orElseThrow();
    }

    private static Priority priority(Rule rule) {
        return rule.versions().stream().filter(version -> version.state() == State.IN_FORCE).findFirst()
                .orElseGet(() -> newest(rule)).content().priority();
    }

    private static List<Rule> sorted(List<Rule> rules, Predicate<Version> wanted) {
        return rules.stream().map(rule -> only(rule, wanted))
                .filter(rule -> !rule.versions().isEmpty()).sorted(ORDER).toList();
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
        inChange(changes -> {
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
        inChange(changes -> {
            records.answer(changes, now(), ids, question, seen, yes);
            return null;
        });
    }

    /** The requests for an exception of all projects, each as it stands now, the newest first. */
    public List<Asked> exceptions() {
        return exceptionsWithRules().stream().map(Asked.OfRule::asked).toList();
    }

    /** As {@link #exceptions()}, each with its rule. A second question for it would hold all requests in memory. */
    public List<Asked.OfRule> exceptionsWithRules() {
        return store.ask(owner, view -> {
            var rules = view.approved();
            var ruleOf = new HashMap<VersionId, RuleId>();
            rules.forEach(rule -> rule.versions().forEach(version -> ruleOf.put(version.id(), rule.id())));
            return asked(view, rules).stream()
                    .map(asked -> new Asked.OfRule(asked, ruleOf.get(asked.request().version()))).toList();
        });
    }

    /**
     * One request with its texts, the version that it is about, and the other requests for the same case.
     *
     * @throws Refused {@code UnknownExceptionRequest}
     */
    public Asked.ForOwner exception(ExceptionId id) {
        return store.ask(owner, view -> {
            var rules = view.approved();
            var all = asked(view, rules);
            var asked = find(all, id);
            var rule = ruleOf(rules, asked.request().version());
            // The sort keeps the newest first within both groups.
            var others = all.stream().filter(other -> isForSameCase(other.request(), asked.request(), rule))
                    .sorted(Comparator.comparing(other -> other.state() != RequestState.APPROVED)).toList();
            return new Asked.ForOwner(asked, view.texts(id).orElseThrow(), rule.id(),
                    find(rule, asked.request().version()), others.stream().limit(MAX_OTHERS).toList(),
                    Math.max(0, others.size() - MAX_OTHERS));
        });
    }

    /**
     * Allows the one break that this request describes, in its case. The rule stays as it is, and nothing is added to
     * the history.
     *
     * @throws Refused {@code UnknownExceptionRequest}; {@code ExceptionAnswered} with the answer if it has one;
     *     {@code ExceptionEnded} if its version is not in force or its project became public after it
     */
    public void yes(ExceptionId request) {
        answer(request, true);
    }

    /**
     * Refuses this request, for good. Nothing is added to the history.
     *
     * @throws Refused as {@link #yes(ExceptionId)}
     */
    public void no(ExceptionId request) {
        answer(request, false);
    }

    private void answer(ExceptionId id, boolean yes) {
        inChange(changes -> {
            var asked = find(asked(changes, changes.approved()), id);
            var request = asked.request();
            request.answer().ifPresent(answer -> {
                throw new Refused(new Reason.ExceptionAnswered(answer, request.withdrawn().isPresent()));
            });
            checkNotEnded(asked);
            changes.answer(now(), id, yes);
            return null;
        });
    }

    /**
     * Takes back a yes, for good: from now on the request allows nothing. Nothing is added to the history.
     *
     * @throws Refused {@code UnknownExceptionRequest}; {@code ExceptionAnswered} if the yes was taken back already;
     *     {@code ExceptionNotApproved} if there is no answer or a no; {@code ExceptionEnded} as
     *     {@link #yes(ExceptionId)}
     */
    public void withdraw(ExceptionId id) {
        inChange(changes -> {
            var asked = find(asked(changes, changes.approved()), id);
            var yes = asked.request().answer().filter(Answer::yes)
                    .orElseThrow(() -> new Refused(new Reason.ExceptionNotApproved(id)));
            if (asked.request().withdrawn().isPresent()) {
                throw new Refused(new Reason.ExceptionAnswered(yes, true));
            }
            checkNotEnded(asked);
            changes.withdraw(now(), id);
            return null;
        });
    }

    /**
     * Drift reports, the newest first.
     *
     * @param project empty for all projects
     * @param before only those with a smaller {@link StoredDrift#number()}
     * @param most how many at most
     */
    public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
        return store.ask(owner, view -> view.drift(project, before, most));
    }

    // The overview. Each list comes in parts as MapView says: after the key or the identifier of the last entry of the
    // part before, and so many entries at most. Texts are read one by one, and only what the answer has is kept.

    /** The numbers of the choice and a part of its groups, as {@link MapView#groups}. */
    public Overview<MapView.Groups> mapGroups(Choice choice, By by, Optional<GroupKey> after, int most) {
        return overview(map -> map.groups(choice, by, after, most), (_, groups) -> Optional.of(groups.get()))
                .orElseThrow();
    }

    /** The pairs of groups that have something in common, as {@link MapView#connections}. */
    public Overview<List<MapView.Pair>> mapConnections(Choice choice, By by, Optional<PairKey> after, int most) {
        return overview(map -> map.connections(choice, by, after, most), (_, pairs) -> Optional.of(pairs.get()))
                .orElseThrow();
    }

    /** The current rules of the choice, the newest first. */
    public Overview<List<OverviewRule>> mapRules(Choice choice, Optional<RuleId> after, int most) {
        return overview(map -> map.rules(choice, after, most), (view, rules) -> Optional.of(rules(view, rules.get())))
                .orElseThrow();
    }

    /** One rule, also if it has ended; empty if there is none. */
    public Optional<Overview<OverviewRule>> mapRule(RuleId rule) {
        return overview(map -> map.rule(rule), (view, found) -> found.get().map(counts -> rule(view, counts)));
    }

    /** The items that a rule comes from, the newest first; empty if there is no such rule. */
    public Optional<Overview<List<OverviewItem>>> mapItemsOf(RuleId rule, Optional<ItemId> after, int most) {
        return overview(map -> map.itemsOf(rule, after, most),
                (view, items) -> view.now(rule).map(_ -> items(view, items.get())));
    }

    /** The rules that a rule clashes with, the newest first; empty if there is no such rule. */
    public Optional<Overview<List<OverviewRule.Clash>>> mapClashesOf(RuleId rule, Optional<RuleId> after, int most) {
        return overview(map -> map.clashesOf(rule, after, most),
                (view, clashes) -> view.now(rule).map(_ -> clashes.get().stream()
                        .map(clash -> new OverviewRule.Clash(rule(view, clash.other()), clash.saidBy())).toList()));
    }

    /**
     * The items from which no current rule comes, the newest first.
     *
     * @param reach only those of sources for this project, or for all projects
     * @param kind only those of this kind
     */
    public Overview<List<OverviewItem>> mapItemsWithoutRule(Optional<Reach> reach, Optional<ItemKind> kind,
            Optional<ItemId> after, int most) {
        return overview(map -> map.itemsWithoutRule(reach, kind, after, most),
                (view, items) -> Optional.of(items(view, items.get()))).orElseThrow();
    }

    /** One item with its whole text; empty if there is none. */
    public Optional<Overview<OverviewItem>> mapItem(ItemId item) {
        return overview(map -> map.item(item),
                (view, found) -> found.get().map(row -> records.item(view, row, true)));
    }

    /** The current rules that come from an item, the newest first; empty if there is no such item. */
    public Optional<Overview<List<OverviewRule>>> mapRulesFrom(ItemId item, Optional<RuleId> after, int most) {
        return overview(map -> ofItem(map, item, map.rulesOf(item, after, most)),
                (view, found) -> found.get().map(rules -> rules(view, rules)));
    }

    /**
     * The current rules that hang on an item, the newest first, each with its steps and the rule that it hangs on, as
     * {@link MapView#hanging}; empty if there is no such item.
     */
    public Optional<Overview<List<OverviewRule.Hanging>>> mapHanging(ItemId item, boolean withClashes,
            Optional<RuleId> after, int most) {
        return overview(map -> ofItem(map, item, map.hanging(item, withClashes, after, most)),
                (view, found) -> found.get().map(rules -> rules.stream().map(one -> new OverviewRule.Hanging(
                        rule(view, one.rule()), one.steps(), one.from(), one.by())).toList()));
    }

    /** What was found about an item, or empty if there is no such item. */
    private static <F> Optional<List<F>> ofItem(MapView map, ItemId item, List<F> found) {
        // Only then does it have to be asked whether there is such an item: each question reads all versions.
        return found.isEmpty() && map.item(item).isEmpty() ? Optional.empty() : Optional.of(found);
    }

    /**
     * Asks beside the store first, without a turn. That answer counts only if nothing was stored since.
     *
     * @param question the part for the map. It knows no text and nothing of the store
     * @param shown adds the rest from the store; nothing if there is no such thing
     */
    private <A, T> Optional<Overview<T>> overview(Function<MapView, A> question,
            BiFunction<OwnerView, Supplier<A>, Optional<T>> shown) {
        var given = beside.ask(question);
        if (given.isPresent()) {
            var overview = store.ask(owner, view -> {
                var position = view.map(records.configured()).position();
                return position.upTo() == given.get().upTo()
                        ? Optional.of(shown(view, position, shown.apply(view, given.get()::answer)))
                        : Optional.<Optional<Overview<T>>>empty();
            });
            if (overview.isPresent()) {
                return overview.get();
            }
        }
        return fromTheStore(question, shown);
    }

    /** The only place that takes this lock, and always before the store, never inside a call to it. */
    private <A, T> Optional<Overview<T>> fromTheStore(Function<MapView, A> question,
            BiFunction<OwnerView, Supplier<A>, Optional<T>> shown) {
        overviews.lock();
        try {
            return store.ask(owner, view -> {
                var map = view.map(records.configured());
                return shown(view, map.position(), shown.apply(view, () -> question.apply(map)));
            });
        } finally {
            overviews.unlock();
        }
    }

    private static <T> Optional<Overview<T>> shown(OwnerView view, MapView.Position position, Optional<T> answer) {
        return answer.map(found -> new Overview<>(position, view.projects(), found));
    }

    private static List<OverviewRule> rules(OwnerView view, List<RuleCounts> counts) {
        return counts.stream().map(one -> rule(view, one)).toList();
    }

    private static OverviewRule rule(OwnerView view, RuleCounts counts) {
        return OverviewRule.of(counts, only(view.now(counts.rule()).orElseThrow(), _ -> true));
    }

    private List<OverviewItem> items(OwnerView view, List<ItemRow> rows) {
        return rows.stream().map(row -> records.item(view, row, false)).toList();
    }

    private static List<Asked> asked(OwnerView view, List<Rule> rules) {
        var inForce = rules.stream().flatMap(rule -> inState(rule, State.IN_FORCE).stream()).collect(toSet());
        return view.exceptions().stream().map(request -> new Asked(request,
                RequestState.of(request, !request.fromBefore() && inForce.contains(request.version())))).toList();
    }

    private static Asked find(List<Asked> all, ExceptionId id) {
        return all.stream().filter(asked -> asked.request().id().equals(id)).findFirst()
                .orElseThrow(() -> new Refused(new Reason.UnknownExceptionRequest(id)));
    }

    /** Whether it is another request of the project, for any version of this rule. */
    private static boolean isForSameCase(ExceptionRequest other, ExceptionRequest request, Rule rule) {
        return !other.id().equals(request.id()) && other.project().equals(request.project())
                && other.about().isSame(request.about())
                && rule.versions().stream().anyMatch(version -> version.id().equals(other.version()));
    }

    private static void checkNotEnded(Asked asked) {
        if (asked.state() == RequestState.ENDED) {
            throw new Refused(new Reason.ExceptionEnded(asked.request().id()));
        }
    }
}
