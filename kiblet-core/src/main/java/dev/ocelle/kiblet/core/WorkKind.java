// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.regex.Pattern;

/** A kind of work, in the form of a project identifier. */
public record WorkKind(String value) {

    private static final Pattern VALID = Pattern.compile("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?");

    public WorkKind {
        if (value == null || !VALID.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "a kind of work has 1 to 63 characters, only a-z, 0-9 and hyphens, "
                            + "with a letter or digit first and last");
        }
    }
}
