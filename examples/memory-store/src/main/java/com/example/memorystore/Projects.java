// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** The projects that the history gives. */
final class Projects {

    private Projects() {}

    /** Each project as its newest entry says. */
    static List<Project> in(List<Entry> entries) {
        var newest = new LinkedHashMap<ProjectId, Project>();
        for (var entry : entries) {
            projectIn(entry).ifPresent(project -> newest.put(project.id(), project));
        }
        return List.copyOf(newest.values());
    }

    /**
     * The versions that count as proposed by this project. A public project starts afresh: what it proposed before the
     * entry that made it public is left out. The order of the entries decides, not their time.
     */
    static Set<VersionId> proposalsOf(ProjectId asker, List<Entry> entries) {
        var start = madePublic(asker, entries);
        return entries.subList(start, entries.size()).stream()
                .filter(entry -> entry.project().equals(Optional.of(asker)))
                .map(Entry::act)
                .filter(Act.Proposed.class::isInstance)
                .map(act -> ((Act.Proposed) act).version())
                .collect(Collectors.toSet());
    }

    /** The place of the entry that made the project public, or 0 if it is private now. */
    private static int madePublic(ProjectId id, List<Entry> entries) {
        var isPublic = false;
        var start = 0;
        for (var place = 0; place < entries.size(); place++) {
            var project = projectIn(entries.get(place)).filter(found -> found.id().equals(id));
            if (project.isPresent()) {
                if (!isPublic) {
                    start = place;
                }
                isPublic = project.get().isPublic();
            }
        }
        return isPublic ? start : 0;
    }

    private static Optional<Project> projectIn(Entry entry) {
        return switch (entry.act()) {
            case Act.ProjectMade made -> Optional.of(made.project());
            case Act.ProjectChanged changed -> Optional.of(changed.project());
            default -> Optional.empty();
        };
    }
}
