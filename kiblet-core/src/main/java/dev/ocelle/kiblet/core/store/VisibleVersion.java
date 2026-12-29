// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import java.util.Objects;

/** A version as a project's desk may work with it. The core never passes this type on. */
public record VisibleVersion(VersionId id, int number, Content content, State state,
        boolean proposedByAsker, boolean publicPermission) {

    public VisibleVersion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(state, "state");
    }
}
