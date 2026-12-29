// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Objects;
import java.util.UUID;

/** The identifier of one entry about one record, made outside the core. */
public record EntryId(UUID value) {

    public EntryId {
        Objects.requireNonNull(value, "value");
    }
}
