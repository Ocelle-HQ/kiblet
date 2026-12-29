// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static dev.ocelle.kiblet.source.git.Sources.assertFails;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.Failure;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Servers that keep a reading waiting or working. They would all go on for much longer than {@link #SOON}. */
class TimeLimitTest {

    private static final Duration LIMIT = Duration.ofSeconds(1);
    /** Long, for a machine with much else to do. */
    private static final Duration SOON = Duration.ofSeconds(15);

    @TempDir
    Path temp;

    /** All at once, so that the test takes little more than one limit. */
    @Test
    void aReadingEndsAtItsLimitWhateverTheServerDoes() throws Exception {
        try (var repository = TestRepository.bare(temp.resolve("rules.git"));
                var silent = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
                var headers = TestCertificate.context().getServerSocketFactory()
                        .createServerSocket(0, 5, InetAddress.getLoopbackAddress());
                var body = new TestServer(repository.repository());
                var work = new TestServer(repository.repository())) {
            repository.write("docs/a.md", "a");
            var serving = Thread.ofVirtual().start(() -> sendHeadersSlowly(headers));
            body.answer((exchange, request) -> {
                var right = body.right(exchange, new byte[0]);
                exchange.getResponseHeaders().add("Content-Type", TestServer.type(exchange));
                exchange.sendResponseHeaders(200, 0);
                for (var one : right) {
                    exchange.getResponseBody().write(one);
                    exchange.getResponseBody().flush();
                    Thread.sleep(200);
                }
                return true;
            });
            var pack = HandMade.packWithLargeResults(2_000);
            work.answer((exchange, request) -> request.isFetch() && HandMade.sendPack(exchange, pack));

            var tests = new LinkedHashMap<String, FutureTask<?>>();
            for (var address : List.of("https://localhost:" + silent.getLocalPort() + "/silent",
                    "https://localhost:" + headers.getLocalPort() + "/headers", body.address(), work.address())) {
                var copies = temp.resolve("copies-" + tests.size());
                var test = new FutureTask<>(() -> assertEndsSoon(copies, address), null);
                Thread.ofPlatform().daemon().start(test);
                tests.put(address, test);
            }
            tests.forEach((address, test) -> assertDoesNotThrow(
                    () -> test.get(SOON.toSeconds(), TimeUnit.SECONDS), address + " did not end as it should"));
            serving.interrupt();
        }
    }

    private static void assertEndsSoon(Path copies, String address) {
        var key = Sources.key(address);
        var thread = new AtomicReference<Thread>();
        try (var sources = Sources.open(copies, Sources.within(LIMIT), key)) {
            var source = sources.source(key, Optional.of(() -> {
                thread.set(Thread.currentThread());
                return "made-up-key";
            }));
            var start = System.nanoTime();
            assertFails(Failure.TOO_SLOW, source);
            var time = Duration.ofNanos(System.nanoTime() - start);

            assertTrue(time.compareTo(LIMIT) >= 0, () -> address + " took " + time);
            assertFalse(thread.get().isAlive(), address);
        }
    }

    private static void sendHeadersSlowly(ServerSocket server) {
        try (var connection = server.accept()) {
            var out = connection.getOutputStream();
            out.write("HTTP/1.1 200 OK\r\nX-Long: ".getBytes(US_ASCII));
            for (var i = 0; i < 1_000; i++) {
                out.write('x');
                out.flush();
                Thread.sleep(200);
            }
        } catch (IOException | InterruptedException e) {
            // The client is gone.
        }
    }
}
