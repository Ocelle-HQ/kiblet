// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.server.owner.ServerWithProjects;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Requests that are let in, and then wait: for the rest of their content, or for the store. */
@ServerWithProjects
class HeldTest extends RealPort {

    private static final String PROOF = "/owner/projects/content/keys";
    private static final String OWNER = "/owner/test/content";
    private static final String AGENT = "/agents/test/test/content";
    private static final ProjectId OTHER = new ProjectId("other");
    private static final String REST = "\"secret\":\"made-up\"}";
    private static final int SQLITE_BUSY = 5;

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
        var lateKey = "{\"name\":\"Late key\",\"end\":\"" + NOW.plus(Duration.ofDays(1)) + "\"}";
        for (var change : List.<Change>of(() -> access.newPassword(HASH, NOW),
                () -> access.signIns().forEach(one -> access.endSignIn(one.id())),
                () -> clock.set(NOW.plus(Duration.ofMinutes(10))),
                () -> clock.set(NOW.plus(TWELVE_HOURS)))) {
            clock.set(NOW);
            assertCode(401, "refused",
                    whileTheStoreIsHeld("POST /owner/projects/other/keys", lateKey, proven(), change));
            assertTrue(access.keys(OTHER).stream().noneMatch(key -> key.name().equals("Late key")));
        }
    }

    private static void assertCode(int status, String code, Received answer) {
        assertEquals(status + " " + code, answer.status() + " " + codeOf(answer));
    }

    private OwnerDesk desk() {
        return kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON));
    }

    private ProjectId publicProject() {
        var id = new ProjectId("h-" + UUID.randomUUID());
        desk().makeProject(id, "Example", Set.of());
        desk().setPublic(id, true);
        return id;
    }

    private boolean isPublic(ProjectId id) {
        return desk().projects().stream().filter(project -> project.id().equals(id)).findFirst().orElseThrow()
                .isPublic();
    }

    /** The door let it in, and says no when the store is free. */
    private void assertNotStored(int status, String code, Change meanwhile) throws Exception {
        clock.set(NOW);
        var project = publicProject();

        assertCode(status, code, whileTheStoreIsHeld("DELETE /owner/projects/" + project.value() + "/public", "",
                proven(), meanwhile));

        assertTrue(isPublic(project), code);
    }

    @Test
    void aChangeThatWaitedIsNotStoredAfterTheSignInHasEnded() throws Exception {
        assertNotStored(401, "refused", () -> access.newPassword(HASH, NOW));
        assertNotStored(401, "refused", () -> access.signIns().forEach(one -> access.endSignIn(one.id())));
        assertNotStored(401, "refused", () -> clock.set(NOW.plus(TWELVE_HOURS)));
    }

    @Test
    void aChangeThatWaitedIsNotStoredAfterItsProofHasRunOut() throws Exception {
        assertNotStored(403, "fresh-proof-needed", () -> clock.set(NOW.plus(Duration.ofMinutes(10))));
    }

    @Test
    void aChangeThatWaitedIsNotStoredWithoutTheAccessFile() throws Exception {
        var away = accessFile().resolveSibling("away.db");
        try {
            assertNotStored(503, "storage-failed", () -> Files.move(accessFile(), away));
        } finally {
            Files.move(away, accessFile());
        }
    }

    /**
     * What the door cannot stop: the change is written down already and waits only for a reader, such as a backup.
     * {@code docs/access.md} says so.
     */
    @Test
    void aChangeThatIsBeingWrittenIsStored() throws Exception {
        // Their first readings write too, and must not be taken for the change.
        until(() -> desk().sources().stream().allMatch(source -> source.failure().isPresent()),
                "the sources were not read");
        var project = publicProject();
        try (var backup = DriverManager.getConnection("jdbc:sqlite:" + database);
                var reading = backup.createStatement();
                var later = DriverManager.getConnection("jdbc:sqlite:" + database);
                var asking = later.createStatement()) {
            asking.execute("PRAGMA busy_timeout = 0");
            reading.execute("BEGIN");
            read(reading);
            try (var socket = begin("DELETE /owner/projects/" + project.value() + "/public HTTP/1.1\r\n"
                    + "Host: 127.0.0.1\r\n" + bearer(proven()) + "\r\n\r\n")) {
                // From here on a new reader has to wait: the change is at its end.
                until(() -> isRefusedAsBusy(asking), "the change did not get to its end");
                access.newPassword(HASH, NOW);
                reading.execute("ROLLBACK");

                assertEquals(204, receive(socket, false).status());
            }
        }
        assertFalse(isPublic(project));
    }

    private static void read(Statement reader) throws SQLException {
        try (var row = reader.executeQuery("SELECT count(*) FROM sqlite_master")) {
            row.next();
        }
    }

    private static boolean isRefusedAsBusy(Statement reader) throws SQLException {
        try {
            read(reader);
            return false;
        } catch (SQLException e) {
            if (e.getErrorCode() == SQLITE_BUSY) {
                return true;
            }
            throw e;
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
