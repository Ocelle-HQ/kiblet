// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.PublicPermission;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.Signed;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.search.Question;
import dev.ocelle.kiblet.core.search.Ranking;
import dev.ocelle.kiblet.core.search.Standing;
import dev.ocelle.kiblet.core.search.Words;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Effect;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleReport;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A store that keeps the history and the records in memory and builds every view from them, for tests.
 *
 * <p>It keeps nothing after the process ends, so it does not promise that a change survives a killed process or
 * a power cut.
 *
 * <p>The port promises no order for projects, rules, versions, sources, records, marks and reports. This store
 * returns them in reverse, so that a caller that forgets to sort fails.
 */
public final class MemoryStore implements Store {

    /** Holds the history and the records. Stores of one place see the same data. */
    public static final class Place {

        private final ReentrantLock lock;
        private volatile Data data = new Data(List.of(), List.of(), List.of(), List.of());

        public Place() {
            this(new ReentrantLock());
        }

        /** For a test that needs a store which does not keep changes apart. */
        Place(ReentrantLock lock) {
            this.lock = lock;
        }
    }

    /** All kinds together, so that a change stores all or nothing. Requests and drift reports are in the order stored. */
    private record Data(List<Entry> entries, List<MemoryRecords.Kept> records, List<KeptRequest> asked,
            List<Drifted> drifted) {

        Data copy() {
            return new Data(new ArrayList<>(entries), new ArrayList<>(records), new ArrayList<>(asked),
                    new ArrayList<>(drifted));
        }

        Data fixed() {
            return new Data(List.copyOf(entries), List.copyOf(records), List.copyOf(asked), List.copyOf(drifted));
        }
    }

    /** {@code after}: how many entries the history had when the request was stored. */
    private record KeptRequest(int after, ExceptionRequest request, RequestTexts texts) {}

    private record Drifted(int after, StoredDrift report, String digest) {}

    private final Place place;
    private volatile boolean closed;

    /** A store at a new, empty place. */
    public MemoryStore() {
        this(new Place());
    }

    public MemoryStore(Place place) {
        this.place = place;
    }

    @Override
    public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
        return locked(() -> question.apply(new ForProject(place.data, asker)));
    }

    @Override
    public <T> T ask(Owner asker, Function<OwnerView, T> question) {
        return locked(() -> question.apply(new ForOwner(place.data, asker.person())));
    }

    @Override
    public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
        return changed(data -> change.apply(new ForProject(data, asker)));
    }

    @Override
    public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
        return changed(data -> change.apply(new ForOwner(data, asker.person())));
    }

    @Override
    public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
        return changed(data -> change.apply(new ForSource(data.records(), reader)));
    }

    /** Runs the function on copies and keeps them only if it returned. */
    private <T> T changed(Function<Data, T> change) {
        return locked(() -> {
            var data = place.data.copy();
            var result = change.apply(data);
            place.data = data.fixed();
            return result;
        });
    }

    @Override
    public void close() {
        closed = true;
    }

    private <T> T locked(Supplier<T> call) {
        if (closed) {
            throw new IllegalStateException("the store is closed");
        }
        if (place.lock.isHeldByCurrentThread()) {
            throw new IllegalStateException("a call to the store from inside a call to the store");
        }
        place.lock.lock();
        try {
            return call.get();
        } finally {
            place.lock.unlock();
        }
    }

    private record ForProject(Data data, ProjectId asker) implements ProjectChanges {

        @Override
        public Optional<Project> project() {
            return projects(data.entries()).stream().filter(project -> project.id().equals(asker)).findFirst();
        }

        @Override
        public List<VisibleRule> approved() {
            return rules(ForProject::hadAYes);
        }

        @Override
        public List<VisibleRule> waiting() {
            var own = ownVersions();
            return rules(version -> version.state() == State.WAITING && own.contains(version.id()));
        }

        @Override
        public List<VisibleRule> settled(int most) {
            var own = ownVersions();
            var rules = new HashSet<RuleId>();
            return data.entries().reversed().stream().map(Entry::act).filter(Act.Proposed.class::isInstance)
                    .map(Act.Proposed.class::cast)
                    .filter(proposed -> own.contains(proposed.version()) && rules.add(proposed.rule()))
                    .flatMap(proposed -> rules(version -> version.id().equals(proposed.version())
                            && version.state() != State.WAITING).stream())
                    .limit(most).toList();
        }

        @Override
        public Optional<VisibleRule> closedLike(String digest) {
            var own = ownVersions();
            return Stream.of(State.REJECTED, State.OUTDATED)
                    .flatMap(state -> rules(version -> version.state() == state && own.contains(version.id())
                            && version.content().digest().equals(digest)).stream()
                            .sorted(Comparator.comparing(rule -> rule.id().value().toString())))
                    .findFirst()
                    // The versions of a rule come in reverse, so the first one has the highest number.
                    .map(ForProject::onlyFirst);
        }

        @Override
        public Optional<VisibleRule> rule(RuleId id) {
            var own = ownVersions();
            return rules(version -> mayRead(version, own)).stream().filter(rule -> rule.id().equals(id)).findFirst();
        }

        @Override
        public Optional<VisibleRule> version(VersionId id) {
            var own = ownVersions();
            return rules(version -> version.id().equals(id) && mayRead(version, own)).stream().findFirst();
        }

        @Override
        public List<VisibleRule> alike(String question, RuleId without, int most) {
            var own = ownVersions();
            var isPublic = project().filter(Project::isPublic).isPresent();
            Predicate<Version> isGiven = version -> version.state() == State.IN_FORCE
                    && (!isPublic || version.publicPermission().isPresent());
            var given = rules(isGiven).stream().collect(Collectors.toMap(VisibleRule::id, Function.identity()));
            var found = new HashMap<RuleId, VisibleRule>();
            for (var rule : rules(version -> own.contains(version.id()) || isGiven.test(version))) {
                if (!rule.id().equals(without)) {
                    found.put(rule.id(), rule);
                }
            }
            var entries = findable(data.entries(), proposed -> found.containsKey(proposed.rule())
                    && found.get(proposed.rule()).versions().stream()
                            .anyMatch(version -> version.id().equals(proposed.version())),
                    proposed -> own.contains(proposed.version()));
            return Ranking.alike(Question.of(question), word -> having(word, entries),
                            equal -> standings(equal, given.keySet(), isPublic), most).stream()
                    // The versions of a rule come in reverse, so the first one is the newest.
                    .map(id -> onlyFirst(given.getOrDefault(id, found.get(id)))).toList();
        }

        /** As this project sees them. */
        private Map<RuleId, Standing> standings(Set<RuleId> equal, Set<RuleId> given, boolean isPublic) {
            var known = rules(version -> hadAYes(version) && (!isPublic || version.publicPermission().isPresent()))
                    .stream().map(VisibleRule::id).collect(Collectors.toSet());
            var own = ownVersions();
            var newestOwn = rules(version -> own.contains(version.id())).stream()
                    .collect(Collectors.toMap(VisibleRule::id, rule -> rule.versions().getFirst().state()));
            return equal.stream().collect(Collectors.toMap(Function.identity(), rule -> given.contains(rule)
                    ? Standing.IN_FORCE : Standing.ofProposal(newestOwn.get(rule), known.contains(rule))));
        }

        private static VisibleRule onlyFirst(VisibleRule rule) {
            return new VisibleRule(rule.id(), rule.versions().subList(0, 1), rule.onlyForAsker(),
                    rule.firstProposedByAsker(), rule.everInForce(), rule.newestOfAsker());
        }

        private boolean mayRead(Version version, Set<VersionId> own) {
            return hadAYes(version) || own.contains(version.id())
                    || version.content().reach().equals(new Reach.OneProject(asker));
        }

        private static boolean hadAYes(Version version) {
            return version.answer().filter(Answer::yes).isPresent();
        }

        /** Of the versions that apply to the asker those that are wanted, with the facts about the whole rule. */
        private List<VisibleRule> rules(Predicate<Version> wanted) {
            var own = ownVersions();
            var visible = new ArrayList<VisibleRule>();
            for (var rule : MemoryStore.rules(data.entries())) {
                var versions = rule.versions().stream()
                        .filter(version -> appliesToAsker(version.content().reach()) && wanted.test(version))
                        .map(version -> visible(version, own))
                        .toList();
                if (!versions.isEmpty()) {
                    visible.add(new VisibleRule(rule.id(), versions,
                            rule.versions().stream().allMatch(
                                    version -> version.content().reach().equals(new Reach.OneProject(asker))),
                            rule.versions().stream()
                                    .anyMatch(version -> version.number() == 1 && own.contains(version.id())),
                            rule.versions().stream().anyMatch(ForProject::hadAYes),
                            rule.versions().stream().filter(version -> own.contains(version.id()))
                                    .map(Version::number).max(Integer::compare)));
                }
            }
            return visible;
        }

        @Override
        public void propose(Instant at, Identity by, Act.Proposed proposed) {
            MemoryRecords.checkItems(data.records(), proposed);
            data.entries().add(new Entry(at, by, Optional.of(asker), proposed));
        }

        @Override
        public List<VisibleReport> reports() {
            return MemoryRecords.reports(data.records(), asker);
        }

        @Override
        public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
            return MemoryRecords.report(data.records(), among, report);
        }

        @Override
        public Map<SourceKey, Set<Integer>> refusedRecords() {
            return MemoryRecords.refused(data.records(), asker);
        }

        @Override
        public void dealtWith(Instant at, Identity by, EntryId report) {
            MemoryRecords.mark(data.records(), report, new Mark(Optional.of(asker), by, at));
        }

        @Override
        public List<ExceptionRequest> exceptions() {
            return own().map(KeptRequest::request).toList().reversed();
        }

        @Override
        public Optional<RequestTexts> texts(ExceptionId request) {
            return own().filter(asked -> asked.request().id().equals(request)).map(KeptRequest::texts).findFirst();
        }

        private Stream<KeptRequest> own() {
            var since = becamePublic(data.entries(), asker);
            return data.asked().stream()
                    .filter(asked -> asked.request().project().equals(asker) && asked.after() >= since);
        }

        @Override
        public boolean hasDrift(String digest) {
            var since = becamePublic(data.entries(), asker);
            return data.drifted().stream().anyMatch(drifted -> drifted.report().project().equals(asker)
                    && drifted.after() >= since && drifted.digest().equals(digest));
        }

        @Override
        public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
                String digest) {
            data.asked().add(new KeptRequest(data.entries().size(), new ExceptionRequest(request, asker, about.version(),
                    about.about(), about.wrong(), by, at, digest, Optional.empty(), Optional.empty(), false), texts));
        }

        @Override
        public void drift(Instant at, Identity by, DriftReport report, String digest) {
            var number = data.drifted().size() + 1L;
            data.drifted().add(new Drifted(data.entries().size(), new StoredDrift(number, asker, report, by, at),
                    digest));
        }

        private boolean appliesToAsker(Reach reach) {
            return reach.equals(new Reach.AllProjects()) || reach.equals(new Reach.OneProject(asker));
        }

        /** What the asker proposed; if it is public now, only since it became public. */
        private Set<VersionId> ownVersions() {
            var all = new HashSet<VersionId>();
            var sincePublic = new HashSet<VersionId>();
            var isPublic = false;
            for (var entry : data.entries()) {
                if (entry.act() instanceof Act.Proposed proposed && entry.project().equals(Optional.of(asker))) {
                    all.add(proposed.version());
                    sincePublic.add(proposed.version());
                }
                var asItIsNow = projectOf(entry.act()).filter(project -> project.id().equals(asker));
                if (asItIsNow.isPresent()) {
                    if (asItIsNow.get().isPublic() && !isPublic) {
                        sincePublic.clear();
                    }
                    isPublic = asItIsNow.get().isPublic();
                }
            }
            return isPublic ? sincePublic : all;
        }

        private VisibleVersion visible(Version version, Set<VersionId> own) {
            return new VisibleVersion(version.id(), version.number(), version.content(), version.state(),
                    own.contains(version.id()), version.publicPermission().isPresent());
        }
    }

    private record ForOwner(Data data, Identity owner) implements OwnerChanges {

        @Override
        public List<Project> projects() {
            return MemoryStore.projects(data.entries());
        }

        @Override
        public List<Rule> rules() {
            return MemoryStore.rules(data.entries());
        }

        @Override
        public List<Rule> approved() {
            return rules(version -> version.answer().filter(Answer::yes).isPresent());
        }

        @Override
        public Optional<Rule> rule(RuleId id) {
            return rules().stream().filter(rule -> rule.id().equals(id)).findFirst();
        }

        @Override
        public Optional<Rule> now(RuleId id) {
            return rule(id).map(rule -> {
                var now = rule.versions().stream().filter(version -> version.state() == State.WAITING
                        || version.state() == State.IN_FORCE).toList();
                // The versions of a rule come in reverse, so the first one is the newest.
                return new Rule(id, now.isEmpty() ? rule.versions().subList(0, 1) : now);
            });
        }

        @Override
        public Optional<Rule> version(VersionId id) {
            return rules(version -> version.id().equals(id)).stream().findFirst();
        }

        @Override
        public void waiting(Consumer<Rule> each) {
            rules(version -> version.state() == State.WAITING).forEach(each);
        }

        @Override
        public List<RuleId> find(String question) {
            var entries = findable(data.entries(), _ -> true, _ -> true);
            return Ranking.all(Question.of(question), word -> having(word, entries), _ -> rules().stream()
                    .collect(Collectors.toMap(Rule::id, rule -> Standing.forOwner(
                            rule.versions().stream().map(Version::state).toList()))));
        }

        @Override
        public Optional<Noticed> newest(SourceKey source, int number) {
            return MemoryRecords.entered(data.records()).toList().reversed().stream()
                    .filter(entered -> entered.source().equals(source) && entered.entry().number() == number)
                    .map(MemoryRecords.Entered::entry).findFirst();
        }

        @Override
        public MapView map(List<SourceKey> configured) {
            return new MemoryMap(projects(), rules(), data.entries().size(), past(), configured);
        }

        @Override
        public Part since(List<SourceKey> configured, FeedPosition after, int most) {
            return MemoryFeed.since(projects(), rules(), data.entries(), past(), configured, after, most);
        }

        private List<Past> past() {
            return MemoryRecords.entered(data.records()).map(MemoryRecords.Entered::past).toList();
        }

        /** Each rule with the versions that are wanted; none without one. */
        private List<Rule> rules(Predicate<Version> wanted) {
            return rules().stream()
                    .map(rule -> new Rule(rule.id(), rule.versions().stream().filter(wanted).toList()))
                    .filter(rule -> !rule.versions().isEmpty()).toList();
        }

        @Override
        public List<Entry> history() {
            return List.copyOf(data.entries());
        }

        @Override
        public void add(Instant at, Act act) {
            MemoryRecords.checkItems(data.records(), act);
            data.entries().add(new Entry(at, owner, Optional.empty(), act));
        }

        @Override
        public List<KnownSource> sources() {
            return MemoryRecords.sources(data.records());
        }

        @Override
        public void dealtWith(Instant at, EntryId report) {
            MemoryRecords.mark(data.records(), report, new Mark(Optional.empty(), owner, at));
        }

        @Override
        public void answer(Instant at, SourceKey source, Noticed now, boolean yes) {
            if (now.question().isEmpty()) {
                throw new IllegalArgumentException("an answer needs an entry with a question");
            }
            data.records().add(new MemoryRecords.Entered(source, at, now, Optional.of(new Answer(yes, owner, at))));
        }

        @Override
        public List<ExceptionRequest> exceptions() {
            return data.asked().stream()
                    .map(asked -> with(asked.request(), asked.request().answer(), asked.request().withdrawn(),
                            asked.after() < becamePublic(data.entries(), asked.request().project())))
                    .toList().reversed();
        }

        @Override
        public Optional<RequestTexts> texts(ExceptionId request) {
            return data.asked().stream().filter(asked -> asked.request().id().equals(request)).map(KeptRequest::texts)
                    .findFirst();
        }

        @Override
        public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
            return data.drifted().reversed().stream().map(Drifted::report)
                    .filter(report -> project.map(report.project()::equals).orElse(true))
                    .filter(report -> before.map(number -> report.number() < number).orElse(true))
                    .limit(most).toList();
        }

        @Override
        public void answer(Instant at, ExceptionId request, boolean yes) {
            replace(request, asked -> asked.answer().isEmpty(), asked -> with(asked,
                    Optional.of(new Answer(yes, owner, at)), asked.withdrawn(), false));
        }

        @Override
        public void withdraw(Instant at, ExceptionId request) {
            replace(request, asked -> asked.withdrawn().isEmpty(),
                    asked -> with(asked, asked.answer(), Optional.of(new Signed(owner, at)), false));
        }

        /** Strict, so that a test of the core finds a second answer. */
        private void replace(ExceptionId request, Predicate<ExceptionRequest> isOpen,
                UnaryOperator<ExceptionRequest> change) {
            if (data.asked().stream().noneMatch(asked -> asked.request().id().equals(request)
                    && isOpen.test(asked.request()))) {
                throw new IllegalArgumentException("there is no such request, or it has this already");
            }
            data.asked().replaceAll(asked -> asked.request().id().equals(request)
                    ? new KeptRequest(asked.after(), change.apply(asked.request()), asked.texts()) : asked);
        }

        private static ExceptionRequest with(ExceptionRequest request, Optional<Answer> answer,
                Optional<Signed> withdrawn, boolean fromBefore) {
            return new ExceptionRequest(request.id(), request.project(), request.version(), request.about(),
                    request.wrong(), request.by(), request.at(), request.digest(), answer, withdrawn, fromBefore);
        }
    }

    private record ForSource(List<MemoryRecords.Kept> records, SourceKey reader) implements SourceChanges {

        @Override
        public KnownSource known() {
            return MemoryRecords.known(records, reader);
        }

        @Override
        public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
            return MemoryRecords.leftOut(records, reader, which);
        }

        @Override
        public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
            MemoryRecords.past(records, reader, number, which).forEach(each);
        }

        @Override
        public void noticed(Instant at, Noticed entry) {
            records.add(new MemoryRecords.Entered(reader, at, entry, Optional.empty()));
        }

        @Override
        public void state(Instant at, SourceState state) {
            records.add(new MemoryRecords.Stated(reader, state));
        }
    }

    /** The words by which a version is found. {@code stored}: the place of its entry in the history. */
    private record Findable(RuleId rule, long stored, Set<String> words) {}

    /** Kept while the text is in use: otherwise each proposal splits all texts again, which takes most of a test. */
    private static final Map<String, Set<String>> WORDS_OF = Collections.synchronizedMap(new WeakHashMap<>());

    private static Set<String> wordsIn(String text) {
        return WORDS_OF.computeIfAbsent(text, Words::in);
    }

    private static List<Findable> findable(List<Entry> entries, Predicate<Act.Proposed> wanted,
            Predicate<Act.Proposed> withSearchWords) {
        var found = new ArrayList<Findable>();
        for (var index = 0; index < entries.size(); index++) {
            if (entries.get(index).act() instanceof Act.Proposed proposed && wanted.test(proposed)) {
                var words = new HashSet<>(wordsIn(proposed.content().text()));
                words.addAll(wordsIn(proposed.content().reason()));
                if (withSearchWords.test(proposed)) {
                    proposed.searchWords().forEach(word -> words.addAll(wordsIn(word)));
                }
                found.add(new Findable(proposed.rule(), index, words));
            }
        }
        return found;
    }

    /** Each rule that has the word, with the place of its last version that has it. */
    private static Map<RuleId, Long> having(Question.Word word, List<Findable> versions) {
        return versions.stream().filter(version -> version.words().stream().anyMatch(word::matches))
                .collect(Collectors.toMap(Findable::rule, Findable::stored, Math::max));
    }

    private static List<Project> projects(List<Entry> entries) {
        var newest = new LinkedHashMap<ProjectId, Project>();
        for (var entry : entries) {
            projectOf(entry.act()).ifPresent(project -> newest.put(project.id(), project));
        }
        return List.copyOf(newest.values()).reversed();
    }

    /** How many entries there were when the project last became public from private, that entry included. */
    private static int becamePublic(List<Entry> entries, ProjectId id) {
        var became = 0;
        var isPrivate = false;
        for (var index = 0; index < entries.size(); index++) {
            var project = projectOf(entries.get(index).act()).filter(found -> found.id().equals(id));
            if (project.isPresent()) {
                if (isPrivate && project.get().isPublic()) {
                    became = index + 1;
                }
                isPrivate = !project.get().isPublic();
            }
        }
        return became;
    }

    /** What an act makes or changes a project to. */
    private static Optional<Project> projectOf(Act act) {
        return switch (act) {
            case Act.ProjectMade(var project) -> Optional.of(project);
            case Act.ProjectChanged(var project) -> Optional.of(project);
            default -> Optional.empty();
        };
    }

    private static List<Rule> rules(List<Entry> entries) {
        var states = new HashMap<VersionId, State>();
        var answers = new HashMap<VersionId, Answer>();
        var permissions = new HashMap<VersionId, PublicPermission>();
        for (var entry : entries) {
            for (Effect effect : entry.act().effects()) {
                states.put(effect.version(), effect.state());
            }
            if (entry.act() instanceof Act.Approved approved) {
                answers.put(approved.version(), new Answer(true, entry.by(), entry.at()));
            } else if (entry.act() instanceof Act.Rejected rejected) {
                answers.put(rejected.version(), new Answer(false, entry.by(), entry.at()));
            } else if (entry.act() instanceof Act.AllowedInPublic allowed) {
                permissions.put(allowed.version(), new PublicPermission(entry.by(), entry.at()));
            }
        }
        var versions = new LinkedHashMap<RuleId, List<Version>>();
        for (var entry : entries) {
            if (entry.act() instanceof Act.Proposed proposed) {
                var id = proposed.version();
                var version = new Version(id, proposed.number(), proposed.content(), entry.by(), entry.at(),
                        entry.project(), states.get(id), Optional.ofNullable(answers.get(id)),
                        Optional.ofNullable(permissions.get(id)), proposed.searchWords(), proposed.madeFrom());
                versions.computeIfAbsent(proposed.rule(), rule -> new ArrayList<>()).add(version);
            }
        }
        return versions.entrySet().stream()
                .map(rule -> new Rule(rule.getKey(), rule.getValue().reversed()))
                .toList()
                .reversed();
    }
}
