// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** What is asked about: the versions with this reach and this kind of work, each only if it is given. */
public record Choice(Optional<Reach> reach, Optional<GroupKey.OfKind> kind) {

    public static final Choice EVERYTHING = new Choice(Optional.empty(), Optional.empty());

    public Choice {
        Objects.requireNonNull(reach, "reach");
        Objects.requireNonNull(kind, "kind");
    }

    /** Whether a version that is for {@code ofVersion} and names {@code kinds} is meant. */
    public boolean has(Reach ofVersion, Set<WorkKind> kinds) {
        return reach.map(ofVersion::equals).orElse(true)
                && kind.map(wanted -> wanted.kind().map(kinds::contains).orElse(kinds.isEmpty())).orElse(true);
    }

    /** The part of this choice that is in the group. */
    Choice in(GroupKey group) {
        return switch (group) {
            case GroupKey.OfReach(var one) -> new Choice(Optional.of(one), kind);
            case GroupKey.OfKind one -> new Choice(reach, Optional.of(one));
        };
    }
}
