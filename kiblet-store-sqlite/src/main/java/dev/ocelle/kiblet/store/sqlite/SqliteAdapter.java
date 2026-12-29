// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreAdapter;
import java.util.Optional;
import java.util.function.Function;

/** The built-in adapter. The setting {@code kiblet.database} names its file. */
public final class SqliteAdapter implements StoreAdapter {

    @Override
    public String name() {
        return "sqlite";
    }

    /** Throws {@link BadFileName} or {@link DatabaseRefused} if the file cannot be used. */
    @Override
    public Store open(Function<String, Optional<String>> settings) {
        return SqliteStore.open(BadFileName.path(settings.apply("kiblet.database").orElseThrow()));
    }
}
