// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static dev.ocelle.kiblet.source.git.Sources.assertFails;
import static dev.ocelle.kiblet.source.git.Sources.files;
import static dev.ocelle.kiblet.source.git.TestServer.send;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.SourceFolder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.zip.GZIPOutputStream;
import javax.net.ssl.HttpsURLConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What Kiblet asks a server, and which answers it takes. */
class HttpsSourceTest {

    private static final List<FileAt> FILES = List.of(new TextFile("docs/a.md", "a"));
    /** Base64 of "x-access-token:made-up-key". */
    private static final String HEADER = "Basic eC1hY2Nlc3MtdG9rZW46bWFkZS11cC1rZXk=";

    @TempDir
    Path temp;

    private TestRepository repository;
    private TestServer server;
    private GitSources sources;

    @BeforeEach
    void start() throws IOException {
        repository = TestRepository.bare(temp.resolve("rules.git"));
        repository.write("docs/a.md", "a");
        server = new TestServer(repository.repository());
    }

    @AfterEach
    void close() throws Exception {
        if (sources != null) {
            sources.close();
        }
        server.close();
        repository.close();
    }

    @Test
    void theRightKeyIsSentWithEveryRequest() throws Exception {
        server.answer((exchange, request) -> !HEADER.equals(request.authorization())
                && send(exchange, 401, new byte[0], "WWW-Authenticate", "Basic realm=\"rules\""));

        assertEquals(FILES, files(source(Optional.of(() -> "made-up-key"))));
        assertTrue(server.takeRequests().stream().allMatch(request -> HEADER.equals(request.authorization())));
    }

    @Test
    void aWrongKeyOrNoneIsRefused() throws Exception {
        server.answer((exchange, request) -> !HEADER.equals(request.authorization())
                && send(exchange, request.authorization() == null ? 401 : 403, new byte[0],
                        "WWW-Authenticate", "Basic realm=\"rules\""));

        assertFails(Failure.REFUSED, source(Optional.of(() -> "another-key")));
        assertFails(Failure.REFUSED, source(Optional.empty()));
        assertEquals(2, server.takeRequests().size());
    }

    @Test
    void theKeyIsAskedForAtEveryReading() throws Exception {
        var keys = new ArrayList<>(List.of("old-key", "made-up-key"));
        server.answer((exchange, request) -> !HEADER.equals(request.authorization())
                && send(exchange, 401, new byte[0]));
        var source = source(Optional.of(keys::removeFirst));

        assertFails(Failure.REFUSED, source);
        assertEquals(FILES, files(source));
    }

    @Test
    void aRedirectIsRefusedAndNotFollowed() throws Exception {
        try (var other = new TestServer(repository.repository())) {
            var source = source(Optional.of(() -> "made-up-key"));
            for (var target : List.of(other.address(), server.address().replace("rules", "moved"))) {
                server.answer((exchange, request) -> !request.address().contains("moved")
                        && send(exchange, 302, new byte[0], "Location", target + "/info/refs?service=git-upload-pack"));
                assertFails(Failure.MOVED, source);
                assertEquals(1, server.takeRequests().size());
            }
            // Also when only the second request is sent elsewhere.
            server.answer((exchange, request) -> !TestServer.isQuestion(exchange)
                    && send(exchange, 307, new byte[0], "Location", other.address() + "/git-upload-pack"));
            assertFails(Failure.MOVED, source);
            assertEquals(List.of(), other.takeRequests());
        }
    }

    @Test
    void aPackedAnswerIsRefused() throws Exception {
        server.answer((exchange, request) -> {
            var packed = new ByteArrayOutputStream();
            try (var out = new GZIPOutputStream(packed)) {
                out.write(server.right(exchange, request.body().getBytes(ISO_8859_1)));
            }
            return send(exchange, 200, packed.toByteArray(), "Content-Type", TestServer.type(exchange),
                    "Content-Encoding", "gzip");
        });

        assertEquals("The server sends a packed answer, which Kiblet did not ask for.",
                assertFails(Failure.OTHER, source(Optional.empty())).getMessage());
        assertEquals("identity", server.takeRequests().getFirst().accepted());

        server.answer((exchange, request) -> {
            exchange.getResponseHeaders().add("Content-Encoding", "identity");
            return false;
        });
        assertEquals(FILES, files(source(Optional.empty())));
    }

    @Test
    void anAnswerThatNeverEndsIsTooMuch() throws Exception {
        for (var part : List.of("info/refs", "command=ls-refs", "command=fetch")) {
            server.answer((exchange, request) -> {
                if (!request.address().contains(part) && !request.body().contains(part)) {
                    return false;
                }
                exchange.getResponseHeaders().add("Content-Type", TestServer.type(exchange));
                exchange.sendResponseHeaders(200, 0);
                exchange.getResponseBody().write(part.equals("command=fetch") ? "000dpackfile\n".getBytes(UTF_8)
                        : part.equals("info/refs") ? "001e# service=git-upload-pack\n0000".getBytes(UTF_8)
                        : new byte[0]);
                // Lines that are right in each of the answers: names of branches, or text about the progress.
                var line = part.equals("command=fetch") ? "\2" + "x".repeat(990) + "\n"
                        : "1234567890123456789012345678901234567890 refs/heads/%s\n";
                for (var i = 0; ; i++) {
                    var text = line.formatted("x".repeat(900) + i);
                    exchange.getResponseBody().write("%04x%s".formatted(text.length() + 4, text).getBytes(UTF_8));
                }
            });
            var limits = new Limits(1 << 20, Duration.ofSeconds(40), 10, 1000, 100);
            var failed = assertFails(Failure.TOO_MUCH, source(limits, server.address(), Optional.empty()));
            assertEquals("The server sends more than the limit allows.", failed.getMessage(), part);
        }
    }

    /** The pack is small and one file in it is one byte larger than allowed. */
    @Test
    void anObjectThatIsTooLargeIsRefusedBeforeItIsStored() throws Exception {
        server.answer((exchange, request) -> request.isFetch()
                && HandMade.sendPack(exchange, HandMade.packWithOneFile((int) Copy.LARGEST_OBJECT + 1)));

        assertEquals("The repository has too many objects, or one that is too large.",
                assertFails(Failure.TOO_MUCH, source(Optional.empty())).getMessage());
    }

    /** Only the header of the pack arrives. JGit would make room for all the objects that it claims. */
    @Test
    void aPackThatClaimsTooManyObjectsIsRefusedAtItsHeader() throws Exception {
        server.answer((exchange, request) -> request.isFetch()
                && HandMade.sendPack(exchange, HandMade.header(Copy.MOST_OBJECTS + 1)));
        var message = "The repository has too many objects, or one that is too large.";
        assertEquals(message, assertFails(Failure.TOO_MUCH, source(Optional.empty())).getMessage());

        server.answer((exchange, request) -> request.isFetch()
                && HandMade.sendPack(exchange, HandMade.header(-1)));
        assertEquals(message, assertFails(Failure.TOO_MUCH, source(Optional.empty())).getMessage());
    }

    /** In git's old protocol the client reads plain files, past the limit for one object. */
    @Test
    void aServerOfPlainFilesIsRefused() throws Exception {
        server.answer((exchange, request) -> {
            var revision = repository.repository().exactRef(TestRepository.MAIN).getObjectId().name();
            return send(exchange, 200, TestServer.isQuestion(exchange)
                    ? (revision + "\trefs/heads/main\n").getBytes(UTF_8) : "ref: refs/heads/main\n".getBytes(UTF_8),
                    "Content-Type", "text/plain");
        });

        assertFails(Failure.OTHER, source(Optional.empty()));
        assertEquals(List.of("/team/rules.git/info/refs?service=git-upload-pack"),
                server.takeRequests().stream().map(TestServer.Request::address).toList());
    }

    @Test
    void anAddressMayEndWithASlash() throws Exception {
        assertEquals(FILES, files(source(Sources.LIMITS, server.address() + "/", Optional.empty())));
    }

    @Test
    void aSourceThatAllowsNoFilterIsRead() throws Exception {
        repository.repository().getConfig().setBoolean("uploadpack", null, "allowFilter", false);

        assertEquals(FILES, files(source(Optional.empty())));
        assertTrue(server.takeRequests().stream().noneMatch(request -> request.body().contains("filter")));
    }

    @Test
    void aSecondReadingAsksOnlyForWhatIsNew() throws Exception {
        var source = source(Optional.empty());
        var known = source.newest(Optional.empty()).orElseThrow().revision();
        assertEquals(1, server.takeRequests().stream().filter(TestServer.Request::isFetch).count());

        assertEquals(Optional.empty(), source.newest(Optional.of(known)));
        var requests = server.takeRequests();
        assertEquals(2, requests.size());
        assertTrue(requests.get(1).body().contains("ref-prefix refs/heads/main0"), requests.get(1).body());

        // The copy has this revision, so it is not fetched again.
        assertEquals(FILES, files(source));
        assertTrue(server.takeRequests().stream().noneMatch(TestServer.Request::isFetch));

        // Something new: the server learns what the copy has.
        repository.write("docs/a.md", "new");
        assertEquals(List.of(new TextFile("docs/a.md", "new")), files(source));
        assertTrue(server.takeRequests().stream().anyMatch(request -> request.body().contains("have " + known)));
    }

    @ParameterizedTest
    @ValueSource(ints = {404, 500})
    void aServerWithoutTheRepositoryIsNotReached(int status) throws Exception {
        server.answer((exchange, request) -> send(exchange, status, new byte[0]));

        assertFails(Failure.NOT_REACHED, source(Optional.empty()));
    }

    @Test
    void aServerThatIsGoneOrNotTrustedIsNotReached() throws Exception {
        var key = Sources.key(server.address());
        try (var strict = GitSources.open(temp.resolve("strict"), 1 << 20, Duration.ofSeconds(40),
                Set.of(key))) {
            assertFails(Failure.NOT_REACHED, strict.source(key, Optional.empty()));
        }
        // The certificate is only for "localhost". Nothing else in this process can change what that means.
        var before = HttpsURLConnection.getDefaultHostnameVerifier();
        HttpsURLConnection.setDefaultHostnameVerifier((host, session) -> host.equals("127.0.0.1"));
        try {
            assertFails(Failure.NOT_REACHED, source(Sources.LIMITS,
                    server.address().replace("localhost", "127.0.0.1"), Optional.empty()));
        } finally {
            HttpsURLConnection.setDefaultHostnameVerifier(before);
        }
        assertEquals(List.of(), server.takeRequests());

        var source = source(Optional.empty());
        server.close();
        assertEquals("The server cannot be reached (ConnectException).",
                assertFails(Failure.NOT_REACHED, source).getMessage());
    }

    @Test
    void anAnswerThatIsCutOffIsNotReachedAndTheNextReadingWorks() throws Exception {
        server.answer((exchange, request) -> {
            if (!request.isFetch()) {
                return false;
            }
            var right = server.right(exchange, request.body().getBytes(ISO_8859_1));
            exchange.getResponseHeaders().add("Content-Type", TestServer.type(exchange));
            exchange.sendResponseHeaders(200, right.length);
            exchange.getResponseBody().write(right, 0, right.length / 2);
            exchange.getResponseBody().flush();
            throw new IOException("the test cuts the connection");
        });
        var source = source(Optional.empty());
        assertFails(Failure.NOT_REACHED, source);

        server.answerRight();
        assertEquals(FILES, files(source));
    }

    /** The memory is not used up here: the test only throws what the JDK would throw. */
    @Test
    void tooLittleMemoryIsAFailureOfTheSource() throws Exception {
        var source = source(Optional.of(() -> {
            throw new OutOfMemoryError("made-up-key");
        }));

        assertEquals("Java does not have enough memory for this reading.",
                assertFails(Failure.TOO_MUCH, source).getMessage());
    }

    private SourceFolder source(Optional<Supplier<String>> key) {
        return source(Sources.LIMITS, server.address(), key);
    }

    /** Closes an earlier one, because only one at a time can have the folder for copies. */
    private SourceFolder source(Limits limits, String address, Optional<Supplier<String>> key) {
        if (sources != null) {
            sources.close();
        }
        var one = Sources.key(address);
        sources = Sources.open(temp.resolve("copies"), limits, one);
        return sources.source(one, key);
    }
}
