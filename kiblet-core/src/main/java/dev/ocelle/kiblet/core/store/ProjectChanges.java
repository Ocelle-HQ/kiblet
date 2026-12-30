// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.source.EntryId;
import java.time.Instant;

/**
 * A change for a project: it can only propose, mark a report as dealt with, ask for an exception and report drift.
 */
public interface ProjectChanges extends ProjectView {

    void propose(Instant at, Identity by, Act.Proposed proposed);

    /**
     * Marks a report as dealt with by this project.
     *
     * <p>Shared: {@code report} names an entry with a report. The {@link Mark} has the project of the call,
     * {@code by} and {@code at}. A second mark of the same asker changes nothing, also not its time.
     */
    void dealtWith(Instant at, Identity by, EntryId report);

    /**
     * Shared: stores one more request of the asker, without an answer. {@code request} is new, and {@code about} names a
     * version that is stored. The store only keeps and compares {@code digest}; the core makes it.
     */
    void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts, String digest);

    /** Shared: stores one more drift report of the asker, about a version that is stored. */
    void drift(Instant at, Identity by, DriftReport report, String digest);
}
