// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.access.Asker;
import dev.ocelle.kiblet.server.access.Passwords;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import dev.ocelle.kiblet.server.access.Visitors.Visitor;
import dev.ocelle.kiblet.server.access.Waits;
import dev.ocelle.kiblet.server.problem.Problem;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {"kiblet.proxies=127.0.0.1, 192.0.2.0/24",
        "kiblet.origins=https://app.example, http://127.0.0.1:5173"})
@ExtendWith(OutputCaptureExtension.class)
class SignInTest extends AgainstTheFile {

    private static final String SIGN_INS = "/owner/sign-ins";
    private static final String NEEDS_PROOF = "POST /owner/projects/test/keys";
    private static final Duration TEN_MINUTES = Duration.ofMinutes(10);

    private final String visitor = newAddress();

    /** Ends what other tests left. */
    @BeforeEach
    void noSignIns() {
        access.newPassword(HASH, NOW);
    }

    private static Secret secretIn(Received answer) {
        assertEquals(201, answer.status(), answer.content());
        return new Secret(contentOf(answer).get("signIn").asString());
    }

    private Received askWith(String content) throws Exception {
        return ask("POST " + SIGN_INS, content, JSON, "X-Forwarded-For: " + visitor);
    }

    private Received refusal() throws Exception {
        return send("GET /unknown");
    }

    // Signing in

    @Test
    void aSignInWorksForTwelveHoursAndUseDoesNotMakeItLonger() throws Exception {
        clock.set(NOW.plusNanos(1_999_999));
        var begin = NOW.plusMillis(1);

        var answer = askToSignIn(visitor, PASSWORD, null);

        var secret = secretIn(answer);
        assertTrue(secret.text().startsWith("kiblet_signin_"), "what it is can be seen");
        assertEquals(begin.plus(TWELVE_HOURS).toString(), contentOf(answer).get("end").asString());
        assertEquals(NOW.toString(), contentOf(answer).get("passwordSetAt").asString());
        assertEquals("no-cache, no-store, max-age=0, must-revalidate", answer.header("Cache-Control"));
        clock.set(begin.plus(TWELVE_HOURS).minusMillis(1));
        assertEquals(200, ask("GET " + SIGN_INS, "", bearer(secret)).status());
        clock.set(begin.plus(TWELVE_HOURS));
        assertEquals(refusal(), ask("GET " + SIGN_INS, "", bearer(secret)));
    }

    @Test
    void aSignInAloneIsNoProof() throws Exception {
        assertCode(403, "fresh-proof-needed", send(NEEDS_PROOF,
                bearer(secretIn(askToSignIn(visitor, PASSWORD, null)))));
    }

    @Test
    void everyWrongPasswordGetsTheSameAnswer() throws Exception {
        var answer = askToSignIn(visitor, WRONG, null);

        assertCode(403, "wrong-password", answer);
        for (var other : List.of("", "short", "x".repeat(73), PASSWORD + " ")) {
            assertEquals(answer, askToSignIn(newAddress(), other, null));
        }
        assertEquals(List.of(), access.signIns());
    }

    /** More often than wrong passwords are free. */
    @Test
    void contentThatDoesNotFitTakesNoCheck() throws Exception {
        for (var content : List.of("", "null", "[]", "{", "{}", "{\"password\":\"" + PASSWORD + "\"}",
                "{\"app\":\"Test app\"}", "{\"password\":null,\"app\":\"Test app\"}",
                "{\"password\":\"" + PASSWORD + "\",\"app\":null}", "{\"password\":[],\"app\":\"Test app\"}",
                "{\"password\":{\"text\":\"" + PASSWORD + "\"},\"app\":\"Test app\"}",
                "{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\",\"earlier\":[]}",
                // A number is read as a text only where nothing is secret.
                "{\"password\":123456789012,\"app\":\"Test app\"}",
                "{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\",\"earlier\":123456789012}")) {
            assertCode(400, "bad-request", askWith(content));
        }
        assertCode(415, "unsupported-content", ask("POST " + SIGN_INS, "password=" + PASSWORD,
                "Content-Type: application/x-www-form-urlencoded", "X-Forwarded-For: " + visitor));

        assertEquals(201, askToSignIn(visitor, PASSWORD, null).status());
    }

    /** Otherwise there would be a sign-in whose secret nobody got. */
    @Test
    void anAnswerThatTheAppCannotReadIsNoticedBeforeTheCheck() throws Exception {
        var from = "X-Forwarded-For: " + visitor;
        var right = "{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\"}";
        var wrong = right.replace(PASSWORD, WRONG);
        for (var i = 0; i < 5; i++) {
            assertCode(406, "not-acceptable", ask("POST " + SIGN_INS, wrong, JSON, from, "Accept: text/plain"));
        }
        assertCode(406, "not-acceptable", ask("POST " + SIGN_INS, right, JSON, from, "Accept: text/plain"));
        assertEquals(List.of(), access.signIns());

        for (var accept : List.of("Accept: */*", "Accept: application/problem+json, application/json",
                "Accept: application/json")) {
            // The answer to a wrong one is a problem, and AgainstTheFile checks its type.
            assertCode(403, "wrong-password", ask("POST " + SIGN_INS, wrong, JSON, from, accept));
            assertEquals(201, ask("POST " + SIGN_INS, right, JSON, from, accept).status());
            assertEquals(refusal(), ask("GET " + SIGN_INS, "", accept));
        }
        assertEquals(201, ask("POST " + SIGN_INS, right, JSON, from).status());
    }

    /** It has no answer that the app must read. */
    @Test
    void aSignInIsEndedWhateverTheAppAccepts() throws Exception {
        var own = signIn();

        assertEquals(204, ask("DELETE " + SIGN_INS + "/" + id(own), "", bearer(own), "Accept: text/plain").status());
        assertEquals(List.of(), access.signIns());
    }

    /** The memory for a connection is made for it. */
    @Test
    void contentHasAtMost16384Bytes() throws Exception {
        var start = "{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\"";

        assertEquals(201, askWith(start + " ".repeat(16_383 - start.length()) + "}").status());
        assertCode(400, "bad-request", askWith(start + " ".repeat(16_384 - start.length()) + "}"));
    }

    @Test
    void longContentTakesNoCheck() throws Exception {
        var head = "POST /owner/sign-ins HTTP/1.1\r\nHost: 127.0.0.1\r\nX-Forwarded-For: " + visitor + "\r\n";
        var start = "{\"app\":\"Test app\",\"password\":\"";
        for (var i = 0; i < 5; i++) {
            var answer = sendRaw(head + JSON + "\r\nTransfer-Encoding: chunked\r\n\r\n"
                    + Integer.toHexString(start.length()) + "\r\n" + start + "\r\n"
                    + Integer.toHexString(1_000_000) + "\r\n" + "x".repeat(1_000_000) + "\r\n");
            check("POST " + SIGN_INS, answer);
            assertCode(400, "bad-request", answer);
        }
        var upload = "Content-Type: multipart/form-data; boundary=x";
        var small = ask("POST " + SIGN_INS, "--x\r\n", upload, "X-Forwarded-For: " + visitor);
        assertCode(415, "unsupported-content", small);
        assertEquals(small, ask("POST " + SIGN_INS, "--x\r\n" + "x".repeat(2_000_000), upload,
                "X-Forwarded-For: " + visitor));

        assertEquals(201, askToSignIn(visitor, PASSWORD, null).status());
    }

    private Received signInAs(String app) throws Exception {
        return askWith("{\"password\":\"" + PASSWORD + "\",\"app\":" + app + "}");
    }

    @Test
    void theNameOfTheAppHasTheRulesOfTheOwnersName() throws Exception {
        var longest = "\ud83d\ude00".repeat(100);

        var tooLong = signInAs("\"" + longest + "x\"");
        assertCode(422, "too-long", tooLong);
        assertEquals("app 100", contentOf(tooLong).get("field").asString() + " " + contentOf(tooLong).get("limit"));
        var bad = signInAs("\"ab\\u0007\"");
        assertCode(422, "bad-character", bad);
        assertEquals("app 3", contentOf(bad).get("field").asString() + " " + contentOf(bad).get("position"));
        assertCode(422, "blank", signInAs("\" \""));
        assertCode(422, "blank", signInAs("\"\""));
        // The name is looked at first, so none of these was a check.
        assertCode(422, "blank", askWith("{\"password\":\"" + WRONG + "\",\"app\":\"\"}"));

        assertEquals(201, signInAs("\"" + longest + "\"").status());
        // Not through ask: a number is read as a text, but the file asks for a text.
        var number = sendWith("{\"password\":\"" + PASSWORD + "\",\"app\":7}", "POST " + SIGN_INS, JSON,
                "X-Forwarded-For: " + visitor);
        assertEquals(201, number.status(), number.content());
        check("POST " + SIGN_INS, number);
        assertEquals(List.of("7", longest), access.signIns().stream().map(SignIn::app).sorted().toList());
    }

    /** It is looked at before the content is read, and even the right password is not checked. */
    @Test
    void aProxyThatIsNotSetUpIsAnsweredFirst() throws Exception {
        for (var content : List.of("{\"broken", "{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\"}")) {
            var answer = ask("POST " + SIGN_INS, content, JSON, "Forwarded: for=" + visitor);

            assertCode(403, "proxy-setting", answer);
            assertTrue(contentOf(answer).get("detail").asString().contains("kiblet.proxies"), answer.content());
        }
        assertEquals(List.of(), access.signIns());
    }

    // While the password is checked

    private AccessStore before(String call, Runnable somethingElse) {
        return (AccessStore) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {AccessStore.class},
                (proxy, method, given) -> {
                    if (method.getName().equals(call)) {
                        somethingElse.run();
                    }
                    try {
                        return method.invoke(access, given);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    private SignInAddresses with(AccessStore store) {
        return new SignInAddresses(store, new Passwords(4), new Waits(clock), clock);
    }

    private static String signIn(SignInAddresses addresses) {
        return signIn(addresses, null);
    }

    private static String signIn(SignInAddresses addresses, Secret earlier) {
        try {
            addresses.signIn(new Visitor(new Waits.Place.Address("made-up"), false),
                    new SignInAddresses.NewSignIn(new Secret(PASSWORD), "Test app", earlier));
            return "signed in";
        } catch (Problem problem) {
            return problem.getMessage();
        } catch (StoreFailed failure) {
            return "failed";
        }
    }

    private Asker.Owner asker(Secret secret) {
        return new Asker.Owner("Test Owner", access.signIn(Secrets.fingerprint(secret)).orElseThrow());
    }

    private static final SignInAddresses.NewProof NEW_PROOF = new SignInAddresses.NewProof(new Secret(PASSWORD));

    @Test
    void aPasswordThatWasChangedMeanwhileIsWrong() {
        var other = new Passwords(4).hash(new Secret("made-up other password"));
        var addresses = with(before("addSignIn", () -> access.newPassword(other, NOW)));
        try {
            assertEquals("wrong-password", signIn(addresses));
            assertEquals(List.of(), access.signIns());
        } finally {
            access.newPassword(HASH, NOW);
        }
    }

    /** The account is read before the check. If it were read again after it, the old password would be enough. */
    @Test
    void theHashThatWasCheckedIsTheOneThatCounts() {
        var other = new Passwords(4).hash(new Secret("made-up other password"));
        var addresses = with(before("earlierSignIn", () -> access.newPassword(other, NOW)));
        try {
            assertEquals("wrong-password", signIn(addresses, new Secret("made-up")));
            assertEquals(List.of(), access.signIns());
        } finally {
            access.newPassword(HASH, NOW);
        }
    }

    /** Otherwise a store that fails would give free guesses. */
    @Test
    void aCheckThatFailsStaysCountedAndIsGivenBack() {
        var addresses = with(before("addSignIn", () -> {
            throw new StoreFailed("made to fail", false, null);
        }));
        for (var i = 0; i < 5; i++) {
            assertEquals("failed", signIn(addresses));
        }
        assertEquals("wait", signIn(addresses));
    }

    @Test
    void aProofForASignInThatEndedMeanwhileIsTheRefusal() {
        var asker = asker(signIn());
        var addresses = with(before("prove", () -> access.endSignIn(asker.signIn().id())));

        assertThrows(AccessDeniedException.class, () -> addresses.prove(asker, NEW_PROOF));
    }

    @Test
    void aProofCountsFromTheMomentItWasAskedFor() {
        var secret = signIn();
        var addresses = with(before("owner", () -> clock.set(NOW.plusSeconds(20))));

        var proof = addresses.prove(asker(secret), NEW_PROOF);

        assertEquals(NOW.plus(TEN_MINUTES), proof.end());
        assertEquals(Optional.of(NOW), asker(secret).signIn().provenAt());
    }

    @Test
    void withoutTheAccessFileThePasswordIsNotCheckedAndNothingStaysTaken() throws Exception {
        var away = accessFile().resolveSibling("away.db");
        Files.move(accessFile(), away);
        try {
            for (var i = 0; i < 5; i++) {
                assertCode(503, "storage-failed", askToSignIn(visitor, PASSWORD, null));
            }
            assertFalse(Files.exists(accessFile()));
        } finally {
            Files.move(away, accessFile());
        }
        assertEquals(201, askToSignIn(visitor, PASSWORD, null).status());
    }

    // List and end

    private List<String> listed(Secret asking) throws Exception {
        return contentOf(ask("GET " + SIGN_INS, "", bearer(asking))).get("items").valueStream()
                .map(entry -> entry.get("id").asString() + (entry.get("current").asBoolean() ? " current" : ""))
                .toList();
    }

    private String id(Secret secret) {
        return asker(secret).signIn().id().toString();
    }

    @Test
    void theListHoldsWhatWorksTheNewestFirst() throws Exception {
        var old = secretIn(askToSignIn(visitor, PASSWORD, null));
        clock.set(NOW.plusSeconds(60));
        var answer = askToSignIn(visitor, PASSWORD, null);
        var young = secretIn(answer);

        assertEquals("{\"items\":[{\"id\":\"" + id(young) + "\",\"app\":\"Test app\","
                + "\"begin\":\"2030-01-01T00:01:00Z\",\"end\":\"2030-01-01T12:01:00Z\",\"current\":true},"
                + "{\"id\":\"" + id(old) + "\",\"app\":\"Test app\",\"begin\":\"2030-01-01T00:00:00Z\","
                + "\"end\":\"2030-01-01T12:00:00Z\",\"current\":false}]}",
                ask("GET " + SIGN_INS, "", bearer(young)).content());
        assertEquals(contentOf(answer).get("id").asString(), id(young));
        assertEquals(List.of(id(young), id(old) + " current"), listed(old));

        clock.set(NOW.plus(TWELVE_HOURS));

        assertEquals(2, access.signIns().size(), "the store still has the one that has ended");
        assertEquals(List.of(id(young) + " current"), listed(young));
        assertCode(404, "unknown-sign-in", ask("DELETE " + SIGN_INS + "/" + id(old), "", bearer(young)));
    }

    @Test
    void signInsOfTheSameMomentAreSortedByIdentifier() throws Exception {
        var all = IntStream.range(0, 8).mapToObj(i -> signIn()).toList();

        var expected = all.stream().map(this::id).sorted().toList();

        assertEquals(expected, listed(all.getFirst()).stream().map(line -> line.replace(" current", "")).toList());
    }

    private void end(String id, Secret asking) throws Exception {
        assertEquals(204, ask("DELETE " + SIGN_INS + "/" + id, "", bearer(asking)).status());
    }

    @Test
    void aSignInCanEndOthersAndItself() throws Exception {
        var own = signIn();
        var other = signIn();
        var stays = signIn();
        var ended = id(other);

        end(ended, own);
        assertEquals(refusal(), ask("GET " + SIGN_INS, "", bearer(other)));
        for (var unknown : List.of(ended, UUID.randomUUID().toString(), "made-up", "1-1-1-1-1", "%20")) {
            assertCode(404, "unknown-sign-in", ask("DELETE " + SIGN_INS + "/" + unknown, "", bearer(own)));
        }
        assertEquals(Stream.of(id(own) + " current", id(stays)).sorted().toList(), listed(own));

        end(id(own), own);
        assertEquals(refusal(), ask("GET " + SIGN_INS, "", bearer(own)));
        assertEquals(List.of(id(stays) + " current"), listed(stays));
    }

    /** The owner does this after a leak, so it must not depend on how an app writes the identifier. */
    @Test
    void anIdentifierInCapitalsEndsTheSignIn() throws Exception {
        var other = signIn();

        end(id(other).toUpperCase(), signIn());

        assertEquals(refusal(), ask("GET " + SIGN_INS, "", bearer(other)));
    }

    // Proof

    @Test
    void aProofOpensWhatNeedsOneForTenMinutes() throws Exception {
        var signIn = signIn();
        var other = signIn();

        var answer = prove(signIn, PASSWORD);

        assertEquals("{\"end\":\"2030-01-01T00:10:00Z\"}", answer.content());
        assertEquals(200, send(NEEDS_PROOF, bearer(signIn)).status());
        assertEquals(403, send(NEEDS_PROOF, bearer(other)).status());
        clock.set(NOW.plus(TEN_MINUTES).minusMillis(1));
        assertEquals(200, send(NEEDS_PROOF, bearer(signIn)).status());
        clock.set(NOW.plus(TEN_MINUTES));
        assertEquals(403, send(NEEDS_PROOF, bearer(signIn)).status());
        assertEquals(200, prove(signIn, PASSWORD).status());
        assertEquals(200, send(NEEDS_PROOF, bearer(signIn)).status());
    }

    @Test
    void withoutTheRightPasswordThereIsNoProof() throws Exception {
        var signIn = signIn();

        for (var content : List.of("{}", "{\"password\":null}", "", "{")) {
            assertCode(400, "bad-request", ask("POST /owner/proof", content, JSON, bearer(signIn)));
        }
        for (var i = 0; i < 5; i++) {
            assertCode(403, "wrong-password", prove(signIn, WRONG));
        }
        var wait = prove(signIn, PASSWORD);
        assertCode(429, "wait", wait);
        assertEquals("1 1", contentOf(wait).get("retryAfterSeconds") + " " + wait.header("Retry-After"));
        assertCode(403, "fresh-proof-needed", send(NEEDS_PROOF, bearer(signIn)));
        assertEquals(refusal(), ask("POST /owner/proof", "{\"password\":\"" + PASSWORD + "\"}", JSON));

        clock.set(NOW.plusSeconds(1));
        assertEquals(200, prove(signIn, PASSWORD).status());
    }

    // The log

    private static List<String> warnings(CapturedOutput output) {
        return output.getAll().lines().filter(line -> line.contains("kiblet.proxies")).toList();
    }

    @Test
    void aWaitForThisComputerOrAProxyIsInTheLog(CapturedOutput output) throws Exception {
        forgetWrongOnes("127.0.0.1");
        // Other tests of this server may have caused one a moment ago.
        clock.set(NOW.plus(Duration.ofHours(1)));
        var expected = 0;
        for (var from : List.of("127.0.0.1", "192.0.2.77")) {
            for (var i = 0; i < 4; i++) {
                assertCode(403, "wrong-password", askToSignIn(from, WRONG, null));
            }
            assertEquals(expected, warnings(output).size(), output.getAll());
            assertCode(403, "wrong-password", askToSignIn(from, WRONG, null));
            assertCode(429, "wait", askToSignIn(from, WRONG, null));

            assertEquals(++expected, warnings(output).size(), output.getAll());
            assertTrue(warnings(output).getLast().contains(" WARN ")
                    && warnings(output).getLast().contains("X-Forwarded-For"), output.getAll());
            // Before that, there is no other one.
            clock.set(clock.instant().plus(TEN_MINUTES).minusMillis(1));
            assertCode(403, "wrong-password", askToSignIn(from, WRONG, null));
            assertEquals(expected, warnings(output).size(), output.getAll());
            clock.set(clock.instant().plusMillis(1));
        }
    }

    @Test
    void aWaitForAnotherPlaceIsNotInTheLog(CapturedOutput output) throws Exception {
        var known = signIn();
        for (var i = 0; i < 6; i++) {
            askToSignIn(visitor, WRONG, null);
            askToSignIn("127.0.0.1", WRONG, known.text());
        }
        assertCode(429, "wait", askToSignIn(visitor, WRONG, null));
        assertCode(429, "wait", askToSignIn("127.0.0.1", WRONG, known.text()));

        assertEquals(List.of(), warnings(output));
    }
}
