// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** An app that wishes for another charset hears what was stored. */
@ServerWithProjects
class Utf8AnswersTest extends WithRules {

    private Received accepting(String accept, String request, String content) throws IOException {
        return ask(request, content, JSON, bearer(proven()), "Accept: " + accept);
    }

    @Test
    void whatIsStoredIsAnsweredInUtf8WhateverCharsetIsWished() throws Exception {
        for (var accept : List.of("application/json;charset=iso-8859-1", "application/json;charset=windows-1252",
                "application/json;charset=utf-16", "application/json;charset=iso-8859-1, */*;q=0.5",
                "*/*;charset=iso-8859-1")) {
            var project = project();
            var id = new VersionId(UUID.randomUUID());
            var waiting = desk().proposeRule(content(project, "waits")).version();

            var written = succeeded(accepting(accept, put(id, ""), written(project, "\u20ac 5").toString()));
            var rejected = succeeded(accepting(accept, "POST /owner/rejections",
                    "{\"versions\":[\"" + waiting.value() + "\"]}"));
            var key = accepting(accept, "POST /owner/projects/" + project.value() + "/keys",
                    "{\"name\":\"Example\",\"end\":\"" + NOW.plus(TWELVE_HOURS) + "\"}");

            assertEquals("\u20ac 5", written.get("version").get("text").asString(), accept);
            assertEquals(1, desk().rule(desk().look(id).rule()).versions().size());
            assertEquals("true", items(rejected).getFirst().get("rejected").toString());
            assertEquals(State.REJECTED, stored(waiting).state());
            assertEquals(201, key.status(), key.content());
            assertEquals(1, access.keys(project).size());
        }
    }

    @Test
    void whatIsNoWishThatCanBeReadStoresNothing() throws Exception {
        var waiting = desk().proposeRule(content(project(), "waits")).version();

        for (var accept : List.of("application/json;charset=made-up", "text/plain;charset=utf-8")) {
            assertCode(406, "not-acceptable", accepting(accept, put(waiting, "/approval"), ""));
        }

        assertEquals(State.WAITING, stored(waiting).state());
    }
}
