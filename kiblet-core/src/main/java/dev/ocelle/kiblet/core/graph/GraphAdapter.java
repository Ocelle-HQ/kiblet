// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.graph;

import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;

/**
 * One kind of graph. It writes only into the folder that it gets, opens no port, and neither keeps the process alive nor
 * makes it wait when it ends.
 */
public interface GraphAdapter {

    /** Always the same, in the form of {@link dev.ocelle.kiblet.core.store.StoreAdapter#name}. */
    String name();

    /**
     * Makes an empty graph.
     *
     * @param folder its path; it is there and empty
     * @param configured the sources of the settings in their order, for which the graph answers as long as it lives
     */
    Graph make(String folder, List<SourceKey> configured);
}
