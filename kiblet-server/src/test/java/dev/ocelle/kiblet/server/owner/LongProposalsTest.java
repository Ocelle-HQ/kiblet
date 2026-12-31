// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Store;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Projects with millions of characters. Not on the server of {@link ServerWithProjects}: what is proposed is stored
 * for ever, and the lists of the owner there would have all of it.
 */
class LongProposalsTest extends WithRules {

    /** Stores them in one change, as if an agent had proposed them. One by one that needs seconds. */
    private List<VersionId> proposed(ProjectId project, int count, int lengthOfPath) {
        var content = new Content("t".repeat(10_000), "r".repeat(10_000), Priority.P2, new Reach.OneProject(project),
                Set.of(), Set.of("a".repeat(lengthOfPath)), List.of(new Link.ComesFrom("s".repeat(10_000))));
        var acts = Stream.generate(() -> new Act.Proposed(new RuleId(UUID.randomUUID()),
                new VersionId(UUID.randomUUID()), 1, content, Optional.empty())).limit(count).toList();
        var agent = new Identity("Example agent", Identity.Kind.AGENT);
        // The server gives its store to nobody.
        ((Store) ReflectionTestUtils.getField(kiblet, "store")).change(project, changes -> {
            acts.forEach(act -> changes.propose(Instant.now(), agent, act));
            return null;
        });
        return acts.stream().map(Act.Proposed::version).toList();
    }

    /** With texts of one field alone, or without one of them, the page would not end here. */
    @Test
    void aPageOfARealListEndsAtOneMillionCharacters() throws Exception {
        var project = project();
        // 39,000 characters each.
        proposed(project, 26, 9_000);
        var list = "/owner/proposals?project=" + project.value() + "&limit=100";

        var first = get(list);
        assertEquals(25, items(first).size());
        var second = get(list + "&after=" + first.get("next").asString());

        assertEquals(1, items(second).size());
        assertTrue(second.get("next").isNull());
    }

    private void reject(List<VersionId> versions) throws Exception {
        var sent = versions.stream().map(version -> "\"" + version.value() + "\"")
                .collect(Collectors.joining(",", "{\"versions\":[", "]}"));
        assertEquals(Set.of("true"),
                Set.copyOf(each(succeeded(asOwner("POST /owner/rejections", sent)), "rejected")));
    }

    @Test
    void aRejectionMakesRoomForTheNextProposalAndAnApprovalToo() throws Exception {
        var project = project();
        var agent = agent(project, "Example agent");
        // They fill the room of the project.
        var proposals = proposed(project, 125, 10_000);
        var full = new Reason.TooMuchNotApproved(5_000_000);
        var next = content(project, "Use tabs.");
        assertEquals(full, assertThrows(Refused.class, () -> agent.proposeRule(next)).reason());

        succeeded(asOwner("PUT /owner/versions/" + UUID.randomUUID(), written(project, "Use spaces.").toString()));
        assertEquals(full, assertThrows(Refused.class, () -> agent.proposeRule(next)).reason());

        reject(proposals.subList(0, 1));
        agent.proposeRule(next);
        proposed(project, 1, 10_000);
        assertEquals(full, assertThrows(Refused.class, () -> agent.proposeRule(content(project, "Again."))).reason());

        succeeded(asOwner(put(proposals.getLast(), "/approval"), ""));
        agent.proposeRule(content(project, "Again."));
    }
}
