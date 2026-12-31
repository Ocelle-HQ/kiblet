// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.RequestTexts;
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

    /**
     * Shared: the requests for an exception of the asker that were stored since it last became public, each with its
     * answer and withdrawal, the newest first in the order of storing. <em>Last became public</em> means the newest
     * entry of the history that made the project public from private, also if it is private again now. If there is no
     * such entry, all of them are given. The order of storing decides, never a time.
     * <p>Adapter: here and in the two methods below it reads only what is of the asker, and here no long text, that is
     * none of {@link RequestTexts}.
     */
    List<ExceptionRequest> exceptions();

    /**
     * Shared: the long texts of a request that {@link #exceptions()} gives; empty for every other identifier.
     */
    Optional<RequestTexts> texts(ExceptionId request);

    /**
     * Shared: whether the asker has stored a drift report with this digest since it last became public.
     */
    boolean hasDrift(String digest);
}
