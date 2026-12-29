// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.time.Instant;
import java.util.Objects;

public record PublicPermission(Identity by, Instant at) {

    public PublicPermission {
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
    }
}
