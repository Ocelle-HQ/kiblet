// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.source.EntryId;
import java.time.Instant;

/** A change for a project: it can only propose and mark a report as dealt with. */
public interface ProjectChanges extends ProjectView {

    void propose(Instant at, Identity by, Act.Proposed proposed);

    /**
     * Marks a report as dealt with by this project.
     *
     * <p>Shared: {@code report} names an entry with a report. The {@link Mark} has the project of the call,
     * {@code by} and {@code at}. A second mark of the same asker changes nothing, also not its time.
     */
    void dealtWith(Instant at, Identity by, EntryId report);
}
