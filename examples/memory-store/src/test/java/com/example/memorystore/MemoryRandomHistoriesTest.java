// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.RandomHistories;
import java.util.function.Supplier;

/** Kiblet's random histories on this store. */
class MemoryRandomHistoriesTest extends RandomHistories {

    @Override
    protected Supplier<Store> newPlace() {
        return () -> new ExampleStore(new History());
    }
}
