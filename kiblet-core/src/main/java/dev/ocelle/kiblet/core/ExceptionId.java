// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;
import java.util.UUID;

/** The identifier of a request for an exception, made outside the core. */
public record ExceptionId(UUID value) {

    public ExceptionId {
        Objects.requireNonNull(value, "value");
    }
}
