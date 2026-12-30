// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AgentKey;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

class DesksTest extends RealPort {

    private AgentKey key(String project, String name) {
        return new AgentKey(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                Secrets.fingerprint(Secrets.newKey()), new ProjectId(project), name, NOW, NOW.plus(TWELVE_HOURS),
                Optional.empty());
    }

    @Test
    void theHistoryNamesTheKeyWithItsIdentifier() {
        var agent = new Asker.Agent(key("test", "Laptop"));

        assertEquals(new Identity("Laptop (00000000-0000-0000-0000-000000000001)", Identity.Kind.AGENT),
                agent.identity());
        assertEquals(agent.identity().name(), Asker.nameInHistory(agent.key()));
    }

    @Test
    void anAddressGetsTheDeskOfItsVisitor() throws Exception {
        var secret = key("test");
        var id = access.key(Secrets.fingerprint(secret)).orElseThrow().id();
        var answer = send("GET /agents/test/test/asker", bearer(secret)).content();

        for (var part : List.of("\"address\":\"test\"", "\"desk\":\"test\"", "\"asker\":\"Test key (" + id + ")\"")) {
            assertEquals(true, answer.contains(part), answer);
        }
    }

    /** The table of rules is wrong if this happens. Even then nobody gets a desk that is not theirs. */
    @Test
    void theOtherDeskIsTheRefusal() throws Exception {
        var refusal = send("GET /unknown");

        assertEquals(refusal, send("GET /owner/test/wrong-desk", bearer(signIn())));
        assertEquals(refusal, send("GET /agents/test/test/wrong-desk", bearer(key("test"))));
    }

    @Test
    void theDoorIsClosedForWhatIsNoKeyOfTheProject() {
        var desks = new Desks(kiblet, new StaticListableBeanFactory().getBeanProvider(DoorAgain.class));

        assertFalse(desks.isOpenTo(null, "test"));
        assertFalse(desks.isOpenTo(new PreAuthenticatedAuthenticationToken("test", null, List.of()), "test"));
        assertFalse(desks.isOpenTo(visitor(key("test", "Laptop")), "other"));
        assertFalse(desks.isOpenTo(visitor(key("unknown", "Laptop")), "unknown"));
        // Cannot be stored by the owner's addresses. The core refuses it.
        assertFalse(desks.isOpenTo(visitor(key("test", "Lap\0top")), "test"));
    }

    private static PreAuthenticatedAuthenticationToken visitor(AgentKey key) {
        return new PreAuthenticatedAuthenticationToken(new Asker.Agent(key), null, List.of());
    }
}
