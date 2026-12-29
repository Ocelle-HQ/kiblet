// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;
import java.util.UUID;

/** The identifier of a version, made outside the core. */
public record VersionId(UUID value) {

    public VersionId {
        Objects.requireNonNull(value, "value");
    }
}
