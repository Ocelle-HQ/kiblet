// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;
import java.util.Objects;

/** A rule with its versions, as the owner sees it. */
public record Rule(RuleId id, List<Version> versions) {

    public Rule {
        Objects.requireNonNull(id, "id");
        versions = List.copyOf(versions);
    }
}
