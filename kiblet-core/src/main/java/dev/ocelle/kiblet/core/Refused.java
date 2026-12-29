// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

/** The core refuses. The message names only the kind of reason, so that it can go into a log. */
public final class Refused extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient Reason reason;

    public Refused(Reason reason) {
        super("refused: " + reason.getClass().getSimpleName());
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
