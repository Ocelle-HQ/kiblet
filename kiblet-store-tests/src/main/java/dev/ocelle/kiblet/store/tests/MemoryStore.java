// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.PublicPermission;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Effect;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Mark;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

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
        private volatile Data data = new Data(List.of(), List.of());

        public Place() {
            this(new ReentrantLock());
        }

        /** For a test that needs a store which does not keep changes apart. */
        Place(ReentrantLock lock) {
            this.lock = lock;
        }
    }

    /** Both kinds together, so that a change stores both or neither. */
    private record Data(List<Entry> entries, List<MemoryRecords.Kept> records) {}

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
        return locked(() -> question.apply(new ForProject(place.data.entries(), place.data.records(), asker)));
    }

    @Override
    public <T> T ask(Owner asker, Function<OwnerView, T> question) {
        return locked(() -> question.apply(
                new ForOwner(place.data.entries(), place.data.records(), asker.person())));
    }

    @Override
    public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
        return changed((entries, records) -> change.apply(new ForProject(entries, records, asker)));
    }

    @Override
    public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
        return changed((entries, records) -> change.apply(new ForOwner(entries, records, asker.person())));
    }

    @Override
    public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
        return changed((entries, records) -> change.apply(new ForSource(records, reader)));
    }

    /** Runs the function on copies and keeps them only if it returned. */
    private <T> T changed(BiFunction<List<Entry>, List<MemoryRecords.Kept>, T> change) {
        return locked(() -> {
            var entries = new ArrayList<>(place.data.entries());
            var records = new ArrayList<>(place.data.records());
            var result = change.apply(entries, records);
            place.data = new Data(List.copyOf(entries), List.copyOf(records));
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

    private record ForProject(List<Entry> entries, List<MemoryRecords.Kept> records, ProjectId asker)
            implements ProjectChanges {

        @Override
        public Optional<Project> project() {
            return projects(entries).stream().filter(project -> project.id().equals(asker)).findFirst();
        }

        @Override
        public List<VisibleRule> rules() {
            var everInForce = new HashSet<VersionId>();
            for (var entry : entries) {
                for (var effect : entry.act().effects()) {
                    if (effect.state() == State.IN_FORCE) {
                        everInForce.add(effect.version());
                    }
                }
            }
            var own = ownVersions();
            var visible = new ArrayList<VisibleRule>();
            for (var rule : MemoryStore.rules(entries)) {
                var versions = rule.versions().stream()
                        .filter(version -> appliesToAsker(version.content().reach()))
                        .map(version -> visible(version, own))
                        .toList();
                if (!versions.isEmpty()) {
                    visible.add(new VisibleRule(rule.id(), versions,
                            versions.size() < rule.versions().size(),
                            rule.versions().stream()
                                    .anyMatch(version -> version.number() == 1 && own.contains(version.id())),
                            rule.versions().stream().anyMatch(version -> everInForce.contains(version.id()))));
                }
            }
            return visible;
        }

        @Override
        public void propose(Instant at, Identity by, Act.Proposed proposed) {
            entries.add(new Entry(at, by, Optional.of(asker), proposed));
        }

        @Override
        public List<VisibleReport> reports() {
            return MemoryRecords.reports(records, asker);
        }

        @Override
        public void dealtWith(Instant at, Identity by, EntryId report) {
            MemoryRecords.mark(records, report, new Mark(Optional.of(asker), by, at));
        }

        private boolean appliesToAsker(Reach reach) {
            return reach.equals(new Reach.AllProjects()) || reach.equals(new Reach.OneProject(asker));
        }

        /** What the asker proposed; if it is public now, only since it became public. */
        private Set<VersionId> ownVersions() {
            var all = new HashSet<VersionId>();
            var sincePublic = new HashSet<VersionId>();
            var isPublic = false;
            for (var entry : entries) {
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

    private record ForOwner(List<Entry> entries, List<MemoryRecords.Kept> records, Identity owner)
            implements OwnerChanges {

        @Override
        public List<Project> projects() {
            return MemoryStore.projects(entries);
        }

        @Override
        public List<Rule> rules() {
            return MemoryStore.rules(entries);
        }

        @Override
        public List<Entry> history() {
            return List.copyOf(entries);
        }

        @Override
        public void add(Instant at, Act act) {
            entries.add(new Entry(at, owner, Optional.empty(), act));
        }

        @Override
        public List<KnownSource> sources() {
            return MemoryRecords.sources(records);
        }

        @Override
        public void dealtWith(Instant at, EntryId report) {
            MemoryRecords.mark(records, report, new Mark(Optional.empty(), owner, at));
        }

        @Override
        public void answer(Instant at, SourceKey source, Noticed now, boolean yes) {
            if (now.question().isEmpty()) {
                throw new IllegalArgumentException("an answer needs an entry with a question");
            }
            records.add(new MemoryRecords.Entered(source, at, now, Optional.of(new Answer(yes, owner, at))));
        }
    }

    private record ForSource(List<MemoryRecords.Kept> records, SourceKey reader) implements SourceChanges {

        @Override
        public KnownSource known() {
            return MemoryRecords.known(records, reader);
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

    private static List<Project> projects(List<Entry> entries) {
        var newest = new LinkedHashMap<ProjectId, Project>();
        for (var entry : entries) {
            projectOf(entry.act()).ifPresent(project -> newest.put(project.id(), project));
        }
        return List.copyOf(newest.values()).reversed();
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
                        Optional.ofNullable(permissions.get(id)));
                versions.computeIfAbsent(proposed.rule(), rule -> new ArrayList<>()).add(version);
            }
        }
        return versions.entrySet().stream()
                .map(rule -> new Rule(rule.getKey(), rule.getValue().reversed()))
                .toList()
                .reversed();
    }
}
