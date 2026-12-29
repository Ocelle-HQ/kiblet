// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

/** The unchanged server file with adapters from outside. {@link StoreAdaptersTest} has the other mistakes. */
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

    @TempDir
    private Path temp;

    /** Four at a time. The last one compares the server file with what it was before the first. */
    @TestFactory
    List<DynamicTest> theServerFile() throws Exception {
        var cases = new LinkedHashMap<String, Executable>();
        cases.put("no jar, no store setting: SQLite", this::byDefaultItIsSqlite);
        cases.put("jar, no store setting: SQLite", this::aJarAloneChangesNothing);
        cases.put("no jar, store setting: refused", this::aNameWithoutItsJarIsRefused);
        cases.put("jar and store setting: the outside adapter", this::theNamedAdapterIsUsed);
        cases.put("one adapter in two jars: refused", this::oneAdapterInTwoJarsIsRefused);
        cases.put("jar in the usual place, no folder setting: refused", this::withoutTheFolderSettingNoJarIsLoaded);
        cases.put("a jar with settings, Spring parts and a changed class", this::aJarCannotChangeTheServer);
        cases.put("an adapter that leaves a thread and does not open", this::aThreadDoesNotKeepARefusedServerAlive);
        cases.put("an adapter that leaves a thread, and a port in use", this::aThreadDoesNotKeepAFailedServerAlive);
        cases.put("backup reads neither setting", this::backupReadsNeitherSetting);

        var before = checksum();
        var tests = new ArrayList<DynamicTest>();
        try (var threads = Executors.newFixedThreadPool(4)) {
            cases.forEach((name, test) -> {
                var result = threads.submit(() -> run(test));
                tests.add(dynamicTest(name, () -> {
                    var failure = result.get();
                    if (failure != null) {
                        throw failure;
                    }
                }));
            });
        }
        tests.add(dynamicTest("all used the same server file", () -> assertEquals(before, checksum())));
        return tests;
    }

    private static Throwable run(Executable test) {
        try {
            test.execute();
            return null;
        } catch (Throwable failure) {
            return failure;
        }
    }

    private static String checksum() throws Exception {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(PackagedServer.JAR)));
    }

    private void byDefaultItIsSqlite() throws Exception {
        var place = new Place();

        assertUses("sqlite", place.starts(Map.of()));

        assertTrue(Files.exists(place.database));
    }

    private void aJarAloneChangesNothing() throws Exception {
        var place = new Place();
        acme().writeTo(place.adapters.resolve("acme.jar"));

        assertUses("sqlite", place.starts(Map.of("KIBLET_ADAPTERS", "adapters")));

        assertTrue(Files.exists(place.database));
        assertFalse(Files.exists(place.marks));
    }

    private void aNameWithoutItsJarIsRefused() throws Exception {
        var place = new Place();

        var output = place.refused(Map.of("KIBLET_ADAPTERS", "adapters", "KIBLET_STORE", "acme"));

        assertTrue(output.endsWith("kiblet.store names the storage adapter 'acme', but there is none with this name. "
                + "There is: sqlite. kiblet.adapters gives the folder with adapter jars; it is 'adapters'."), output);
        // The secret is there in every start, see Place.
        assertFalse(output.contains(SECRET), output);
    }

    private void theNamedAdapterIsUsed() throws Exception {
        var place = new Place();
        acme().writeTo(place.adapters.resolve("acme.jar"));

        var output = place.starts(Map.of(), "--kiblet.adapters=adapters", "--kiblet.store=acme");

        assertUses("acme", output);
        assertFalse(output.contains(SECRET), output);
        assertEquals(List.of("opened with " + SECRET, "closed"), Files.readAllLines(place.marks));
        assertFalse(Files.exists(place.database));
    }

    private void oneAdapterInTwoJarsIsRefused() throws Exception {
        var place = new Place();
        var first = acme().writeTo(place.adapters.resolve("acme-1.jar"));
        var second = Files.copy(first, place.adapters.resolve("acme-2.jar"));

        var output = place.refused(Map.of("KIBLET_ADAPTERS", "adapters"));

        assertTrue(output.endsWith("More than one storage adapter has the name 'acme': " + ACME + " in " + first
                + " and " + ACME + " in " + second + "."), output);
    }

    private void withoutTheFolderSettingNoJarIsLoaded() throws Exception {
        var place = new Place();
        acme().writeTo(place.adapters.resolve("acme.jar"));

        var output = place.refused(Map.of("KIBLET_STORE", "acme"));

        assertTrue(output.endsWith("There is: sqlite. kiblet.adapters gives the folder with adapter jars; it is not "
                + "set."), output);
    }

    /** With its settings the server could not start, because no machine has this address. */
    private void aJarCannotChangeTheServer() throws Exception {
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

    private void aThreadDoesNotKeepARefusedServerAlive() throws Exception {
        var place = new Place();
        new AdapterJar(temp)
                .adapter(ACME, NAMED_ACME, LEAVES_A_THREAD + "throw new IllegalStateException(\"no connection\");")
                .writeTo(place.adapters.resolve("acme.jar"));

        var output = place.refused(Map.of("KIBLET_ADAPTERS", "adapters", "KIBLET_STORE", "acme"));

        assertTrue(output.endsWith("The storage adapter 'acme' cannot open its store: "
                + "java.lang.IllegalStateException: no connection"), output);
    }

    /** Here the adapter is fine and the start fails later. */
    private void aThreadDoesNotKeepAFailedServerAlive() throws Exception {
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

    private void backupReadsNeitherSetting() throws Exception {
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
