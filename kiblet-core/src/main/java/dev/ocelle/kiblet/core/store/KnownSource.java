// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Everything that is kept about one source.
 *
 * <p>Shared: {@code state} is the last one stored. {@code records} has one for each number that has an entry. A source
 * that has nothing yet has no state and no records. Records come in no promised order; the core sorts.
 * <p>Adapter: every entry of a source is kept, also an older one that no view gives any more.
 */
public record KnownSource(SourceKey key, Optional<SourceState> state, List<KnownRecord> records) {

    public KnownSource {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(state, "state");
        records = List.copyOf(records);
    }
}
