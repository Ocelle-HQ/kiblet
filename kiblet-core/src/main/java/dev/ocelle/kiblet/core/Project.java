// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;
import java.util.Set;

public record Project(ProjectId id, String name, boolean isPublic, Set<WorkKind> kinds) {

    public Project {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        kinds = Set.copyOf(kinds);
    }
}
