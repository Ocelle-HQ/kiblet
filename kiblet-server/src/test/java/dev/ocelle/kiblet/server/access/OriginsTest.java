// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.TestPropertySource;

/**
 * With two named pages. {@link OneRefusalTest} has the server without any. The proxies are here only to share the
 * server of the tests in {@code owner} that need them.
 */
@TestPropertySource(properties = {"kiblet.proxies=127.0.0.1, 192.0.2.0/24",
        "kiblet.origins=https://app.example, http://127.0.0.1:5173"})
@ExtendWith(OutputCaptureExtension.class)
class OriginsTest extends RealPort {

    private static final String PAGE = "Origin: https://app.example";
    private static final String[] QUESTION = {PAGE, "Access-Control-Request-Method: DELETE",
            "Access-Control-Request-Headers: authorization,content-type"};

    @Test
    void theBrowsersQuestionIsAnsweredForEveryAddressAlike() throws Exception {
        var runs = TestAddresses.RUNS.get();
        var answer = send("OPTIONS /owner/projects/test/public", QUESTION);

        assertEquals(200, answer.status());
        assertEquals("https://app.example", answer.header("Access-Control-Allow-Origin"));
        assertEquals("GET,POST,PUT,DELETE", answer.header("Access-Control-Allow-Methods"));
        assertEquals("authorization, content-type", answer.header("Access-Control-Allow-Headers"));
        assertNull(answer.header("Access-Control-Allow-Credentials"));
        assertEquals("", answer.content());
        for (var address : List.of("/owner/unknown", "/owner/sign-ins", "/unknown", "/test-without-a-door")) {
            assertEquals(answer, send("OPTIONS " + address, QUESTION));
        }
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    @Test
    void aNamedPageCanReadEveryAnswer() throws Exception {
        var signIn = bearer(signIn());
        var answers = List.of(
                send("GET /owner/test/asker", PAGE, signIn),
                send("GET /owner/test/asker", PAGE),
                send("GET /owner/test/asker", PAGE, bearer(Secrets.newSignIn())),
                send("GET /unknown", PAGE, signIn),
                send("POST /owner/projects/test/keys", PAGE, signIn),
                send("GET /owner/unknown", PAGE, signIn),
                send("GET /owner/test/fails/wait", PAGE, signIn),
                send("GET /owner/test/fails/mistake", PAGE, signIn),
                send("GET /owner/test/fails/429", PAGE, signIn));

        assertEquals(List.of(200, 401, 401, 401, 403, 404, 429, 500, 400),
                answers.stream().map(Received::status).toList());
        for (var answer : answers) {
            assertEquals("https://app.example", answer.header("Access-Control-Allow-Origin"));
            assertEquals("Retry-After", answer.header("Access-Control-Expose-Headers"));
            assertNull(answer.header("Access-Control-Allow-Credentials"));
        }
        assertEquals("7", answers.get(6).header("Retry-After"));
        assertEquals("http://127.0.0.1:5173", send("GET /owner/test/asker", "Origin: http://127.0.0.1:5173", signIn)
                .header("Access-Control-Allow-Origin"));
    }

    @Test
    void everyOtherPageIsRefusedAlsoWithARightSecret() throws Exception {
        var runs = TestAddresses.RUNS.get();
        var refusal = send("GET /owner/test/asker", "Origin: https://unknown.example");
        assertEquals(401, refusal.status());
        assertNull(refusal.header("Access-Control-Allow-Origin"));

        var secret = signIn(NOW.plus(Duration.ofHours(1)), Optional.of(NOW));
        for (var origin : List.of("null", "", " ", "https://unknown.example", "http://127.0.0.1:" + port,
                "http://app.example", "https://app.example:443", "https://app.example/", "HTTPS://APP.EXAMPLE",
                "https://app.example.", "https://app.example.unknown.example", "https://sub.app.example",
                "https://app.example, https://app.example", "https://app.example https://unknown.example", "*",
                "https://app.example\u0085")) {
            for (var request : List.of("GET /owner/test/asker", "POST /owner/projects/test/keys",
                    "POST /owner/sign-ins", "OPTIONS /owner/test/asker", "GET /actuator/health", "GET /unknown")) {
                assertEquals(refusal, send(request, "Origin: " + origin, bearer(secret)), request + " " + origin);
                assertEquals(refusal, send(request, "Origin: " + origin), request + " " + origin);
            }
        }
        // The page of a foreign name that leads to this server.
        assertEquals(refusal, sendRaw("GET /owner/test/asker HTTP/1.1\r\nHost: unknown.example:" + port
                + "\r\nOrigin: http://unknown.example:" + port + "\r\n" + bearer(secret) + "\r\n\r\n"));
        assertEquals(refusal, send("GET /owner/test/asker", PAGE, "Origin: https://unknown.example", bearer(secret)));
        assertEquals(refusal, send("GET /owner/test/asker", "Origin: https://unknown.example", PAGE, bearer(secret)));
        assertEquals(refusal, send("GET /owner/test/asker", PAGE, PAGE, bearer(secret)));
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    /** The browser tells its user nothing, so the log is the only place that says why. */
    @Test
    void aPageThatIsNotNamedIsInTheLogOnceInTenMinutes(CapturedOutput output) throws Exception {
        // Other tests of this server may have caused one a moment ago.
        clock.set(NOW.plus(Duration.ofHours(1)));
        send("GET /actuator/health", PAGE);
        send("GET /agents/test", "Origin: https://unknown.example");
        send("GET /owner/projects", PAGE, PAGE);
        assertEquals(List.of(), warnings(output), "naming it would not help");

        send("OPTIONS /owner/sign-ins", "Origin: https://unknown.example");
        send("OPTIONS /owner/sign-ins", "Origin: https://unknown.example");
        assertEquals(1, warnings(output).size(), output.getAll());
        assertTrue(warnings(output).getFirst().contains(" WARN ")
                && warnings(output).getFirst().contains("'https://unknown.example'"), output.getAll());

        clock.set(clock.instant().plus(Duration.ofMinutes(10)).minusMillis(1));
        send("GET /owner/projects", "Origin: https://unknown.example");
        assertEquals(1, warnings(output).size(), output.getAll());
        clock.set(clock.instant().plusMillis(1));
        send("GET /owner/projects", "Origin: a\u00e9" + "b".repeat(1_000));
        assertEquals(2, warnings(output).size(), output.getAll());
        assertTrue(warnings(output).getLast().contains("'a?" + "b".repeat(98) + "'"), output.getAll());
    }

    private static List<String> warnings(CapturedOutput output) {
        return output.getAll().lines().filter(line -> line.contains("kiblet.origins")).toList();
    }

    @Test
    void healthAndTheAgentsDoorKnowNoPageAtAll() throws Exception {
        var refusal = send("GET /owner/test/asker", "Origin: https://unknown.example");
        var key = bearer(key("test"));

        assertEquals(refusal, send("GET /actuator/health", PAGE));
        assertEquals(refusal, send("OPTIONS /actuator/health", QUESTION));
        for (var address : List.of("/agents/test", "/agents/test/test/asker", "/%61gents/test", "/agents",
                "/agents/")) {
            assertEquals(refusal, send("GET " + address, PAGE, key));
            assertEquals(refusal, send("OPTIONS " + address, QUESTION));
        }
        assertEquals(200, send("GET /agents/test", key).status());
        assertEquals(200, send("GET /actuator/health").status());
    }

    /** With a named page, others still learn nothing from the secret. */
    @Test
    void theRefusalIsStillOne() throws Exception {
        var refusal = send("GET /unknown");
        for (var headers : List.of(new String[0], new String[] {bearer(key("test"))}, new String[] {bearer(signIn())},
                new String[] {bearer(Secrets.newKey())})) {
            assertEquals(refusal, send("GET /unknown", headers));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "null", "app.example", "https://", "//app.example", "https://app.example/",
            "https://app.example/page", "https://app.example?x", "https://app.example#x", "https://me@app.example",
            "https://*.example", "https://App.example", "HTTPS://app.example", "https://app.example:", "https://a..b",
            "https://app.example:443", "http://app.example:80", "https://app.example:0443",
            "https://b\u00fccher.example", "https://app.example https://b.example",
            "https://app.example;https://b.example",
            "https://app.example,", ",", "https://app.example,*"})
    void aWrongEntryStopsTheStart(String setting) {
        var message = assertThrows(BadSetting.class, () -> new Origins(setting, clock)).getMessage();

        assertTrue(message.startsWith("kiblet.origins: '"), message);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://app.example", "http://localhost:3000", "http://[::1]:5173",
            "https://app.example:80", "http://app.example:443", "capacitor://localhost", "tauri://localhost",
            "https://xn--bcher-kva.example, https://b_c.example"})
    void aRightEntryIsAccepted(String setting) {
        assertTrue(new Origins(setting, clock).forNamedPages().isPresent());
    }

    @Test
    void anEmptySettingNamesNoPage() {
        assertTrue(Origins.from(new MockEnvironment(), clock).forNamedPages().isEmpty());
        assertTrue(new Origins(" ", clock).forNamedPages().isEmpty());
    }

    @Test
    void aBrokenPlaceholderIsNamedButNotShown() {
        var settings = new MockEnvironment().withProperty("kiblet.origins", "made-up-${nothing}");

        assertEquals("The setting kiblet.origins has a ${...} in its value that cannot be replaced.",
                assertThrows(BadSetting.class, () -> Origins.from(settings, clock)).getMessage());
    }
}
