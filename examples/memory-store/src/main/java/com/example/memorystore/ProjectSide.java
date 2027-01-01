// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.search.Question;
import dev.ocelle.kiblet.core.search.Ranking;
import dev.ocelle.kiblet.core.search.Standing;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.VisibleReport;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What one project reads, proposes and marks, during one call. */
record ProjectSide(Memory.Data data, ProjectId asker) implements ProjectChanges {

    @Override
    public Optional<Project> project() {
        return Projects.in(data.entries()).stream().filter(project -> project.id().equals(asker)).findFirst();
    }

    @Override
    public List<VisibleRule> approved() {
        return rules((version, isOwn) -> hadAYes(version));
    }

    @Override
    public List<VisibleRule> waiting() {
        return rules((version, isOwn) -> isOwn && version.state() == State.WAITING);
    }

    /** From the last entry to the first: what is stored last comes first. */
    @Override
    public List<VisibleRule> settled(int most) {
        var own = Projects.proposalsOf(asker, data.entries());
        var rules = new HashSet<RuleId>();
        var newest = data.entries().reversed().stream().map(Entry::act).filter(Act.Proposed.class::isInstance)
                .map(Act.Proposed.class::cast)
                .filter(proposed -> own.contains(proposed.version()) && rules.add(proposed.rule())).toList();
        return newest.stream().flatMap(proposed -> rules((version, isOwn) -> version.id().equals(proposed.version())
                && version.state() != State.WAITING).stream()).limit(most).toList();
    }

    @Override
    public Optional<VisibleRule> closedLike(String digest) {
        return closedLike(digest, State.REJECTED).or(() -> closedLike(digest, State.OUTDATED));
    }

    private Optional<VisibleRule> closedLike(String digest, State state) {
        return rules((version, isOwn) -> isOwn && version.state() == state
                && version.content().digest().equals(digest)).stream()
                .min(Comparator.comparing(rule -> rule.id().value().toString()))
                .flatMap(rule -> version(rule.versions().getLast().id()));
    }

    @Override
    public Optional<VisibleRule> rule(RuleId id) {
        return rules(this::mayRead).stream().filter(rule -> rule.id().equals(id)).findFirst();
    }

    @Override
    public Optional<VisibleRule> version(VersionId id) {
        return rules((version, isOwn) -> version.id().equals(id) && mayRead(version, isOwn)).stream().findFirst();
    }

    /**
     * What the asker may not find is left out before anything is counted, so that the order does not show it. Search
     * words count only for the one who sent them.
     */
    @Override
    public List<VisibleRule> alike(String question, RuleId without, int most) {
        var book = new RuleBook(data.entries());
        var own = Projects.proposalsOf(asker, data.entries());
        var isPublic = project().filter(Project::isPublic).isPresent();
        var versions = book.findable(
                version -> isForAsker(version) && (own.contains(version.id()) || isGiven(version, isPublic)),
                version -> own.contains(version.id()));
        var others = versions.stream().filter(version -> !version.rule().equals(without)).toList();
        var given = byId(rules(book, own, (version, isOwn) -> isGiven(version, isPublic)));
        var proposed = byId(rules(book, own, (version, isOwn) -> isOwn));
        return Ranking.alike(Question.of(question), word -> RuleBook.having(word, others),
                        equal -> standings(equal, book, given, proposed, isPublic), most).stream()
                .map(id -> onlyNewest(given.getOrDefault(id, proposed.get(id)))).toList();
    }

    /** As the asker sees them: a yes that is hidden from it must not move a rule. */
    private Map<RuleId, Standing> standings(Set<RuleId> equal, RuleBook book, Map<RuleId, VisibleRule> given,
            Map<RuleId, VisibleRule> proposed, boolean isPublic) {
        var known = byId(rules(book, Set.of(), (version, isOwn) -> isForAsker(version) && hadAYes(version)
                && (!isPublic || version.publicPermission().isPresent())));
        return equal.stream().collect(Collectors.toMap(Function.identity(), rule -> given.containsKey(rule)
                ? Standing.IN_FORCE
                : Standing.ofProposal(proposed.get(rule).versions().getLast().state(), known.containsKey(rule))));
    }

    private static boolean isGiven(Version version, boolean isPublic) {
        return version.state() == State.IN_FORCE && (!isPublic || version.publicPermission().isPresent());
    }

    private static Map<RuleId, VisibleRule> byId(List<VisibleRule> rules) {
        return rules.stream().collect(Collectors.toMap(VisibleRule::id, Function.identity()));
    }

    private static VisibleRule onlyNewest(VisibleRule rule) {
        return new VisibleRule(rule.id(), List.of(rule.versions().getLast()), rule.onlyForAsker(),
                rule.firstProposedByAsker(), rule.everInForce(), rule.newestOfAsker());
    }

    private boolean mayRead(Version version, boolean isOwn) {
        return isOwn || hadAYes(version) || version.content().reach().equals(new Reach.OneProject(asker));
    }

    private static boolean hadAYes(Version version) {
        return version.answer().filter(Answer::yes).isPresent();
    }

    /**
     * Each rule with those versions for the asker that are wanted. {@code wanted} is also told whether the asker
     * proposed the version. This looks at every rule, which memory allows. A database looks only at what may be given,
     * so that the time of a reply does not show how much others have.
     */
    private List<VisibleRule> rules(BiPredicate<Version, Boolean> wanted) {
        return rules(new RuleBook(data.entries()), Projects.proposalsOf(asker, data.entries()), wanted);
    }

    private List<VisibleRule> rules(RuleBook book, Set<VersionId> own, BiPredicate<Version, Boolean> wanted) {
        return book.rules().stream()
                .map(rule -> visible(rule, wanted, own, book.wasEverInForce(rule)))
                .filter(rule -> !rule.versions().isEmpty())
                .toList();
    }

    /** The entry names the project that called. */
    @Override
    public void propose(Instant at, Identity by, Act.Proposed proposed) {
        data.entries().add(new Entry(at, by, Optional.of(asker), proposed));
    }

    /**
     * The sources of other projects are left out before their records are read, so that the time of a reply does not
     * show how much others have. A database asks only for the rows of the asker. Nor does it read the text or the
     * standings of a report that may not be named: it looks first at the answer that it keeps with the last entry.
     */
    @Override
    public List<VisibleReport> reports() {
        return data.sources().entrySet().stream()
                .filter(source -> source.getKey().project().map(asker::equals).orElse(true))
                .flatMap(source -> reports(source.getKey(), source.getValue()))
                .toList();
    }

    /**
     * It looks only in the sources that are named, and gives the first last report of them if it does not find this
     * one. A database looks for both each time, with an index that has the source first, then the report. And it asks
     * the rule when it stores an entry and keeps the answer: here the standings are at hand, there reading them would
     * show in the time.
     */
    @Override
    public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
        var reports = data.sources().entrySet().stream().filter(source -> among.contains(source.getKey()))
                .flatMap(source -> lastReports(source.getKey(), source.getValue())).toList();
        return reports.stream().filter(last -> last.id().equals(report)).findFirst()
                .or(() -> reports.stream().findFirst());
    }

    private static Stream<LastReport> lastReports(SourceKey source, Records records) {
        var newest = records.newest();
        return records.reported().entrySet().stream().map(reported -> new LastReport(source, reported.getKey(),
                reported.getValue().id(), mayBeNamed(reported.getValue(), newest.get(reported.getKey()))));
    }

    private static boolean mayBeNamed(Noticed reported, Noticed newest) {
        return Offer.holds(reported.standings(), newest.standings());
    }

    @Override
    public Map<SourceKey, Set<Integer>> refusedRecords() {
        var refused = new HashMap<SourceKey, Set<Integer>>();
        data.sources().forEach((source, records) -> {
            if (source.project().map(asker::equals).orElse(true) && !records.refused().isEmpty()) {
                refused.put(source, records.refused());
            }
        });
        return refused;
    }

    @Override
    public void dealtWith(Instant at, Identity by, EntryId report) {
        data.mark(report, new Mark(Optional.of(asker), by, at));
    }

    private Stream<VisibleReport> reports(SourceKey source, Records records) {
        var newest = records.newest();
        return records.reported().entrySet().stream()
                .filter(reported -> mayBeNamed(reported.getValue(), newest.get(reported.getKey())))
                .map(reported -> new VisibleReport(source, reported.getValue(), newest.get(reported.getKey()),
                        isDealtWith(reported.getValue().id())));
    }

    /** A mark of the asker or of the owner. No other project's mark is looked at. */
    private boolean isDealtWith(EntryId report) {
        var marks = data.marks().getOrDefault(report, Map.of());
        return marks.containsKey(Optional.of(asker)) || marks.containsKey(Optional.empty());
    }

    /** Only versions for the asker are shown. The facts are about the whole rule. */
    private VisibleRule visible(Rule rule, BiPredicate<Version, Boolean> wanted, Set<VersionId> own,
            boolean everInForce) {
        var shown = rule.versions().stream().filter(this::isForAsker)
                .filter(version -> wanted.test(version, own.contains(version.id())))
                .map(version -> visible(version, own.contains(version.id()))).toList();
        var onlyForAsker = rule.versions().stream()
                .allMatch(version -> version.content().reach().equals(new Reach.OneProject(asker)));
        var numbersOfAsker = rule.versions().stream().filter(version -> own.contains(version.id()))
                .map(Version::number).toList();
        return new VisibleRule(rule.id(), shown, onlyForAsker, numbersOfAsker.contains(1), everInForce,
                numbersOfAsker.stream().max(Integer::compare));
    }

    private VisibleVersion visible(Version version, boolean isByAsker) {
        return new VisibleVersion(version.id(), version.number(), version.content(), version.state(),
                isByAsker, version.publicPermission().isPresent());
    }

    private boolean isForAsker(Version version) {
        return switch (version.content().reach()) {
            case Reach.AllProjects all -> true;
            case Reach.OneProject one -> one.project().equals(asker);
        };
    }

    @Override
    public List<ExceptionRequest> exceptions() {
        return data.exceptions().of(asker, data.entries()).map(Exceptions.KeptRequest::request).toList().reversed();
    }

    /** Only of a request that {@link #exceptions} gives. */
    @Override
    public Optional<RequestTexts> texts(ExceptionId request) {
        return data.exceptions().of(asker, data.entries()).filter(asked -> asked.request().id().equals(request))
                .map(Exceptions.KeptRequest::texts).findFirst();
    }

    @Override
    public boolean hasDrift(String digest) {
        return data.exceptions().hasDrift(asker, data.entries(), digest);
    }

    @Override
    public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
            String digest) {
        data.exceptions().ask(data.entries().size(), asker, at, by, request, about, texts, digest);
    }

    @Override
    public void drift(Instant at, Identity by, DriftReport report, String digest) {
        data.exceptions().drift(data.entries().size(), asker, at, by, report, digest);
    }
}
