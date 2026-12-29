// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.StoreContract;
import java.util.function.Supplier;

/** The shared tests of every storage adapter. */
class MemoryStoreTest extends StoreContract {

    @Override
    protected Supplier<Store> newPlace() {
        var history = new History();
        return () -> new ExampleStore(history);
    }
}
