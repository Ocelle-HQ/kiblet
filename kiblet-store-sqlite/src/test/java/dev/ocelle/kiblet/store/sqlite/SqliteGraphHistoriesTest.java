// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.GraphHistories;
import dev.ocelle.kiblet.store.tests.MemoryGraph;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.io.TempDir;

/** As {@link SqliteGraphTest}, after random histories. */
class SqliteGraphHistoriesTest extends GraphHistories {

    @TempDir(factory = SqliteRandomHistoriesTest.InMemory.class)
    Path temp;

    @Override
    protected Graph newGraph(List<SourceKey> configured) {
        return new MemoryGraph(configured);
    }

    @Override
    protected Supplier<Store> newStorePlace() {
        try {
            var database = Files.createTempDirectory(temp, "place").resolve("kiblet.db");
            return () -> SqliteStore.open(database);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
