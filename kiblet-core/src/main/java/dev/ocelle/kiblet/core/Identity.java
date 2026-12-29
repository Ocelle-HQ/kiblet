// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;

/** Who acts, by name. */
public record Identity(String name, Kind kind) {

    public enum Kind { PERSON, AGENT }

    public Identity {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
    }
}
