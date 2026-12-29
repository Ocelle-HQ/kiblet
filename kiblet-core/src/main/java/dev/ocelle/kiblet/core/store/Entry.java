// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** One entry of the history. No project means that the owner asked. */
public record Entry(Instant at, Identity by, Optional<ProjectId> project, Act act) {

    public Entry {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(act, "act");
    }
}
