// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/** What one version says. Kinds and paths have no order; links do. */
public record Content(String text, String reason, Priority priority, Reach reach,
        Set<WorkKind> kinds, Set<String> paths, List<Link> links) {

    public Content {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(reach, "reach");
        priority = priority == null ? Priority.P0 : priority;
        kinds = Set.copyOf(kinds);
        paths = Set.copyOf(paths);
        links = List.copyOf(links);
    }
}
