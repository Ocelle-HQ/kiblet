// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleReport;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** Stores with one mistake each: a memory store with as little changed as possible. */
final class BrokenStores {

    private BrokenStores() {}

    static Supplier<Store> forgetsTheHistory() {
        return wrapped(ForgetsTheHistory::new);
    }

    static Supplier<Store> keepsHalfAChange() {
        return wrapped(KeepsHalfAChange::new);
    }

    static Supplier<Store> forgetsLinks() {
        return wrapped(store -> new Rewrites(store, BrokenStores::withoutLinks));
    }

    static Supplier<Store> mixesProjects() {
        return wrapped(MixesProjects::new);
    }

    static Supplier<Store> losesAnEffect() {
        return wrapped(store -> new Rewrites(store, BrokenStores::withoutReplaced));
    }

    static Supplier<Store> answersFromTwoMoments() {
        return wrapped(AnswersFromTwoMoments::new);
    }

    /** Not a wrapper: the memory store itself, with a lock that lets everybody in. */
    static Supplier<Store> runsTwoChangesAtOnce() {
        var place = new MemoryStore.Place(new NoLock());
        return () -> new MemoryStore(place);
    }

    static Supplier<Store> mixesTwoSources() {
        return wrapped(MixesTwoSources::new);
    }

    static Supplier<Store> forgetsAMark() {
        return wrapped(ForgetsAMark::new);
    }

    static Supplier<Store> keepsAnAnswerWithoutTheAnswer() {
        return wrapped(KeepsAnAnswerWithoutTheAnswer::new);
    }

    static Supplier<Store> showsAnotherProjectsReport() {
        return wrapped(ShowsAnotherProjectsReport::new);
    }

    static Supplier<Store> passesOverTheProjectOfASource() {
        return wrapped(PassesOverTheProjectOfASource::new);
    }

    /** As a database adapter may do with a text that a column cannot hold. */
    static Supplier<Store> cutsTexts(UnaryOperator<String> cut) {
        return wrapped(store -> new CutsTexts(store, cut));
    }

    static Supplier<Store> givesTheTimeOfTheNewestEntry() {
        return wrapped(GivesTheTimeOfTheNewestEntry::new);
    }

    /** A proposal stays the project's when it becomes public. */
    static Supplier<Store> forgetsThatAPublicProjectStartsAfresh() {
        return wrapped(store -> new MistakesWhose(store, (later, isByAsker) -> true));
    }

    /** Every change of a public project counts as one that made it public. */
    static Supplier<Store> startsAfreshAtEveryChange() {
        return wrapped(store -> new MistakesWhose(store, (later, isByAsker) ->
                isByAsker && (later.isEmpty() || !later.getLast().isPublic())));
    }

    private static Supplier<Store> wrapped(UnaryOperator<Store> mistake) {
        var place = new MemoryStore.Place();
        return () -> mistake.apply(new MemoryStore(place));
    }

    private static Act withoutLinks(Act act) {
        if (act instanceof Act.Proposed proposed) {
            var content = proposed.content();
            return new Act.Proposed(proposed.rule(), proposed.version(), proposed.number(),
                    new Content(content.text(), content.reason(), content.priority(), content.reach(),
                            content.kinds(), content.paths(), List.of()),
                    proposed.outdated());
        }
        return act;
    }

    private static Act withoutReplaced(Act act) {
        if (act instanceof Act.Approved approved) {
            return new Act.Approved(approved.version(), Set.of(), approved.outdated());
        }
        return act;
    }

    /** Passes every call on. Each broken store changes one of them. */
    private static class Wrapper implements Store {

        final Store store;

        Wrapper(Store store) {
            this.store = store;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, question);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, question);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, change);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, change);
        }

        @Override
        public void close() {
            store.close();
        }
    }

    private static final class ForgetsTheHistory extends Wrapper {

        ForgetsTheHistory(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, view -> question.apply(new Forgetful(view, null)));
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, changes -> change.apply(new Forgetful(changes, changes)));
        }

        private record Forgetful(OwnerView view, OwnerChanges changes) implements OwnerChanges {
            @Override
            public List<Project> projects() {
                return view.projects();
            }

            @Override
            public List<Rule> rules() {
                return view.rules();
            }

            @Override
            public List<Entry> history() {
                return List.of();
            }

            @Override
            public void add(Instant at, Act act) {
                changes.add(at, act);
            }

            @Override
            public List<KnownSource> sources() {
                return view.sources();
            }

            @Override
            public void dealtWith(Instant at, EntryId report) {
                changes.dealtWith(at, report);
            }

            @Override
            public void answer(Instant at, SourceKey source, Noticed now, boolean yes) {
                changes.answer(at, source, now, yes);
            }
        }
    }

    /** Stores what the function added before it threw. */
    private static final class KeepsHalfAChange extends Wrapper {

        KeepsHalfAChange(Store store) {
            super(store);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return keeping(function -> store.change(asker, function), change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return keeping(function -> store.change(asker, function), change);
        }

        private static <C, T> T keeping(Function<Function<C, T>, T> store, Function<C, T> change) {
            var thrown = new AtomicReference<Throwable>();
            var result = store.apply(changes -> {
                try {
                    return change.apply(changes);
                } catch (RuntimeException | Error e) {
                    thrown.set(e);
                    return null;
                }
            });
            if (thrown.get() instanceof RuntimeException e) {
                throw e;
            }
            if (thrown.get() instanceof Error e) {
                throw e;
            }
            return result;
        }
    }

    /** Changes every act on its way into the store. */
    private static final class Rewrites extends Wrapper {

        private final UnaryOperator<Act> mistake;

        Rewrites(Store store, UnaryOperator<Act> mistake) {
            super(store);
            this.mistake = mistake;
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, changes -> change.apply(new ProjectChanges() {
                @Override
                public Optional<Project> project() {
                    return changes.project();
                }

                @Override
                public List<VisibleRule> rules() {
                    return changes.rules();
                }

                @Override
                public void propose(Instant at, Identity by, Act.Proposed proposed) {
                    changes.propose(at, by, (Act.Proposed) mistake.apply(proposed));
                }

                @Override
                public List<VisibleReport> reports() {
                    return changes.reports();
                }

                @Override
                public void dealtWith(Instant at, Identity by, EntryId report) {
                    changes.dealtWith(at, by, report);
                }
            }));
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, changes -> change.apply(new OwnerChanges() {
                @Override
                public List<Project> projects() {
                    return changes.projects();
                }

                @Override
                public List<Rule> rules() {
                    return changes.rules();
                }

                @Override
                public List<Entry> history() {
                    return changes.history();
                }

                @Override
                public void add(Instant at, Act act) {
                    changes.add(at, mistake.apply(act));
                }

                @Override
                public List<KnownSource> sources() {
                    return changes.sources();
                }

                @Override
                public void dealtWith(Instant at, EntryId report) {
                    changes.dealtWith(at, report);
                }

                @Override
                public void answer(Instant at, SourceKey source, Noticed now, boolean yes) {
                    changes.answer(at, source, now, yes);
                }
            }));
        }
    }

    /** Keeps the rules it has shown, and shows them to every project that asks after. */
    private static final class MixesProjects extends Wrapper {

        private final Map<RuleId, VisibleRule> shown = new LinkedHashMap<>();

        MixesProjects(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(new ProjectView() {
                @Override
                public Optional<Project> project() {
                    return view.project();
                }

                @Override
                public List<VisibleRule> rules() {
                    view.rules().forEach(rule -> shown.put(rule.id(), rule));
                    return List.copyOf(shown.values());
                }

                @Override
                public List<VisibleReport> reports() {
                    return view.reports();
                }
            }));
        }
    }

    /** Says of a project's proposals something else than the port asks. */
    private static final class MistakesWhose extends Wrapper {

        /** Gets what the project was changed to after its proposal, in order, and the right answer. */
        private final BiPredicate<List<Project>, Boolean> mistake;

        MistakesWhose(Store store, BiPredicate<List<Project>, Boolean> mistake) {
            super(store);
            this.mistake = mistake;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            var history = history();
            return store.ask(asker, view -> question.apply(new Mistaken(asker, history, view, null)));
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            var history = history();
            return store.change(asker, changes -> change.apply(new Mistaken(asker, history, changes, changes)));
        }

        private List<Entry> history() {
            return store.ask(new Owner(Samples.ALICE), OwnerView::history);
        }

        private final class Mistaken implements ProjectChanges {

            private final ProjectId asker;
            private final List<Entry> history;
            private final ProjectView view;
            private final ProjectChanges changes;

            Mistaken(ProjectId asker, List<Entry> history, ProjectView view, ProjectChanges changes) {
                this.asker = asker;
                this.history = history;
                this.view = view;
                this.changes = changes;
            }

            @Override
            public Optional<Project> project() {
                return view.project();
            }

            @Override
            public List<VisibleRule> rules() {
                return view.rules().stream().map(rule -> new VisibleRule(rule.id(), rule.versions().stream()
                        .map(version -> new VisibleVersion(version.id(), version.number(), version.content(),
                                version.state(), isByAsker(rule.id(), version.number(), version.proposedByAsker()),
                                version.publicPermission())).toList(),
                        rule.versionsLeftOut(), isByAsker(rule.id(), 1, rule.firstProposedByAsker()),
                        rule.everInForce())).toList();
            }

            /** What this change has added itself is not in the history yet and keeps the right answer. */
            private boolean isByAsker(RuleId rule, int number, boolean right) {
                for (var index = 0; index < history.size(); index++) {
                    if (history.get(index).act() instanceof Act.Proposed proposed && proposed.rule().equals(rule)
                            && proposed.number() == number) {
                        return history.get(index).project().equals(Optional.of(asker))
                                && mistake.test(changesAfter(index), right);
                    }
                }
                return right;
            }

            private List<Project> changesAfter(int index) {
                return history.stream().skip(index).map(Entry::act).filter(Act.ProjectChanged.class::isInstance)
                        .map(Act.ProjectChanged.class::cast).map(Act.ProjectChanged::project)
                        .filter(project -> project.id().equals(asker)).toList();
            }

            @Override
            public List<VisibleReport> reports() {
                return view.reports();
            }

            @Override
            public void propose(Instant at, Identity by, Act.Proposed proposed) {
                changes.propose(at, by, proposed);
            }

            @Override
            public void dealtWith(Instant at, Identity by, EntryId report) {
                changes.dealtWith(at, by, report);
            }
        }
    }

    /** Every read of a question is a question of its own. */
    private static final class AnswersFromTwoMoments extends Wrapper {

        /** Refuses a call from inside a question, so that only the moments are wrong. */
        private final ThreadLocal<Boolean> asking = ThreadLocal.withInitial(() -> false);

        AnswersFromTwoMoments(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            refuseInside();
            store.ask(asker, view -> null);
            return asking(() -> question.apply(new ProjectView() {
                @Override
                public Optional<Project> project() {
                    return store.ask(asker, ProjectView::project);
                }

                @Override
                public List<VisibleRule> rules() {
                    return store.ask(asker, ProjectView::rules);
                }

                @Override
                public List<VisibleReport> reports() {
                    return store.ask(asker, ProjectView::reports);
                }
            }));
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            refuseInside();
            store.ask(asker, view -> null);
            return asking(() -> question.apply(new OwnerView() {
                @Override
                public List<Project> projects() {
                    return store.ask(asker, OwnerView::projects);
                }

                @Override
                public List<Rule> rules() {
                    return store.ask(asker, OwnerView::rules);
                }

                @Override
                public List<Entry> history() {
                    return store.ask(asker, OwnerView::history);
                }

                @Override
                public List<KnownSource> sources() {
                    return store.ask(asker, OwnerView::sources);
                }
            }));
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            refuseInside();
            return super.change(asker, change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            refuseInside();
            return super.change(asker, change);
        }

        private void refuseInside() {
            if (asking.get()) {
                throw new IllegalStateException("a call from inside a question");
            }
        }

        private <T> T asking(Supplier<T> question) {
            asking.set(true);
            try {
                return question.get();
            } finally {
                asking.set(false);
            }
        }
    }

    /** Keeps the records it has shown, and shows them to every source that asks after. */
    private static final class MixesTwoSources extends Wrapper {

        private final Map<Map.Entry<SourceKey, Integer>, KnownRecord> shown = new LinkedHashMap<>();

        MixesTwoSources(Store store) {
            super(store);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceChanges() {
                @Override
                public KnownSource known() {
                    var known = changes.known();
                    known.records().forEach(
                            record -> shown.put(Map.entry(reader, record.newest().number()), record));
                    return new KnownSource(known.key(), known.state(), List.copyOf(shown.values()));
                }

                @Override
                public void noticed(Instant at, Noticed entry) {
                    changes.noticed(at, entry);
                }

                @Override
                public void state(Instant at, SourceState state) {
                    changes.state(at, state);
                }
            }));
        }
    }

    /** Gives the time of the newest entry as that of the report and of the question, in a reading. */
    private static final class GivesTheTimeOfTheNewestEntry extends Wrapper {

        private final Map<EntryId, Instant> times = new LinkedHashMap<>();

        GivesTheTimeOfTheNewestEntry(Store store) {
            super(store);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceChanges() {
                @Override
                public KnownSource known() {
                    var known = changes.known();
                    return new KnownSource(known.key(), known.state(), known.records().stream().map(record -> {
                        var newest = Optional.ofNullable(times.get(record.newest().id()));
                        return new KnownRecord(record.newest(), record.reported(),
                                record.reportedAt().map(at -> newest.orElse(at)),
                                record.askedAt().map(at -> newest.orElse(at)), record.answers(), record.marks());
                    }).toList());
                }

                @Override
                public void noticed(Instant at, Noticed entry) {
                    times.put(entry.id(), at);
                    changes.noticed(at, entry);
                }

                @Override
                public void state(Instant at, SourceState state) {
                    changes.state(at, state);
                }
            }));
        }
    }

    /** Takes the mark of a project and does not store it. */
    private static final class ForgetsAMark extends Wrapper {

        ForgetsAMark(Store store) {
            super(store);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, changes -> change.apply(new ProjectChanges() {
                @Override
                public Optional<Project> project() {
                    return changes.project();
                }

                @Override
                public List<VisibleRule> rules() {
                    return changes.rules();
                }

                @Override
                public List<VisibleReport> reports() {
                    return changes.reports();
                }

                @Override
                public void propose(Instant at, Identity by, Act.Proposed proposed) {
                    changes.propose(at, by, proposed);
                }

                @Override
                public void dealtWith(Instant at, Identity by, EntryId report) {
                    // Forgotten.
                }
            }));
        }
    }

    /** Stores the entry of an answer, and shows no answer. */
    private static final class KeepsAnAnswerWithoutTheAnswer extends Wrapper {

        KeepsAnAnswerWithoutTheAnswer(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, view -> question.apply(new OwnerView() {
                @Override
                public List<Project> projects() {
                    return view.projects();
                }

                @Override
                public List<Rule> rules() {
                    return view.rules();
                }

                @Override
                public List<Entry> history() {
                    return view.history();
                }

                @Override
                public List<KnownSource> sources() {
                    return view.sources().stream().map(BrokenStores::withoutAnswers).toList();
                }
            }));
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceChanges() {
                @Override
                public KnownSource known() {
                    return withoutAnswers(changes.known());
                }

                @Override
                public void noticed(Instant at, Noticed entry) {
                    changes.noticed(at, entry);
                }

                @Override
                public void state(Instant at, SourceState state) {
                    changes.state(at, state);
                }
            }));
        }
    }

    private static KnownSource withoutAnswers(KnownSource source) {
        return new KnownSource(source.key(), source.state(), source.records().stream()
                .map(record -> new KnownRecord(record.newest(), record.reported(), record.reportedAt(), record.askedAt(),
                        Map.of(), record.marks()))
                .toList());
    }

    /** Keeps the reports it has shown, and shows them to every project that asks after. */
    private static final class ShowsAnotherProjectsReport extends Wrapper {

        private final Set<VisibleReport> shown = new LinkedHashSet<>();

        ShowsAnotherProjectsReport(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(new ProjectView() {
                @Override
                public Optional<Project> project() {
                    return view.project();
                }

                @Override
                public List<VisibleRule> rules() {
                    return view.rules();
                }

                @Override
                public List<VisibleReport> reports() {
                    shown.addAll(view.reports());
                    return List.copyOf(shown);
                }
            }));
        }
    }

    /** Shows a project the reports of every source that differs from one of its own only in the project. */
    private static final class PassesOverTheProjectOfASource extends Wrapper {

        private final Map<SourceKey, VisibleReport> kept = new LinkedHashMap<>();

        PassesOverTheProjectOfASource(Store store) {
            super(store);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> {
                var result = change.apply(changes);
                changes.known().records().forEach(record -> record.reported().ifPresent(reported ->
                        kept.put(reader, new VisibleReport(reader, reported, record.newest(), false))));
                return result;
            });
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(new ProjectView() {
                @Override
                public Optional<Project> project() {
                    return view.project();
                }

                @Override
                public List<VisibleRule> rules() {
                    return view.rules();
                }

                @Override
                public List<VisibleReport> reports() {
                    var reports = new LinkedHashSet<>(view.reports());
                    var own = reports.stream().map(report -> withoutProject(report.source())).toList();
                    kept.values().stream().filter(report -> report.source().project().isPresent()
                            && own.contains(withoutProject(report.source()))).forEach(reports::add);
                    return List.copyOf(reports);
                }
            }));
        }

        private static SourceKey withoutProject(SourceKey key) {
            return new SourceKey(key.name(), key.address(), key.branch(), key.folder(), Optional.empty());
        }
    }

    private static final class CutsTexts extends Wrapper {

        private final UnaryOperator<String> cut;

        CutsTexts(Store store, UnaryOperator<String> cut) {
            super(store);
            this.cut = cut;
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceChanges() {
                @Override
                public KnownSource known() {
                    return changes.known();
                }

                @Override
                public void noticed(Instant at, Noticed entry) {
                    changes.noticed(at, new Noticed(entry.id(), entry.number(), entry.file(), entry.revision(),
                            entry.text(), cut.apply(entry.standings()), entry.report(), entry.question()));
                }

                @Override
                public void state(Instant at, SourceState state) {
                    changes.state(at, new SourceState(state.revision(), state.readSince(), state.failure(),
                            state.failingSince(), cut.apply(state.messages())));
                }
            }));
        }
    }

    /** Never waits, but still knows which thread is inside, so that only the changes are not kept apart. */
    private static final class NoLock extends ReentrantLock {

        private static final long serialVersionUID = 1L;

        private final transient ThreadLocal<Boolean> inside = ThreadLocal.withInitial(() -> false);

        @Override
        public void lock() {
            inside.set(true);
        }

        @Override
        public void unlock() {
            inside.set(false);
        }

        @Override
        public boolean isHeldByCurrentThread() {
            return inside.get();
        }
    }
}
