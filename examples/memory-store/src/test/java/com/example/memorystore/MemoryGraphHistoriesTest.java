// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.GraphHistories;
import dev.ocelle.kiblet.store.tests.MemoryGraph;
import java.util.List;
import java.util.function.Supplier;

/** A graph that follows this store through Kiblet's random histories: it must not miss anything. */
class MemoryGraphHistoriesTest extends GraphHistories {

    @Override
    protected Graph newGraph(List<SourceKey> configured) {
        return new MemoryGraph(configured);
    }

    @Override
    protected Supplier<Store> newStorePlace() {
        return () -> new ExampleStore(new Memory());
    }
}
