// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** {@code proposedFor} is empty when the owner proposed. */
public record Version(VersionId id, int number, Content content, Identity proposer, Instant at,
        Optional<ProjectId> proposedFor, State state,
        Optional<Answer> answer, Optional<PublicPermission> publicPermission) {

    public Version {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(proposer, "proposer");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(proposedFor, "proposedFor");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(answer, "answer");
        Objects.requireNonNull(publicPermission, "publicPermission");
    }
}
