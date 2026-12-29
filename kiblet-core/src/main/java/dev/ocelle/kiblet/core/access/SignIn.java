// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.access;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** One sign-in of the owner with one app, and when the owner last proved again to be the owner. */
public record SignIn(UUID id, Fingerprint fingerprint, String app, Instant begin, Instant end,
        Optional<Instant> provenAt) {

    public SignIn {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fingerprint, "fingerprint");
        Objects.requireNonNull(app, "app");
        Objects.requireNonNull(begin, "begin");
        Objects.requireNonNull(end, "end");
        Objects.requireNonNull(provenAt, "provenAt");
    }
}
