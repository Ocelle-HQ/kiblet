// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.TestPropertySource;

/** The operator wants to see everything in the log. Also, the server takes itself for one in a cloud. */
@TestPropertySource(properties = {"logging.level.root=TRACE", "spring.mvc.log-request-details=true",
        "spring.main.cloud-platform=kubernetes"})
@ExtendWith(OutputCaptureExtension.class)
class QuietLogTest extends RealPort {

    private static final String JSON = "Content-Type: application/json";
    private static final String FORM = "Content-Type: application/x-www-form-urlencoded";

    /** The next tests of this process would write much more than they need. */
    @AfterAll
    static void backToTheUsualLevel() {
        LoggingSystem.get(QuietLogTest.class.getClassLoader()).setLogLevel(LoggingSystem.ROOT_LOGGER_NAME,
                LogLevel.INFO);
    }

    @Test
    void noSecretGetsIntoTheLog(CapturedOutput output) throws Exception {
        var signIn = signIn();
        var key = key("test");
        var password = "made-up-password-in-the-content";

        assertEquals(200, send("GET /owner/test/asker", bearer(signIn)).status());
        assertEquals(200, send("GET /agents/test", bearer(key)).status());
        assertEquals(401, send("GET /agents/other", bearer(key)).status());
        send("GET /agents/test", "Authorization : Bearer " + key.text());
        assertEquals(200, sendWith("{\"secret\":\"" + password + "\"}", "POST /owner/test/content",
                bearer(signIn), JSON).status());
        assertEquals(400, sendWith("{\"number\":\"" + password + "\"}", "POST /owner/test/content", bearer(signIn),
                JSON).status());
        assertEquals(400, sendWith("{\"secret\":" + password, "POST /owner/test/content", bearer(signIn), JSON)
                .status());
        assertEquals(200, sendWith("secret=" + password, "POST /owner/test/form", bearer(signIn), FORM).status());
        assertEquals(400, sendWith("secret=" + password + "%zz", "POST /owner/test/form", bearer(signIn), FORM)
                .status());
        assertEquals(400, send("GET /actuator/health?made-up=%zz").status());
        send("GET /owner/test/cookies", bearer(signIn), "Cookie: made-up=" + password + "\"x");
        sendWith("--x\r\nContent-Disposition: form-data; name=\"secret\"\r\n\r\n" + password + "\r\n--x--",
                "POST /owner/test/form", bearer(signIn), "Content-Type: multipart/form-data; boundary=x");
        send("GET /owner/test/asker", bearer(signIn) + "\u0001");
        var signedIn = sendWith("{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\",\"earlier\":\"" + signIn.text()
                + "\"}", "POST /owner/sign-ins", JSON).content();
        var made = new Secret(signedIn.replaceFirst(".*\"signIn\":\"([^\"]*)\".*", "$1"));
        assertEquals(200, sendWith("{\"password\":\"" + PASSWORD + "\"}", "POST /owner/proof", bearer(made), JSON)
                .status());

        try (var client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/agents/test"))
                    .header("Authorization", "Bearer " + key.text()).build();
            // The client asks for HTTP/2, which the server does not speak.
            for (var i = 0; i < 2; i++) {
                var answer = client.send(request, BodyHandlers.ofString());
                assertEquals("200 HTTP_1_1", answer.statusCode() + " " + answer.version());
            }
        }

        LoggerFactory.getLogger(QuietLogTest.class).trace("the log is at TRACE");
        assertTrue(output.getAll().contains("the log is at TRACE"));
        for (var secret : new String[] {signIn.text(), key.text(), password, PASSWORD, made.text(),
                Secrets.fingerprint(signIn).value(), Secrets.fingerprint(key).value(),
                Secrets.fingerprint(made).value(), HASH}) {
            var lines = output.getAll().lines().filter(line -> line.contains(secret)).toList();
            assertEquals(List.of(), lines);
        }
    }

    /** Spring Boot would switch it on by itself here, and trust every private network. */
    @Test
    void nobodyCanInventAnAddress() throws Exception {
        assertEquals("127.0.0.1", send("GET /owner/test/visitor", bearer(signIn()), "X-Forwarded-For: 192.0.2.7")
                .content());
    }
}
