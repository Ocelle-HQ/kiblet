// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Without the settings of the add-on. A class of its own, because it needs another server. */
@ServerWithProjects
class CharterAddressesOffTest extends WithRules {

    @Test
    void theAnswerSaysThatItIsOff() throws Exception {
        assertEquals("{\"on\":false,\"items\":[]}", get("/owner/charters").toString());
        assertCode(404, "unknown-charter", ask("POST /owner/charters/" + project().value() + "/attempts", "",
                bearer(signIn())));
    }
}
