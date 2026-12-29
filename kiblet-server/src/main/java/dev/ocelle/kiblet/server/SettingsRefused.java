// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

/**
 * A setting of the sources is wrong. The message is finished, for the operator. It never holds a value, and there is
 * no cause, because a key may stand in either.
 */
final class SettingsRefused extends RuntimeException {

    private static final long serialVersionUID = 1L;

    SettingsRefused(String message) {
        super(message);
    }
}
