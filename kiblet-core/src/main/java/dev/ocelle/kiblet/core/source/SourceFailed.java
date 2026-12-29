// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Objects;

/** A source could not be read. The message never holds a key. */
public final class SourceFailed extends Exception {

    private static final long serialVersionUID = 1L;

    private final Failure failure;

    /**
     * @param cause what was thrown below, or null
     */
    public SourceFailed(Failure failure, String message, Throwable cause) {
        super(Objects.requireNonNull(message, "message"), cause);
        this.failure = Objects.requireNonNull(failure, "failure");
    }

    public Failure failure() {
        return failure;
    }
}
