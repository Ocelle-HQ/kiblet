// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;

/**
 * The list of {@link ProjectDesk#proposals}.
 *
 * @param newest the newest proposal of the project for each rule that is listed
 * @param someLeftOut whether older rejected and ended ones are not listed
 */
public record OwnProposals(List<OwnProposal> newest, boolean someLeftOut) {

    public OwnProposals {
        newest = List.copyOf(newest);
    }
}
