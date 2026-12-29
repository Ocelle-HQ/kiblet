// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;
import java.util.UUID;

/** The identifier of a rule, made outside the core. */
public record RuleId(UUID value) {

    public RuleId {
        Objects.requireNonNull(value, "value");
    }
}
