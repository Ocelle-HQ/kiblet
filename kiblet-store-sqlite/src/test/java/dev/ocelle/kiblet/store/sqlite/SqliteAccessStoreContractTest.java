// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.store.tests.AccessStoreContract;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.function.Supplier;
import org.junit.jupiter.api.io.TempDir;

class SqliteAccessStoreContractTest extends AccessStoreContract {

    @TempDir
    Path temp;

    @Override
    protected Supplier<AccessStore> newPlace() {
        try {
            var file = java.nio.file.Files.createTempDirectory(temp, "place").resolve("access.db");
            return () -> SqliteAccessStore.open(file, new Files(), SqliteAccessStoreContractTest::withoutSyncing,
                    System::nanoTime);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The race of the shared tests makes some 700 changes. With a disk that needs 5 milliseconds for each sync, they
     * would take longer than its limit. Nothing here depends on syncing; the other tests of this module do sync.
     */
    private static Connection withoutSyncing(Connection real) {
        return new Statements().before((number, sql) -> {
            if (sql.startsWith("BEGIN")) {
                LayoutTest.execute(real, "PRAGMA synchronous = 0");
            }
        }).apply(real);
    }
}
