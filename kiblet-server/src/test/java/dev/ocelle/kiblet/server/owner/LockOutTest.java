// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.server.KibletServer;
import dev.ocelle.kiblet.server.access.Passwords;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import dev.ocelle.kiblet.server.access.TestAddresses;
import dev.ocelle.kiblet.server.access.Waits;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.test.context.TestPropertySource;

/** Somebody guesses passwords and does not stop. The clock is the one of the test, so nobody waits. */
@TestPropertySource(properties = {"kiblet.proxies=127.0.0.1, 192.0.2.0/24",
        "kiblet.origins=https://app.example, http://127.0.0.1:5173"})
class LockOutTest extends AgainstTheFile {

    private final String address = newAddress();

    @Autowired
    private Waits waits;

    private static void assertSignedIn(Received answer) {
        assertEquals(201, answer.status(), answer.content());
    }

    /** A sign-in from another address, which has ended. */
    private String endedSignIn() {
        var secret = signIn();
        access.endSignIn(access.signIn(Secrets.fingerprint(secret)).orElseThrow().id());
        return secret.text();
    }

    /** Until this place has to wait. */
    private void guess(String from, String earlier) throws Exception {
        for (var i = 0; i < 5; i++) {
            assertCode(403, "wrong-password", askToSignIn(from, WRONG, earlier));
        }
        assertCode(429, "wait", askToSignIn(from, WRONG, earlier));
    }

    @Test
    void whoGuessesForADayDoesNotKeepAKnownAppOut() throws Exception {
        var earlier = endedSignIn();
        var end = NOW.plus(Duration.ofHours(24));
        var checked = 0;
        var longest = 0L;
        while (clock.instant().isBefore(end)) {
            var guess = askToSignIn(address, WRONG, null);
            if (guess.status() == 403) {
                // 4 without a wait, 10 with waits of 1 to 512 seconds after them, then one every 15 minutes.
                assertTrue(++checked <= 111, "more guesses than the waits allow");
                assertSignedIn(askToSignIn(address, PASSWORD, earlier));
            } else {
                assertCode(429, "wait", guess);
                assertCode(429, "wait", askToSignIn(address, PASSWORD, null));
                assertSignedIn(askToSignIn(address, PASSWORD, earlier));
                var seconds = contentOf(guess).get("retryAfterSeconds").asLong();
                assertEquals(guess.header("Retry-After"), Long.toString(seconds));
                longest = Math.max(longest, seconds);
                clock.set(clock.instant().plusSeconds(seconds));
            }
        }

        assertEquals(900, longest);
    }

    @Test
    void aNewPasswordDoesNotMakeAnAppUnknown() throws Exception {
        var earlier = signIn().text();
        guess(address, null);
        var other = "made-up other password";
        access.newPassword(new Passwords(4).hash(new Secret(other)), NOW);
        try {
            assertCode(429, "wait", askToSignIn(address, other, null));
            assertSignedIn(askToSignIn(address, other, earlier));
        } finally {
            access.newPassword(HASH, NOW);
        }
    }

    /** A second server with the same access file knows what the first one stored, and none of its counts. */
    @Test
    void aRestartDoesNotMakeAnAppUnknown() throws Exception {
        var earlier = endedSignIn();
        var first = port;
        try (var second = new SpringApplicationBuilder(KibletServer.class, TestAddresses.class).run(
                "--server.address=127.0.0.1", "--server.port=0", "--kiblet.proxies=127.0.0.1",
                "--kiblet.database=" + Files.createTempDirectory("restarted").resolve("kiblet.db"),
                "--kiblet.access-file=" + accessFile())) {
            port = Integer.parseInt(second.getEnvironment().getProperty("local.server.port"));
            guess(address, null);

            assertCode(429, "wait", askToSignIn(address, PASSWORD, null));
            assertSignedIn(askToSignIn(address, PASSWORD, earlier));
        } finally {
            port = first;
        }
    }

    /** What cannot be looked up, and what is not known, change nothing, and the answers do not tell. */
    @Test
    void anUnknownEarlierSignInChangesNothing() throws Exception {
        var wrong = askToSignIn(address, WRONG, null);
        assertCode(403, "wrong-password", wrong);
        for (var unknown : List.of(Secrets.newSignIn().text(), "", "made-up")) {
            assertEquals(wrong, askToSignIn(address, WRONG, unknown));
        }
        assertEquals(wrong, askToSignIn(address, WRONG, null));

        var wait = askToSignIn(address, PASSWORD, null);
        assertCode(429, "wait", wait);
        for (var unknown : List.of(Secrets.newSignIn().text(), "", "made-up", key("test").text())) {
            assertEquals(wait, askToSignIn(address, PASSWORD, unknown));
        }
        clock.set(NOW.plusSeconds(1));
        var signedIn = askToSignIn(address, PASSWORD, "made-up");
        assertSignedIn(signedIn);
        assertEquals(List.of("end", "id", "passwordSetAt", "signIn"),
                contentOf(signedIn).propertyNames().stream().sorted().toList());
    }

    /** It opens nothing, neither as a sign-in nor without the password. */
    @Test
    void whoStoleAnEarlierSignInMakesOnlyThatOneWait() throws Exception {
        var stolen = signIn();
        var another = endedSignIn();

        guess(address, stolen.text());

        assertCode(429, "wait", askToSignIn(newAddress(), PASSWORD, stolen.text()));
        assertCode(429, "wait", prove(stolen, PASSWORD));
        assertSignedIn(askToSignIn(address, PASSWORD, another));
        assertSignedIn(askToSignIn(address, PASSWORD, null));
        assertEquals(200, prove(signIn(), PASSWORD).status());
        assertEquals(401, ask("GET /owner/sign-ins", "", bearer(new Secret(another))).status());
    }

    @Test
    void whoGuessesProofsMakesOnlyThatSignInWait() throws Exception {
        var stolen = signIn();
        for (var i = 0; i < 5; i++) {
            assertCode(403, "wrong-password", prove(stolen, WRONG));
        }

        assertCode(429, "wait", prove(stolen, PASSWORD));
        assertCode(429, "wait", askToSignIn(address, PASSWORD, stolen.text()));
        assertEquals(200, prove(signIn(), PASSWORD).status());
        assertSignedIn(askToSignIn(address, PASSWORD, null));
    }

    @Test
    void aFloodThatKeepsTheOpenChecksBusyDoesNotReachAKnownApp() throws Exception {
        var earlier = endedSignIn();
        var signIn = signIn();
        var begun = new CountDownLatch(2);
        var mayEnd = new CountDownLatch(1);
        try (var strangers = Executors.newFixedThreadPool(2)) {
            try {
                for (var stranger : List.of("made-up one", "made-up two")) {
                    strangers.submit(() -> waits.attempt(new Waits.Place.Address(stranger), () -> {
                        begun.countDown();
                        try {
                            mayEnd.await();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        return false;
                    }));
                }
                begun.await();

                var busy = askToSignIn(address, PASSWORD, null);
                assertCode(429, "wait", busy);
                assertEquals("1", busy.header("Retry-After"));
                assertSignedIn(askToSignIn(address, PASSWORD, earlier));
                assertEquals(200, prove(signIn, PASSWORD).status());
            } finally {
                mayEnd.countDown();
            }
        }
        assertSignedIn(askToSignIn(address, PASSWORD, null));
    }

    @Test
    void theOwnerSignsInFromAnotherAddressAndGivesAProof() throws Exception {
        guess(address, null);

        var answer = askToSignIn(newAddress(), PASSWORD, null);

        assertSignedIn(answer);
        var signIn = new Secret(contentOf(answer).get("signIn").asString());
        assertEquals(200, prove(signIn, PASSWORD).status());
        assertEquals(200, ask("GET /owner/sign-ins", "", bearer(signIn)).status());
        assertEquals(200, send("GET /agents/test", bearer(key("test"))).status());
        assertCode(429, "wait", askToSignIn(address, PASSWORD, null));
    }

    @Test
    void allAddressesOfThisComputerShareOneWait() throws Exception {
        forgetWrongOnes("127.0.0.1");
        guess("127.0.0.1", null);

        assertCode(429, "wait", askToSignIn("127.0.0.2", PASSWORD, null));
        assertCode(429, "wait", askToSignIn("::1", PASSWORD, null));
        assertSignedIn(askToSignIn(address, PASSWORD, null));
    }

    @Test
    void oneNetworkOfIpv6IsOnePlace() throws Exception {
        guess("2001:db8:0:1::1", null);

        assertCode(429, "wait", askToSignIn("2001:db8:0:1:ffff::2", PASSWORD, null));
        assertCode(429, "wait", askToSignIn("[2001:db8:0:1::3]:4711", PASSWORD, null));
        assertSignedIn(askToSignIn("2001:db8:0:2::1", PASSWORD, null));
    }

    /** What a visitor sends stands before what the proxy adds. */
    @Test
    void aVisitorBehindTheProxyCannotChooseItsPlace() throws Exception {
        for (var i = 0; i < 5; i++) {
            assertCode(403, "wrong-password", askToSignIn(newAddress() + ", " + address, WRONG, null));
        }

        assertCode(429, "wait", askToSignIn(newAddress() + ", " + address, PASSWORD, null));
    }
}
