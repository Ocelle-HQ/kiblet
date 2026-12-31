// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.time.Instant;
import java.util.Objects;

/** Who did something, and when. */
public record Signed(Identity by, Instant at) {

    public Signed {
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
    }
}
