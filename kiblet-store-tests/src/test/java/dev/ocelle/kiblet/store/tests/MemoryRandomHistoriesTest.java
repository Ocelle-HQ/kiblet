// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.store.Store;
import java.util.function.Supplier;

class MemoryRandomHistoriesTest extends RandomHistories {

    @Override
    protected Supplier<Store> newPlace() {
        return MemoryStore::new;
    }
}
