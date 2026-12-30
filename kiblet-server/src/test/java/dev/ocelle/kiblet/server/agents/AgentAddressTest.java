// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.server.access.Asker;
import dev.ocelle.kiblet.server.access.RealPort;
import dev.ocelle.kiblet.server.access.Secrets;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AgentAddressTest extends RealPort {

    @Test
    void itTellsTheAgentItsProjectAndTheEndOfItsKey() throws Exception {
        var secret = key("test");
        var name = Asker.nameInHistory(access.key(Secrets.fingerprint(secret)).orElseThrow());

        var received = send("GET /agents/test", bearer(secret));

        assertEquals(200, received.status());
        assertEquals("{\"project\":\"test\",\"nameInHistory\":\"" + name + "\",\"end\":\"2030-01-01T12:00:00Z\"}",
                received.content());
    }

    @Test
    void aKeyWorksUntilItsEnd() throws Exception {
        var end = NOW.plus(Duration.ofHours(1));
        var secret = bearer(key("test", end, Optional.empty()));

        clock.set(end.minusMillis(1));
        assertEquals(200, send("GET /agents/test", secret).status());
        clock.set(end);
        assertEquals(send("GET /unknown"), send("GET /agents/test", secret));
    }

    @Test
    void nothingElseIsThereYet() throws Exception {
        assertEquals(404, send("GET /agents/test/unknown", bearer(key("test"))).status());
        assertEquals(405, send("POST /agents/test", bearer(key("test"))).status());
    }
}
