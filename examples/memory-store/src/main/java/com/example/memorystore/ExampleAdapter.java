// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreAdapter;
import java.util.Optional;
import java.util.function.Function;
import org.slf4j.LoggerFactory;

/**
 * Offers the memory store under the name {@code example-memory}. The file in {@code META-INF/services} announces this
 * class to the server.
 */
public final class ExampleAdapter implements StoreAdapter {

    @Override
    public String name() {
        return "example-memory";
    }

    /** It has no settings. An adapter with a database reads its address here, for example {@code acme.url}. */
    @Override
    public Store open(Function<String, Optional<String>> settings) {
        LoggerFactory.getLogger(ExampleAdapter.class)
                .warn("The adapter example-memory keeps its data in memory: everything is gone when the server ends.");
        return new ExampleStore(new History());
    }
}
