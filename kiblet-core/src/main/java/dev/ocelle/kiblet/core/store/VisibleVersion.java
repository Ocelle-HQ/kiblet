// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import java.util.Objects;

/**
 * A version as a project's desk may work with it. The core never passes this type on.
 *
 * @param proposedByAsker the entry that added the version has this project as asker and, if the project is public now,
 *     comes after the newest entry that made it public. That is the entry that made the project, if it was public from
 *     the start, or one that changed it from private to public. A change that leaves it public does not count. The
 *     order of the entries decides, not their time.
 */
public record VisibleVersion(VersionId id, int number, Content content, State state,
        boolean proposedByAsker, boolean publicPermission) {

    public VisibleVersion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(state, "state");
    }
}
