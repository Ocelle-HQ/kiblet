// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import java.util.List;
import java.util.function.Supplier;

/**
 * The random histories of {@link MapHistories}, answered by a graph that follows the store. To test an adapter, extend
 * this class and say how to make a graph.
 */
public abstract class GraphHistories extends MapHistories {

    /** As in {@link GraphContract#newGraph}. */
    protected abstract Graph newGraph(List<SourceKey> configured);

    /** As in {@link GraphContract#newStorePlace}. */
    protected Supplier<Store> newStorePlace() {
        return MemoryStore::new;
    }

    @Override
    protected final Supplier<Store> newPlace() {
        var place = newStorePlace();
        return () -> new StoreWithGraph(place.get(), this::newGraph, SOURCES);
    }
}
