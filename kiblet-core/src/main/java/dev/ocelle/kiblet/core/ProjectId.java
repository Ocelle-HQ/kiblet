// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.regex.Pattern;

/** The identifier of a project. What is refused is not repaired: no trimming, no case change. */
public record ProjectId(String value) {

    private static final Pattern VALID = Pattern.compile("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?");

    public ProjectId {
        if (value == null || !VALID.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "a project id has 1 to 63 characters, only a-z, 0-9 and hyphens, "
                            + "with a letter or digit first and last");
        }
    }
}
