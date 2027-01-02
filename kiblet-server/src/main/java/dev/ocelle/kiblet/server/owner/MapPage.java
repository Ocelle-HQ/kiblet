// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Overview;
import java.util.List;

/** A part of a list of the overview. {@code upTo}: up to which stored change it is complete. */
record MapPage<T>(List<T> items, String next, long upTo, boolean isNewest) {

    static <T> MapPage<T> of(Page<T> page, Overview<?> answer) {
        return new MapPage<>(page.items(), page.next(), answer.position().upTo(), answer.position().isNewest());
    }
}
