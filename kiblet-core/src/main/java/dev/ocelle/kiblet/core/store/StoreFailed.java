// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

/** The storage failed. */
public final class StoreFailed extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final boolean outcomeUnknown;

    public StoreFailed(String message, boolean outcomeUnknown, Throwable cause) {
        super(message, cause);
        this.outcomeUnknown = outcomeUnknown;
    }

    /**
     * True only if the store cannot tell whether the change was stored.
     */
    public boolean outcomeUnknown() {
        return outcomeUnknown;
    }
}
