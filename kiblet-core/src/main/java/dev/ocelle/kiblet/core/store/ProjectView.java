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
     * versions left out.
     * <p>Shared: a project that becomes public starts afresh. What it proposed before is not proposed by the asker, as
     * {@link VisibleVersion} says; while it is private, all that it ever proposed is.
     * <p>Rules and versions come in no promised order; the core sorts.
     */
    List<VisibleRule> rules();

    /**
     * Shared: each record that has a report, only of sources with the asker's project or with none. In no promised
     * order; the core sorts.
     * <p>Adapter: as for rules, it does not read what cannot concern the asker, so that the time of a reply does not
     * show how much others have.
     */
    List<VisibleReport> reports();
}
