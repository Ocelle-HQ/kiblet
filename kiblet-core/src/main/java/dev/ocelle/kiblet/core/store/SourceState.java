// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.source.Failure;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * How the last readings of a source went. A store keeps every field, empty ones too, and gives it back as given.
 * {@code messages} is text of the core, which a store does not read.
 */
public record SourceState(Optional<String> revision, Optional<Instant> readSince,
        Optional<Failure> failure, Optional<Instant> failingSince, String messages) {

    public SourceState {
        Objects.requireNonNull(revision, "revision");
        Objects.requireNonNull(readSince, "readSince");
        Objects.requireNonNull(failure, "failure");
        Objects.requireNonNull(failingSince, "failingSince");
        Objects.requireNonNull(messages, "messages");
    }
}
