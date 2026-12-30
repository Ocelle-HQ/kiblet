// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;

/**
 * A proposal of a project, or a rule that it gets and proposed again, as the project sees it. It has no time or
 * person, and no hint that a state or a link is not told.
 *
 * @param number the number of the version within its rule, from 1
 * @param content as proposed, but only with the links that this project may see
 * @param stored true only in the answer to a proposal that was stored just now
 */
public record OwnProposal(RuleId rule, VersionId version, int number, Content content, ProposalState state,
        boolean stored) {

    public OwnProposal {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(state, "state");
    }
}
