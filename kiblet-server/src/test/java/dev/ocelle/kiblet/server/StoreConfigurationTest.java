// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

@ExtendWith(OutputCaptureExtension.class)
class StoreConfigurationTest {

    @TempDir
    private Path temp;

    @Test
    void onlyKibletIsABeanAndTheStoreIsClosedAtTheEnd() {
        var database = temp.resolve("kiblet.db");

        try (var context = start(database.toString())) {
            assertEquals(1, context.getBeanNamesForType(Kiblet.class).length);
            assertEquals(0, context.getBeanNamesForType(Store.class).length);
            assertTrue(Files.exists(database));
        }

        // Refused while the server's store is still open.
        SqliteStore.open(database).close();
    }

    @Test
    void aRefusedDatabaseEndsTheStartWithItsMessage(CapturedOutput output) throws Exception {
        var database = Files.writeString(temp.resolve("notes.txt"), "not a database");

        assertThrows(RuntimeException.class, () -> start(database.toString()));

        assertEndsWithReport(output, database.toRealPath() + ": this is not a Kiblet database. It was left as it is.");
        assertFalse(Files.exists(temp.resolve("notes.txt-access.db")), "an access file");
    }

    @Test
    void aNameThatThisComputerCannotUseEndsTheStartWithAMessage(CapturedOutput output) {
        assertThrows(RuntimeException.class, () -> start("kib\0let.db"));

        assertTrue(output.getAll().contains("APPLICATION FAILED TO START"), output.getAll());
        assertTrue(output.getAll().stripTrailing().lines().reduce((first, last) -> last).orElseThrow()
                .contains("cannot use this file name"), output.getAll());
        assertFalse(output.getAll().contains("\tat "), output.getAll());
    }

    /** Such a value can be a secret with two unlucky characters in it. */
    @Test
    void aSettingWithABrokenPlaceholderIsNamedButNotShown(CapturedOutput output) {
        assertThrows(RuntimeException.class, () -> start("made-up-${nothing}-secret"));

        assertEndsWithReport(output, "The storage adapter 'sqlite' cannot open its store: The setting kiblet.database "
                + "has a ${...} in its value that cannot be replaced.");
        assertFalse(output.getAll().contains("made-up"), output.getAll());
    }

    /** A taken port, for example, keeps the explanation of Spring Boot. */
    @Test
    void anotherFailureKeepsItsOwnExplanation() {
        assertNull(new RefusedStartAnalyzer().analyze(new IllegalStateException(new IOException("port in use"))));
    }

    private static void assertEndsWithReport(CapturedOutput output, String message) {
        assertTrue(output.getAll().contains("APPLICATION FAILED TO START"), output.getAll());
        assertTrue(output.getAll().stripTrailing().endsWith(message), output.getAll());
        assertFalse(output.getAll().contains("\tat "), output.getAll());
    }

    private static ConfigurableApplicationContext start(String database) {
        return new SpringApplicationBuilder(KibletServer.class)
                .web(WebApplicationType.NONE)
                .run("--kiblet.database=" + database);
    }
}
