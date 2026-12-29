// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.server.PackagedServer.Check;
import dev.ocelle.kiblet.server.PackagedServer.Ended;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/** The unchanged server file with adapters from outside. {@link StoreAdaptersTest} has the other mistakes. */
@Execution(ExecutionMode.CONCURRENT)
class AdapterJarTest {

    private static final String ACME = "com.example.acme.AcmeAdapter";
    private static final String NAMED_ACME = "return \"acme\";";
    private static final String SECRET = "made-up-secret";
    private static final String LEAVES_A_THREAD = """
            Thread.ofPlatform().daemon(false).start(() -> {
                while (true) { java.util.concurrent.locks.LockSupport.park(); }
            });
            """;
    private static final Check ANSWERS = port -> {
        try (var socket = new Socket(Proxy.NO_PROXY)) {
            socket.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 5000);
        }
    };

    private static String before;

    @TempDir
    private Path temp;

    @BeforeAll
    static void rememberTheServerFile() throws Exception {
        before = checksum();
    }

    @AfterAll
    static void allUsedTheSameServerFile() throws Exception {
        assertEquals(before, checksum());
    }

    private static String checksum() throws Exception {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(PackagedServer.JAR)));
    }

    @Test
    void byDefaultItIsSqlite() throws Exception {
        var place = new Place();

        assertUses("sqlite", place.starts(Map.of()));

        assertTrue(Files.exists(place.database));
    }

    @Test
    void aJarAloneChangesNothing() throws Exception {
        var place = new Place();
        acme().writeTo(place.adapters.resolve("acme.jar"));

        assertUses("sqlite", place.starts(Map.of("KIBLET_ADAPTERS", "adapters")));

        assertTrue(Files.exists(place.database));
        assertFalse(Files.exists(place.marks));
    }

    @Test
    void aNameWithoutItsJarIsRefused() throws Exception {
        var place = new Place();

        var output = place.refused(Map.of("KIBLET_ADAPTERS", "adapters", "KIBLET_STORE", "acme"));

        assertTrue(output.endsWith("kiblet.store names the storage adapter 'acme', but there is none with this name. "
                + "There is: sqlite. kiblet.adapters gives the folder with adapter jars; it is 'adapters'."), output);
        // The secret is there in every start, see Place.
        assertFalse(output.contains(SECRET), output);
    }

    @Test
    void theNamedAdapterIsUsed() throws Exception {
        var place = new Place();
        acme().writeTo(place.adapters.resolve("acme.jar"));

        var output = place.starts(Map.of(), "--kiblet.adapters=adapters", "--kiblet.store=acme");

        assertUses("acme", output);
        assertFalse(output.contains(SECRET), output);
        assertEquals(List.of("opened with " + SECRET, "closed"), Files.readAllLines(place.marks));
        assertFalse(Files.exists(place.database));
        assertTrue(Files.exists(place.accessFile), "with every adapter, the access file is in this folder");
    }

    @Test
    void withoutTheFolderSettingNoJarIsLoaded() throws Exception {
        var place = new Place();
        acme().writeTo(place.adapters.resolve("acme.jar"));

        var output = place.refused(Map.of("KIBLET_STORE", "acme"));

        assertTrue(output.endsWith("There is: sqlite. kiblet.adapters gives the folder with adapter jars; it is not "
                + "set."), output);
    }

    /** With its settings the server could not start, because no machine has this address. */
    @Test
    void aJarCannotChangeTheServer() throws Exception {
        var place = new Place();
        var properties = "kiblet.store=acme\nserver.address=192.0.2.1\n";
        StoreAdaptersTest.withAChangedProjectId(new AdapterJar(temp))
                .source("com.example.acme.Uninvited", """
                        @org.springframework.boot.autoconfigure.AutoConfiguration
                        public class Uninvited {
                            public Uninvited() { throw new IllegalStateException("uninvited"); }
                        }
                        """)
                .file("META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports",
                        "com.example.acme.Uninvited")
                .file("application.properties", properties)
                .file("config/application.properties", properties)
                .file("application.yaml", "kiblet:\n  store: acme\nserver:\n  address: 192.0.2.1\n")
                .writeTo(place.adapters.resolve("acme.jar"));

        assertUses("sqlite", place.starts(Map.of("KIBLET_ADAPTERS", "adapters")));

        assertFalse(Files.exists(place.marks));
    }

    @Test
    void aThreadDoesNotKeepAFailedServerAlive() throws Exception {
        var place = new Place();
        new AdapterJar(temp).adapter(ACME, NAMED_ACME, LEAVES_A_THREAD + AdapterJar.OPENS)
                .writeTo(place.adapters.resolve("acme.jar"));

        try (var taken = new ServerSocket(0)) {
            var ended = place.run(Map.of("KIBLET_ADAPTERS", "adapters", "KIBLET_STORE", "acme"),
                    "--server.port=" + taken.getLocalPort());

            assertEquals(1, ended.code(), ended.output());
            assertTrue(ended.output().contains("was already in use"), ended.output());
        }
        assertEquals(List.of("opened with " + SECRET, "closed"), Files.readAllLines(place.marks));
    }

    /** The memory is not used up here: the test only throws what Java would throw. */
    @Test
    void aThreadThatDiesWithoutMemoryEndsTheServerSoThatItIsStartedAgain() throws Exception {
        var place = new Place();
        new AdapterJar(temp).adapter(ACME, NAMED_ACME, """
                Thread.ofPlatform().start(() -> { throw new OutOfMemoryError("made up"); });
                """ + LEAVES_A_THREAD + AdapterJar.OPENS).writeTo(place.adapters.resolve("acme.jar"));

        var ended = place.run(Map.of("KIBLET_ADAPTERS", "adapters", "KIBLET_STORE", "acme"), "--server.port=0");

        assertEquals(1, ended.code(), ended.output());
        assertTrue(ended.output().contains("Java has too little memory, and a thread of the server died."),
                ended.output());
    }

    /** It serves one request, and the others go on. */
    @Test
    void aVirtualThreadThatDiesWithoutMemoryEndsNothingElse() throws Exception {
        var place = new Place();
        new AdapterJar(temp).adapter(ACME, NAMED_ACME, """
                try {
                    Thread.ofVirtual().start(() -> { throw new OutOfMemoryError("made up"); }).join();
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                """ + AdapterJar.OPENS).writeTo(place.adapters.resolve("acme.jar"));

        assertUses("acme", place.starts(Map.of("KIBLET_ADAPTERS", "adapters", "KIBLET_STORE", "acme")));
    }

    @Test
    void backupReadsNeitherSetting() throws Exception {
        var place = new Place();
        SqliteStore.open(place.database).close();

        var backup = place.run(Map.of("KIBLET_STORE", "unknown", "KIBLET_ADAPTERS", "no-such-folder"),
                "backup", "kiblet.db", "monday.kiblet.gz");

        assertEquals(new Ended(0, "Backup made: monday.kiblet.gz" + System.lineSeparator()), backup);
    }

    private AdapterJar acme() throws IOException {
        return new AdapterJar(temp).adapter(ACME, NAMED_ACME, AdapterJar.OPENS);
    }

    private static void assertUses(String name, String output) {
        var lines = output.lines().filter(line -> line.contains("Storage adapter in use")).toList();
        assertEquals(1, lines.size(), output);
        assertTrue(lines.getFirst().endsWith(": Storage adapter in use: " + name), output);
    }

    /** A working folder of its own with an empty folder "adapters". Every start gets the adapter's own settings. */
    private final class Place {

        private final Path folder = Files.createTempDirectory(temp, "server").toRealPath();
        private final Path adapters = Files.createDirectory(folder.resolve("adapters"));
        private final Path database = folder.resolve("kiblet.db");
        private final Path accessFile = folder.resolve("kiblet-access.db");
        private final Path marks = folder.resolve("marks.txt");

        private Place() throws IOException {}

        /** Starts and stops the server, and returns its output. */
        private String starts(Map<String, String> environment, String... arguments) throws Exception {
            return new PackagedServer(temp).whileRunning(folder, withOwn(environment), List.of(arguments), ANSWERS);
        }

        /** Returns the output of a start that ends with 1 and opens nothing. */
        private String refused(Map<String, String> environment) throws Exception {
            var ended = run(environment, "--server.port=0");
            assertEquals(1, ended.code(), ended.output());
            assertFalse(ended.output().contains("\tat "), ended.output());
            assertFalse(Files.exists(database), "a rules database");
            assertFalse(Files.exists(accessFile), "an access file");
            assertFalse(Files.exists(marks), "a store was opened");
            return ended.output().stripTrailing();
        }

        private Ended run(Map<String, String> environment, String... arguments) throws Exception {
            return new PackagedServer(temp).run(folder, withOwn(environment), arguments);
        }

        private Map<String, String> withOwn(Map<String, String> environment) {
            var all = new HashMap<>(environment);
            all.put("ACME_MARKS", marks.toString());
            all.put("ACME_PASSWORD", SECRET);
            return all;
        }
    }
}
