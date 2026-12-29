// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

@ExtendWith(OutputCaptureExtension.class)
class AccessConfigurationTest {

    @TempDir
    private Path temp;

    private ConfigurableApplicationContext start(String... settings) {
        var all = new ArrayList<>(List.of("--server.address=127.0.0.1", "--server.port=0",
                "--kiblet.database=" + temp.resolve("kiblet.db")));
        all.addAll(List.of(settings));
        return SpringApplication.run(KibletServer.class, all.toArray(String[]::new));
    }

    private static List<String> lines(CapturedOutput output, String part) {
        return output.getAll().lines().filter(line -> line.contains(part)).toList();
    }

    @Test
    void theLogNamesTheFileAndSaysHowToMakeTheOwner(CapturedOutput output) throws Exception {
        var file = temp.resolve("kiblet-access.db");
        try (var context = start()) {
            assertTrue(Files.exists(file));
            assertEquals(1, lines(output, "Access file in use: " + file).size(), output.getAll());
            var warnings = lines(output, "make-owner");
            assertEquals(1, warnings.size(), output.getAll());
            assertTrue(warnings.getFirst().contains(file.toString()) && warnings.getFirst().contains(" WARN "),
                    warnings.getFirst());
            assertTrue(warnings.getFirst().contains("name the file that you used so far in kiblet.access-file"),
                    warnings.getFirst());
            assertEquals(List.of(), lines(output, "chmod"));
            assertEquals(List.of(), lines(output, "security password"));

            context.getBean(AccessStore.class).makeOwner(new OwnerAccount("Test Owner", "made-up hash", Instant.EPOCH));
        }
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r--r--"));
        // Also the other half of ConnectionsTest, to save a start.
        try (var context = start("--server.tomcat.maxConnections=77")) {
            assertEquals(2, lines(output, "Access file in use: ").size());
            assertEquals(1, lines(output, "make-owner").size());
            var open = lines(output, "chmod");
            assertEquals(1, open.size(), output.getAll());
            assertTrue(open.getFirst().contains(" WARN ") && open.getFirst().endsWith("chmod 600 '" + file + "'"),
                    open.getFirst());
            assertEquals(77, ConnectionsTest.in(context));
        }
    }

    @Test
    void aRefusedRulesDatabaseMakesNoAccessFile(CapturedOutput output) throws Exception {
        Files.writeString(temp.resolve("kiblet.db"), "not a database");

        assertRefused(output, "this is not a Kiblet database. It was left as it is.");

        assertFalse(Files.exists(temp.resolve("kiblet-access.db")));
    }

    @Test
    void anUnusableAccessFileStopsTheStart(CapturedOutput output) throws Exception {
        Files.writeString(temp.resolve("notes.txt"), "not a database");

        assertRefused(output, "It was left as it is.", "--kiblet.access-file=" + temp.resolve("notes.txt"));

        assertEquals("not a database", Files.readString(temp.resolve("notes.txt")));
    }

    @Test
    void aDamagedAccessFileStopsTheStart(CapturedOutput output) throws Exception {
        var file = AccessCommandsTest.damaged(temp.resolve("kiblet-access.db"));

        assertRefused(output, file + AccessCommandsTest.DAMAGED);
    }

    /** A source of one project makes the start read the database. Nobody may be told to move the rules away. */
    @Test
    void aDamagedDatabaseIsNotTakenForTheAccessFile(CapturedOutput output) throws Exception {
        var database = temp.resolve("kiblet.db");
        SqliteStore.open(database).close();
        var bytes = Files.readAllBytes(database);
        var page = pageOfTheProjects(database);
        Arrays.fill(bytes, (page - 1) * 4096, page * 4096, (byte) 0xFF);
        Files.write(database, bytes);

        assertRefused(output, "(database disk image is malformed)", "--kiblet.sources[0].name=team",
                "--kiblet.sources[0].address=" + temp, "--kiblet.sources[0].branch=main",
                "--kiblet.sources[0].folder=docs", "--kiblet.sources[0].project=demo");

        assertEquals(List.of(), lines(output, "move it away"));
        assertFalse(Files.exists(temp.resolve("kiblet-access.db")));
    }

    @Test
    void aBrokenPlaceholderIsNamedButNotShown(CapturedOutput output) {
        assertRefused(output, "One of the settings kiblet.access-file and kiblet.database has a ${...} in its value "
                + "that cannot be replaced.", "--kiblet.access-file=made-up-${nothing}");

        assertEquals(List.of(), lines(output, "made-up"));
    }

    @Test
    void aWrongOriginStopsTheStart(CapturedOutput output) {
        assertRefused(output, "all in small letters, and nothing after them.", "--kiblet.origins=*");
    }

    @Test
    void aWrongProxyStopsTheStart(CapturedOutput output) {
        assertRefused(output, "or a network of them, for example 192.0.2.0/24.", "--kiblet.proxies=10.1/16");
    }

    /** Each of them would put what a visitor wrote in the place of its address. */
    @ParameterizedTest
    @ValueSource(strings = {"--server.tomcat.remoteip.remote-ip-header=X-Forwarded-For",
            "--server.tomcat.remoteip.remoteIpHeader=X-Forwarded-For",
            "--server.tomcat.remoteip.protocol-header=X-Forwarded-Proto", "--server.forward-headers-strategy=native",
            "--server.forward-headers-strategy=FRAMEWORK", "--server.forward-headers-strategy="})
    void anotherReaderOfForwardedAddressesStopsTheStart(String setting, CapturedOutput output) {
        assertRefused(output, "Name your proxies in kiblet.proxies instead.", setting);
    }

    /** One connection of it carries 100 requests, and the memory is counted for one each. */
    @ParameterizedTest
    @ValueSource(strings = {"--server.http2.enabled=true", "--server.http2.enabled=on"})
    void http2StopsTheStart(String setting, CapturedOutput output) {
        assertRefused(output, "Kiblet cannot be started with server.http2.enabled. A proxy before it can speak HTTP/2 "
                + "to the outside.", setting);
    }

    /** The value can be a secret, so it is not shown. */
    @ParameterizedTest
    @ValueSource(strings = {"server.tomcat.remoteip.remote-ip-header", "server.tomcat.remoteip.protocol-header"})
    void aBrokenPlaceholderInASettingOfTomcatIsNamedButNotShown(String setting, CapturedOutput output) {
        assertRefused(output, "The setting " + setting + " has a ${...} in its value that cannot be replaced.",
                "--" + setting + "=made-up-${nothing}");

        assertEquals(List.of(), lines(output, "made-up"));
    }

    @Test
    void aBrokenPlaceholderWithoutANameIsNotShownEither(CapturedOutput output) {
        assertRefused(output, "A setting has a ${...} in its value that cannot be replaced.",
                "--server.port=made-up-${nothing}");

        assertEquals(List.of(), lines(output, "made-up"));
    }

    private static int pageOfTheProjects(Path database) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var found = connection.createStatement().executeQuery(
                        "SELECT rootpage FROM sqlite_schema WHERE name = 'project_entry_by_project'")) {
            return found.getInt(1);
        }
    }

    private void assertRefused(CapturedOutput output, String lastWords, String... settings) {
        assertThrows(RuntimeException.class, () -> start(settings).close());

        assertTrue(output.getAll().contains("APPLICATION FAILED TO START"), output.getAll());
        assertTrue(output.getAll().stripTrailing().endsWith(lastWords), output.getAll());
        assertEquals(List.of(), lines(output, "\tat "));
    }
}
