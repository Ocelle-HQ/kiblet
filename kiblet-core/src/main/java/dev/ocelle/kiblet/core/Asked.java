// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;
import java.util.Objects;

/**
 * A request for an exception as whoever looks sees it now. Only {@link RequestState#APPROVED} allows anything, and only
 * the break that the request describes, in its case. The request names persons, times and keys; a project is not told
 * them.
 */
public record Asked(ExceptionRequest request, RequestState state) {

    public Asked {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(state, "state");
    }

    /** A request with the rule of its version, for the owner's list. */
    public record OfRule(Asked asked, RuleId rule) {

        public OfRule {
            Objects.requireNonNull(asked, "asked");
            Objects.requireNonNull(rule, "rule");
        }
    }

    /** One request with its long texts, for its project. */
    public record WithTexts(Asked asked, RequestTexts texts) {

        public WithTexts {
            Objects.requireNonNull(asked, "asked");
            Objects.requireNonNull(texts, "texts");
        }
    }

    /**
     * One request with all that a person sees before an answer.
     *
     * @param version the complete version of the rule that the request is about
     * @param others at most 5 other requests of the project for the same rule and case, earlier or later and of any
     *     version, also from before the project became public: the approved first, then the newest
     * @param more how many others there are besides
     */
    public record ForOwner(Asked asked, RequestTexts texts, RuleId rule, Version version, List<Asked> others,
            int more) {

        public ForOwner {
            Objects.requireNonNull(asked, "asked");
            Objects.requireNonNull(texts, "texts");
            Objects.requireNonNull(rule, "rule");
            Objects.requireNonNull(version, "version");
            others = List.copyOf(others);
        }
    }
}
