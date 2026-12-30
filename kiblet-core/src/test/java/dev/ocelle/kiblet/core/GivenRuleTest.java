// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What a project is told has no place for a person, a time, the stored state or a position in the history. */
class GivenRuleTest {

    /** A new part needs a look first: may every project that gets the rule know it? */
    @Test
    void aReplyToAProjectHasTheseParts() {
        assertEquals("[RuleId rule, VersionId version, int number, Content content]", parts(GivenRule.class));
        assertEquals("[RuleId rule, VersionId version, int number]", parts(Proposal.class));
        assertEquals("[RuleId rule, VersionId version, int number, Content content, ProposalState state, "
                + "boolean stored]", parts(OwnProposal.class));
        assertEquals("[WAITING, APPROVED, REJECTED, ENDED]", List.of(ProposalState.values()).toString());
        assertEquals("[String text, String reason, Priority priority, Reach reach, Set<WorkKind> kinds, "
                + "Set<String> paths, List<Link> links]", parts(Content.class));
        assertEquals("[ProjectId project]", parts(Reach.OneProject.class));
        assertEquals("[String text]", parts(Link.ComesFrom.class));
        assertEquals("[VersionId version, Optional<String> part]", parts(Link.Replaces.class));
        assertEquals("[RuleId rule]", parts(Link.Contradicts.class));
        assertEquals("[UUID value]", parts(RuleId.class));
        assertEquals("[UUID value]", parts(VersionId.class));
        assertEquals("[String value]", parts(ProjectId.class));
        assertEquals("[String value]", parts(WorkKind.class));
        assertEquals("[]", parts(Reach.AllProjects.class));
        assertEquals(List.of(Reach.OneProject.class, Reach.AllProjects.class),
                List.of(Reach.class.getPermittedSubclasses()));
        assertEquals(3, Link.class.getPermittedSubclasses().length);
    }

    private static String parts(Class<?> type) {
        return Arrays.stream(type.getRecordComponents())
                .map(part -> part.getGenericType().getTypeName().replaceAll("\\b(?:\\w++[.$])++", "")
                        + " " + part.getName())
                .toList().toString();
    }
}
