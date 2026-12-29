// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** A server of its own that nobody has claimed: the sign-in is closed too. */
@TestPropertySource(properties = "made-up.server=without-an-owner")
class WithoutOwnerTest extends RealPort {

    @Override
    @BeforeEach
    void ownerAndProject() {
        assertTrue(access.owner().isEmpty());
    }

    @Test
    void theSignInIsTheRefusalWhateverIsSent() throws Exception {
        var refusal = send("GET /unknown");
        assertEquals(401, refusal.status());

        for (var content : List.of("{\"password\":\"made-up password\",\"app\":\"Test app\"}", "{\"broken", "")) {
            assertEquals(refusal, sendWith(content, "POST /owner/sign-ins", "Content-Type: application/json"));
        }
        assertEquals(refusal, send("POST /owner/sign-ins", "Content-Type: application/json", "Content-Length: 50"));
        assertEquals(200, send("GET /actuator/health").status());
    }
}
