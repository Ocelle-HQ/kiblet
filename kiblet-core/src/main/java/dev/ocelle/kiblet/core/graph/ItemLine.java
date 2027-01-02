// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.graph;

import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.Objects;

/**
 * Something a rule can be made from, as it stands now. The store has worked out the last two for the configured sources.
 *
 * @param place greater the later its first entry was stored
 * @param number that of the record
 * @param reach the project that holds it, or all projects
 * @param isRead whether a configured source reads its place
 * @param shownFrom as {@link dev.ocelle.kiblet.core.map.MapView.ItemRow#shownFrom}. It has an address and names, so a
 *     graph keeps it in memory only, and writes a number in its place
 */
public record ItemLine(Item item, long place, int number, Reach reach, boolean isRead, SourceKey shownFrom) {

    public ItemLine {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(reach, "reach");
        Objects.requireNonNull(shownFrom, "shownFrom");
    }
}
