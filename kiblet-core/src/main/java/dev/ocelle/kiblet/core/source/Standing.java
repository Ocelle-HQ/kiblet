// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.List;
import java.util.Objects;

/**
 * How one point stands and why. The reasons of the whole record hold for each decision and are not repeated
 * there. {@code given}: agents have it by the last report.
 */
public record Standing(Point point, How how, List<Cause> reasons, boolean given) {

    public enum How { COUNTS, NOT_ACCEPTED_YET, NO_LONGER_COUNTS, WAITS, LEFT_OUT }

    public Standing {
        Objects.requireNonNull(point, "point");
        Objects.requireNonNull(how, "how");
        reasons = List.copyOf(reasons);
    }
}
