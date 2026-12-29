// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.time.Instant;

/** A change for the owner: any act. */
public interface OwnerChanges extends OwnerView {

    void add(Instant at, Act act);

    /**
     * Marks a report as dealt with by the owner.
     *
     * <p>Shared: {@code report} names an entry with a report. The {@link Mark} has no project, the owner of the call
     * and {@code at}. A second mark of the owner changes nothing, also not its time.
     */
    void dealtWith(Instant at, EntryId report);

    /**
     * Answers the question that {@code now} has.
     *
     * <p>Shared: stores {@code now} as {@link SourceChanges#noticed} does for {@code source}, and with it the answer
     * to its question: {@code yes}, the owner of the call and {@code at}. {@link KnownRecord#answers()} gives it.
     * Several entries may have one question.
     */
    void answer(Instant at, SourceKey source, Noticed now, boolean yes);
}
