// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import dev.ocelle.kiblet.core.State;
import java.util.Collection;

/** How far a rule is, as the one who asks sees it. Of rules that fit equally well, the first of these comes first. */
public enum Standing {

    IN_FORCE, WAITING, CLOSED;

    /** @param versions the states of all versions of the rule */
    public static Standing forOwner(Collection<State> versions) {
        if (versions.contains(State.IN_FORCE)) {
            return IN_FORCE;
        }
        return versions.contains(State.WAITING) ? WAITING : CLOSED;
    }

    /**
     * For a project that proposed the rule and gets no version of it, as the list of its proposals shows it. A rule
     * that it gets is {@link #IN_FORCE}. A yes that is hidden from a public project looks like none, so it must not move a
     * rule: that would tell of it.
     *
     * @param newest the state of the newest version for the project or for all projects that it proposed itself
     * @param knowsOfAYes a version for the project or for all projects is or was in force and, if the project is
     *     public, has a public permission
     */
    public static Standing ofProposal(State newest, boolean knowsOfAYes) {
        return switch (newest) {
            case WAITING -> WAITING;
            case REJECTED, OUTDATED -> CLOSED;
            case IN_FORCE, REPLACED, WITHDRAWN -> knowsOfAYes ? CLOSED : WAITING;
        };
    }
}
