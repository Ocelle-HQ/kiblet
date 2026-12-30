// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Limit;
import dev.ocelle.kiblet.core.RuleId;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * How much one key can store in 24 hours. Kept in memory, so a start of the server forgets it. What was counted is
 * not given back if the store then fails.
 */
final class ProposalLimits implements Limit {

    private static final int MOST = 200;
    private static final int MOST_VERSIONS = 5;
    private static final Duration WINDOW = Duration.ofHours(24);

    private final InstantSource clock;
    /** In the order in which they were counted. */
    private final Map<Identity, List<Counted>> counted = new HashMap<>();

    private record Counted(Instant at, Optional<RuleId> newVersionOf) {}

    ProposalLimits(InstantSource clock) {
        this.clock = clock;
    }

    @Override
    public synchronized void count(Identity by, Optional<RuleId> newVersionOf) {
        var now = clock.instant();
        drop(now.minus(WINDOW));
        var mine = counted.getOrDefault(by, List.of());
        var versions = mine.stream().filter(one -> one.newVersionOf().equals(newVersionOf)).toList();
        if (newVersionOf.isPresent() && versions.size() >= MOST_VERSIONS
                // Of both limits, the one that lasts longer is told.
                && (mine.size() < MOST || versions.getFirst().at().isAfter(mine.getFirst().at()))) {
            throw reached(MOST_VERSIONS + " new versions of one rule", versions.getFirst().at());
        }
        if (mine.size() >= MOST) {
            throw reached(MOST + " proposals", mine.getFirst().at());
        }
        counted.computeIfAbsent(by, _ -> new ArrayList<>()).add(new Counted(now, newVersionOf));
    }

    /** How much is held. */
    synchronized int size() {
        return counted.values().stream().mapToInt(List::size).sum();
    }

    private void drop(Instant until) {
        counted.values().forEach(list -> list.removeIf(one -> !one.at().isAfter(until)));
        counted.values().removeIf(List::isEmpty);
    }

    private static Tools.NotDone reached(String limit, Instant oldest) {
        // Rounded up to a whole second, so that it is possible at the time that is told.
        var next = oldest.plus(WINDOW).plusSeconds(1).minusNanos(1).truncatedTo(ChronoUnit.SECONDS);
        return new Tools.NotDone("The limit is reached: one key can store " + limit + " in 24 hours. The next is "
                + "possible at " + next + " (UTC). Nothing was stored. If a report is not finished, do not mark it as "
                + "done.");
    }
}
