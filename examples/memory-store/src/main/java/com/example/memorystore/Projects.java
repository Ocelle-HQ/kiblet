// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import java.util.LinkedHashMap;
import java.util.List;

/** The projects that the history gives. */
final class Projects {

    private Projects() {}

    /** Each project as its newest entry says. */
    static List<Project> in(List<Entry> entries) {
        var newest = new LinkedHashMap<ProjectId, Project>();
        for (var entry : entries) {
            switch (entry.act()) {
                case Act.ProjectMade made -> newest.put(made.project().id(), made.project());
                case Act.ProjectChanged changed -> newest.put(changed.project().id(), changed.project());
                default -> {
                    // Other acts say nothing about a project.
                }
            }
        }
        return List.copyOf(newest.values());
    }
}
