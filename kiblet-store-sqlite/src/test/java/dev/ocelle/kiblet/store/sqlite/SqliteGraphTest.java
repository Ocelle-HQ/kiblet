// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.GraphContract;
import dev.ocelle.kiblet.store.tests.MemoryGraph;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.io.TempDir;

/** A graph that follows this store. What {@link SqliteFeed} misses shows here. */
class SqliteGraphTest extends GraphContract {

    @TempDir
    Path temp;

    @Override
    protected Graph newGraph(List<SourceKey> configured) {
        return new MemoryGraph(configured);
    }

    @Override
    protected Supplier<Store> newStorePlace() {
        return () -> SqliteStore.open(temp.resolve("kiblet.db"));
    }
}
