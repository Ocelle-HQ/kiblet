// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.RandomHistories;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.extension.AnnotatedElementContext;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.io.TempDirFactory;

class SqliteRandomHistoriesTest extends RandomHistories {

    @TempDir(factory = InMemory.class)
    Path temp;

    private final ThreadLocal<SearchTwins> twins = new ThreadLocal<>();
    private final ThreadLocal<SqliteStore> opened = new ThreadLocal<>();

    /** issue 28: the index finds what a search through all versions finds, and is what it would be if made again. */
    @Override
    protected void afterStep(List<Entry> history, boolean isLast) {
        if (twins.get() == null) {
            twins.set(new SearchTwins(place().resolve("kiblet.db"), opened.get()));
        }
        twins.get().follow(history, isLast);
        if (isLast) {
            try {
                twins.get().end();
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            } finally {
                twins.remove();
            }
        }
    }

    /** One database for each thread at a time: together those of a long run would fill the memory. */
    @Override
    protected Supplier<Store> newPlace() {
        var place = emptied();
        return () -> {
            opened.set(SqliteStore.open(place.resolve("kiblet.db")));
            return opened.get();
        };
    }

    private Path place() {
        return temp.resolve(Thread.currentThread().getName());
    }

    private Path emptied() {
        var place = place();
        try {
            Files.createDirectories(place);
            try (var files = Files.list(place)) {
                for (var file : files.toList()) {
                    Files.delete(file);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return place;
    }

    /** These tests do not ask what survives a power cut, so they need no real disk. */
    static final class InMemory implements TempDirFactory {

        private static final Path SHARED_MEMORY = Path.of("/dev/shm");

        @Override
        public Path createTempDirectory(AnnotatedElementContext element, ExtensionContext context)
                throws IOException {
            return Files.isWritable(SHARED_MEMORY)
                    ? Files.createTempDirectory(SHARED_MEMORY, "kiblet") : Files.createTempDirectory("kiblet");
        }
    }
}
