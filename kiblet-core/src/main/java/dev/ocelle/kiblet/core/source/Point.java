// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Objects;
import java.util.OptionalInt;

/** The whole record, or one of its numbered decisions. */
public record Point(OptionalInt decision) {

    public static final Point WHOLE = new Point(OptionalInt.empty());

    public Point {
        Objects.requireNonNull(decision, "decision");
    }

    public static Point of(int decision) {
        return new Point(OptionalInt.of(decision));
    }
}
