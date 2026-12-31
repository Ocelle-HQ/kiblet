// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.ExceptionsContract;
import java.util.function.Supplier;

/** The shared tests of exceptions and drift reports. */
class MemoryExceptionsTest extends ExceptionsContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
