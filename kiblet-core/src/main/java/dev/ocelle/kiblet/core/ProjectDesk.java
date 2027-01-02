// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.time.Instant;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What can be asked, proposed and reported for one project. Made by {@link Kiblet#forProject}.
 *
 * <p>Something hidden is refused exactly as something that does not exist. No answer or refusal tells anything about
 * another project or about a rule that this project does not get, with these exceptions. The number of a version shows
 * that its rule had others, and so does {@code TooManyVersions}, which tells no more than the number of the next
 * version would. {@code NewVersionsFromOwner} can show that one of them applied elsewhere, never where. A rule that was
 * first proposed for this project becomes unknown to it once a version was in force and the project does not get the
 * rule, which differs from a rule that still waits. Its own proposal has ended when the rule got a newer version or a
 * yes, also one that it does not get. In a public project, one with a yes that is hidden from it still waits instead,
 * also after a newer version that it does not get; without that yes it would have ended. In a public project, a {@link
 * Limit} also counts what was proposed before, and so do the limits of a key for drift reports and requests; and a
 * report that was dealt with before stays so. And the time of a reply grows with what the store reads for it: with the
 * versions for this project or for all projects that had a yes, also those that it does not get; with the own proposals
 * that the call needs; with every version of a named rule that is for this project alone; and with facts without text
 * about every version of a rule that had such a yes, that this project proposed for, or that the call names and that
 * has a version for this project or for all projects. It does not grow with other rules, and does not tell one from an
 * identifier that does not exist. For a proposal it also grows with the words of what the project may see. In the same
 * way as with rules it grows with the last reports of sources for this project or for all projects, also those that it
 * cannot list, and of no other source, but not with the size of what is held back. Of drift reports and requests for an
 * exception it grows only with its own. Where the store keeps the rows of all projects in one file, a reply can still
 * take a little longer if others stored much in between, and the count for the limits of a key looks at those of all
 * keys. A reply can also wait while the store does other work, such as the reading of a large source of another
 * project. All this shows that Kiblet is or was busy, not for whom.
 *
 * <p>The checks and replies are in the contract {@code kitty-specs/kiblet-core-01MAZD6S/contracts/rules.md}. The
 * tables and rows that tests of this class name are in it. How much room a project has, which proposals are listed
 * and how many versions a rule can have is in {@code kitty-specs/kiblet-old-proposals-01MB4SC5/spec.md} instead
 * (FR-002, FR-004 and FR-005).
 *
 * <p>A project <em>gets</em> a version that is in force and applies to it or to all projects; a public project only
 * if that version has a public permission. It gets a rule if it gets one of its versions.
 *
 * <p>A project that becomes public starts afresh. What was proposed for it before counts here as proposed by somebody
 * else, until it is private again: it may not name it, and no answer or refusal confirms it. Wherever these comments
 * say that something was proposed for a project, they mean this. Drift reports and requests for an exception from
 * before it last became public are not there for it at all, also when it is private again.
 *
 * <p>What a drift report is answered and when a request is stored is in the contract
 * {@code kitty-specs/kiblet-exceptions-01MB3P6E/contracts/core.md}. Nobody can answer a request here.
 *
 * <p>Every method refuses with {@code UnknownProject} if this project does not exist. Each proposal checks and
 * writes in one transaction. It adds exactly one entry to the history, or leaves everything as it was: if the same
 * proposal is there already, which is then the answer, or if it throws {@link Refused} or what the {@link Limit}
 * throws. Refusals are listed in the order in which they are checked; the first that applies is given.
 *
 * <p>A proposal first checks text, limits and the form of paths, before the store is called: field by field in the
 * order of {@link Reason.Field}, and within one field {@code TooMany}, {@code TooLong}, {@code BadCharacter},
 * {@code Blank}, {@code BadPath}. After all fields comes {@code ProposalTooLong}, then {@code UnknownProject}.
 */
public final class ProjectDesk {

    private static final Limit NO_LIMIT = (_, _) -> {
        // As much as the caller likes.
    };

    private static final int MOST_ALIKE = 10;

    /** From so many on, only the owner adds a version. */
    private static final int MOST_VERSIONS = 200;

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
        return store.ask(asker, view -> new Sight(existing(view), view.approved()).given());
    }

    /**
     * Those of {@link #rules} that apply to the kinds of work and files of this work, in the same order. In doubt a
     * rule is given. The contract is {@code kitty-specs/kiblet-agents-01MB0V5J/contracts/choosing.md}. The store is
     * asked once, and the rules are picked after that. With them comes how many exceptions count now for each.
     *
     * @throws Refused {@code UnknownProject}
     */
    public Applying rulesFor(Work work) {
        Objects.requireNonNull(work, "work");
        var gets = store.ask(asker, view -> {
            var project = existing(view);
            var sight = new Sight(project, view.approved());
            return new Gets(project.kinds(), sight.given(), new Exceptions(sight, view.exceptions()).given());
        });
        return Applying.of(work, gets.kinds(), gets.rules()).with(gets.exceptions());
    }

    /**
     * Proposes a new rule for this project or for all projects. Its version 1 waits until the owner answers.
     *
     * <p>If the project gets a rule, or has proposed one, with the same text, reach, kinds and paths, that is the
     * answer and nothing is stored. White space around the text and the form of its line ends do not count. Of
     * several, the answer is one that the project gets, else one that waits, that was rejected, that has ended.
     *
     * <p>With what is stored come at most ten rules that may look alike: rules that the project gets, and those that it
     * proposed, in every state. They are found by the words of the text and by the search words sent with it. That is
     * advice: it changes nothing. It rests only on what the project may see. The search words of others find nothing.
     * A repeat starts no search and has an empty list. A search takes long in a large store, and no limit counts a
     * repeat; so each search counts in the {@link Limit}.
     *
     * @param searchWords words by which the rule is found, beside its text. They are no part of it: a repeat with
     *     others stores nothing, and they count for no size. White space around one is cut off, and one that is there
     *     twice counts once
     * @param limit asked just before storing, so never for a repeat or a refusal
     * @throws Refused text and limits; {@code UnknownProject}; {@code ReachNotAllowed} if it is for another
     *     project, whether that exists or not; then, if it is not a repeat, {@code UnknownRule} for the first
     *     {@code contradicts} link to a rule that the project may not name; {@code UnknownVersion} for the first
     *     {@code replaces} link to a version that it may not name; {@code UnknownKinds} if the rule is for this
     *     project and names a kind that the project does not have; for the first whole replacement that is not
     *     possible {@code NotInForce} or, if the old version applies where the new rule does not,
     *     {@code ReachNotCovered}; at last {@code TooMuchNotApproved} if this proposal and all those of this project
     *     that it sees as waiting have together more than 5,000,000 {@code char}s. A yes or a no makes room.
     *     <p>The project may name a rule that it gets, or that was first proposed for it and was never in force. It
     *     may name a version that it gets, that a link it gets names, or that was proposed for it; the last holds
     *     for a public project only while it may name the rule.
     */
    public Proposed proposeRule(Content content, List<String> searchWords, Limit limit) {
        return proposeRule(content, searchWords, limit, Optional.empty());
    }

    /**
     * {@link #proposeRule(Content, List, Limit)} from a record, which the owner then sees with the version. Agents
     * never get it. It is no part of the rule: a repeat is answered before the report is looked at, and its record is
     * not stored.
     *
     * @param report the last report of the record. Whether it was dealt with does not matter
     * @throws Refused as the other one, and after all of that {@code UnknownReport} if {@link #dealtWith} would refuse
     *     this report
     */
    public Proposed proposeRule(Content content, List<String> searchWords, Limit limit, Optional<EntryId> report) {
        Objects.requireNonNull(limit, "limit");
        Objects.requireNonNull(report, "report");
        var words = TextRules.check(content, searchWords);
        return propose((project, changes) -> {
            if (!content.reach().equals(new Reach.AllProjects()) && !isForAsker(content)) {
                throw new Refused(new Reason.ReachNotAllowed());
            }
            var visible = withLinked(changes, content, changes.closedLike(content.digest()));
            var sight = new Sight(project, visible);
            var own = sight.sameRule(content).orElseGet(() -> {
                sight.checkLinks(content);
                var rules = ProposalRules.ofProject(visible);
                ProposalRules.checkKinds(project, content);
                rules.replacedAsWhole(content, Set.of());
                sight.checkRoom(content);
                var madeFrom = records.madeFrom(project, changes, report);
                limit.count(by, Optional.empty());
                return add(changes, sight,
                        rules.next(new RuleId(ids.get()), new VersionId(ids.get()), content, words, madeFrom));
            });
            return withAlike(changes, project, visible, own, content, words);
        });
    }

    /**
     * {@link #proposeRule(Content, List, Limit)} without search words and without a limit of the caller. The reply to a
     * repeat has the identifiers of what was there.
     */
    public Proposal proposeRule(Content content) {
        return withoutState(proposeRule(content, List.of(), NO_LIMIT));
    }

    /**
     * Proposes a new version of a rule, for this project. A version of the rule that still waits becomes outdated;
     * the reply does not say so. The version in force stays in force until the owner says yes. A whole replacement
     * that an approved version of this rule already has may be kept: it is not checked further and has no new
     * effect. This holds only for a link that the project may see, as {@link #rules} says, and for a public project
     * only if that approved version has a public permission. Any other is checked like a new link, so that the reply
     * does not tell that it exists. The project must still be allowed to name the old version.
     *
     * <p>If the whole content is that of the rule as {@link #rules} gives it, or of any proposal of this project for
     * the rule, that is the answer and nothing is stored. Text and reason are compared as in {@link #proposeRule}.
     * What waits or was rejected and somebody else proposed is never confirmed.
     *
     * <p>What may look alike comes with what is stored as in {@link #proposeRule(Content, List, Limit)}.
     *
     * @param searchWords as in {@link #proposeRule(Content, List, Limit)}; those of older versions still find the rule
     * @param limit asked just before storing, so never for a repeat or a refusal
     * @throws Refused text and limits; {@code UnknownProject}; {@code ReachNotAllowed} if it is for anything but
     *     this project alone; then, if it is not a repeat, {@code UnknownRule} if the project may not name the rule;
     *     {@code NewVersionsFromOwner} if any version of the rule applies to another project or to all projects;
     *     {@code TooManyVersions} if the rule has 200 versions or more, whoever proposed them and whatever became of
     *     them; {@code UnknownRule} and {@code UnknownVersion} for links, as {@link #proposeRule}; {@code OwnRule} if a
     *     link names this rule or one of its versions; then {@code UnknownKinds}, {@code NotInForce} and
     *     {@code ReachNotCovered} and {@code TooMuchNotApproved}, as {@link #proposeRule}. For the last, a waiting
     *     version that this one would end still counts.
     */
    public Proposed proposeVersion(RuleId rule, Content content, List<String> searchWords, Limit limit) {
        return proposeVersion(rule, content, searchWords, limit, Optional.empty());
    }

    /**
     * {@link #proposeVersion(RuleId, Content, List, Limit)} from a record, as in
     * {@link #proposeRule(Content, List, Limit, Optional)}.
     *
     * @throws Refused as the other one, and after all of that {@code UnknownReport} as in
     *     {@link #proposeRule(Content, List, Limit, Optional)}
     */
    public Proposed proposeVersion(RuleId rule, Content content, List<String> searchWords, Limit limit,
            Optional<EntryId> report) {
        Objects.requireNonNull(limit, "limit");
        Objects.requireNonNull(report, "report");
        var words = TextRules.check(content, searchWords);
        return propose((project, changes) -> {
            if (!isForAsker(content)) {
                throw new Refused(new Reason.ReachNotAllowed());
            }
            var visible = withLinked(changes, content, changes.rule(rule));
            var sight = new Sight(project, visible);
            var own = sight.sameVersion(rule, content).orElseGet(() -> {
                var known = visible.stream().filter(other -> other.id().equals(rule)).filter(sight::mayName)
                        .findFirst().orElseThrow(() -> new Refused(new Reason.UnknownRule(rule)));
                if (!known.onlyForAsker()) {
                    throw new Refused(new Reason.NewVersionsFromOwner());
                }
                // Each is for this project alone, so the store gives all of them.
                if (known.versions().size() >= MOST_VERSIONS) {
                    throw new Refused(new Reason.TooManyVersions());
                }
                sight.checkLinks(content);
                var rules = ProposalRules.ofProject(visible);
                rules.checkNoLinkToOwnRule(rule, content);
                ProposalRules.checkKinds(project, content);
                rules.replacedAsWhole(content, sight.kept(known));
                sight.checkRoom(content);
                var madeFrom = records.madeFrom(project, changes, report);
                limit.count(by, Optional.of(rule));
                return add(changes, sight, rules.next(rule, new VersionId(ids.get()), content, words, madeFrom));
            });
            return withAlike(changes, project, visible, own, content, words);
        });
    }

    /**
     * {@link #proposeVersion(RuleId, Content, List, Limit)} without search words and without a limit of the caller. The
     * reply to a repeat has the identifiers of what was there.
     */
    public Proposal proposeVersion(RuleId rule, Content content) {
        return withoutState(proposeVersion(rule, content, List.of(), NO_LIMIT));
    }

    /**
     * The newest proposal of this project for each rule, as the project sees it, sorted by state, then priority, then
     * the text of the identifier of the rule. The state is that of section 2 of the contract
     * {@code kitty-specs/kiblet-agents-01MB0V5J/contracts/proposals.md}: a public project is not told of a yes without
     * a public permission. A link that the project may not see is left out as in {@link #rules}.
     *
     * <p>Every one that the project sees as waiting or approved is listed, and of the rejected and ended ones together
     * the 100 that were stored last. A rule whose newest proposal is left out is not listed.
     *
     * @throws Refused {@code UnknownProject}
     */
    public OwnProposals proposals() {
        return store.ask(asker, view -> {
            var project = existing(view);
            var approved = view.approved();
            // The settled ones that are not closed for the project are among these, so 101 closed ones are left.
            var ownApproved = approved.stream().flatMap(rule -> rule.versions().stream())
                    .filter(VisibleVersion::proposedByAsker).count();
            var waiting = view.waiting();
            var settled = view.settled(Math.toIntExact(Sight.MOST_CLOSED + 1 + ownApproved));
            var read = Stream.of(approved, waiting, settled).flatMap(List::stream).toList();
            return new Sight(project, joined(read)).proposals(settled);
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
        return store.ask(asker, view -> records.reports(existing(view), view.reports(), view.refusedRecords()));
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
            records.dealtWith(existing(changes), changes, now(), by, report);
            return null;
        });
    }

    /**
     * Tells of one break of a rule and gets what follows from it. The report is stored if the project gets this
     * version, and once: the same version, case and words again are a repeat, whoever of the project sends them. The
     * answer is the same whether it is stored or not. Nothing is added to the history.
     *
     * @param wrong the break; it is only stored, and never changes what the answer shows
     * @param mayStore asked just before storing, so never for a repeat or a version that the project does not get
     * @throws Refused text and limits, in the order of {@link Reason.Field}; {@code UnknownProject}
     */
    public DriftAnswer reportDrift(VersionId version, Case about, String wrong, Predicate<Identity> mayStore) {
        Objects.requireNonNull(mayStore, "mayStore");
        var report = new DriftReport(version, about, wrong);
        TextRules.check(report);
        return store.change(asker, changes -> {
            var exceptions = exceptions(changes, Optional.of(version));
            return exceptions.notGiven(version)
                    .orElseGet(() -> exceptions.inForce(report, stored(changes, report, mayStore)));
        });
    }

    private DriftAnswer.Stored stored(ProjectChanges changes, DriftReport report, Predicate<Identity> mayStore) {
        var digest = Exceptions.digest(report);
        if (changes.hasDrift(digest)) {
            return DriftAnswer.Stored.ALREADY;
        }
        if (!mayStore.test(by)) {
            return DriftAnswer.Stored.NOT_LIMIT;
        }
        changes.drift(now(), by, report, digest);
        return DriftAnswer.Stored.NEW;
    }

    /**
     * Asks the owner for an exception for one break of a version that the project gets, in one case. It is stored
     * unless the answer says something else. Nothing is added to the history.
     *
     * @param wrong the one break; a yes covers only that
     * @param limit asked just before storing, so never for anything else; what it throws reaches the caller as it is
     * @throws Refused text and limits, in the order of {@link Reason.Field}; {@code UnknownProject};
     *     {@code TooManyWaiting} if 20 requests of the project wait, and no other answer fits
     */
    public AskAnswer askException(VersionId version, Case about, String wrong, RequestTexts texts,
            Consumer<Identity> limit) {
        Objects.requireNonNull(limit, "limit");
        var asked = new DriftReport(version, about, wrong);
        TextRules.check(asked, texts);
        return store.change(asker, changes -> {
            var exceptions = exceptions(changes, Optional.of(version));
            var digest = Exceptions.digest(wrong, texts);
            return exceptions.notGiven(version).<AskAnswer>map(AskAnswer.NotGiven::new)
                    .or(() -> exceptions.notStored(asked, digest))
                    .orElseGet(() -> {
                        limit.accept(by);
                        var id = new ExceptionId(ids.get());
                        changes.ask(now(), by, id, asked, texts, digest);
                        return new AskAnswer.Waits(id);
                    });
        });
    }

    /**
     * The newest 100 requests of this project, the newest first.
     *
     * @throws Refused {@code UnknownProject}
     */
    public List<Asked> exceptions() {
        return store.ask(asker, view -> exceptions(view, Optional.empty()).newest());
    }

    /**
     * One request of this project, also an older one.
     *
     * @throws Refused {@code UnknownProject}; {@code UnknownExceptionRequest} for every other identifier, whatever the
     *     cause
     */
    public Asked.WithTexts exception(ExceptionId id) {
        return store.ask(asker, view -> exceptions(view, Optional.empty()).find(id)
                .flatMap(asked -> view.texts(id).map(texts -> new Asked.WithTexts(asked, texts)))
                .orElseThrow(() -> new Refused(new Reason.UnknownExceptionRequest(id))));
    }

    /**
     * The exceptions of this project that count now and fit all that is given, the newest first and however many. Work
     * and place are compared as a drift report compares them. A version that the project does not get has none, and
     * nothing says why nothing fits.
     *
     * @throws Refused {@code UnknownProject}, and nothing else
     */
    public List<Asked> exceptionsThatCount(Optional<VersionId> version, Optional<String> work, Optional<String> place) {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(work, "work");
        Objects.requireNonNull(place, "place");
        return store.ask(asker, view -> exceptions(view, Optional.empty()).thatCount(version, work, place));
    }

    /** @param named the version that the call is about, if any. It can be an own proposal without a yes. */
    private Exceptions exceptions(ProjectView view, Optional<VersionId> named) {
        var project = existing(view);
        var read = Stream.concat(view.approved().stream(), named.flatMap(view::version).stream()).toList();
        return new Exceptions(new Sight(project, joined(read)), view.exceptions());
    }

    /** What every proposal needs, what this one needs besides, and what its links name. */
    private static List<VisibleRule> withLinked(ProjectView view, Content content, Optional<VisibleRule> besides) {
        var read = new ArrayList<>(view.approved());
        read.addAll(view.waiting());
        besides.ifPresent(read::add);
        // Of a rule that a link names, only the facts count.
        var known = read.stream().map(VisibleRule::id).collect(Collectors.toSet());
        content.links().stream().distinct().flatMap(link -> switch (link) {
            case Link.ComesFrom _ -> Stream.<VisibleRule>empty();
            case Link.Contradicts(var rule) -> known.contains(rule) ? Stream.empty() : view.rule(rule).stream();
            case Link.Replaces replaces -> view.version(replaces.version()).stream();
        }).forEach(read::add);
        return joined(read);
    }

    /** Each rule once, and in it each version once. */
    private static List<VisibleRule> joined(List<VisibleRule> parts) {
        var rules = new LinkedHashMap<RuleId, VisibleRule>();
        var versions = new HashMap<RuleId, Map<VersionId, VisibleVersion>>();
        for (var part : parts) {
            rules.putIfAbsent(part.id(), part);
            var ofRule = versions.computeIfAbsent(part.id(), _ -> new LinkedHashMap<>());
            part.versions().forEach(version -> ofRule.putIfAbsent(version.id(), version));
        }
        return rules.values().stream().map(rule -> new VisibleRule(rule.id(),
                List.copyOf(versions.get(rule.id()).values()), rule.onlyForAsker(), rule.firstProposedByAsker(),
                rule.everInForce(), rule.newestOfAsker())).toList();
    }

    /** What one question to the store gives {@link #rulesFor}. */
    private record Gets(Set<WorkKind> kinds, List<GivenRule> rules, Map<VersionId, Integer> exceptions) {}

    private Proposed propose(BiFunction<Project, ProjectChanges, Proposed> decide) {
        return store.change(asker, changes -> decide.apply(existing(changes), changes));
    }

    /** @param read all that had a yes, and more */
    private static Proposed withAlike(ProjectView view, Project project, List<VisibleRule> read, OwnProposal own,
            Content content, List<String> searchWords) {
        if (!own.stored()) {
            return new Proposed(own, List.of());
        }
        var question = Stream.concat(searchWords.stream(), Stream.of(content.text())).collect(Collectors.joining("\n"));
        var alike = view.alike(question, own.rule(), MOST_ALIKE);
        // The state of a proposal depends on all versions of its rule that had a yes, and those were read before.
        var sight = new Sight(project, joined(Stream.concat(read.stream(), alike.stream()).toList()));
        return new Proposed(own, sight.alike(alike));
    }

    private OwnProposal add(ProjectChanges changes, Sight sight, Act.Proposed act) {
        changes.propose(now(), by, act);
        return new OwnProposal(act.rule(), act.version(), act.number(), sight.withoutHiddenLinks(act.content()),
                ProposalState.WAITING, true);
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private static Proposal withoutState(Proposed proposed) {
        var own = proposed.own();
        return new Proposal(own.rule(), own.version(), own.number());
    }

    private Project existing(ProjectView view) {
        return view.project().orElseThrow(() -> new Refused(new Reason.UnknownProject(asker)));
    }

    private boolean isForAsker(Content content) {
        return content.reach().equals(new Reach.OneProject(asker));
    }
}
