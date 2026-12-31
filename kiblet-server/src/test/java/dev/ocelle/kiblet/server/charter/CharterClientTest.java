// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.ocelle.kiblet.server.charter.CharterClient.Failed;
import dev.ocelle.kiblet.server.charter.StandIn.Answer;
import dev.ocelle.kiblet.server.charter.StandIn.Fault;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.ref.Reference;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class CharterClientTest {

    private static final String INFO = "/api/v1/info";
    private static final Duration LONG = Duration.ofSeconds(20);
    private static final Duration SHORT = Duration.ofMillis(150);
    private static final CharterLimits PATIENT = new CharterLimits(LONG, LONG, LONG, SHORT, SHORT);

    @TempDir
    private Path folder;
    private Path tokenFile;
    private final StandIn service = StandIn.start();
    /** Where the token must never go. */
    private final StandIn elsewhere = StandIn.start();

    @BeforeEach
    void writeToken() throws IOException {
        tokenFile = Files.writeString(folder.resolve("token"), StandIn.TOKEN);
    }

    /** Whatever the test did: FR-012 of the specification; issue 24, criterion 10. */
    @AfterEach
    void theTokenWentNowhereElse(CapturedOutput output) {
        service.close();
        elsewhere.close();
        assertEquals(List.of(), elsewhere.requests());
        assertFalse(output.getAll().contains(StandIn.TOKEN), "the log has the token");
    }

    private interface Ask {
        CharterClient.Answer of(CharterClient.Calls calls) throws Failed, InterruptedException;
    }

    private CharterClient.Answer ask(URI address, CharterLimits limits, Ask ask) throws Failed, InterruptedException {
        try (var calls = new CharterClient(address, tokenFile, limits).begin()) {
            return ask.of(calls);
        }
    }

    private CharterClient.Answer info() throws Failed, InterruptedException {
        return ask(service.address(), PATIENT, calls -> calls.get(INFO));
    }

    private String failure(URI address, CharterLimits limits) {
        var failed = assertTimeoutPreemptively(Duration.ofSeconds(10), () -> assertThrows(Failed.class,
                () -> ask(address, limits, calls -> calls.get(INFO))));
        var all = new StringWriter();
        failed.printStackTrace(new PrintWriter(all));
        assertFalse(all.toString().contains(StandIn.TOKEN), all::toString);
        assertEquals(failed.reason.word(), failed.getMessage());
        return failed.reason.word();
    }

    // Reasons and limits

    @Test
    void theReasonsAreTheWordsOfTheSpecification() {
        assertEquals(List.of("pending", "no-project", "own-store", "token-file", "token-refused", "may-not-read",
                "may-not-write", "registration-off", "unreachable", "too-slow", "version-not-supported", "bad-answer",
                "name-taken", "held-by-a-pack", "too-large", "refused", "other"),
                Stream.of(CharterReason.values()).map(CharterReason::word).toList());
    }

    @Test
    void theRealLimitsAreThoseOfTheContract() {
        assertEquals(new CharterLimits(Duration.ofSeconds(5), Duration.ofSeconds(30), Duration.ofSeconds(120),
                Duration.ofMillis(100), Duration.ofSeconds(1)), CharterLimits.REAL);
    }

    // Calls

    @Test
    void aCallHasTheTokenTheConditionAndTheBody() throws Exception {
        ask(service.address(), PATIENT, calls -> calls.get(INFO));
        ask(service.address(), PATIENT, calls -> calls.put("/a", "text/x", "one".getBytes(UTF_8), Optional.empty()));
        ask(service.address(), PATIENT, calls -> calls.put("/a", "text/x", new byte[0], Optional.of("sha256:1")));

        var sent = service.requests();
        assertEquals(List.of("GET " + INFO, "PUT /a", "PUT /a"), sent.stream().map(StandIn.Request::call).toList());
        assertEquals(List.of("", "one", ""), sent.stream().map(StandIn.Request::text).toList());
        assertEquals(List.of(Map.of(), Map.of("content-type", "text/x", "if-none-match", "*"),
                Map.of("content-type", "text/x", "if-match", "\"sha256:1\"")),
                sent.stream().map(StandInTest::ownHeaders).toList());
    }

    @Test
    void anAnswerHasItsStatusAndItsBodyAlsoIfItIsNoJson() throws Exception {
        assertEquals("0.3.0", info().body().path("serviceVersion").stringValue(""));

        service.fault(1, _ -> true, Fault.answers(Answer.of(503, "<html>{}")));
        var answer = info();
        assertEquals("503 true", answer.status() + " " + answer.body().isMissingNode());
        service.fault(1, _ -> true, Fault.answers(Answer.of(500, "")));
        assertEquals(500, info().status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/charter", "/charter/", "/charter//"})
    void aPathInTheAddressStays(String path) throws Exception {
        ask(service.address().resolve(path), PATIENT, calls -> calls.get(INFO));
        assertEquals("GET /charter" + INFO, service.requests().getFirst().call());
    }

    // Nowhere else

    @ParameterizedTest
    @ValueSource(ints = {301, 302, 303, 307, 308})
    void aRedirectIsNotFollowed(int status) throws Exception {
        var there = elsewhere.address() + INFO;
        service.fault(_ -> true, Fault.answers(new Answer(status, "{}", Map.of("Location", there))));

        assertEquals(status, info().status());
        assertEquals(status, ask(service.address(), PATIENT,
                calls -> calls.put("/a", "text/x", new byte[1], Optional.empty())).status());
        assertEquals(2, service.requests().size());
    }

    @Test
    void anAddressInAnAnswerIsNotCalled() throws Exception {
        var there = elsewhere.address() + INFO;
        service.fault(_ -> true, Fault.answers(new Answer(202, "{\"_links\":{\"self\":{\"href\":\"" + there + "\"}}}",
                Map.of("Location", there, "Link", "<" + there + ">; rel=next", "Refresh", "0; url=" + there))));

        assertEquals(Optional.of(there), info().location());
        assertEquals(1, service.requests().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"http", "HTTP"})
    void overHttpAProxyOfJavaIsNotUsed(String scheme) throws Exception {
        var address = URI.create(service.address().toString().replace("http", scheme));
        var before = Stream.of("http.proxyHost", "http.proxyPort", "http.nonProxyHosts")
                .map(name -> Optional.ofNullable(System.getProperty(name))).toList();
        try {
            System.setProperty("http.proxyHost", "127.0.0.1");
            System.setProperty("http.proxyPort", String.valueOf(elsewhere.address().getPort()));
            System.setProperty("http.nonProxyHosts", "");
            assertEquals(200, ask(address, PATIENT, calls -> calls.get(INFO)).status());
        } finally {
            restore("http.proxyHost", before.get(0));
            restore("http.proxyPort", before.get(1));
            restore("http.nonProxyHosts", before.get(2));
        }
    }

    /** Java then gives an answer without a body. */
    @ParameterizedTest
    @ValueSource(strings = {"https", "HTTPS"})
    void overHttpsAProxyThatRefusesIsAnAnswerAndDoesNotGetTheToken(String scheme) throws Exception {
        var before = Stream.of("https.proxyHost", "https.proxyPort")
                .map(name -> Optional.ofNullable(System.getProperty(name))).toList();
        var asked = new CompletableFuture<String>();
        try (var proxy = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
            Thread.startVirtualThread(() -> {
                try (var socket = proxy.accept()) {
                    var head = new byte[10_000];
                    asked.complete(new String(head, 0, socket.getInputStream().read(head), UTF_8));
                    socket.getOutputStream().write(("HTTP/1.1 407 Who are you\r\nProxy-Authenticate: Basic realm=x\r\n"
                            + "Content-Length: 0\r\n\r\n").getBytes(UTF_8));
                } catch (IOException failure) {
                    asked.completeExceptionally(failure);
                }
            });
            System.setProperty("https.proxyHost", "127.0.0.1");
            System.setProperty("https.proxyPort", String.valueOf(proxy.getLocalPort()));
            var answer = ask(URI.create(scheme + "://charter.invalid"), PATIENT, calls -> calls.get(INFO));
            assertEquals("407 true", answer.status() + " " + answer.body().isMissingNode());
        } finally {
            restore("https.proxyHost", before.get(0));
            restore("https.proxyPort", before.get(1));
        }
        var head = asked.get(10, TimeUnit.SECONDS);
        assertTrue(head.startsWith("CONNECT charter.invalid:443 "), head);
        assertFalse(head.contains(StandIn.TOKEN));
    }

    private static void restore(String name, Optional<String> value) {
        value.ifPresentOrElse(text -> System.setProperty(name, text), () -> System.clearProperty(name));
    }

    // Slow, long, broken

    @Test
    void theTimeLimitCountsUntilTheWholeAnswerIsRead() {
        var limits = new CharterLimits(LONG, SHORT, LONG, SHORT, SHORT);
        service.fault(1, _ -> true, call -> call.drip(Answer.of(200, "")));
        assertEquals("too-slow", failure(service.address(), limits));
        service.fault(1, _ -> true, service.hangs());
        assertEquals("too-slow", failure(service.address(), limits));
    }

    @Test
    void allCallsTogetherHaveALimitToo() throws Exception {
        var limits = new CharterLimits(LONG, LONG, SHORT, SHORT, LONG);
        service.fault(1, _ -> true, service.hangs());
        try (var calls = new CharterClient(service.address(), tokenFile, limits).begin()) {
            assertEquals(CharterReason.TOO_SLOW, assertThrows(Failed.class, () -> calls.get(INFO)).reason);
            assertTimeoutPreemptively(Duration.ofSeconds(5), () -> calls.pause(LONG));
            assertEquals(CharterReason.TOO_SLOW, assertThrows(Failed.class, () -> calls.get(INFO)).reason);
        }
        assertEquals(1, service.requests().size(), "nothing is sent after the end");
    }

    @Test
    void anAnswerOfMoreThanOneMebibyteIsNotUnderstood() throws Exception {
        var most = 1024 * 1024;
        service.fault(1, _ -> true, Fault.answers(Answer.of(200, '"' + "x".repeat(most - 2) + '"')));
        assertEquals(most - 2, info().body().stringValue("").length());

        service.fault(1, _ -> true, Fault.answers(Answer.of(401, '"' + "x".repeat(most - 1) + '"')));
        var answer = info();
        assertEquals("401 true", answer.status() + " " + answer.body().isMissingNode());
        // Also one that says no length and does not end.
        service.fault(1, _ -> true, call -> call.drip(Answer.of(200, "x".repeat(most + 1))));
        assertTrue(info().body().isMissingNode());
    }

    @Test
    void aConnectionThatEndsTooEarlyIsUnreachable() throws Exception {
        service.fault(_ -> true, Fault.CUT);
        assertEquals("unreachable", failure(service.address(), PATIENT));
        assertEquals("unreachable", withRawServer("HTTP/1.1 200 OK\r\nContent-Length: 50\r\n\r\n{\"serviceVersion\""));
    }

    @Test
    void whatIsNoHttpIsABadAnswer() throws Exception {
        assertEquals("bad-answer", withRawServer("220 mail.example ready\r\n\r\n"));
    }

    private String withRawServer(String answer) throws Exception {
        try (var server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
            Thread.startVirtualThread(() -> {
                try (var socket = server.accept()) {
                    socket.getInputStream().read(new byte[1_000]);
                    socket.getOutputStream().write(answer.getBytes(UTF_8));
                } catch (IOException _) {
                    // The test then fails, because the answer is another one.
                }
            });
            return failure(URI.create("http://127.0.0.1:" + server.getLocalPort()), PATIENT);
        }
    }

    @Test
    void withoutAConnectionItIsUnreachable() throws Exception {
        int free;
        try (var server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            free = server.getLocalPort();
        }
        assertEquals("unreachable", failure(URI.create("http://127.0.0.1:" + free), PATIENT));
        assertEquals("unreachable", failure(URI.create("http://kiblet.invalid"), PATIENT));
    }

    /** The system drops a connection for which the program has no more room. */
    @Test
    void aConnectionThatTakesTooLongIsUnreachableAndNotTooSlow() throws Exception {
        var waiting = new ArrayList<Socket>();
        try (var server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            for (var one = 0; one < 2; one++) {
                waiting.add(new Socket(server.getInetAddress(), server.getLocalPort()));
            }
            assertEquals("unreachable", failure(URI.create("http://127.0.0.1:" + server.getLocalPort()),
                    new CharterLimits(SHORT, LONG, LONG, SHORT, SHORT)));
        } finally {
            for (var socket : waiting) {
                socket.close();
            }
        }
    }

    @Test
    void brokenTlsIsUnreachable() {
        assertEquals("unreachable", failure(URI.create("https://127.0.0.1:" + service.address().getPort()), PATIENT));
        assertEquals(List.of(), service.requests());
    }

    @Test
    void anInterruptEndsTheCall() throws Exception {
        var began = new CountDownLatch(1);
        var gone = new CountDownLatch(1);
        service.fault(_ -> true, call -> {
            began.countDown();
            try {
                call.drip(Answer.of(200, ""));
            } catch (IOException _) {
                gone.countDown();
            }
        });
        var interrupted = new CountDownLatch(1);
        try (var calls = new CharterClient(service.address(), tokenFile, PATIENT).begin()) {
            var thread = Thread.startVirtualThread(() -> {
                try {
                    calls.get(INFO);
                } catch (InterruptedException _) {
                    interrupted.countDown();
                } catch (Failed _) {
                    // The latch stays closed.
                }
            });
            assertTrue(began.await(10, TimeUnit.SECONDS));
            thread.interrupt();
            assertTrue(interrupted.await(10, TimeUnit.SECONDS));
            assertTrue(gone.await(10, TimeUnit.SECONDS), "the connection is still open");
        }
    }

    @Test
    void afterThePublicationNoThreadOfItsClientIsLeft() throws Exception {
        var before = threadsOfClients();
        var calls = new CharterClient(service.address(), tokenFile, PATIENT).begin();
        calls.get(INFO);
        var own = threadsOfClients();
        own.removeAll(before);
        assertFalse(own.isEmpty());

        calls.close();

        for (var thread : own) {
            assertTrue(thread.join(Duration.ofSeconds(5)), thread::getName);
        }
        // Java itself ends a client that nobody holds.
        Reference.reachabilityFence(calls);
    }

    private static Set<Thread> threadsOfClients() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().matches("HttpClient-\\d+-SelectorManager")).collect(toSet());
    }

    // The token file

    @ParameterizedTest
    @ValueSource(strings = {"", "\n", "\r\n"})
    void oneEndOfALineIsAllowedAndNotSent(String end) throws Exception {
        Files.writeString(tokenFile, StandIn.TOKEN + end);
        assertEquals(200, info().status());
        assertEquals("Bearer " + StandIn.TOKEN, service.requests().getFirst().headers().get("authorization"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"T\n\n", "T\r", "T\n\r", "T\nT", "T\r\nT\r\n", " T", "T ", "T T", "\tT", "T\u0000",
            "T\u007f", "T\u00e4", "T\u2028", "\ufeffT", "\n", "\r\n", ""})
    void anythingElseInTheFileIsItsFailure(String text) throws Exception {
        Files.write(tokenFile, text.replace("T", StandIn.TOKEN).getBytes(text.contains("\u00e4") ? ISO_8859_1 : UTF_8));
        assertEquals("token-file", failure(service.address(), PATIENT));
        assertEquals(List.of(), service.requests());
    }

    @Test
    void aMissingFileOrAFolderIsItsFailure() throws Exception {
        Files.delete(tokenFile);
        assertEquals("token-file", failure(service.address(), PATIENT));
        Files.createDirectory(tokenFile);
        assertEquals("token-file", failure(service.address(), PATIENT));
    }

    /** A pipe would be read until somebody writes into it. The limit is on another thread: that read does not end. */
    @Test
    @Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void aPipeIsItsFailureAndIsNotRead() throws Exception {
        Files.delete(tokenFile);
        assumeTrue(Files.isExecutable(Path.of("/usr/bin/mkfifo")), "no mkfifo here");
        assertEquals(0, new ProcessBuilder("/usr/bin/mkfifo", tokenFile.toString()).start().waitFor());

        assertEquals("token-file", assertThrows(Failed.class, this::info).reason.word());
        assertEquals(List.of(), service.requests());
    }
}
