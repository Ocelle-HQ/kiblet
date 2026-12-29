// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleRule;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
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
            }));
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
