// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreAdapter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteAdapterTest {

    @TempDir
    private Path temp;

    private final StoreAdapter adapter = ServiceLoader.load(StoreAdapter.class).findFirst().orElseThrow();

    @Test
    void itIsAnnouncedAndNamedSqlite() {
        assertEquals(SqliteAdapter.class, adapter.getClass());
        assertEquals("sqlite", adapter.name());
    }

    @Test
    void itOpensAStoreInTheFileOfTheSetting() {
        var database = temp.resolve("rules.db");

        try (var store = open(database.toString())) {
            assertEquals(Optional.empty(), store.ask(new ProjectId("apple"), view -> view.project()));
            assertTrue(Files.exists(database));
        }
    }

    @Test
    void aFileThatIsNoDatabaseIsRefused() throws Exception {
        var notes = Files.writeString(temp.resolve("notes.txt"), "not a database");

        var refused = assertThrows(DatabaseRefused.class, () -> open(notes.toString()));

        assertEquals(notes.toRealPath() + ": this is not a Kiblet database. It was left as it is.",
                refused.getMessage());
    }

    @Test
    void aNameThatThisComputerCannotUseIsRefused() {
        var refused = assertThrows(BadFileName.class, () -> open("kib\0let.db"));

        assertTrue(refused.getMessage().startsWith("kib\0let.db: this computer cannot use this file name."),
                refused.getMessage());
    }

    private Store open(String database) {
        return adapter.open(name -> Optional.ofNullable(Map.of("kiblet.database", database).get(name)));
    }
}
