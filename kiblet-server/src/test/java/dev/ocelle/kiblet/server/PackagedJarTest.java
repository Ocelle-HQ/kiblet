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
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackagedJarTest {

    private static final Duration START_LIMIT = Duration.ofSeconds(60);
    private static final Duration REQUEST_LIMIT = Duration.ofSeconds(5);
    private static final Pattern STARTED = Pattern.compile("Tomcat started on port (\\d+)");

    @TempDir
    private Path temp;

    @Test
    void byDefaultOnlyLoopbackAnswers() throws Exception {
        List<InetAddress> others = otherAddresses();

        withServer(List.of(), port -> {
            assertHealthUp(InetAddress.getByName("127.0.0.1"), port);
            for (InetAddress other : others) {
                assertThrows(
                        ConnectException.class,
                        () -> connect(other, port),
                        "the server must refuse a connection on " + other.getHostAddress());
            }
            // Still alive, so the refusals did not come from a server that had ended.
            assertHealthUp(InetAddress.getByName("127.0.0.1"), port);
        });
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

    private static void assertHealthUp(InetAddress address, int port)
            throws IOException, InterruptedException, URISyntaxException {
        URI uri = new URI("http", null, address.getHostAddress(), port, "/actuator/health", null, null);
        try (HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(REQUEST_LIMIT).build();
            long deadline = System.nanoTime() + START_LIMIT.toNanos();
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
     * program can add rules to a server yet, so for the second backup this test is the program that writes.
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

        Known before = backUpDuringWrites(old, "tuesday.kiblet.gz");

        Ended restore = run(old, "restore", "tuesday.kiblet.gz", fresh.resolve("kiblet.db").toString());
        assertEquals(0, restore.code(), restore.output());
        assertTrue(restore.output().contains("The last change in it was made at "), restore.output());
        assertFalse(restore.output().contains("WARNING"), restore.output());

        withServer(fresh, List.of(), port -> assertHealthUp(InetAddress.getByName("127.0.0.1"), port));

        Known after = ask(fresh.resolve("kiblet.db"));
        assertEquals(before.rules(), after.rules());
        assertEquals(1, after.rules().size());
        // Writes before and after the moment of the backup: it was made while the writer was at work.
        assertTrue(after.history().size() > 2, "no write before the backup");
        assertTrue(after.history().size() < before.history().size(), "no write after the backup");
        assertEquals(before.history().subList(0, after.history().size()), after.history());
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
    private void withServer(List<String> arguments, Check check) throws Exception {
        List<String> all = new ArrayList<>(arguments);
        all.add("--kiblet.database=" + temp.resolve("kiblet.db"));
        withServer(temp, all, check);
    }

    /** Runs the jar in a folder, hands its port to the check, and always stops it. A failure shows its output. */
    private void withServer(Path folder, List<String> arguments, Check check) throws Exception {
        Path output = Files.createTempFile(temp, "server", ".log");
        List<String> all = new ArrayList<>(List.of("--server.port=0"));
        all.addAll(arguments);
        Process server = start(folder, output, all);
        try {
            check.run(awaitPort(server, output));
            assertFalse(read(output).contains("WARNING: "), "the Java runtime warns");
        } catch (Exception | AssertionError failure) {
            throw new AssertionError(failure.getMessage() + "\nServer output:\n" + read(output), failure);
        } finally {
            stop(server);
        }
    }

    /** Runs the jar until it ends by itself. */
    private Ended run(Path folder, String... arguments) throws Exception {
        Path output = Files.createTempFile(temp, "run", ".log");
        Process process = start(folder, output, List.of(arguments));
        try {
            assertTrue(process.waitFor(START_LIMIT.toSeconds(), TimeUnit.SECONDS), "did not end: " + read(output));
            return new Ended(process.exitValue(), read(output));
        } finally {
            stop(process);
        }
    }

    private static Process start(Path folder, Path output, List<String> arguments) throws IOException {
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar",
                System.getProperty("kiblet.server.jar")));
        command.addAll(arguments);
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(folder.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile());
        builder.environment().keySet().removeIf(name -> name.startsWith("SERVER_")
                || name.startsWith("SPRING_")
                || name.startsWith("MANAGEMENT_")
                || name.startsWith("KIBLET_")
                // Options from the machine, which Java announces in the output.
                || name.endsWith("JAVA_OPTIONS")
                || name.equals("JAVA_TOOL_OPTIONS"));
        return builder.start();
    }

    private record Ended(int code, String output) {}

    private static int awaitPort(Process server, Path output) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + START_LIMIT.toNanos();
        while (true) {
            // Asked before reading, so that the last lines of an ended process are not missed.
            boolean running = server.isAlive();
            Matcher started = STARTED.matcher(read(output));
            if (started.find()) {
                return Integer.parseInt(started.group(1));
            }
            assertTrue(running, "the server ended before it started");
            assertTrue(System.nanoTime() < deadline, "the server did not start within " + START_LIMIT);
            Thread.sleep(100);
        }
    }

    private static String read(Path output) throws IOException {
        return new String(Files.readAllBytes(output));
    }

    private static void stop(Process server) throws InterruptedException {
        server.destroy();
        if (!server.waitFor(10, TimeUnit.SECONDS)) {
            server.destroyForcibly().waitFor();
        }
    }

    private interface Check {
        void run(int port) throws Exception;
    }
}
