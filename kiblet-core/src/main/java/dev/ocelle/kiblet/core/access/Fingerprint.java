// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.access;

import java.util.regex.Pattern;

/**
 * The fingerprint of a secret: 64 lower-case hexadecimal digits. Its text form does not show them, so that they do
 * not get into a log.
 */
public record Fingerprint(String value) {

    private static final Pattern VALID = Pattern.compile("[0-9a-f]{64}");

    public Fingerprint {
        if (value == null || !VALID.matcher(value).matches()) {
            throw new IllegalArgumentException("a fingerprint has 64 lower-case hexadecimal digits");
        }
    }

    @Override
    public String toString() {
        return "Fingerprint[]";
    }
}
