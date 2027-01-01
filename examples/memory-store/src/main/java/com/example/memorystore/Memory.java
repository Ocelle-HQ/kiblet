// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.Past;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Where this adapter keeps its data, in memory. Everything is gone when the process ends. Stores of one memory see the
 * same data.
 *
 * <p>A real adapter has its database here.
 */
final class Memory {

    /**
     * The history in the order added, the records of each source, the entries of all sources in the order added, and
     * the marks of each report, one for each project and one for the owner (no project). The values in the two maps
     * never change; they are replaced. Then the requests for an exception and the drift reports.
     */
    record Data(List<Entry> entries, Map<SourceKey, Records> sources, List<Past> past,
            Map<EntryId, Map<Optional<ProjectId>, Mark>> marks, Exceptions exceptions) {

        Records records(SourceKey source) {
            return sources.getOrDefault(source, Records.NONE);
        }

        /** An entry about a record; with an answer if the owner's answer adds it. */
        void add(SourceKey source, Instant at, Noticed entry, Optional<Answer> answer) {
            sources.put(source, records(source).with(at, entry, answer));
            past.add(new Past(source, entry, answer.map(Answer::yes)));
        }

        /** The entries of the sources with the same project setting as the reader that {@code which} accepts. */
        Stream<Past> siblings(SourceKey reader, Predicate<SourceKey> which) {
            return past.stream().filter(line -> line.source().project().equals(reader.project())
                    && which.test(line.source()));
        }

        /** A second mark of the same asker changes nothing. */
        void mark(EntryId report, Mark mark) {
            var ofReport = new HashMap<>(marks.getOrDefault(report, Map.of()));
            ofReport.putIfAbsent(mark.project(), mark);
            marks.put(report, Map.copyOf(ofReport));
        }

        private Data copy() {
            return new Data(new ArrayList<>(entries), new HashMap<>(sources), new ArrayList<>(past),
                    new HashMap<>(marks), exceptions.copy());
        }
    }

    private final ReentrantLock lock = new ReentrantLock();
    private Data data = new Data(new ArrayList<>(), new HashMap<>(), new ArrayList<>(), new HashMap<>(),
            new Exceptions());

    /** Runs one call at a time. A call from inside a call is refused, as the port asks. */
    <T> T oneAtATime(Supplier<T> call) {
        if (lock.isHeldByCurrentThread()) {
            throw new IllegalStateException("a call to the store from inside a call to the store");
        }
        lock.lock();
        try {
            return call.get();
        } finally {
            lock.unlock();
        }
    }

    /** Only inside {@link #oneAtATime}, and only to read. */
    Data data() {
        return data;
    }

    /** Only inside {@link #oneAtATime}. A copy to change. */
    Data draft() {
        return data.copy();
    }

    /** Only inside {@link #oneAtATime}. */
    void keep(Data draft) {
        data = draft;
    }
}
