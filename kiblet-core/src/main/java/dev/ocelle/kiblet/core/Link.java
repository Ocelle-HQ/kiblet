// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;
import java.util.Optional;

public sealed interface Link {

    /** The source, kept as given. */
    record ComesFrom(String text) implements Link {
        public ComesFrom {
            Objects.requireNonNull(text, "text");
        }
    }

    /** Replaces a version as a whole, or only the named part. */
    record Replaces(VersionId version, Optional<String> part) implements Link {
        public Replaces {
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(part, "part");
        }
    }

    record Contradicts(RuleId rule) implements Link {
        public Contradicts {
            Objects.requireNonNull(rule, "rule");
        }
    }
}
