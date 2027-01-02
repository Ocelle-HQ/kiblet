// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What follows from a drift report: the first row of FR-001 in {@code kitty-specs/kiblet-exceptions-01MB3P6E/spec.md}
 * that fits. No row says that the reported break is allowed, and none says why it was chosen.
 */
public sealed interface DriftAnswer {

    /** What became of the report. {@code NOT_LIMIT}: the caller did not let it be stored. */
    enum Stored { NEW, ALREADY, NOT_LIMIT }

    /** A version that the project gets. */
    record Current(RuleId rule, VersionId version, int number) {

        public Current {
            Objects.requireNonNull(rule, "rule");
            Objects.requireNonNull(version, "version");
        }
    }

    /**
     * Rows 1 and 2: the rule counts, so the work goes back unless its break is one of {@code allowed}.
     *
     * @param allowed the newest 10 exceptions for this version and case
     * @param moreAllowed how many there are besides; {@code moreAsked} is the same for {@code asked}
     * @param asked at most 5 requests for this version and case that allow nothing: those that wait first, then the
     *     newest that were rejected. One for a break that is allowed by now is left out
     * @param elsewhere only if nothing is allowed here: the newest 3 exceptions from this version at the same place for
     *     other work. They do not count here
     * @param nearby only if nothing is allowed here: how many exceptions from this version that are not shown are for
     *     this place, or for this work at another place
     * @param others how many exceptions from this version are neither for this case, nor shown, nor in {@code nearby}.
     *     If something is allowed here, these are all that are not for this case
     */
    record InForce(List<ExceptionRequest> allowed, int moreAllowed, List<Asked> asked, int moreAsked,
            List<ExceptionRequest> elsewhere, int nearby, int others, Stored stored) implements DriftAnswer {

        public InForce {
            allowed = List.copyOf(allowed);
            asked = List.copyOf(asked);
            elsewhere = List.copyOf(elsewhere);
            Objects.requireNonNull(stored, "stored");
        }
    }

    /** Row 3: it counted before. {@code current} is what took its place, if the project gets anything that did. */
    record CountedBefore(Optional<Current> current) implements DriftAnswer {

        public CountedBefore {
            Objects.requireNonNull(current, "current");
        }
    }

    /** Row 4: a proposal of this project. {@code current} is the version of its rule that the project gets. */
    record OwnProposal(ProposalState state, Optional<Current> current) implements DriftAnswer {

        public OwnProposal {
            Objects.requireNonNull(state, "state");
            Objects.requireNonNull(current, "current");
        }
    }

    /** Row 5: the same for a hidden version and a made-up one. Nothing was checked, so this is no pass. */
    record Unknown() implements DriftAnswer {}
}
