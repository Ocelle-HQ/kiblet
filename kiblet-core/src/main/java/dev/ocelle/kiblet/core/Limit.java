// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Optional;

/** How much may be proposed. The caller of {@link ProjectDesk} brings it. */
@FunctionalInterface
public interface Limit {

    /**
     * Asked once for each proposal, just before it is stored, and never for one that is refused or was there already.
     * What it throws stops the proposal and reaches the caller as it is.
     *
     * @param newVersionOf the rule that gets a new version; empty for a new rule
     */
    void count(Identity by, Optional<RuleId> newVersionOf);
}
