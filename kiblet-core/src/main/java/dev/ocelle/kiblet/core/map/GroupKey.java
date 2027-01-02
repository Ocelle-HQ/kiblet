// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

/** What a group is about. */
public sealed interface GroupKey {

    /** "All projects" and "no kind" first, then by name, compared by code point. Names are plain ASCII. */
    Comparator<GroupKey> ORDER = Comparator.comparing(GroupKey::name);

    /** The versions for one project, or those for all projects. */
    record OfReach(Reach reach) implements GroupKey {
        public OfReach {
            Objects.requireNonNull(reach, "reach");
        }
    }

    /** The versions for one kind of work, or those that name none. */
    record OfKind(Optional<WorkKind> kind) implements GroupKey {
        public OfKind {
            Objects.requireNonNull(kind, "kind");
        }
    }

    private static String name(GroupKey key) {
        return switch (key) {
            case OfReach(Reach.AllProjects()) -> "";
            case OfReach(Reach.OneProject(ProjectId(var project))) -> project;
            case OfKind(var kind) -> kind.map(WorkKind::value).orElse("");
        };
    }
}
