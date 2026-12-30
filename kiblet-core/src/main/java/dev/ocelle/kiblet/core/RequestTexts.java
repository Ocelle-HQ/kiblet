// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;
import java.util.Optional;

/**
 * The long texts of a request.
 *
 * @param refutation what a second agent found against the reason; empty if nobody tried
 */
public record RequestTexts(String reason, String sideEffects, Optional<String> refutation) {

    public RequestTexts {
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(sideEffects, "sideEffects");
        Objects.requireNonNull(refutation, "refutation");
    }
}
