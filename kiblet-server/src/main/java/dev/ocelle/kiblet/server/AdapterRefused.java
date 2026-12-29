// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

/** The storage adapter cannot be chosen or opened. The message is finished, for the operator. */
final class AdapterRefused extends RuntimeException {

    private static final long serialVersionUID = 1L;

    AdapterRefused(String message) {
        super(message);
    }

    AdapterRefused(String message, Throwable cause) {
        super(message, cause);
    }
}
