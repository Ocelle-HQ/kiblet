// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.server.charter.CharterLimits;
import dev.ocelle.kiblet.server.charter.StandIn;
import dev.ocelle.kiblet.server.follow.Follower;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

/** With the add-on on, and an hour between two publications that nobody asks for. */
class CharterAddressesTest extends WithRules {

    private static final StandIn SERVICE = StandIn.start();
    private static final String ATTEMPT = "POST /owner/charters/test/attempts";

    /** Both projects of {@code RealPort}, and one that is not there. */
    @DynamicPropertySource
    static void charters(DynamicPropertyRegistry registry) throws IOException {
        var token = Files.writeString(Files.createTempDirectory("charter").resolve("token"), StandIn.TOKEN);
        registry.add("kiblet.charter.address", SERVICE::address);
        registry.add("kiblet.charter.token-file", token::toString);
        registry.add("kiblet.charter.projects", () -> "test,not-there,other");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Times {

        @Bean
        Follower.Times times() {
            return new Follower.Times(Duration.ofHours(1), Duration.ofHours(1), Duration.ofHours(1));
        }

        @Bean
        CharterLimits limits() {
            return CharterLimits.REAL;
        }
    }

    @AfterEach
    void heal() {
        SERVICE.heal();
    }

    @AfterAll
    static void stop() {
        SERVICE.close();
    }

    private JsonNode charter(int place) throws IOException {
        return get("/owner/charters").get("items").get(place);
    }

    @Test
    void eachNamedProjectSaysHowItsCharterStands() throws Exception {
        until(() -> charter(1).get("reason").asString().equals("no-project") && charter(2).get("upToDate").asBoolean(),
                "the publications did not end");

        var answer = get("/owner/charters");

        assertEquals(true, answer.get("on").asBoolean());
        assertEquals(List.of("test", "not-there", "other"), each(answer, "project"));
        assertEquals(List.of("kiblet-test", "kiblet-not-there", "kiblet-other"), each(answer, "charter"));
        var missing = charter(1);
        assertEquals("false true", missing.get("upToDate") + " " + missing.get("atLeast"));
        var right = charter(2);
        assertEquals("true null false", right.get("upToDate") + " " + right.get("reason") + " " + right.get("atLeast"));
        var start = Instant.parse(missing.get("since").asString());
        assertTrue(start.isBefore(Instant.parse(right.get("since").asString())), answer::toString);
    }

    /** SC-008 of the specification: not only after the next hour. */
    @Test
    void anAttemptBeginsDuringAWaitAndTheRequestDoesNotWaitForIt() throws Exception {
        until(() -> charter(0).get("upToDate").asBoolean(), "the publication did not end");
        var began = new CountDownLatch(1);
        SERVICE.fault(request -> true, call -> {
            began.countDown();
            SERVICE.hangs().handle(call);
        });

        assertEquals(202, ask(ATTEMPT, "", bearer(signIn())).status());

        assertTrue(began.await(2, TimeUnit.SECONDS), "no call within 2 seconds");
        assertEquals(202, ask(ATTEMPT, "", bearer(signIn())).status());
        assertEquals(true, charter(0).get("upToDate").asBoolean());
    }

    /** The first is there, but no setting names it. */
    @Test
    void anAttemptForAnotherProjectIsRefused() throws Exception {
        var fourth = project().value();
        for (var other : List.of(fourth, "no-such-project", "No%20Identifier", "kiblet-test")) {
            assertCode(404, "unknown-charter", ask("POST /owner/charters/" + other + "/attempts", "", bearer(signIn())));
        }
    }

    /** Story 4.5. */
    @Test
    void anAgentIsRefused() throws Exception {
        var refusal = send("GET /unknown");
        for (var request : List.of("GET /owner/charters", ATTEMPT)) {
            assertEquals(refusal, send(request, bearer(key("test"))));
            assertNotEquals(refusal, send(request, bearer(signIn())));
        }
    }
}
