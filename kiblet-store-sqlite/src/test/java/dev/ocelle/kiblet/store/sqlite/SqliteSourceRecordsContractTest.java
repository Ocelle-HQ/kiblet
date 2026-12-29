// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.SourceRecordsContract;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.function.Supplier;
import org.junit.jupiter.api.io.TempDir;

class SqliteSourceRecordsContractTest extends SourceRecordsContract {

    @TempDir
    Path temp;

    @Override
    protected Supplier<Store> newPlace() {
        try {
            var database = java.nio.file.Files.createTempDirectory(temp, "place").resolve("kiblet.db");
            return () -> SqliteStore.open(database);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
