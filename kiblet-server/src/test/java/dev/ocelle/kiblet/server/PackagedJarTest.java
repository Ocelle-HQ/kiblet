// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

    /** Runs the jar, hands its port to the check, and always stops it. A failure shows its output. */
    private void withServer(List<String> arguments, Check check) throws Exception {
        Path output = Files.createTempFile(temp, "server", ".log");
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar",
                System.getProperty("kiblet.server.jar"),
                "--server.port=0"));
        command.addAll(arguments);
        ProcessBuilder builder = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(output.toFile());
        builder.environment().keySet().removeIf(name -> name.startsWith("SERVER_")
                || name.startsWith("SPRING_")
                || name.startsWith("MANAGEMENT_"));
        Process server = builder.start();
        try {
            check.run(awaitPort(server, output));
        } catch (Exception | AssertionError failure) {
            throw new AssertionError(failure.getMessage() + "\nServer output:\n" + read(output), failure);
        } finally {
            stop(server);
        }
    }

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
