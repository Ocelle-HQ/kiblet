// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What one entry of the history does. Its effects follow from its fields. */
public sealed interface Act {

    /** At most one effect for each version; the core sees to that. */
    Set<Effect> effects();

    record ProjectMade(Project project) implements Act {
        public ProjectMade {
            Objects.requireNonNull(project, "project");
        }

        @Override
        public Set<Effect> effects() {
            return Set.of();
        }
    }

    record ProjectChanged(Project project) implements Act {
        public ProjectChanged {
            Objects.requireNonNull(project, "project");
        }

        @Override
        public Set<Effect> effects() {
            return Set.of();
        }
    }

    /** {@code searchWords} are kept as given, in their order. They are no part of the content. */
    record Proposed(RuleId rule, VersionId version, int number, Content content,
            Optional<VersionId> outdated, List<String> searchWords) implements Act {
        public Proposed {
            Objects.requireNonNull(rule, "rule");
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(content, "content");
            Objects.requireNonNull(outdated, "outdated");
            searchWords = List.copyOf(searchWords);
        }

        /** Without search words. */
        public Proposed(RuleId rule, VersionId version, int number, Content content, Optional<VersionId> outdated) {
            this(rule, version, number, content, outdated, List.of());
        }

        @Override
        public Set<Effect> effects() {
            return withOthers(new Effect(version, State.WAITING), outdated.stream(), State.OUTDATED);
        }
    }

    record Approved(VersionId version, Set<VersionId> replaced, Set<VersionId> outdated) implements Act {
        public Approved {
            Objects.requireNonNull(version, "version");
            replaced = Set.copyOf(replaced);
            outdated = Set.copyOf(outdated);
        }

        @Override
        public Set<Effect> effects() {
            var others = Stream.concat(
                    replaced.stream().map(other -> new Effect(other, State.REPLACED)),
                    outdated.stream().map(other -> new Effect(other, State.OUTDATED)));
            return Stream.concat(Stream.of(new Effect(version, State.IN_FORCE)), others)
                    .collect(Collectors.toUnmodifiableSet());
        }
    }

    record Rejected(VersionId version) implements Act {
        public Rejected {
            Objects.requireNonNull(version, "version");
        }

        @Override
        public Set<Effect> effects() {
            return Set.of(new Effect(version, State.REJECTED));
        }
    }

    record Withdrawn(VersionId version, Optional<VersionId> outdated) implements Act {
        public Withdrawn {
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(outdated, "outdated");
        }

        @Override
        public Set<Effect> effects() {
            return withOthers(new Effect(version, State.WITHDRAWN), outdated.stream(), State.OUTDATED);
        }
    }

    record AllowedInPublic(VersionId version) implements Act {
        public AllowedInPublic {
            Objects.requireNonNull(version, "version");
        }

        @Override
        public Set<Effect> effects() {
            return Set.of();
        }
    }

    private static Set<Effect> withOthers(Effect own, Stream<VersionId> others, State state) {
        return Stream.concat(Stream.of(own), others.map(other -> new Effect(other, state)))
                .collect(Collectors.toUnmodifiableSet());
    }
}
