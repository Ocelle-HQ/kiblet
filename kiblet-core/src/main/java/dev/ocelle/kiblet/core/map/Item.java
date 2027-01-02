// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import java.util.Objects;

/** Something a rule can be made from. Only the owner gets to see it. */
public record Item(ItemKind kind, ItemId id) {

    public Item {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
    }
}
