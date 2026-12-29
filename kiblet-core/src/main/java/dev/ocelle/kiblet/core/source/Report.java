// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import dev.ocelle.kiblet.core.store.ReportKind;
import java.util.List;
import java.util.Objects;

/** What a project is told about a record. */
public record Report(ReportKind kind, Differs differs) {

    public Report {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(differs, "differs");
    }

    /**
     * What differs from the last report. A section has the name of its heading; the text outside all sections
     * has the empty name. {@code standings} are the decisions that stand differently.
     */
    public record Differs(boolean title, boolean pageStatus, List<String> sections, List<Integer> decisions,
            List<Integer> standings) {

        public Differs {
            sections = List.copyOf(sections);
            decisions = List.copyOf(decisions);
            standings = List.copyOf(standings);
        }
    }
}
