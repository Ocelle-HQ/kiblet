// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Project;
import java.util.List;
import java.util.Optional;

/**
 * What a project can read.
 */
public interface ProjectView {

    /**
     * The asker itself; empty if there is no such project.
     */
    Optional<Project> project();

    /**
     * Shared: exactly the rules that have a version for the asker's project or for all projects, and of each only
     * those versions. The three yes-or-no facts of a {@link VisibleRule} are about the whole rule, also about
     * versions left out. Rules and versions come in no promised order; the core sorts.
     */
    List<VisibleRule> rules();
}
