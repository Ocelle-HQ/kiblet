// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Two apps of the owner at once, and agents that propose while the owner reads. */
@ServerWithProjects
class AnswerRacesTest extends WithRules {

    private static List<Integer> statuses(List<Received> answers) {
        return answers.stream().map(Received::status).toList();
    }

    @Test
    void ofAYesAndANoOneCountsAndTheOtherHearsWhich() throws Exception {
        var project = project();
        var version = agent(project, "Example agent").proposeRule(content(project, "waits")).version();

        var answers = atOnce(put(version, "/approval"), "", put(version, "/rejection"), "", proven());

        var isApproved = stored(version).state() == State.IN_FORCE;
        assertEquals(isApproved ? List.of(200, 409) : List.of(409, 200), statuses(answers), answers::toString);
        var refused = answers.get(isApproved ? 1 : 0);
        check(put(version, isApproved ? "/rejection" : "/approval"), refused);
        assertEquals("already-answered", codeOf(refused));
        assertEquals(isApproved, contentOf(refused).get("answer").get("approved").asBoolean());
    }

    @Test
    void theSameTwiceAtOnceIsStoredOnce() throws Exception {
        var project = publicProject();
        var waiting = agent(project, "Example agent").proposeRule(content(project, "waits")).version();
        var inForce = approved(content(project, "in force")).version();
        var id = new VersionId(UUID.randomUUID());
        var before = desk().history().size();

        for (var sent : Map.of(put(id, ""), written(project, "new").toString(), put(waiting, "/approval"), "",
                put(inForce, "/public-approval"), "").entrySet()) {
            var answers = atOnce(sent.getKey(), sent.getValue(), sent.getKey(), sent.getValue(), proven());

            assertEquals(List.of(200, 200), statuses(answers), answers::toString);
            assertEquals(answers.getFirst().content(), answers.getLast().content());
            check(sent.getKey(), answers.getLast());
        }

        // Written and approved, approved, and approved for public projects.
        assertEquals(before + 4, desk().history().size());
        assertEquals(1, desk().rule(desk().look(id).rule()).versions().size());
    }

    @Test
    void whatTheOwnerWroteCountsAlsoIfAnAgentProposedMeanwhile() throws Exception {
        var project = project();
        var agent = agent(project, "Example agent");
        var rule = agent.proposeRule(content(project, "one"));
        desk().yes(rule.version());
        var seen = get("/owner/versions/" + rule.version().value()).get("version");
        var proposed = agent.proposeVersion(rule.rule(), content(project, "of the agent")).version();

        var answer = succeeded(asOwner(put(new VersionId(UUID.randomUUID()), ""),
                written(project, "of the owner").put("rule", seen.get("rule").asString())
                        .put("inForce", seen.get("id").asString()).toString()));

        assertEquals("in-force", answer.get("version").get("state").asString());
        assertEquals(List.of("of the owner"),
                agent.rules().stream().map(given -> given.content().text()).toList());
        assertEquals(State.OUTDATED, stored(proposed).state());
    }

    @Test
    void aYesDoesNotCountForWhatAnAgentProposedMeanwhile() throws Exception {
        var project = project();
        var agent = agent(project, "Example agent");
        var rule = agent.proposeRule(content(project, "one"));
        var seen = get("/owner/versions/" + rule.version().value()).get("version").get("id").asString();
        var newest = agent.proposeVersion(rule.rule(), content(project, "two")).version();

        var answer = asOwner("PUT /owner/versions/" + seen + "/approval", "");

        assertCode(409, "not-newest", answer);
        assertEquals(newest.value().toString(), contentOf(answer).get("newest").asString());
        assertEquals(List.of(State.OUTDATED, State.WAITING),
                Stream.of(rule.version(), newest).map(version -> stored(version).state()).toList());
        assertTrue(agent.rules().isEmpty());
    }
}
