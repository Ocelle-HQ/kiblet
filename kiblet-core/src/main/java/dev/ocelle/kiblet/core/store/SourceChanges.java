// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import java.time.Instant;

/**
 * What a reading sees and can store: only its own source. There is no way from here to a rule, an answer or a mark.
 *
 * <p>Shared: a reader sees and writes only its own source. Two sources that differ in any part of the key share
 * nothing.
 */
public interface SourceChanges {

    /** Everything kept about this source, also what this call has added. */
    KnownSource known();

    /**
     * Adds an entry about one record, after all earlier ones. It replaces none, also not one with the same number.
     * {@code at} is when it was noticed; no view gives it back.
     */
    void noticed(Instant at, Noticed entry);

    /**
     * Stores how the readings of this source go. From now on {@link #known()} gives this state. {@code at} is the
     * time of this call; no view gives it back.
     */
    void state(Instant at, SourceState state);
}
