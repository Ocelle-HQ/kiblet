// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A process that is killed during a fetch, at three known moments. The next reading gives the newest files. */
class KilledTest {

    @TempDir
    Path temp;

    /** The question is answered, and the server has got the request for the files. */
    @Test
    void killedAfterTheQuestion() throws Exception {
        killWhileTheServerAnswers(0);
    }

    @Test
    void killedDuringTheTransfer() throws Exception {
        killWhileTheServerAnswers(2);
    }

    @Test
    void killedBeforeTheFetchIsMarkedAsComplete() throws Exception {
        try (var repository = TestRepository.bare(temp.resolve("rules.git"));
                var server = new TestServer(repository.repository())) {
            repository.write("docs/a.md", "one");
            var child = start(server);

            assertTrue(child.waitFor(60, TimeUnit.SECONDS));
            assertEquals(ReadingChild.HALTED, child.exitValue(), () -> output(child));
            assertTheNextReadingIsRight(repository, server);
        }
    }

    /**
     * @param part the server sends one of so many parts of its answer, or nothing if this is 0
     */
    private void killWhileTheServerAnswers(int part) throws Exception {
        try (var repository = TestRepository.bare(temp.resolve("rules.git"));
                var server = new TestServer(repository.repository())) {
            repository.write("docs/a.md", "one");
            var asked = new CountDownLatch(1);
            var killed = new CountDownLatch(1);
            server.answer((exchange, request) -> {
                if (!request.isFetch()) {
                    return false;
                }
                if (part > 0) {
                    sendPart(exchange, server.right(exchange, request.body().getBytes(ISO_8859_1)), part);
                }
                asked.countDown();
                killed.await();
                return true;
            });
            var child = start(server);
            try {
                assertTrue(asked.await(60, TimeUnit.SECONDS), "the child did not ask");
                assertThrows(SourcesRefused.class,
                        () -> Sources.open(copies(), Sources.LIMITS, Sources.key(server.address())),
                        "two processes use the folder");
            } finally {
                child.destroyForcibly().waitFor();
                killed.countDown();
            }
            server.answerRight();
            assertTheNextReadingIsRight(repository, server);
        }
    }

    private static void sendPart(HttpExchange exchange, byte[] right, int part) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", TestServer.type(exchange));
        exchange.sendResponseHeaders(200, right.length);
        exchange.getResponseBody().write(right, 0, right.length / part);
        exchange.getResponseBody().flush();
    }

    private void assertTheNextReadingIsRight(TestRepository repository, TestServer server) throws Exception {
        var key = Sources.key(server.address());
        assertTrue(Files.exists(copies().resolve(Copies.name(key)).resolve("fetching")), "killed at another moment");
        var newest = repository.write("docs/a.md", "two");

        try (var sources = Sources.open(copies(), Sources.LIMITS, key)) {
            var given = sources.source(key, Optional.empty()).newest(Optional.empty()).orElseThrow();
            assertEquals(newest, given.revision());
            assertEquals(List.of(new TextFile("docs/a.md", "two")), given.files());
        }
    }

    private Path copies() {
        return temp.resolve("copies");
    }

    private Process start(TestServer server) throws Exception {
        var trust = temp.resolve("trust.p12");
        TestCertificate.writeTo(trust);
        return ReadingChild.start(copies(), server.address(), trust);
    }

    private static String output(Process child) {
        try {
            return new String(child.getInputStream().readAllBytes(), ISO_8859_1);
        } catch (IOException e) {
            return e.toString();
        }
    }
}
