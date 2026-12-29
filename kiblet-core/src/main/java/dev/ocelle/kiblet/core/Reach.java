// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;

/** Where a version applies. */
public sealed interface Reach {

    record OneProject(ProjectId project) implements Reach {
        public OneProject {
            Objects.requireNonNull(project, "project");
        }
    }

    record AllProjects() implements Reach {}
}
