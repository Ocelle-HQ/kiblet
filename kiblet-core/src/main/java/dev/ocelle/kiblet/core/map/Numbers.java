// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import java.util.Objects;
import java.util.Optional;

/**
 * The numbers of a group.
 *
 * @param inForce versions of the group that are in force
 * @param waiting versions of the group that wait
 * @param clashes clashes with at least one rule in the group, each once
 * @param itemsUsed items that current rules of the group come from
 * @param held only if neither the choice nor the group is about a kind of work, and "no kind" is about one
 */
public record Numbers(int inForce, int waiting, int clashes, int itemsUsed, Optional<Held> held) {

    public Numbers {
        Objects.requireNonNull(held, "held");
    }

    /**
     * @param items what the project, or "all projects", holds: all in the places that its configured sources read,
     *     and each other item that a current rule comes from
     * @param withoutRule those of them that no current rule comes from, of whatever project
     */
    public record Held(int items, int withoutRule) {}
}
