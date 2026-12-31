// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.server.PackagedServer.Ended;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import dev.ocelle.kiblet.store.sqlite.SqliteAccessStore;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import dev.ocelle.kiblet.store.tests.Keys;
import java.io.IOException;
import java.net.ConnectException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Proxy;
import java.net.Socket;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

@Execution(ExecutionMode.CONCURRENT)
class PackagedJarTest {

    private static final Duration REQUEST_LIMIT = Duration.ofSeconds(30);

    @TempDir
    private Path temp;

    /**
     * With one processor only for the second part, which saves a start. For the same reason the charters are here too:
     * without their settings, there is no thread and no client for them (issue 24, criterion 1).
     */
    @Test
    void byDefaultOnlyLoopbackAnswersAndALockedAccessFileDoesNotHoldUpOthers() throws Exception {
        List<InetAddress> others = otherAddresses();

        var options = "-XX:ActiveProcessorCount=1 " + PackagedCharterTest.LOG_CLASSES;
        var log = new PackagedServer(temp).withProcess(temp, Map.of("JAVA_TOOL_OPTIONS", options),
                List.of("--kiblet.database=" + temp.resolve("kiblet.db")), (port, server) -> {
            assertHealthUp(InetAddress.getByName("127.0.0.1"), port);
            for (InetAddress other : others) {
                assertThrows(
                        ConnectException.class,
                        () -> connect(other, port),
                        "the server must refuse a connection on " + other.getHostAddress());
            }
            // Still alive, so the refusals did not come from a server that had ended.
            assertHealthUp(InetAddress.getByName("127.0.0.1"), port);

            aLockedAccessFileDoesNotHoldUpOthers(port);

            assertFalse(PackagedCharterTest.hasFollower(server), "a thread for charters");
            assertFalse(PackagedCharterTest.hasHttpClient(temp), "a client for charters");
        });
        // Each class for charters has this word in its name, and a log line shows the name of its class.
        assertFalse(log.contains("Charter"), log);
    }

    // Shows that the refusal above means something: the same connect reaches this address.
    @Test
    void aNamedAddressAnswers() throws Exception {
        InetAddress other = otherAddresses().getFirst();

        withServer(List.of("--server.address=" + other.getHostAddress()), port -> {
            connect(other, port);
            assertHealthUp(other, port);
        });
    }

    /**
     * SQLite waits in native code, and a virtual thread that does so keeps its processor. Without the remedy in
     * {@link KibletServer}, one such request would stop every other one on a computer with one processor.
     */
    private void aLockedAccessFileDoesNotHoldUpOthers(int port) throws Exception {
        var waiting = new ArrayList<Socket>();
        try (var other = DriverManager.getConnection("jdbc:sqlite:" + temp.resolve("kiblet-access.db"));
                var lock = other.createStatement()) {
            lock.execute("BEGIN EXCLUSIVE");
            // Each waits 10 seconds, so without the remedy the stranger comes after its limit.
            for (var i = 0; i < 5; i++) {
                waiting.add(ask(port, "/agents/test", "Bearer kiblet_key_made-up"));
            }
            try (var stranger = ask(port, "/agents/test", "Bearer made-up")) {
                assertEquals('H', stranger.getInputStream().read());
            }
            lock.execute("ROLLBACK");
        } finally {
            for (var socket : waiting) {
                socket.close();
            }
        }
    }

    private static Socket ask(int port, String address, String authorization) throws IOException {
        var socket = new Socket(Proxy.NO_PROXY);
        socket.connect(new InetSocketAddress("127.0.0.1", port), (int) REQUEST_LIMIT.toMillis());
        socket.setSoTimeout((int) REQUEST_LIMIT.toMillis());
        socket.getOutputStream().write(("GET " + address + " HTTP/1.1\r\nHost: 127.0.0.1\r\nAuthorization: "
                + authorization + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        return socket;
    }

    /** The machine's addresses besides loopback and link-local, IPv4 first. */
    private static List<InetAddress> otherAddresses() throws IOException {
        List<InetAddress> addresses = new ArrayList<>();
        for (NetworkInterface network : NetworkInterface.networkInterfaces().toList()) {
            if (network.isUp() && !network.isLoopback()) {
                for (InetAddress address : network.inetAddresses().toList()) {
                    if (!address.isLoopbackAddress()
                            && !address.isLinkLocalAddress()
                            && !address.isMulticastAddress()) {
                        // Drops the IPv6 scope name, which does not fit into a URI.
                        addresses.add(InetAddress.getByAddress(address.getAddress()));
                    }
                }
            }
        }
        assertFalse(addresses.isEmpty(), "this test needs a network address besides loopback");
        addresses.sort(Comparator.comparing(address -> !(address instanceof Inet4Address)));
        return addresses;
    }

    private static void connect(InetAddress address, int port) throws IOException {
        try (Socket socket = new Socket(Proxy.NO_PROXY)) {
            socket.connect(new InetSocketAddress(address, port), (int) REQUEST_LIMIT.toMillis());
        }
    }

    static void assertHealthUp(InetAddress address, int port)
            throws IOException, InterruptedException, URISyntaxException {
        URI uri = new URI("http", null, address.getHostAddress(), port, "/actuator/health", null, null);
        try (HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(REQUEST_LIMIT).build();
            long deadline = System.nanoTime() + PackagedServer.START_LIMIT.toNanos();
            HttpResponse<String> response = client.send(request, BodyHandlers.ofString());
            // Tomcat logs its port before the application is ready, and until then health is 503.
            while (response.statusCode() == 503 && System.nanoTime() < deadline) {
                Thread.sleep(100);
                response = client.send(request, BodyHandlers.ofString());
            }
            assertEquals(200, response.statusCode(), uri + " " + response.body());
            assertTrue(response.body().contains("\"status\":\"UP\""), response.body());
        }
    }

    /**
     * The walk of an operator, from an empty folder: the default database, a second server, backup, restore. No
     * program can add rules to a server yet, so for the second backup this test is the program that writes. That
     * backup then brings no owner, sign-in or key to another folder.
     */
    @Test
    void anOperatorStartsBacksUpAndRestores() throws Exception {
        Path old = Files.createDirectory(temp.resolve("old kiblet")).toRealPath();
        Path fresh = Files.createDirectory(temp.resolve("new kiblet")).toRealPath();
        Path database = old.resolve("kiblet.db");

        withServer(old, List.of(), port -> {
            assertHealthUp(InetAddress.getByName("127.0.0.1"), port);
            assertTrue(Files.exists(database), "the default database");

            Ended second = run(old, "--server.port=0");
            assertNotEquals(0, second.code(), second.output());
            assertTrue(second.output().stripTrailing().endsWith(
                    database + ": another Kiblet server or a restore is using this database."
                            + " Stop that server, or wait for the restore."),
                    second.output());
            assertFalse(second.output().contains("\tat "), second.output());

            Ended backup = run(old, "backup", "kiblet.db", "monday.kiblet.gz");
            assertEquals(0, backup.code(), backup.output());
            assertEquals(List.of("Backup made: monday.kiblet.gz"), backup.output().lines().toList());
        });

        Secret key = Secrets.newKey();
        Secret signIn = Secrets.newSignIn();
        addOwner(old.resolve("kiblet-access.db"), key, signIn);
        Known before = backUpDuringWrites(old, "tuesday.kiblet.gz");

        Ended restore = run(old, "restore", "tuesday.kiblet.gz", fresh.resolve("kiblet.db").toString());
        assertEquals(0, restore.code(), restore.output());
        assertTrue(restore.output().contains("The last change in it was made at "), restore.output());
        assertFalse(restore.output().contains("WARNING"), restore.output());

        String log = new PackagedServer(temp).whileRunning(fresh, Map.of(), List.of(), port -> {
            assertHealthUp(InetAddress.getByName("127.0.0.1"), port);
            assertRefused(port, "/agents/demo-0", key);
            assertRefused(port, "/owner/projects", signIn);
        });
        assertTrue(log.contains("there is no owner account yet"), log);

        Known after = ask(fresh.resolve("kiblet.db"));
        assertEquals(before.rules(), after.rules());
        assertEquals(1, after.rules().size());
        // Writes before and after the moment of the backup: it was made while the writer was at work.
        assertTrue(after.history().size() > 2, "no write before the backup");
        assertTrue(after.history().size() < before.history().size(), "no write after the backup");
        assertEquals(before.history().subList(0, after.history().size()), after.history());
    }

    private static void addOwner(Path file, Secret key, Secret signIn) {
        Instant now = Instant.now();
        Instant end = now.plus(Duration.ofDays(1));
        SqliteAccessStore access = SqliteAccessStore.open(file);
        assertTrue(access.makeOwner(new OwnerAccount("Robin Example", "made-up hash", now)));
        assertTrue(access.addSignIn(new SignIn(UUID.randomUUID(), Secrets.fingerprint(signIn), "Test app", now, end,
                Optional.empty()), "made-up hash"));
        Keys.add(access, new AgentKey(UUID.randomUUID(), Secrets.fingerprint(key), new ProjectId("demo-0"), "Agent",
                now, end, Optional.empty()));
    }

    private static void assertRefused(int port, String address, Secret secret) throws IOException {
        try (Socket socket = ask(port, address, "Bearer " + secret.text())) {
            assertEquals("HTTP/1.1 401 ", new String(socket.getInputStream().readNBytes(13),
                    StandardCharsets.US_ASCII));
        }
    }

    private record Known(List<Rule> rules, List<Entry> history) {}

    private static Known ask(Path database) {
        try (Store store = SqliteStore.open(database)) {
            OwnerDesk owner = owner(store);
            return new Known(owner.rulesInForce(), owner.history());
        }
    }

    private static OwnerDesk owner(Store store) {
        return new Kiblet(store, InstantSource.system(), UUID::randomUUID)
                .forOwner(new Identity("Robin Example", Identity.Kind.PERSON));
    }

    /** Approves a rule, and makes projects for as long as the backup runs. */
    private Known backUpDuringWrites(Path folder, String backup) throws Exception {
        FutureTask<Ended> command = new FutureTask<>(() -> run(folder, "backup", "kiblet.db", backup));
        try (Store store = SqliteStore.open(folder.resolve("kiblet.db"))) {
            OwnerDesk owner = owner(store);
            owner.yes(owner.proposeRule(new Content("Tests come first.", "They show what is meant.", Priority.P0,
                    new Reach.AllProjects(), Set.of(), Set.of(), List.of())).version());
            Thread.ofPlatform().start(command);
            for (int i = 0; !command.isDone(); i++) {
                owner.makeProject(new ProjectId("demo-" + i), "Demo", Set.of());
            }
        }
        assertEquals(0, command.get().code(), command.get().output());
        return ask(folder.resolve("kiblet.db"));
    }

    /** With a database of its own. */
    private void withServer(List<String> arguments, PackagedServer.Check check) throws Exception {
        List<String> all = new ArrayList<>(arguments);
        all.add("--kiblet.database=" + temp.resolve("kiblet.db"));
        withServer(temp, all, check);
    }

    private void withServer(Path folder, List<String> arguments, PackagedServer.Check check) throws Exception {
        new PackagedServer(temp).whileRunning(folder, Map.of(), arguments, check);
    }

    private Ended run(Path folder, String... arguments) throws Exception {
        return new PackagedServer(temp).run(folder, Map.of(), arguments);
    }
}
