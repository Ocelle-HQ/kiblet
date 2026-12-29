// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.store.sqlite.BadFileName;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.env.MockEnvironment;

class AccessFileTest {

    /** Relative names count from the folder where the server is started. */
    @ParameterizedTest
    @CsvSource({
        "kiblet.db, kiblet-access.db",
        "prod.db, prod-access.db",
        "rules, rules-access.db",
        "rules.db.old, rules.db.old-access.db",
        "data/prod.db, data/prod-access.db",
        "/srv/my.db/prod.db, /srv/my.db/prod-access.db"})
    void theDefaultIsMadeFromTheNameOfTheDatabase(String database, String expected) {
        assertEquals(Path.of(expected).toAbsolutePath(),
                AccessFile.path(new MockEnvironment().withProperty("kiblet.database", database)));
    }

    @Test
    void aSetValueIsTaken() {
        var settings = new MockEnvironment().withProperty("kiblet.database", "/srv/prod.db");

        assertEquals(Path.of("/etc/own.file"),
                AccessFile.path(settings.withProperty("kiblet.access-file", "/etc/own.file")));
        // As an environment variable that is there but empty.
        assertEquals(Path.of("/srv/prod-access.db"),
                AccessFile.path(settings.withProperty("kiblet.access-file", "")));
    }

    @Test
    void aNameThatThisComputerCannotUseIsRefused() {
        var settings = new MockEnvironment().withProperty("kiblet.database", "kiblet.db")
                .withProperty("kiblet.access-file", "a\0b");

        assertThrows(BadFileName.class, () -> AccessFile.path(settings));
    }

    /** The server refuses it too. */
    @Test
    void anEmptyNameOfTheDatabaseIsRefused() {
        var settings = new MockEnvironment().withProperty("kiblet.database", "");

        assertThrows(BadFileName.class, () -> AccessFile.path(settings));
    }
}
