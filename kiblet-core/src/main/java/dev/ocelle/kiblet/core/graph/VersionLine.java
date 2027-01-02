// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.graph;

import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.Objects;
import java.util.Set;

/** A version that is in force or waits. */
public record VersionLine(State state, Reach reach, Set<WorkKind> kinds) {

    public VersionLine {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(reach, "reach");
        kinds = Set.copyOf(kinds);
    }
}
