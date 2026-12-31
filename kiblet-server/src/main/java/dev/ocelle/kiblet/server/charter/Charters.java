// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.server.charter.Publication.End;
import dev.ocelle.kiblet.server.charter.Publication.Mark;
import dev.ocelle.kiblet.server.follow.Follower;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The charters of the named projects: keeps them right, and knows how each stands. What leads from one state to
 * another is in {@code kitty-specs/kiblet-charter-01MB4SAF/data-model.md}. Without settings there are none.
 */
public final class Charters implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(Charters.class);

    /**
     * How one charter stands.
     *
     * @param reason empty if it is up to date
     * @param atLeast whether {@code since} is only the start of Kiblet, and it may have been so before
     */
    public record State(ProjectId project, String charter, Optional<CharterReason> reason, Instant since,
            boolean atLeast) {}

    /** One charter. A change writes only numbers into it, so it is noted also with too little memory. */
    private static final class Standing {

        private final ProjectId project;
        /** Null if it is up to date. */
        private CharterReason reason = CharterReason.PENDING;
        private long since;
        private boolean atLeast = true;

        /** While it is pending: whether it was up to date before the change, and since when. */
        private boolean wasUpToDate;
        private long sinceBefore;
        private boolean atLeastBefore;

        /** Whether the owner changed something since the last publication began, and when for the first time. */
        private boolean isChanged;
        private long changedAt;

        /** Only for the thread of the follower. */
        private Optional<Mark> mark = Optional.empty();

        Standing(ProjectId project, long start) {
            this.project = project;
            this.since = start;
        }

        private void set(CharterReason reason, long since, boolean atLeast) {
            this.reason = reason;
            this.since = since;
            this.atLeast = atLeast;
        }

        private void changed(long now) {
            if (!isChanged) {
                isChanged = true;
                changedAt = now;
            }
            if (reason == null) {
                becomesPending(now);
            }
        }

        private void becomesPending(long since) {
            wasUpToDate = true;
            sinceBefore = this.since;
            atLeastBefore = atLeast;
            set(CharterReason.PENDING, since, false);
        }

        private void ended(End end, long now) {
            if (end.failure().isPresent()) {
                failed(end.failure().get(), now);
                return;
            }
            if (end.hasWritten() || reason != null && reason != CharterReason.PENDING) {
                set(null, now, false);
            } else if (reason != null && wasUpToDate) {
                set(null, sinceBefore, atLeastBefore);
            } else {
                // It was so all the time.
                reason = null;
            }
            if (isChanged) {
                becomesPending(changedAt);
            }
        }

        private void failed(CharterReason failure, long now) {
            if (isFirst()) {
                reason = failure;
            } else if (reason != failure) {
                set(failure, now, false);
            }
        }

        /** Whether no publication ended since the start. */
        private boolean isFirst() {
            return reason == CharterReason.PENDING && !wasUpToDate;
        }
    }

    private final boolean isOn;
    private final List<Standing> standings;
    private final InstantSource clock;
    private final Publication publication;
    private final Follower<ProjectId> follower;

    /** Guards the standings and what follows. Nothing is read from a store, sent or logged under it. */
    private final Object lock = new Object();
    private boolean isClosed;

    /** @param desks the desk of a project; asked only on the thread of a publication */
    public Charters(Optional<CharterSettings> settings, CharterLimits limits, Follower.Times times,
            InstantSource clock, Function<ProjectId, ProjectDesk> desks) {
        var projects = settings.map(CharterSettings::projects).orElse(List.of());
        var start = clock.millis();
        this.isOn = settings.isPresent();
        this.standings = projects.stream().map(project -> new Standing(project, start)).toList();
        this.clock = clock;
        this.publication = settings.map(set -> new Publication(
                new CharterClient(set.address(), set.tokenFile(), limits), limits, clock, desks)).orElse(null);
        this.follower = new Follower<>(projects, this::publish, times);
    }

    public boolean isOn() {
        return isOn;
    }

    /** Every charter gets a publication, now and later. Does nothing without settings. */
    public void start() {
        if (isOn) {
            start(follower::start);
        }
    }

    /** Kiblet has to start also if there is no thread to be had. */
    static void start(Runnable follower) {
        try {
            follower.run();
        } catch (Throwable e) {
            LOG.error("No charter is published until the next start of Kiblet, because no thread can be made: {}",
                    e.getClass().getSimpleName());
        }
    }

    /** The owner changed something, and it is stored. Returns at once. */
    public void changed() {
        try {
            var now = clock.millis();
            synchronized (lock) {
                for (var place = 0; place < standings.size(); place++) {
                    standings.get(place).changed(now);
                }
            }
        } finally {
            follower.changed();
        }
    }

    /**
     * A new attempt for this project is due at once. Returns at once.
     *
     * @return false if no charter is made for it
     */
    public boolean ask(String project) {
        var named = standings.stream().map(each -> each.project).filter(each -> each.value().equals(project))
                .findFirst();
        named.ifPresent(follower::ask);
        return named.isPresent();
    }

    /** In the order of the settings. */
    public List<State> states() {
        synchronized (lock) {
            return standings.stream().map(each -> new State(each.project, PackContent.name(each.project),
                    Optional.ofNullable(each.reason), Instant.ofEpochMilli(each.since), each.atLeast)).toList();
        }
    }

    /** The publication that runs is interrupted and not waited for. What comes of it changes nothing any more. */
    @Override
    public void close() {
        synchronized (lock) {
            isClosed = true;
        }
        follower.close();
    }

    /** Whether nothing of it runs any more. */
    public boolean ended() {
        return follower.ended();
    }

    /** @return whether the charter is right */
    boolean publish(ProjectId project) {
        var standing = standings.stream().filter(each -> each.project.equals(project)).findFirst().orElseThrow();
        synchronized (lock) {
            standing.isChanged = false;
        }
        var end = publication.of(project, standing.mark);
        standing.mark = end.mark();

        CharterReason before;
        synchronized (lock) {
            if (isClosed) {
                return false;
            }
            before = standing.reason;
            standing.ended(end, clock.millis());
        }
        say(project, Optional.ofNullable(before).filter(reason -> reason != CharterReason.PENDING), end);
        return end.failure().isEmpty();
    }

    private static void say(ProjectId project, Optional<CharterReason> before, End end) {
        var name = project.value();
        var after = end.failure();
        var thrown = end.thrown().map(each -> " (" + each + ")").orElse("");
        if (after.isEmpty()) {
            before.ifPresent(reason -> LOG.info("Charter of {}: published again, after {}", name, reason.word()));
        } else if (before.isEmpty()) {
            LOG.warn("Charter of {}: not up to date: {}{}", name, after.get().word(), thrown);
        } else if (!before.equals(after)) {
            LOG.warn("Charter of {}: still not up to date, now: {}{}", name, after.get().word(), thrown);
        }
    }
}
