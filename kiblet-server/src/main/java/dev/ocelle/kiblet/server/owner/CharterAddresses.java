// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.server.charter.CharterReason;
import dev.ocelle.kiblet.server.charter.Charters;
import dev.ocelle.kiblet.server.problem.Problem;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner sees how the charters stand, and asks for a new attempt. */
@RestController
class CharterAddresses {

    record Entry(String project, String charter, boolean upToDate, String reason, Instant since, boolean atLeast) {

        private static Entry of(Charters.State state) {
            return new Entry(state.project().value(), state.charter(), state.reason().isEmpty(),
                    state.reason().map(CharterReason::word).orElse(null), state.since(), state.atLeast());
        }
    }

    record Entries(boolean on, List<Entry> items) {}

    private final Charters charters;

    CharterAddresses(Charters charters) {
        this.charters = charters;
    }

    @GetMapping(path = "/owner/charters", produces = MediaType.APPLICATION_JSON_VALUE)
    Entries charters() {
        return new Entries(charters.isOn(), charters.states().stream().map(Entry::of).toList());
    }

    @PostMapping("/owner/charters/{project}/attempts")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void attempt(@PathVariable String project) {
        if (!charters.ask(project)) {
            throw Problem.unknownCharter();
        }
    }
}
