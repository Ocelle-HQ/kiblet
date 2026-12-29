// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.Rule;
import java.util.List;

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
}
