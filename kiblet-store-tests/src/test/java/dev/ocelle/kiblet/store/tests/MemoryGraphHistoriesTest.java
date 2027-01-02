// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;

/** Issue 33, criterion 1. */
class MemoryGraphHistoriesTest extends GraphHistories {

    @Override
    protected Graph newGraph(List<SourceKey> configured) {
        return new MemoryGraph(configured);
    }
}
