// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import java.time.Instant;
import java.util.Optional;

/**
 * What one reading of a source sees and adds, during one call.
 *
 * <p>The time of a state is not kept: no view gives it back.
 */
record SourceSide(Memory.Data data, SourceKey reader) implements SourceChanges {

    @Override
    public KnownSource known() {
        return data.records(reader).known(reader, data.marks());
    }

    @Override
    public void noticed(Instant at, Noticed entry) {
        data.sources().put(reader, data.records(reader).with(at, entry, Optional.empty()));
    }

    @Override
    public void state(Instant at, SourceState state) {
        data.sources().put(reader, data.records(reader).with(state));
    }
}
