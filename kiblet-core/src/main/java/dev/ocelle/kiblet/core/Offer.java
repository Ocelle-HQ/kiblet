// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.source.StandingsText;
import dev.ocelle.kiblet.core.store.ProjectView;

/**
 * The one rule about whether the last report of a record is offered to projects, or held back until something more is
 * known. The lists ask it each time. A store asks it once, when it stores an entry, and keeps the answer for
 * {@link ProjectView#report} and {@link ProjectView#reports}: standings have no limit, and reading them then would show
 * in the time.
 *
 * <p>If this rule ever changes, every store must make the answers that it keeps anew, in an upgrade.
 */
public final class Offer {

    private Offer() {}

    /**
     * Whether exactly that counts now what counted in the report.
     *
     * @param reported the standings of the last entry with a report of a record
     * @param newest those of its last entry, which can be the same one
     * @throws IllegalArgumentException if these are no standings of the core
     */
    public static boolean holds(String reported, String newest) {
        return Records.Stand.of(StandingsText.read(newest).standings()).countsAsIn(StandingsText.read(reported));
    }
}
