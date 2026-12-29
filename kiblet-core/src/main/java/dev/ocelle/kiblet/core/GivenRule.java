// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;

/**
 * A rule in force, as a project gets it. It has no state, time or person, and no hint that something was left
 * out.
 *
 * @param number the number of the version within its rule, from 1
 * @param content as approved, but only with the links that this project may see
 */
public record GivenRule(RuleId rule, VersionId version, int number, Content content) {

    public GivenRule {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(content, "content");
    }
}
