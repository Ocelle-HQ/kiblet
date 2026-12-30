// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Requests that are let in, and send the rest of their content only later. */
class HeldTest extends RealPort {

    private static final String PROOF = "/owner/projects/content/keys";
    private static final String OWNER = "/owner/test/content";
    private static final String AGENT = "/agents/test/test/content";
    private static final ProjectId OTHER = new ProjectId("other");
    private static final String REST = "\"secret\":\"made-up\"}";

    private interface Change {
        void run() throws Exception;
    }

    @BeforeEach
    void nothingIsRead() {
        TestAddresses.READING.drainPermits();
    }

    private static void awaitReading(int requests) throws InterruptedException {
        assertTrue(TestAddresses.READING.tryAcquire(requests, 1, TimeUnit.MINUTES), "not all of them are read");
    }

    private Socket hold(String address, String header) throws Exception {
        return begin("POST " + address + " HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Type: application/json\r\n" + header
                + "\r\nContent-Length: " + (REST.length() + 1) + "\r\n\r\n{");
    }

    private Received held(String address, Secret secret, String rest, Change meanwhile) throws Exception {
        try (var socket = hold(address, bearer(secret))) {
            awaitReading(1);
            meanwhile.run();
            socket.getOutputStream().write(rest.getBytes(StandardCharsets.US_ASCII));
            return receive(socket, false);
        }
    }

    /** Refused like a new request, and the code of the address does not run. */
    private void assertRefused(int status, String address, Secret secret, Change meanwhile) throws Exception {
        var runs = TestAddresses.RUNS.get();

        var answer = held(address, secret, REST, meanwhile);

        assertEquals(status, answer.status(), answer.content());
        assertEquals(sendWith("{" + REST, "POST " + address, "Content-Type: application/json", bearer(secret)), answer);
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    private Secret proven() {
        return signIn(NOW.plus(TWELVE_HOURS), Optional.of(NOW));
    }

    @Test
    void whatIsStillGoodGetsIn() throws Exception {
        for (var address : List.of(PROOF, OWNER)) {
            assertEquals("7", held(address, proven(), REST, () -> {}).content());
        }
        assertEquals("7", held(AGENT, key("test"), REST, () -> {}).content());
    }

    @Test
    void aProofCanRunOut() throws Exception {
        assertRefused(403, PROOF, proven(), () -> clock.set(NOW.plus(Duration.ofMinutes(10))));
    }

    @Test
    void aSignInCanEnd() throws Exception {
        for (var address : List.of(PROOF, OWNER)) {
            assertRefused(401, address, proven(), () -> access.signIns().forEach(one -> access.endSignIn(one.id())));
            assertRefused(401, address, proven(), () -> access.newPassword(HASH, NOW));
            assertRefused(401, address, proven(), () -> clock.set(NOW.plus(TWELVE_HOURS)));
            clock.set(NOW);
        }
    }

    /**
     * The reading of a source holds the store for seconds. The access file is another one, so what is done there does
     * not wait.
     */
    @Test
    void aSignInThatEndsWhileTheStoreIsHeldMakesNoKey() throws Exception {
        for (var change : List.<Change>of(() -> access.newPassword(HASH, NOW),
                () -> access.signIns().forEach(one -> access.endSignIn(one.id())),
                () -> clock.set(NOW.plus(Duration.ofMinutes(10))),
                () -> clock.set(NOW.plus(TWELVE_HOURS)))) {
            clock.set(NOW);
            assertCode(401, "refused", madeWhileTheStoreIsHeld(change));
            assertTrue(access.keys(OTHER).stream().noneMatch(key -> key.name().equals("Late key")));
        }
    }

    private static void assertCode(int status, String code, Received answer) {
        assertEquals(status + " " + code, answer.status() + " " + codeOf(answer));
    }

    private Received madeWhileTheStoreIsHeld(Change meanwhile) throws Exception {
        var content = "{\"name\":\"Late key\",\"end\":\"" + NOW.plus(Duration.ofDays(1)) + "\"}";
        try (var other = DriverManager.getConnection("jdbc:sqlite:" + database);
                var holding = other.createStatement()) {
            holding.execute("BEGIN EXCLUSIVE");
            try (var socket = begin("POST /owner/projects/other/keys HTTP/1.1\r\nHost: 127.0.0.1\r\n"
                    + "Content-Type: application/json\r\n" + bearer(proven()) + "\r\nContent-Length: "
                    + content.length() + "\r\n\r\n" + content)) {
                awaitReading(1);
                // Time to go through the door, which nothing says. If it is too short, this shows less and stays green.
                Thread.sleep(500);
                meanwhile.run();
                holding.execute("ROLLBACK");
                return receive(socket, false);
            }
        }
    }

    /** An address may take content that can be missing. Then it must not run either. */
    @Test
    void contentCanTurnOutToBeEmpty() throws Exception {
        // Other tests send to this address too.
        TestAddresses.ENTERED.drainPermits();
        for (var hasEnded : List.of(false, true)) {
            var runs = TestAddresses.RUNS.get();
            try (var socket = begin("POST /owner/test/optional HTTP/1.1\r\nHost: 127.0.0.1\r\n" + bearer(signIn())
                    + "\r\nContent-Type: application/json\r\nTransfer-Encoding: chunked\r\n\r\n")) {
                assertTrue(TestAddresses.ENTERED.tryAcquire(1, TimeUnit.MINUTES), "it did not come in");
                if (hasEnded) {
                    access.newPassword(HASH, NOW);
                }
                socket.getOutputStream().write("0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));

                assertEquals(hasEnded ? 401 : 200, receive(socket, false).status());
            }
            assertEquals(hasEnded ? runs : runs + 1, TestAddresses.RUNS.get());
        }
    }

    @Test
    void aKeyCanBeWithdrawnOrEnd() throws Exception {
        assertRefused(401, AGENT, key("test"), () -> access.withdrawKeys(PROJECT, NOW));
        assertRefused(401, AGENT, key("test"), () -> clock.set(NOW.plus(TWELVE_HOURS)));
    }

    @Test
    void theAccessFileCanFail() throws Exception {
        var away = accessFile().resolveSibling("away.db");
        try {
            assertRefused(503, OWNER, signIn(), () -> Files.move(accessFile(), away));
        } finally {
            Files.move(away, accessFile());
        }
    }

    /** Content that cannot be read stops the request before anything is asked again. */
    @Test
    void brokenContentIsABadRequestAndNothingRuns() throws Exception {
        var runs = TestAddresses.RUNS.get();

        var answer = held(OWNER, signIn(), "x".repeat(REST.length()), () -> access.newPassword(HASH, NOW));

        assertEquals("400 bad-request", answer.status() + " " + codeOf(answer));
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    /** Tomcat has 200 threads. Nobody needs a password for this. */
    @Test
    void manyOfThemDoNotKeepOthersOut() throws Exception {
        var signIn = signIn();
        var earlier = signIn();
        var strangers = new ArrayList<Socket>();
        try {
            for (var i = 0; i < 210; i++) {
                strangers.add(hold("/owner/sign-ins", "X-Test: 1"));
            }
            awaitReading(210);

            assertEquals(200, send("GET /actuator/health").status());
            assertEquals(200, send("GET /owner/sign-ins", bearer(signIn)).status());
            assertEquals(200, send("GET /agents/test", bearer(key("test"))).status());
            assertEquals(201, sendWith("{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\",\"earlier\":\""
                    + earlier.text() + "\"}", "POST /owner/sign-ins", "Content-Type: application/json").status());
        } finally {
            for (var stranger : strangers) {
                stranger.close();
            }
        }
    }
}
