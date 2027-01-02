// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.graph;

/**
 * Up to where a graph has read a store. Only the store makes one, and it chooses what the two numbers mean, as long
 * as none gets smaller from one part to the next and their sum is {@link #upTo}.
 */
public record FeedPosition(long history, long records) {

    /** Before everything. */
    public static final FeedPosition START = new FeedPosition(0, 0);

    /** Shared: as {@link dev.ocelle.kiblet.core.map.MapView.Position#upTo} of the same moment. */
    public long upTo() {
        return history + records;
    }
}
