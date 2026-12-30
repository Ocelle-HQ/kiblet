// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.boot.test.context.SpringBootTest.UseMainMethod.ALWAYS;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.server.access.Secrets;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

// The address is set here so that a SERVER_ADDRESS in the shell cannot move the server away from
// the client. PackagedJarTest proves the default.
@SpringBootTest(
        useMainMethod = ALWAYS,
        webEnvironment = RANDOM_PORT,
        properties = "server.address=127.0.0.1")
@ExtendWith(OutputCaptureExtension.class)
class KibletServerTest {

    private static final String OPEN = "X-Test-Open";

    @TempDir
    private static Path temp;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("kiblet.database", () -> temp.resolve("kiblet.db").toString());
    }

    @Value("${local.server.port}")
    private int port;
    @Autowired
    private AccessStore access;

    @Test
    void healthIsUp() throws Exception {
        HttpResponse<String> response = get("/actuator/health");

        assertEquals(200, response.statusCode());
        assertEquals("{\"status\":\"UP\"}", response.body());
    }

    /** Asked behind the door, because every stranger gets the refusal for everything. */
    @Test
    void theActuatorListPageIsOff() throws Exception {
        assertEquals(404, get("/actuator", OPEN, "yes").statusCode());
        assertRefused(get("/actuator"));
    }

    @Test
    void anUnknownPathIsRefusedAlsoForTheOwner() throws Exception {
        var secret = Secrets.newSignIn();
        access.makeOwner(new OwnerAccount("Test Owner", "made-up hash", Instant.now()));
        access.addSignIn(new SignIn(UUID.randomUUID(), Secrets.fingerprint(secret), "Test app", Instant.now(),
                Instant.now().plusSeconds(3600), Optional.empty()), "made-up hash");

        assertRefused(get("/unknown"));
        assertRefused(get("/unknown", "Authorization", "Bearer " + secret.text()));
        assertEquals(404, get("/owner/unknown", "Authorization", "Bearer " + secret.text()).statusCode());
    }

    /** The thread of a request has no name. */
    @Test
    void aThreadThatDiedIsNamedAlsoWithoutAName(CapturedOutput output) {
        var nameless = Thread.ofVirtual().unstarted(() -> {});

        KibletServer.threadDied(nameless, new IllegalStateException("made up"));
        KibletServer.threadDied(Thread.ofPlatform().name("made-up name").unstarted(() -> {}),
                new IllegalStateException("made up"));

        assertTrue(output.getAll().contains("The thread VirtualThread[#" + nameless.threadId() + "]"),
                output.getAll());
        assertTrue(output.getAll().contains("The thread made-up name died"), output.getAll());
    }

    private static void assertRefused(HttpResponse<String> response) {
        assertEquals(401, response.statusCode());
        assertTrue(response.body().contains("\"code\":\"refused\""), response.body());
    }

    private HttpResponse<String> get(String path, String... headers) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
            if (headers.length > 0) {
                request.headers(headers);
            }
            return client.send(request.build(), BodyHandlers.ofString());
        }
    }

    /** Opens every address to a request with this header. */
    @TestConfiguration(proxyBeanMethods = false)
    static class OpenDoor {

        @Bean
        @Order(0)
        SecurityFilterChain openForThisTest(HttpSecurity http) {
            return http.securityMatcher(request -> request.getHeader(OPEN) != null)
                    .authorizeHttpRequests(rules -> rules.anyRequest().permitAll()).build();
        }
    }
}
