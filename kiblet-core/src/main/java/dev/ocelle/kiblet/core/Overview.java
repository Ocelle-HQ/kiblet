// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.map.MapView.Position;
import java.util.List;
import java.util.Objects;

/**
 * One answer about all rules and what they were made from. All of it is from one moment.
 *
 * @param position up to which change it is complete
 * @param projects every project that exists, in no promised order
 */
public record Overview<T>(Position position, List<Project> projects, T answer) {

    public Overview {
        Objects.requireNonNull(position, "position");
        projects = List.copyOf(projects);
        Objects.requireNonNull(answer, "answer");
    }
}
