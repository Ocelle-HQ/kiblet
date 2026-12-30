// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.server.problem.Problem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.http.MockHttpOutputMessage;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(OutputCaptureExtension.class)
class LongTextTest extends RealPort {

    private static final int MOST = 262_144;
    private static final String JSON = "Content-Type: application/json";
    private static final String OWNER = "/owner/test/long";
    private static final String AGENT = "/agents/test/test/long";

    private interface Change {
        void run() throws Exception;
    }

    /** A place that is not given back would hold up every later test. */
    @AfterEach
    void everyPlaceIsFree() {
        assertEquals(2, LongText.PLACES.availablePermits());
    }

    private static LongText text(String text) {
        return new LongText(new AtomicReference<>(ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8))));
    }

    private static LongText longText() {
        return text("x".repeat(16_385));
    }

    private static String read(byte[] content) throws IOException {
        return read(new ByteArrayInputStream(content));
    }

    private static String read(InputStream content) throws IOException {
        var message = new MockHttpInputMessage(content);
        message.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return new LongTexts().read(LongText.class, message).with(Function.identity());
    }

    private static void assertCode(int status, String code, Received answer) {
        assertEquals(status + " " + code, answer.status() + " " + codeOf(answer));
    }

    // What is read

    @Test
    void theTextIsWhatWasSentWhateverItsLength() throws IOException {
        for (var length : new int[] {1, 16_384, 16_385, 16_386, 32_770, 131_080, 131_081, MOST - 1, MOST}) {
            var sent = "0123456789\n".repeat(length / 11 + 1).substring(0, length);
            assertEquals(sent, read(sent.getBytes(StandardCharsets.US_ASCII)));
        }
        // Characters of two to four bytes on both sides of every border inside.
        for (var start = 0; start < 9; start++) {
            var sent = "x".repeat(start) + "\u00e9\u20ac\ud83d\ude00".repeat(20_000);
            assertEquals(sent, read(sent.getBytes(StandardCharsets.UTF_8)));
        }
    }

    @Test
    void oneByteMoreThanTheMostIsRefusedAndTheRestIsNotRead() throws Exception {
        var signIn = bearer(signIn());
        assertEquals("262144 characters", sendWith("x".repeat(MOST), "POST " + OWNER, signIn, JSON).content());

        assertCode(400, "bad-request", sendWith("x".repeat(MOST + 1), "POST " + OWNER, signIn, JSON));

        var content = new ByteArrayInputStream("x".repeat(1_000_000).getBytes(StandardCharsets.US_ASCII));
        assertThrows(HttpMessageNotReadableException.class, () -> read(content));
        assertTrue(content.available() > 1_000_000 - MOST - 100, "too much was read");
    }

    /** The memory for all other content is still made for 16,384 bytes. */
    @Test
    void aNeighbourIsRefusedAsBefore() throws Exception {
        var signIn = bearer(signIn());
        var content = "{\"secret\":\"" + "x".repeat(16_384) + "\"}";

        assertEquals(200, sendWith(content, "POST " + OWNER, signIn, JSON).status());
        assertCode(400, "bad-request", sendWith(content, "POST /owner/test/content", signIn, JSON));
    }

    @Test
    void brokenBytesAreRefusedAndNeverReplaced() throws Exception {
        // No such byte; a longer form of a zero; half of a pair; a character that ends too early, inside and at the end.
        for (var broken : List.of("22ff22", "22c08022", "22eda08022", "22e28222", "22e282", "22f09f98")) {
            var bytes = HexFormat.of().parseHex(broken);
            assertThrows(HttpMessageNotReadableException.class, () -> read(bytes), broken);
        }
        var runs = TestAddresses.RUNS.get();
        assertCode(400, "bad-request", sendRaw("POST " + OWNER + " HTTP/1.1\r\nHost: 127.0.0.1\r\n" + bearer(signIn())
                + "\r\n" + JSON + "\r\nContent-Length: 3\r\n\r\n\"\u00ff\""));
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    @Test
    void aMarkForTheOrderOfBytesStaysAndIsNoJson() throws IOException {
        var text = read("\ufeff{}".getBytes(StandardCharsets.UTF_8));

        assertEquals("\ufeff{}", text);
        var json = new JsonMapper();
        assertThrows(JacksonException.class, () -> json.readTree(text));
        assertDoesNotThrow(() -> json.readTree(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void onlyJsonIsRead() throws Exception {
        var signIn = bearer(signIn());
        // Spring's own converter would take this for the record itself.
        var content = "{\"utf8\":null}";
        for (var type : List.of("application/json", "application/json;charset=utf-8", "Application/JSON")) {
            assertEquals("13 characters", sendWith(content, "POST " + OWNER, signIn, "Content-Type: " + type)
                    .content(), type);
        }

        var runs = TestAddresses.RUNS.get();
        for (var type : List.of("application/example+json", "application/*+json", "application/*", "*/*", "text/json",
                "text/plain", "application/octet-stream", "application/x-www-form-urlencoded", "made-up",
                "application/json;charset=iso-8859-1", "application/json;charset=utf-16",
                "application/json;charset=made-up")) {
            assertCode(415, "unsupported-content",
                    sendWith(content, "POST " + OWNER, signIn, "Content-Type: " + type));
        }
        assertCode(415, "unsupported-content", sendWith(content, "POST " + OWNER, signIn));
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    @Test
    void contentCanBeMissing() throws Exception {
        var signIn = bearer(signIn());

        assertEquals("nothing", send("POST " + OWNER, signIn).content());
        assertEquals("nothing", send("POST " + OWNER, signIn, JSON).content());
        assertCode(400, "bad-request", send("POST " + AGENT, bearer(key("test")), JSON));
    }

    @Test
    void itIsNeverAnAnswer() {
        var texts = new LongTexts();
        var text = text("made up");
        var answer = new MockHttpOutputMessage();

        assertFalse(texts.canWrite(LongText.class, MediaType.APPLICATION_JSON));
        assertThrows(UnsupportedOperationException.class,
                () -> texts.write(text, MediaType.APPLICATION_JSON, answer));
    }

    // The door is asked again

    /** Whoever is let in and sends the rest later is refused like a new request, and the code does not run. */
    private void assertRefusedAfter(Change meanwhile, String address, Secret secret) throws Exception {
        TestAddresses.READING.drainPermits();
        var runs = TestAddresses.RUNS.get();
        try (var socket = begin("POST " + address + " HTTP/1.1\r\nHost: 127.0.0.1\r\n" + bearer(secret) + "\r\n"
                + JSON + "\r\nContent-Length: " + MOST + "\r\n\r\n" + "x".repeat(MOST - 1))) {
            assertTrue(TestAddresses.READING.tryAcquire(1, TimeUnit.MINUTES), "it is not read");
            meanwhile.run();
            socket.getOutputStream().write('x');

            var answer = receive(socket, false);

            assertEquals(401, answer.status(), answer.content());
            assertEquals(send("GET /unknown"), answer);
        }
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    @Test
    void whatEndsWhileTheContentIsHeldIsRefused() throws Exception {
        assertRefusedAfter(() -> access.withdrawKeys(PROJECT, NOW), AGENT, key("test"));
        assertRefusedAfter(() -> access.signIns().forEach(one -> access.endSignIn(one.id())), OWNER, signIn());

        assertEquals("262144 characters", sendWith("x".repeat(MOST), "POST " + AGENT, bearer(key("test")), JSON)
                .content());
    }

    @Test
    void alsoWhenThereIsNoContentInTheEnd() throws Exception {
        TestAddresses.ENTERED.drainPermits();
        var runs = TestAddresses.RUNS.get();
        try (var socket = begin("POST " + OWNER + " HTTP/1.1\r\nHost: 127.0.0.1\r\n" + bearer(signIn())
                + "\r\nTransfer-Encoding: chunked\r\n\r\n")) {
            assertTrue(TestAddresses.ENTERED.tryAcquire(1, TimeUnit.MINUTES), "it did not come in");
            access.newPassword(HASH, NOW);
            socket.getOutputStream().write("0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));

            assertEquals(401, receive(socket, false).status());
        }
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    // The places

    private static void takeBothPlaces() {
        assertTrue(LongText.PLACES.tryAcquire(2), "an earlier test has not given one back");
    }

    private static int freePlacesInside(LongText text) {
        return text.with(_ -> LongText.PLACES.availablePermits());
    }

    @Test
    void onlyLongContentTakesAPlace() {
        assertEquals(1, freePlacesInside(longText()));
        assertEquals(2, freePlacesInside(text("x".repeat(16_384))));
        // A queue that is not fair looks the same in a test: only who comes at the right moment gets in before others.
        assertTrue(LongText.PLACES.isFair());
        assertEquals(10, LongText.LONGEST_WAIT.toSeconds());
    }

    @Test
    void oneMoreThanThePlacesWaitsAndAShortTextPassesIt() throws Exception {
        takeBothPlaces();
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            var waiting = CompletableFuture.supplyAsync(
                    () -> longText().with(Duration.ofMinutes(1), String::length), threads);
            try {
                while (!LongText.PLACES.hasQueuedThreads()) {
                    assertFalse(waiting.isDone(), "it did not wait");
                    Thread.onSpinWait();
                }
                assertEquals("short", text("short").with(Function.identity()));
                assertFalse(waiting.isDone());
            } finally {
                LongText.PLACES.release(2);
            }
            assertEquals(16_385, waiting.get(1, TimeUnit.MINUTES));
        }
    }

    @Test
    void withoutAPlaceItIsTheAnswerOfABusyStoreAndNothingRuns(CapturedOutput output) throws Exception {
        var signIn = bearer(signIn());
        var hasRun = new AtomicBoolean();
        takeBothPlaces();
        try {
            var text = longText();
            Function<String, String> work = _ -> {
                hasRun.set(true);
                return "";
            };
            assertEquals("storage-failed",
                    assertThrows(Problem.class, () -> text.with(Duration.ZERO, work)).getMessage());
            assertFalse(hasRun.get());

            var before = output.getAll().length();
            assertCode(503, "storage-failed", sendWith("x".repeat(MOST), "POST " + OWNER, signIn, JSON));
            // Other threads log too. A stack trace of this request would name the class.
            var logged = output.getAll().substring(before);
            assertFalse(logged.contains(LongText.class.getName()), logged);
        } finally {
            LongText.PLACES.release(2);
        }
    }

    /** Nothing interrupts a request today. If something does, it is no reason to run without a place. */
    @Test
    void whoIsInterrupted() {
        var text = longText();
        Thread.currentThread().interrupt();

        var problem = assertThrows(Problem.class, () -> text.with(String::length));

        assertTrue(Thread.interrupted(), "the thread no longer knows it");
        assertEquals("storage-failed", problem.getMessage());
    }

    @Test
    void whatTheWorkThrowsComesThroughAndThePlaceIsGivenBack() {
        var mistake = new IllegalArgumentException("made up");
        var text = longText();

        assertSame(mistake, assertThrows(IllegalArgumentException.class, () -> text.with(_ -> {
            throw mistake;
        })));
        assertEquals(2, LongText.PLACES.availablePermits());
    }

    /** Spring keeps the record until the answer is sent, so it must not keep the bytes. */
    @Test
    void theBytesAreLetGoAndASecondCallIsAMistake() {
        for (var text : List.of(text("short"), longText())) {
            assertNull(text.with(_ -> text.utf8().get()));
            assertThrows(IllegalStateException.class, () -> text.with(String::length));
        }
    }

    @Test
    void itsTextFormShowsNoContent() {
        assertFalse(text("made up").toString().contains("made up"));
    }
}
