// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MapHistories;
import java.util.function.Supplier;

/** The overview after Kiblet's random histories of rules and records. */
class MemoryMapHistoriesTest extends MapHistories {

    @Override
    protected Supplier<Store> newPlace() {
        return () -> new ExampleStore(new Memory());
    }
}
