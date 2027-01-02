// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.Objects;

/**
 * The last report of one record, as the core needs it to decide whether a proposal may name it. {@code mayBeNamed} is
 * what {@link Offer#holds} says for the standings of this report and of the last entry of the record. It has no text,
 * no standings and no mark, so that nobody reads one for it.
 */
public record LastReport(SourceKey source, int number, EntryId id, boolean mayBeNamed) {

    public LastReport {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(id, "id");
    }
}
