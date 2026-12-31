// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.RuleId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a project's desk may work with. The core never passes this type on. The facts are about the whole rule, also
 * about versions that are not given.
 *
 * @param versions some or all of those that the question may give
 * @param onlyForAsker every version of the rule is for the asker's project alone
 * @param firstProposedByAsker version 1 was proposed by the asker as {@link VisibleVersion} says: for a public project
 *     only since it became public
 * @param everInForce any version was ever in force
 * @param newestOfAsker the highest number of a version that the asker proposed, in the same sense
 */
public record VisibleRule(RuleId id, List<VisibleVersion> versions,
        boolean onlyForAsker,
        boolean firstProposedByAsker,
        boolean everInForce,
        Optional<Integer> newestOfAsker) {

    public VisibleRule {
        Objects.requireNonNull(id, "id");
        versions = List.copyOf(versions);
        Objects.requireNonNull(newestOfAsker, "newestOfAsker");
    }
}
