// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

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
    public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
        var newest = new HashMap<Integer, EntryId>();
        var refused = new HashSet<Integer>();
        data.siblings(reader, which).forEach(line -> {
            var number = line.entry().number();
            newest.put(number, line.entry().id());
            if (line.answer().filter(yes -> !yes).isPresent()) {
                refused.add(number);
            }
        });
        newest.keySet().retainAll(refused);
        return newest;
    }

    @Override
    public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
        data.siblings(reader, which).filter(line -> line.entry().number() == number).forEach(each);
    }

    @Override
    public void noticed(Instant at, Noticed entry) {
        data.add(reader, at, entry, Optional.empty());
    }

    @Override
    public void state(Instant at, SourceState state) {
        data.sources().put(reader, data.records(reader).with(state));
    }
}
