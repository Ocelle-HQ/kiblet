// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.StoredDrift;
import java.util.List;
import java.util.Optional;

/**
 * What the owner can read.
 *
 * <p>Shared: a view is what the entries so far give. The state of a version is its newest effect. Its proposer,
 * time and {@code proposedFor} come from its {@code Proposed} entry, its answer from the {@code Approved} or
 * {@code Rejected} entry whose {@code version} it is, its public permission likewise from
 * {@code AllowedInPublic}. A project is as its newest entry says.
 * <p>Shared: text comes back exactly as given, except an unpaired surrogate, and times to the millisecond. The
 * store returns what it has stored, even if the core's rules for new text would refuse it today.
 */
public interface OwnerView {

    /**
     * In no promised order; the core sorts.
     */
    List<Project> projects();

    /**
     * Every rule with every version, in no promised order; the core sorts.
     */
    List<Rule> rules();

    /**
     * Shared: every source that has an entry or a state, each as {@link SourceChanges#known()} gives it, in no promised
     * order; the core sorts.
     */
    List<KnownSource> sources();

    /**
     * Shared: every entry once, complete, in the order added.
     */
    List<Entry> history();

    /**
     * Shared: the requests for an exception of all projects, the newest first in the order of storing.
     * {@link ExceptionRequest#fromBefore()} is true for those that {@link ProjectView#exceptions()} no longer gives to
     * their project.
     * <p>Adapter: it reads no long text.
     */
    List<ExceptionRequest> exceptions();

    /**
     * Shared: the long texts of any request; empty if there is no such request.
     */
    Optional<RequestTexts> texts(ExceptionId request);

    /**
     * Shared: drift reports, the newest first in the order of storing: those of {@code project}, or of all projects if
     * it is empty; only those with a smaller {@link StoredDrift#number()} than {@code before}, if it is given; at most
     * {@code most}. A later report has a greater number, whatever its project, and the number of a report never changes.
     * <p>Adapter: it reads only what it gives.
     */
    List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most);
}
