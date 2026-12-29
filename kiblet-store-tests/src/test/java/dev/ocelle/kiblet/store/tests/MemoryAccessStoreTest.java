// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.access.AccessStore;
import java.util.function.Supplier;

class MemoryAccessStoreTest extends AccessStoreContract {

    @Override
    protected Supplier<AccessStore> newPlace() {
        var place = new MemoryAccessStore.Place();
        return () -> new MemoryAccessStore(place);
    }
}
