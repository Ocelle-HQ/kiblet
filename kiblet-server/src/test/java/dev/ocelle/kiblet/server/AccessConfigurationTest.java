// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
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
    void theLogNamesTheFileAndSaysHowToMakeTheOwner(CapturedOutput output) {
        var file = temp.resolve("kiblet-access.db");
        try (var context = start()) {
            assertTrue(Files.exists(file));
            assertEquals(1, lines(output, "Access file in use: " + file).size(), output.getAll());
            var warnings = lines(output, "make-owner");
            assertEquals(1, warnings.size(), output.getAll());
            assertTrue(warnings.getFirst().contains(file.toString()) && warnings.getFirst().contains(" WARN "),
                    warnings.getFirst());
            assertEquals(List.of(), lines(output, "security password"));

            context.getBean(AccessStore.class).makeOwner(new OwnerAccount("Test Owner", "made-up hash", Instant.EPOCH));
        }
        // Also the other half of ConnectionsTest, to save a start.
        try (var context = start("--server.tomcat.maxConnections=77")) {
            assertEquals(2, lines(output, "Access file in use: ").size());
            assertEquals(1, lines(output, "make-owner").size());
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

    private void assertRefused(CapturedOutput output, String lastWords, String... settings) {
        assertThrows(RuntimeException.class, () -> start(settings).close());

        assertTrue(output.getAll().contains("APPLICATION FAILED TO START"), output.getAll());
        assertTrue(output.getAll().stripTrailing().endsWith(lastWords), output.getAll());
        assertEquals(List.of(), lines(output, "\tat "));
    }
}
