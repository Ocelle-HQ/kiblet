// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import java.util.Objects;

/** The state that an act gives a version. */
public record Effect(VersionId version, State state) {

    public Effect {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(state, "state");
    }
}
