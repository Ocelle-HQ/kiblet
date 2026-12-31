// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;
import java.util.Objects;

/** What became of a request for an exception. Only {@link Waits} means that something was stored. */
public sealed interface AskAnswer {

    /** It is stored and waits for a person. Until a yes the rule counts. */
    record Waits(ExceptionId id) implements AskAnswer {

        public Waits {
            Objects.requireNonNull(id, "id");
        }
    }

    /** There is one for this break in this case, or one with the same words that a person did not allow. */
    record Already(Asked asked) implements AskAnswer {

        public Already {
            Objects.requireNonNull(asked, "asked");
        }
    }

    /** So many wait for this version and case that no more is stored: these. */
    record Full(List<Asked> waiting) implements AskAnswer {

        public Full {
            waiting = List.copyOf(waiting);
        }
    }

    /** The project does not get this version. {@code answer}: what a drift report on it gets, in rows 3 to 5. */
    record NotGiven(DriftAnswer answer) implements AskAnswer {

        public NotGiven {
            Objects.requireNonNull(answer, "answer");
        }
    }
}
