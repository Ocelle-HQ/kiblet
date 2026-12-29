// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.RuleId;
import java.util.List;
import java.util.Objects;

/** What a project's desk may work with. The core never passes this type on. {@code versionsLeftOut}: the rule
 * has versions that this asker may not see. {@code firstProposedByAsker}: version 1 was proposed with this
 * project as asker. {@code everInForce}: any version was ever in force, also one left out. */
public record VisibleRule(RuleId id, List<VisibleVersion> versions,
        boolean versionsLeftOut,
        boolean firstProposedByAsker,
        boolean everInForce) {

    public VisibleRule {
        Objects.requireNonNull(id, "id");
        versions = List.copyOf(versions);
    }
}
