// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.time.Instant;
import java.util.Objects;

/**
 * A drift report as the owner sees it.
 *
 * @param number its place in the order of storing; only for the owner, because it counts the reports of all projects
 */
public record StoredDrift(long number, ProjectId project, DriftReport report, Identity by, Instant at) {

    public StoredDrift {
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(report, "report");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
    }
}
