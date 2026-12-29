// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.time.Instant;
import java.util.Objects;

public record Answer(boolean yes, Identity by, Instant at) {

    public Answer {
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
    }
}
