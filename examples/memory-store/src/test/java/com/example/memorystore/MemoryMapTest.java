// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MapContract;
import java.util.function.Supplier;

/** The shared stories of the overview. */
class MemoryMapTest extends MapContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
