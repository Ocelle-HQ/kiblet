// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * That a report was dealt with: who did it and when, as given to {@code dealtWith}. {@code project} is the project
 * that called; none means the owner.
 */
public record Mark(Optional<ProjectId> project, Identity by, Instant at) {

    public Mark {
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
    }
}
