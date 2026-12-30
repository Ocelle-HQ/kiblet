// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.access;

import dev.ocelle.kiblet.core.ProjectId;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** A key for the agents of one project. */
public record AgentKey(UUID id, Fingerprint fingerprint, ProjectId project, String name,
        Instant begin, Instant end, Optional<Instant> withdrawnAt) {

    public AgentKey {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fingerprint, "fingerprint");
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(begin, "begin");
        Objects.requireNonNull(end, "end");
        Objects.requireNonNull(withdrawnAt, "withdrawnAt");
    }
}
