// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

/** How a request for an exception stands now. It is not stored: it follows from how things are. */
public enum RequestState {
    WAITING, APPROVED, REJECTED, WITHDRAWN,

    /** The version no longer counts, or the project became public after the request. The answer does not matter. */
    ENDED;

    /** @param canCount whether its version counts now for whoever looks, and the request is not from before */
    static RequestState of(ExceptionRequest request, boolean canCount) {
        if (!canCount) {
            return ENDED;
        }
        if (request.withdrawn().isPresent()) {
            return WITHDRAWN;
        }
        return request.answer().map(answer -> answer.yes() ? APPROVED : REJECTED).orElse(WAITING);
    }
}
