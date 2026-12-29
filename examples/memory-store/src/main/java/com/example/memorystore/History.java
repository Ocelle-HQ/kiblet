// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Entry;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Where this adapter keeps its data: a list of entries in memory, in the order they were added. Everything is gone
 * when the process ends. Stores of one history see the same data.
 *
 * <p>A real adapter has its database here.
 */
final class History {

    private final ReentrantLock lock = new ReentrantLock();
    private List<Entry> entries = List.of();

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

    /** Only inside {@link #oneAtATime}. The list never changes. */
    List<Entry> entries() {
        return entries;
    }

    /** Only inside {@link #oneAtATime}. */
    void replaceWith(List<Entry> newEntries) {
        entries = List.copyOf(newEntries);
    }
}
