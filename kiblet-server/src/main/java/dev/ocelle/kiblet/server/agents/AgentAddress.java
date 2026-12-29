// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.server.access.Asker;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The first address of a project's agents, to try a connection. */
@RestController
class AgentAddress {

    record Connection(String project, String nameInHistory, Instant end) {}

    /** The rule of this address has compared the project in it with the one of the key. */
    @GetMapping("/agents/{project}")
    Connection connection(Asker.Agent agent) {
        return new Connection(agent.key().project().value(), agent.identity().name(), agent.key().end());
    }
}
