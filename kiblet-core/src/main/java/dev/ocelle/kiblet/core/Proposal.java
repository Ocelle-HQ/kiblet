// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;

/**
 * The reply to a proposal: what was proposed now waits for an answer under these identifiers. It says nothing
 * about other versions or rules, also not whether an older version became outdated.
 *
 * @param number the number of the version within its rule, from 1
 */
public record Proposal(RuleId rule, VersionId version, int number) {

    public Proposal {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(version, "version");
    }
}
