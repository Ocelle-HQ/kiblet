// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;
import java.util.Objects;

/**
 * The answer to a proposal of a project.
 *
 * @param alike what may look alike, most alike first: of each rule the version that the project gets, or else its own
 *     newest proposal, as {@link ProjectDesk#proposals} would show it. It shares words with the proposal and can say
 *     something else, also the opposite. The rule of the proposal is not in it.
 */
public record Proposed(OwnProposal own, List<OwnProposal> alike) {

    public Proposed {
        Objects.requireNonNull(own, "own");
        alike = List.copyOf(alike);
    }
}
