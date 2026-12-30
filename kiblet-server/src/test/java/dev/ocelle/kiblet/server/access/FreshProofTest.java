// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class FreshProofTest extends RealPort {

    private static final String JSON = "Content-Type: application/json";
    private static final Duration TEN_MINUTES = Duration.ofMinutes(10);
    private static final List<String> WITH_PROOF =
            List.of("POST /owner/projects/test/keys", "DELETE /owner/projects/test/public");

    private static final String NOTHING = "00000000-0000-4000-8000-000000000000";
    /**
     * The addresses of versions and records that ask for a proof, each with content that names nothing there is, so
     * that the answer is 404 with and without an address behind the door.
     */
    private static final Map<String, String> NAMING_NOTHING = Map.of(
            "PUT /owner/versions/" + NOTHING, "{\"rule\":\"" + NOTHING + "\",\"inForce\":null,\"text\":\"Example\","
                    + "\"reason\":\"Example\",\"priority\":\"P2\",\"kinds\":[],\"paths\":[],\"source\":null,"
                    + "\"links\":[],\"project\":\"test\"}",
            "PUT /owner/versions/" + NOTHING + "/approval", "",
            "PUT /owner/versions/" + NOTHING + "/public-approval", "",
            "PUT /owner/questions/" + NOTHING + "/accepted", "{\"seen\":\"" + NOTHING + "\"}");

    private Secret provenAt(Instant at) {
        return signIn(NOW.plus(TWELVE_HOURS), Optional.of(at));
    }

    private void assertAnswers(int status, Secret secret) throws Exception {
        for (var request : WITH_PROOF) {
            assertEquals(status, send(request, bearer(secret)).status(), request);
        }
    }

    @Test
    void withoutAProofTheAnswerSaysThatOneIsNeeded() throws Exception {
        var runs = TestAddresses.RUNS.get();
        for (var request : WITH_PROOF) {
            var answer = send(request, bearer(signIn()));

            assertEquals(403, answer.status());
            assertEquals("{\"type\":\"about:blank\",\"title\":\"Forbidden\",\"status\":403,"
                    + "\"code\":\"fresh-proof-needed\"}", answer.content());
            assertEquals("application/problem+json", answer.header("Content-Type"));
        }
        assertEquals(runs, TestAddresses.RUNS.get());
        assertEquals(200, send("PUT /owner/projects/test/public", bearer(signIn())).status());
    }

    @Test
    void theAddressesOfVersionsAndRecordsAskForAProof() throws Exception {
        for (var request : NAMING_NOTHING.entrySet()) {
            var without = sendWith(request.getValue(), request.getKey(), JSON, bearer(signIn()));
            var with = sendWith(request.getValue(), request.getKey(), JSON, bearer(provenAt(NOW)));

            assertEquals("403 fresh-proof-needed", without.status() + " " + codeOf(without), request.getKey());
            assertEquals(404, with.status(), request.getKey());
        }
    }

    @Test
    void aProofCountsForLessThanTenMinutes() throws Exception {
        assertAnswers(200, provenAt(NOW));
        assertAnswers(200, provenAt(NOW.minus(TEN_MINUTES).plusMillis(1)));
        assertAnswers(403, provenAt(NOW.minus(TEN_MINUTES)));
        assertAnswers(403, provenAt(NOW.minus(TEN_MINUTES).minusMillis(1)));
    }

    @Test
    void aProofFromTheFutureDoesNotCount() throws Exception {
        assertAnswers(403, provenAt(NOW.plusMillis(1)));
        assertAnswers(403, provenAt(NOW.plus(Duration.ofMinutes(5))));
    }

    @Test
    void theProofOfAnotherSignInDoesNotCount() throws Exception {
        assertAnswers(200, provenAt(NOW));
        assertAnswers(403, signIn());
    }

    @Test
    void usingAProofDoesNotMakeItLonger() throws Exception {
        var secret = provenAt(NOW);
        clock.set(NOW.plus(Duration.ofMinutes(9)));
        assertAnswers(200, secret);

        clock.set(NOW.plus(TEN_MINUTES));

        assertAnswers(403, secret);
    }

    @Test
    void aProofEndsWithItsSignIn() throws Exception {
        assertAnswers(401, signIn(NOW, Optional.of(NOW)));
    }

    @Test
    void nobodyElseLearnsThatAProofIsNeeded() throws Exception {
        for (var request : Stream.concat(WITH_PROOF.stream(), NAMING_NOTHING.keySet().stream()).toList()) {
            var refusal = send("GET /unknown");
            assertEquals(refusal, send(request));
            assertEquals(refusal, send(request, bearer(key("test"))));
            assertEquals(refusal, send(request, bearer(Secrets.newSignIn())));
        }
    }

    /** Nobody adds or removes one without a look at this test. */
    @Test
    void theseNeedAProof() {
        assertEquals(List.of("DELETE /owner/projects/{project}/public", "POST /owner/projects/{project}/keys",
                "PUT /owner/versions/{version}", "PUT /owner/versions/{version}/approval",
                "PUT /owner/versions/{version}/public-approval", "PUT /owner/questions/{question}/accepted",
                "PUT /owner/exceptions/{exception}/approval"), Doors.NEED_PROOF);
    }
}
