// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static dev.ocelle.kiblet.source.git.TestServer.send;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.SourceFailed;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import java.util.logging.StreamHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

/** The key stays out of every message, log and file, also when the server writes it into its answer. */
class KeyTest {

    private static final String KEY = "made-up-key";
    private static final String IN_HEADER =
            Base64.getEncoder().encodeToString(("x-access-token:" + KEY).getBytes(UTF_8));
    private static final List<String> FORMS =
            List.of(KEY, IN_HEADER, Base64.getEncoder().withoutPadding().encodeToString(KEY.getBytes(UTF_8)));

    @TempDir
    Path temp;

    @Test
    void theKeyIsNowhereAfterAnyReading() throws Exception {
        var echo = KEY + " " + IN_HEADER;
        var answers = new LinkedHashMap<TestServer.Answer, Failure>();
        answers.put((exchange, request) -> send(exchange, 401, new byte[0], "WWW-Authenticate",
                "Basic realm=\"" + echo + "\""), Failure.REFUSED);
        answers.put((exchange, request) -> send(exchange, 302, new byte[0], "Location",
                exchange.getRequestURI() + "&" + KEY + IN_HEADER), Failure.MOVED);
        answers.put((exchange, request) -> send(exchange, 500, echo.getBytes(UTF_8)), Failure.NOT_REACHED);
        answers.put((exchange, request) -> send(exchange, 200, new byte[0], "Content-Encoding", echo), Failure.OTHER);
        answers.put((exchange, request) -> send(exchange, 200, echo.getBytes(UTF_8), "Content-Type", echo),
                Failure.OTHER);
        answers.put((exchange, request) -> send(exchange, 200, line("ERR " + echo), "Content-Type",
                TestServer.type(exchange)), Failure.OTHER);
        answers.put((exchange, request) -> !TestServer.isQuestion(exchange) && send(exchange, 200,
                line("ERR " + echo), "Content-Type", TestServer.type(exchange)), Failure.OTHER);
        for (var band : List.of("\2", "\3")) {
            answers.put((exchange, request) -> request.isFetch() && send(exchange, 200,
                    join(line("packfile\n"), line(band + echo + "\n")), "Content-Type",
                    TestServer.type(exchange)), Failure.OTHER);
        }
        answers.put((exchange, request) -> false, null);

        var log = new ByteArrayOutputStream();
        var root = Logger.getLogger("");
        var level = root.getLevel();
        var handler = new StreamHandler(log, new SimpleFormatter());
        handler.setLevel(Level.ALL);
        root.setLevel(Level.ALL);
        root.addHandler(handler);
        try {
            readWith(answers, handler, log);
        } finally {
            root.removeHandler(handler);
            root.setLevel(level);
        }
    }

    @Test
    void aLoggerThatWasThereBeforeDoesNotHaveTheKeyEither() throws Exception {
        try (var repository = TestRepository.bare(temp.resolve("rules.git"));
                var server = new TestServer(repository.repository())) {
            repository.write("docs/a.md", "a");
            var trust = temp.resolve("trust.p12");
            TestCertificate.writeTo(trust);

            var child = ReadingChild.start(LogChild.class, temp.resolve("copies"), server.address(), trust);
            var output = new String(child.getInputStream().readAllBytes(), UTF_8);

            assertEquals(0, child.waitFor(), output);
            assertTrue(output.contains("docs/a.md"), output);
            assertHasNoKey("the log", output);
        }
    }

    private void readWith(Map<TestServer.Answer, Failure> answers, Handler handler, ByteArrayOutputStream log)
            throws Exception {
        try (var repository = TestRepository.bare(temp.resolve("rules.git"));
                var server = new TestServer(repository.repository())) {
            repository.write("docs/a.md", "a");
            var key = Sources.key(server.address());
            try (var sources = Sources.open(temp.resolve("copies"), Sources.LIMITS, key)) {
                var source = sources.source(key, Optional.of(() -> KEY));
                var number = 0;
                for (var answer : answers.entrySet()) {
                    server.answer(answer.getKey());
                    var thrown = new StringWriter();
                    Failure failure = null;
                    try {
                        source.newest(Optional.empty());
                    } catch (SourceFailed e) {
                        failure = e.failure();
                        e.printStackTrace(new PrintWriter(thrown, true));
                    }
                    number++;
                    assertEquals(answer.getValue(), failure, "answer " + number + ": " + thrown);
                    assertTrue(server.takeRequests().getFirst().authorization().contains(IN_HEADER));
                    assertHasNoKey("the failure of answer " + number, thrown.toString());
                    for (var file : filesOf(temp.resolve("copies"))) {
                        assertHasNoKey(file.toString(), Files.readString(file, ISO_8859_1));
                    }
                }
            }
        }
        Logger.getLogger("sun.net.www.protocol.http.Other").finest("the log of the JDK is here");
        LoggerFactory.getLogger("org.eclipse.jgit.Other").warn("the log of JGit is here");
        handler.flush();
        var text = log.toString(UTF_8);
        assertTrue(text.contains("the log of the JDK is here") && text.contains("the log of JGit is here"), text);
        assertHasNoKey("the log", text);
    }

    private static void assertHasNoKey(String where, String text) {
        for (var form : FORMS) {
            assertFalse(text.contains(form), () -> where + " holds the key: "
                    + text.lines().filter(line -> line.contains(form)).findFirst().orElse(""));
        }
    }

    private static List<Path> filesOf(Path folder) throws IOException {
        try (var paths = Files.walk(folder)) {
            return paths.filter(Files::isRegularFile).toList();
        }
    }

    private static byte[] line(String text) {
        return "%04x%s".formatted(text.length() + 4, text).getBytes(UTF_8);
    }

    private static byte[] join(byte[] first, byte[] second) {
        var both = new ByteArrayOutputStream();
        both.writeBytes(first);
        both.writeBytes(second);
        return both.toByteArray();
    }
}
