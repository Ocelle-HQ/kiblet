// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

/** A setting of the server that cannot be used. The message is finished, for the operator. */
public final class BadSetting extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BadSetting(String message) {
        super(message);
    }

    /** Without the value, which can be a secret with two unlucky characters in it. */
    public static BadSetting unresolved(String names) {
        return new BadSetting(names + " has a ${...} in its value that cannot be replaced.");
    }
}
