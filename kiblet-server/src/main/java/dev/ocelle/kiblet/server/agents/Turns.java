// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.core.ProjectId;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * How many calls of tools run at once, counted for each project alone, so that no project keeps the others waiting for
 * long. The next ones wait in the order in which they came.
 */
final class Turns {

    static final Duration LONGEST_WAIT = Duration.ofSeconds(10);
    static final int MOST = 4;

    private final Duration longest;
    /** One for each project that has used a tool. The door lets nobody in for a project that does not exist. */
    private final Map<ProjectId, Semaphore> places = new ConcurrentHashMap<>();

    Turns(Duration longest) {
        this.longest = longest;
    }

    /** If the wait takes too long, the call does not run. Do not hold a place for long texts meanwhile. */
    Tools.Answer take(ProjectId project, Supplier<Tools.Answer> call) {
        var mine = placesOf(project);
        if (!hasPlace(mine)) {
            return new Tools.Answer(Words.BUSY, true);
        }
        try {
            return call.get();
        } finally {
            mine.release();
        }
    }

    private boolean hasPlace(Semaphore mine) {
        try {
            return mine.tryAcquire(longest.toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    Semaphore placesOf(ProjectId project) {
        return places.computeIfAbsent(project, _ -> new Semaphore(MOST, true));
    }
}
