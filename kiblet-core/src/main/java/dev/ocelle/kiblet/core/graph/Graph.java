// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.graph;

import dev.ocelle.kiblet.core.map.MapView;

/**
 * A copy of what the overview needs, filled from the store part by part and made new at each start. It never decides
 * anything: the store is the truth.
 *
 * <p>Shared: what no part has brought yet does not exist for any question, also not as what a list goes on after, even
 * if a link leads to it. When it comes, that link is there.
 * <p>One thread uses a graph, from making it to closing it, so an adapter need not guard against two.
 */
public interface Graph extends AutoCloseable {

    /** Shared: takes in the part as a whole, or throws. To put a part again changes nothing. */
    void put(Part part);

    /**
     * Shared: answers as the overview of the store, for the sources that the graph was made for. Its position is that of
     * the last part. It is used before the next part is put.
     */
    MapView map();

    @Override
    void close();
}
