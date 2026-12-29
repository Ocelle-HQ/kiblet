// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.example.good;

import dev.ocelle.kiblet.core.ProjectId;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Good example for the architecture test: allowed packages, primitives and arrays. */
public record Plain(ProjectId id, List<Duration> waits, byte[] bytes, int[][] grid) {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    public BigDecimal next() {
        return BigDecimal.valueOf(COUNTER.incrementAndGet());
    }
}
