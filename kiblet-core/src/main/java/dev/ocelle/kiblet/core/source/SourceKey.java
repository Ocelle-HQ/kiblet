// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import dev.ocelle.kiblet.core.ProjectId;
import java.util.Objects;
import java.util.Optional;

/**
 * What makes a source. A change of one part is another source. No project means that the source is for all
 * projects.
 */
public record SourceKey(String name, String address, String branch, String folder, Optional<ProjectId> project) {

    public SourceKey {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(branch, "branch");
        Objects.requireNonNull(folder, "folder");
        Objects.requireNonNull(project, "project");
    }
}
