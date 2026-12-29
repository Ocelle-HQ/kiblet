// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.Report;
import dev.ocelle.kiblet.core.source.Standing.How;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A report that waits until it is dealt with.
 *
 * @param since when the report was made; only the owner's desk gives it, so it is empty for a project
 */
public record WaitingReport(EntryId id, Report report, Shown record, Optional<Instant> since) {

    public WaitingReport {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(report, "report");
        Objects.requireNonNull(record, "record");
        Objects.requireNonNull(since, "since");
    }

    /**
     * A record as it is shown. {@code source} is the name of the source. {@code decisions} are those of the numbered
     * list, or the whole record if it has none. {@code link} leads to exactly this text.
     */
    public record Shown(String source, int number, String title, List<Decision> decisions, String revision,
            String file, String text, String link) {

        public Shown {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(title, "title");
            decisions = List.copyOf(decisions);
            Objects.requireNonNull(revision, "revision");
            Objects.requireNonNull(file, "file");
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(link, "link");
        }
    }

    /** {@code replacedBy}: the numbers of the records that replaced it, if it no longer counts because of them. */
    public record Decision(Point point, How how, List<Integer> replacedBy) {

        public Decision {
            Objects.requireNonNull(point, "point");
            Objects.requireNonNull(how, "how");
            replacedBy = List.copyOf(replacedBy);
        }
    }
}
