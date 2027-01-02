// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.FeedContract;
import java.util.function.Supplier;

/** The shared stories of what a graph is fed with. */
class MemoryFeedTest extends FeedContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
