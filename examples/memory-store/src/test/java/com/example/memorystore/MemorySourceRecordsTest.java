// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.SourceRecordsContract;
import java.util.function.Supplier;

/** The shared tests of the records of sources. */
class MemorySourceRecordsTest extends SourceRecordsContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
