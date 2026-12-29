// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.boot.test.context.SpringBootTest.UseMainMethod.ALWAYS;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

// The address is set here so that a SERVER_ADDRESS in the shell cannot move the server away from
// the client. PackagedJarTest proves the default.
@SpringBootTest(
        useMainMethod = ALWAYS,
        webEnvironment = RANDOM_PORT,
        properties = "server.address=127.0.0.1")
class KibletServerTest {

    @TempDir
    private static Path temp;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("kiblet.database", () -> temp.resolve("kiblet.db").toString());
    }

    @Value("${local.server.port}")
    private int port;

    @Test
    void healthIsUp() throws Exception {
        HttpResponse<String> response = get("/actuator/health");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"UP\""), response.body());
    }

    @Test
    void theActuatorListPageIsOff() throws Exception {
        assertEquals(404, get("/actuator").statusCode());
    }

    @Test
    void anUnknownPathIsNotFound() throws Exception {
        assertEquals(404, get("/unknown").statusCode());
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
            URI uri = URI.create("http://127.0.0.1:" + port + path);
            return client.send(HttpRequest.newBuilder(uri).build(), BodyHandlers.ofString());
        }
    }
}
