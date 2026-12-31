// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnProposal;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.ProposalState;
import dev.ocelle.kiblet.core.PublicPermission;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.TextRules;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import java.time.Instant;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * What the core should answer: a second opinion, written from the specification and the contract "checks and
 * replies" without reading the desks. The contract is
 * {@code kitty-specs/kiblet-core-01MAZD6S/contracts/rules.md}; the tables and rows named here are in it. What a
 * project proposes twice is in {@code kitty-specs/kiblet-agents-01MB0V5J/contracts/proposals.md}. This class
 * is written for reading, not for speed: one flat list of versions, searched from the start each time. Only the rules
 * for text are shared with the core.
 */
final class Model {

    /** A version, and what has happened to it so far. */
    private static final class Known {
        final RuleId rule;
        final VersionId id;
        final int number;
        final Content content;
        final Entry proposed;
        final List<String> searchWords;
        State state = State.WAITING;
        Answer answer;
        PublicPermission permission;

        Known(RuleId rule, VersionId id, int number, Content content, Entry proposed, List<String> searchWords) {
            this.rule = rule;
            this.id = id;
            this.number = number;
            this.content = content;
            this.proposed = proposed;
            this.searchWords = searchWords;
        }

        boolean inForce() {
            return state == State.IN_FORCE;
        }

        boolean everInForce() {
            return inForce() || state == State.REPLACED || state == State.WITHDRAWN;
        }

        boolean waits() {
            return state == State.WAITING;
        }

        boolean appliesTo(ProjectId project) {
            return content.reach().equals(new Reach.AllProjects()) || isOnlyFor(project);
        }

        boolean isOnlyFor(ProjectId project) {
            return content.reach().equals(new Reach.OneProject(project));
        }

        boolean replacesAsAWhole(VersionId other) {
            return content.links().contains(new Link.Replaces(other, Optional.empty()));
        }

        Version version() {
            return new Version(id, number, content, proposed.by(), proposed.at(), proposed.project(), state,
                    Optional.ofNullable(answer), Optional.ofNullable(permission), searchWords);
        }
    }

    private static final List<ProposalState> LISTED = List.of(
            ProposalState.WAITING, ProposalState.APPROVED, ProposalState.REJECTED, ProposalState.ENDED);
    private static final List<ProposalState> PREFERRED = List.of(
            ProposalState.APPROVED, ProposalState.WAITING, ProposalState.REJECTED, ProposalState.ENDED);

    private final Map<ProjectId, Project> projects = new HashMap<>();
    /** In the order proposed, so the versions of one rule are in the order of their numbers. */
    private final List<Known> versions = new ArrayList<>();
    private final List<Entry> history = new ArrayList<>();
    /** How many versions there were when a project last became public. */
    private final Map<ProjectId, Integer> versionsBeforePublic = new HashMap<>();

    /** The reply to a step, or the {@link Reason} why it is refused. */
    Object play(Step step, InstantSource clock, Supplier<UUID> ids) {
        try {
            return switch (step) {
                case Step.MakeProject make -> makeProject(make, clock);
                case Step.ChangeProject change -> changeProject(change, clock);
                case Step.SetPublic set -> setPublic(set, clock);
                case Step.ProposeRule propose -> proposeRule(propose, clock, ids);
                case Step.ProposeVersion propose -> proposeVersion(propose, clock, ids);
                case Step.AnswerVersion answer -> answer(answer, clock);
                case Step.Withdraw withdraw -> withdraw(withdraw, clock);
                case Step.AllowInPublic allow -> allowInPublic(allow, clock);
                case Step.AnswerShown answer -> answerShown(answer, clock);
                case Step.NoToMany many -> noToMany(many, clock);
                case Step.WriteAndApprove write -> writeAndApprove(write, clock, ids);
            };
        } catch (Refused refused) {
            return refused.reason();
        }
    }

    // What the owner reads.

    List<Project> projects() {
        return projects.values().stream().sorted(Comparator.comparing(project -> project.id().value())).toList();
    }

    List<Rule> rules() {
        return rulesWith(_ -> true);
    }

    List<Rule> rulesInForce() {
        return rulesWith(Known::inForce);
    }

    List<Rule> waitingProposals() {
        return rulesWith(Known::waits);
    }

    List<Entry> history() {
        return List.copyOf(history);
    }

    /** Rules with only the wanted versions. */
    private List<Rule> rulesWith(Predicate<Known> wanted) {
        return versions.stream().filter(wanted).map(version -> version.rule).distinct()
                .map(rule -> new Rule(rule, of(rule).stream().filter(wanted).map(Known::version).toList()))
                .sorted(Comparator.comparing(Model::priority).thenComparing(rule -> rule.id().value().toString()))
                .toList();
    }

    /** Of the version in force or else the newest, among the versions that the list shows. */
    private static Priority priority(Rule listed) {
        return listed.versions().stream().filter(version -> version.state() == State.IN_FORCE).findFirst()
                .orElse(listed.versions().getLast()).content().priority();
    }

    // What a project reads.

    /** The rules that a project gets, or the reason why it gets none. */
    Object rulesFor(ProjectId asker) {
        if (!projects.containsKey(asker)) {
            return new Reason.UnknownProject(asker);
        }
        return versions.stream().filter(version -> gets(asker, version))
                .map(version -> given(asker, version))
                .sorted(Comparator.comparing((GivenRule given) -> given.content().priority())
                        .thenComparing(given -> given.rule().value().toString()))
                .toList();
    }

    private boolean gets(ProjectId asker, Known version) {
        return version.inForce() && version.appliesTo(asker) && (!isPublic(asker) || version.permission != null);
    }

    private boolean getsRule(ProjectId asker, RuleId rule) {
        return of(rule).stream().anyMatch(version -> gets(asker, version));
    }

    private boolean isPublic(ProjectId asker) {
        return projects.get(asker).isPublic();
    }

    private GivenRule given(ProjectId asker, Known version) {
        var content = version.content;
        var links = content.links().stream().filter(link -> seesLink(asker, link)).toList();
        return new GivenRule(version.rule, version.id, version.number, new Content(content.text(),
                content.reason(), content.priority(), content.reach(), content.kinds(), content.paths(), links));
    }

    /** Table 2 of the contract. */
    private boolean seesLink(ProjectId asker, Link link) {
        return switch (link) {
            case Link.ComesFrom _ -> !isPublic(asker);
            case Link.Contradicts contradicts -> getsRule(asker, contradicts.rule());
            case Link.Replaces replaces -> seesReplaced(asker, existing(replaces.version()));
        };
    }

    private boolean seesReplaced(ProjectId asker, Known version) {
        return version.appliesTo(asker) && version.everInForce()
                && (!isPublic(asker) || version.permission != null);
    }

    /** The newest proposal of a project for each rule, or the reason why it gets none. */
    Object proposalsOf(ProjectId asker) {
        if (!projects.containsKey(asker)) {
            return new Reason.UnknownProject(asker);
        }
        return versions.stream().filter(version -> isOwn(asker, version))
                .filter(version -> of(version.rule).stream()
                        .noneMatch(other -> other.number > version.number && isOwn(asker, other)))
                .map(version -> asSeen(asker, version, false))
                .sorted(Comparator.comparing((OwnProposal own) -> LISTED.indexOf(own.state()))
                        .thenComparing(own -> own.content().priority())
                        .thenComparing(own -> own.rule().value().toString()))
                .toList();
    }

    /** Section 2 of the contract about proposals, row by row. */
    private ProposalState stateFor(ProjectId asker, Known version) {
        if (version.waits()) {
            return ProposalState.WAITING;
        }
        if (version.state == State.REJECTED) {
            return ProposalState.REJECTED;
        }
        if (gets(asker, version)) {
            return ProposalState.APPROVED;
        }
        var gotAYes = version.answer != null && version.answer.yes();
        var isNotTold = gotAYes && isPublic(asker) && version.permission == null
                && of(version.rule).stream().noneMatch(other -> seesReplaced(asker, other));
        return isNotTold ? ProposalState.WAITING : ProposalState.ENDED;
    }

    private OwnProposal asSeen(ProjectId asker, Known version, boolean stored) {
        return new OwnProposal(version.rule, version.id, version.number, given(asker, version).content(),
                stateFor(asker, version), stored);
    }

    /** Section 3, step 2. For a new rule the reason, the priority and the links do not count. */
    private Optional<OwnProposal> repeated(ProjectId asker, Optional<RuleId> rule, Content content) {
        return versions.stream().filter(version -> rule.isEmpty() || rule.get().equals(version.rule))
                .filter(version -> isOwn(asker, version) && isSame(rule.isEmpty(), version.content, content)
                        || gets(asker, version)
                                && isSame(rule.isEmpty(), given(asker, version).content(), content))
                .map(version -> asSeen(asker, version, false))
                .min(Comparator.comparing((OwnProposal own) -> PREFERRED.indexOf(own.state()))
                        .thenComparing(own -> own.rule().value().toString())
                        .thenComparing(own -> -own.number()));
    }

    private static boolean isSame(boolean isNewRule, Content one, Content other) {
        return trimmed(one.text()).equals(trimmed(other.text())) && one.reach().equals(other.reach())
                && one.kinds().equals(other.kinds()) && one.paths().equals(other.paths())
                && (isNewRule || trimmed(one.reason()).equals(trimmed(other.reason()))
                        && one.priority() == other.priority() && one.links().equals(other.links()));
    }

    private static String trimmed(String text) {
        return String.join("\n", text.split("\r\n", -1)).strip();
    }

    // Changes to projects.

    private Object makeProject(Step.MakeProject step, InstantSource clock) {
        owner(step.by());
        var project = new Project(step.id(), step.name(), false, step.kinds());
        TextRules.check(project);
        refuseIf(projects.containsKey(project.id()), new Reason.ProjectExists(project.id()));
        projects.put(project.id(), project);
        return done(step.by(), clock, new Act.ProjectMade(project));
    }

    private Object changeProject(Step.ChangeProject step, InstantSource clock) {
        owner(step.by());
        TextRules.check(new Project(step.id(), step.name(), false, step.kinds()));
        refuseUnknown(step.id());
        var project = new Project(step.id(), step.name(), isPublic(step.id()), step.kinds());
        projects.put(project.id(), project);
        return done(step.by(), clock, new Act.ProjectChanged(project));
    }

    private Object setPublic(Step.SetPublic step, InstantSource clock) {
        owner(step.by());
        refuseUnknown(step.id());
        var before = projects.get(step.id());
        if (step.isPublic() && !before.isPublic()) {
            versionsBeforePublic.put(step.id(), versions.size());
        }
        var project = new Project(step.id(), before.name(), step.isPublic(), before.kinds());
        projects.put(project.id(), project);
        return done(step.by(), clock, new Act.ProjectChanged(project));
    }

    // Proposals: tables 1 and 4 of the contract.

    private Object proposeRule(Step.ProposeRule step, InstantSource clock, Supplier<UUID> ids) {
        var content = step.content();
        if (step.asker().isPresent()) {
            var asker = step.asker().get();
            asker(asker, step.by(), content, step.searchWords());
            refuseIf(!content.reach().equals(new Reach.AllProjects()) && !isFor(asker, content),
                    new Reason.ReachNotAllowed());
            var repeated = repeated(asker, Optional.empty(), content);
            if (repeated.isPresent()) {
                return repeated.get();
            }
            refuseLinksThatAskerMayNotName(asker, content);
        } else {
            owner(step.by());
            TextRules.check(content);
        }
        checkForEveryone(content, _ -> false);
        return add(new RuleId(ids.get()), step.by(), step.asker(), content, step.searchWords(), clock, ids);
    }

    private Object proposeVersion(Step.ProposeVersion step, InstantSource clock, Supplier<UUID> ids) {
        var content = step.content();
        var rule = step.rule();
        if (step.asker().isPresent()) {
            var asker = step.asker().get();
            asker(asker, step.by(), content, step.searchWords());
            refuseIf(!isFor(asker, content), new Reason.ReachNotAllowed());
            var repeated = repeated(asker, Optional.of(rule), content);
            if (repeated.isPresent()) {
                return repeated.get();
            }
            refuseIf(!mayName(asker, rule), new Reason.UnknownRule(rule));
            refuseIf(!of(rule).stream().allMatch(version -> version.isOnlyFor(asker)),
                    new Reason.NewVersionsFromOwner());
            refuseLinksThatAskerMayNotName(asker, content);
        } else {
            owner(step.by());
            TextRules.check(content);
            refuseIf(of(rule).isEmpty(), new Reason.UnknownRule(rule));
            refuseIf(of(rule).stream().anyMatch(version ->
                    (version.waits() || version.inForce()) && version.content.equals(content)),
                    new Reason.Unchanged());
        }
        refuseIf(content.links().stream().anyMatch(link -> names(link, rule)), new Reason.OwnRule());
        checkForEveryone(content, replaces -> isKept(step.asker(), rule, replaces.version()));
        return add(rule, step.by(), step.asker(), content, step.searchWords(), clock, ids);
    }

    private Object add(RuleId rule, Identity by, Optional<ProjectId> asker, Content content,
            List<String> sent, InstantSource clock, Supplier<UUID> ids) {
        var id = new VersionId(ids.get());
        var number = of(rule).size() + 1;
        var outdated = outdate(rule);
        var words = sent.stream().map(String::strip).distinct().toList();
        var entry = new Entry(now(clock), by, asker, new Act.Proposed(rule, id, number, content, outdated, words));
        history.add(entry);
        var added = new Known(rule, id, number, content, entry, words);
        versions.add(added);
        return asker.isPresent() ? asSeen(asker.get(), added, true) : new Proposal(rule, id, number);
    }

    private void asker(ProjectId asker, Identity by, Content content, List<String> searchWords) {
        TextRules.check(by);
        TextRules.check(content);
        refuseIf(searchWords.stream().anyMatch(String::isBlank), new Reason.Blank(Reason.Field.SEARCH_WORDS));
        refuseUnknown(asker);
    }

    private static boolean isFor(ProjectId asker, Content content) {
        return content.reach().equals(new Reach.OneProject(asker));
    }

    /** A public project has only what it proposed since it became public. */
    private boolean isOwn(ProjectId asker, Known version) {
        return version.proposed.project().equals(Optional.of(asker))
                && (!isPublic(asker) || versions.indexOf(version) >= versionsBeforePublic.get(asker));
    }

    /** Row 5: the project gets the rule, or it proposed the rule first and none of its versions ever counted. */
    private boolean mayName(ProjectId asker, RuleId rule) {
        var all = of(rule);
        return getsRule(asker, rule)
                || !all.isEmpty() && isOwn(asker, all.getFirst()) && all.stream().noneMatch(Known::everInForce);
    }

    /** Row 7b. */
    private boolean mayName(ProjectId asker, VersionId id) {
        return versions.stream().filter(version -> version.id.equals(id)).anyMatch(version ->
                gets(asker, version)
                        || isOwn(asker, version) && (!isPublic(asker) || mayName(asker, version.rule))
                        || seesReplaced(asker, version) && versions.stream().anyMatch(other -> gets(asker, other)
                                && other.content.links().stream().anyMatch(link -> replaces(link, id))));
    }

    private void refuseLinksThatAskerMayNotName(ProjectId asker, Content content) {
        for (var link : content.links()) {
            if (link instanceof Link.Contradicts contradicts) {
                refuseIf(!mayName(asker, contradicts.rule()), new Reason.UnknownRule(contradicts.rule()));
            }
        }
        for (var link : content.links()) {
            if (link instanceof Link.Replaces replaces) {
                refuseIf(!mayName(asker, replaces.version()), new Reason.UnknownVersion(replaces.version()));
            }
        }
    }

    private void checkForEveryone(Content content, Predicate<Link.Replaces> kept) {
        if (content.reach() instanceof Reach.OneProject one) {
            refuseUnknown(one.project());
            var kinds = projects.get(one.project()).kinds();
            refuseIf(!kinds.containsAll(content.kinds()), new Reason.UnknownKinds(kinds));
        }
        for (var link : content.links()) {
            switch (link) {
                case Link.ComesFrom _ -> { }
                case Link.Contradicts contradicts ->
                        refuseIf(of(contradicts.rule()).isEmpty(), new Reason.UnknownRule(contradicts.rule()));
                case Link.Replaces replaces -> existing(replaces.version());
            }
        }
        refuseImpossibleReplacements(content, kept);
    }

    private void refuseImpossibleReplacements(Content content, Predicate<Link.Replaces> kept) {
        for (var link : content.links()) {
            if (link instanceof Link.Replaces replaces && replaces.part().isEmpty() && !kept.test(replaces)) {
                var old = existing(replaces.version());
                refuseIf(!old.inForce(), new Reason.NotInForce(old.id));
                refuseIf(!content.reach().equals(new Reach.AllProjects())
                        && !content.reach().equals(old.content.reach()), new Reason.ReachNotCovered(old.id));
            }
        }
    }

    /** "A link that is kept": an approved version of this rule has replaced the old one already. */
    private boolean isKept(Optional<ProjectId> asker, RuleId rule, VersionId old) {
        return of(rule).stream()
                .filter(earlier -> earlier.answer != null && earlier.answer.yes() && earlier.replacesAsAWhole(old))
                .anyMatch(earlier -> asker.isEmpty() || seesReplaced(asker.get(), existing(old))
                        && (!isPublic(asker.get()) || earlier.permission != null));
    }

    private boolean names(Link link, RuleId rule) {
        return link.equals(new Link.Contradicts(rule))
                || of(rule).stream().anyMatch(version -> replaces(link, version.id));
    }

    private static boolean replaces(Link link, VersionId version) {
        return link instanceof Link.Replaces replaces && replaces.version().equals(version);
    }

    // What a person does with a version.

    private Object answer(Step.AnswerVersion step, InstantSource clock) {
        owner(step.by());
        var version = existing(step.version());
        refuseUnlessWaiting(version);
        if (!step.yes()) {
            version.state = State.REJECTED;
            version.answer = new Answer(false, step.by(), now(clock));
            return done(step.by(), clock, new Act.Rejected(version.id));
        }
        refuseImpossibleReplacements(version.content,
                replaces -> isKept(Optional.empty(), version.rule, replaces.version()));

        var replaced = new HashSet<VersionId>();
        var outdated = new HashSet<VersionId>();
        for (var other : List.copyOf(versions)) {
            // A version that was replaced before is not in force, so a link that is kept has no effect here.
            if (other.inForce() && (other.rule.equals(version.rule) || version.replacesAsAWhole(other.id))) {
                other.state = State.REPLACED;
                replaced.add(other.id);
                if (!other.rule.equals(version.rule)) {
                    outdate(other.rule).ifPresent(outdated::add);
                }
            }
        }
        version.state = State.IN_FORCE;
        version.answer = new Answer(true, step.by(), now(clock));
        return done(step.by(), clock, new Act.Approved(version.id, replaced, outdated));
    }

    private void refuseUnlessWaiting(Known version) {
        if (version.waits()) {
            return;
        }
        var newest = of(version.rule).getLast();
        if (version.answer != null) {
            throw new Refused(new Reason.AlreadyAnswered(version.answer,
                    newest == version ? Optional.empty() : Optional.of(newest.id)));
        }
        refuseIf(newest != version, new Reason.NotNewest(newest.id));
        var lastInForce = of(version.rule).stream().filter(Known::everInForce).toList().getLast();
        throw new Refused(lastInForce.state == State.WITHDRAWN
                ? new Reason.RuleWithdrawn() : new Reason.RuleReplaced());
    }

    private Object withdraw(Step.Withdraw step, InstantSource clock) {
        owner(step.by());
        var version = existing(step.version());
        refuseIf(!version.inForce(), new Reason.NotTheVersionInForce(
                of(version.rule).stream().filter(Known::inForce).map(other -> other.id).findFirst()));
        version.state = State.WITHDRAWN;
        return done(step.by(), clock, new Act.Withdrawn(version.id, outdate(version.rule)));
    }

    private Object allowInPublic(Step.AllowInPublic step, InstantSource clock) {
        owner(step.by());
        var version = existing(step.version());
        refuseIf(!version.inForce(), new Reason.NotInForce(version.id));
        refuseIf(version.permission != null, new Reason.AlreadyAllowed());
        version.permission = new PublicPermission(step.by(), now(clock));
        return done(step.by(), clock, new Act.AllowedInPublic(version.id));
    }

    // Small parts.

    private List<Known> of(RuleId rule) {
        return versions.stream().filter(version -> version.rule.equals(rule)).toList();
    }

    private Known existing(VersionId id) {
        return versions.stream().filter(version -> version.id.equals(id)).findFirst()
                .orElseThrow(() -> new Refused(new Reason.UnknownVersion(id)));
    }

    private Optional<VersionId> outdate(RuleId rule) {
        var waiting = of(rule).stream().filter(Known::waits).findFirst();
        waiting.ifPresent(version -> version.state = State.OUTDATED);
        return waiting.map(version -> version.id);
    }

    private Object done(Identity by, InstantSource clock, Act act) {
        history.add(new Entry(now(clock), by, Optional.empty(), act));
        return Step.DONE;
    }

    private static Instant now(InstantSource clock) {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private static void owner(Identity by) {
        refuseIf(by.kind() != Identity.Kind.PERSON, new Reason.NotAPerson());
        TextRules.check(by);
    }

    private void refuseUnknown(ProjectId project) {
        refuseIf(!projects.containsKey(project), new Reason.UnknownProject(project));
    }

    private static void refuseIf(boolean refused, Reason reason) {
        if (refused) {
            throw new Refused(reason);
        }
    }

    // The owner's answers in one step: contracts/core.md of the mission kiblet-approval-01MB0TRN.

    private Object writeAndApprove(Step.WriteAndApprove step, InstantSource clock, Supplier<UUID> ids) {
        owner(step.by());
        var content = step.content();
        TextRules.check(content);
        refuseIf(versions.stream().anyMatch(version -> version.id.equals(step.id())),
                new Reason.VersionExists(step.id()));
        var earlier = step.rule().map(this::of).orElse(List.of());
        step.rule().ifPresent(rule -> refuseIf(earlier.isEmpty(), new Reason.UnknownRule(rule)));
        var inForce = earlier.stream().filter(Known::inForce).findFirst();
        refuseIf(!inForce.map(version -> version.id).equals(step.seenInForce()),
                new Reason.NotTheVersionInForce(inForce.map(version -> version.id)));
        refuseIf(inForce.isPresent() && inForce.get().content.equals(content), new Reason.Unchanged());
        step.rule().ifPresent(rule -> refuseIf(content.links().stream().anyMatch(link -> names(link, rule)),
                new Reason.OwnRule()));
        checkForEveryone(content, replaces -> step.rule().isPresent()
                && isKept(Optional.empty(), step.rule().get(), replaces.version()));
        refuseIf(step.shownPublic() && !(isForAPublicProject(content)
                && earlier.stream().allMatch(version -> version.content.reach().equals(content.reach()))),
                new Reason.NeedsSeparateYes());

        var written = add(step.rule().orElseGet(() -> new RuleId(ids.get())), step.by(), Optional.empty(), content,
                List.of(), clock, () -> step.id().value());
        answer(new Step.AnswerVersion(step.by(), step.id(), true), clock);
        if (step.shownPublic()) {
            allowInPublic(new Step.AllowInPublic(step.by(), step.id()), clock);
        }
        return written;
    }

    private Object answerShown(Step.AnswerShown step, InstantSource clock) {
        owner(step.by());
        var version = existing(step.version());
        refuseUnlessWaiting(version);
        refuseImpossibleReplacements(version.content,
                replaces -> isKept(Optional.empty(), version.rule, replaces.version()));
        refuseIf(step.shownPublic() && !(isForAPublicProject(version.content) && of(version.rule).stream()
                .allMatch(other -> other.content.reach().equals(version.content.reach()))),
                new Reason.NeedsSeparateYes());

        answer(new Step.AnswerVersion(step.by(), step.version(), true), clock);
        if (step.shownPublic()) {
            allowInPublic(new Step.AllowInPublic(step.by(), step.version()), clock);
        }
        return Step.DONE;
    }

    private boolean isForAPublicProject(Content content) {
        return content.reach() instanceof Reach.OneProject one && isPublic(one.project());
    }

    /** One after the other; the refusal of one is only its own. */
    private Object noToMany(Step.NoToMany step, InstantSource clock) {
        owner(step.by());
        var refused = new HashMap<VersionId, Reason>();
        for (var id : step.versions().stream().distinct().toList()) {
            try {
                answer(new Step.AnswerVersion(step.by(), id, false), clock);
            } catch (Refused refusal) {
                refused.put(id, refusal.reason());
            }
        }
        return refused;
    }
}
