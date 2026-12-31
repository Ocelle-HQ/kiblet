// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;

/** One break of one version of a rule in one case: what an agent reports, and what a request is about. */
public record DriftReport(VersionId version, Case about, String wrong) {

    public DriftReport {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(about, "about");
        Objects.requireNonNull(wrong, "wrong");
    }
}
