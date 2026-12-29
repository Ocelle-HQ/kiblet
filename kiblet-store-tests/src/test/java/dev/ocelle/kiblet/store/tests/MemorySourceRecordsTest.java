// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.store.Store;
import java.util.function.Supplier;

class MemorySourceRecordsTest extends SourceRecordsContract {

    @Override
    protected Supplier<Store> newPlace() {
        var place = new MemoryStore.Place();
        return () -> new MemoryStore(place);
    }
}
