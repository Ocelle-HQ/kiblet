// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandsTest {

    private static final String USAGE_LINES = """
            java -jar kiblet-server.jar
            java -jar kiblet-server.jar backup <database> <backup>
            java -jar kiblet-server.jar restore <backup> <database>
            java -jar kiblet-server.jar make-owner
            java -jar kiblet-server.jar new-password""";

    @TempDir
    private Path temp;

    @Test
    void onlyNoArgumentOrAnOptionStartsTheServer() {
        assertTrue(KibletServer.startsServer(new String[0]));
        assertTrue(KibletServer.startsServer(new String[] {"--server.port=0"}));
        assertFalse(KibletServer.startsServer(new String[] {"backup"}));
        assertFalse(KibletServer.startsServer(new String[] {"bakup"}));
    }

    @Test
    void aBackupIsMadeAndRestored() {
        var database = databaseWithAProject();
        var backup = temp.resolve("monday.kiblet.gz");

        var made = run("backup", database.toString(), backup.toString());
        assertEquals(0, made.code(), made.errors());
        assertEquals(List.of("Backup made: " + backup), made.out().lines().toList());

        var copy = temp.resolve("restored.db");
        var restored = run("restore", backup.toString(), copy.toString());
        assertEquals(0, restored.code(), restored.errors());
        assertTrue(Files.exists(copy));
        assertEquals(List.of(
                "Restored: " + copy,
                "The last change in it was made at 2026-01-05T09:30:00Z (UTC).",
                "Everything after this backup is undone. Rules that were withdrawn or replaced can be in force again,"
                        + " exceptions that were taken back or had ended can count again, and projects can be public or"
                        + " private as they were then. Check all of this before anyone uses them."),
                restored.out().lines().toList());
    }

    @Test
    void aRestoreOfAnEmptyDatabaseSaysThatThereIsNoChange() {
        var database = temp.resolve("kiblet.db");
        SqliteStore.open(database).close();
        var backup = temp.resolve("empty.kiblet.gz");
        assertEquals(0, run("backup", database.toString(), backup.toString()).code());

        var restored = run("restore", backup.toString(), temp.resolve("restored.db").toString());

        assertEquals(0, restored.code(), restored.errors());
        assertTrue(restored.out().contains("There is no change in it yet."), restored.out());
        assertTrue(restored.out().contains("is undone"), restored.out());
    }

    @Test
    void aRefusedBackupIsOneLineAndExit1() {
        var missing = temp.resolve("kiblet.db");

        var result = run("backup", missing.toString(), temp.resolve("b.gz").toString());

        assertEquals(1, result.code());
        assertEquals(List.of(missing + ": there is no database here. Nothing was made."),
                result.errors().lines().toList());
        assertEquals("", result.out());
    }

    @Test
    void aRefusedRestoreIsOneLineAndExit1() {
        var missing = temp.resolve("none.kiblet.gz");

        var result = run("restore", missing.toString(), temp.resolve("kiblet.db").toString());

        assertEquals(1, result.code());
        assertEquals(List.of(missing + ": there is no such file."), result.errors().lines().toList());
    }

    /** As with an accented letter under a character set that does not have it. */
    @Test
    void aNameThatThisComputerCannotUseIsOneLineAndExit1() {
        var result = run("backup", "kib\0let.db", temp.resolve("b.gz").toString());

        assertEquals(1, result.code());
        assertEquals(1, result.errors().lines().count(), result.errors());
        assertTrue(result.errors().contains("cannot use this file name"), result.errors());
    }

    @Test
    void wrongUseIsExit2AndTheFiveCalls() {
        var database = temp.resolve("kiblet.db");

        for (var args : List.of(
                new String[] {"bakup", database.toString(), "b.gz"},
                new String[] {"backup", database.toString()},
                new String[] {"restore", "a", "b", "c"},
                new String[] {"help"})) {
            var result = run(args);

            assertEquals(2, result.code(), String.join(" ", args));
            assertEquals(USAGE_LINES.lines().toList(), result.errors().lines().toList());
        }
        assertFalse(Files.exists(database));
    }

    private Path databaseWithAProject() {
        var database = temp.resolve("kiblet.db");
        try (var store = SqliteStore.open(database)) {
            var kiblet = new Kiblet(store, InstantSource.fixed(Instant.parse("2026-01-05T09:30:00Z")),
                    UUID::randomUUID);
            kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON))
                    .makeProject(new ProjectId("demo"), "Demo", Set.of());
        }
        return database;
    }

    private record Result(int code, String out, String errors) {}

    private static Result run(String... args) {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        var code = Commands.ofThisComputer().run(args, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Result(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }
}
