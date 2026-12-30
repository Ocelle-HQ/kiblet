// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.source.Cause;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.Report;
import dev.ocelle.kiblet.core.source.Standing.How;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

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

    /**
     * How a decision stands.
     *
     * @param replacedBy the numbers of the records that replaced it, if it no longer counts because of them
     * @param unclear if it counts only because a person said so, why that was not clear; empty for every other
     */
    public record Decision(Point point, How how, List<Integer> replacedBy, List<Why> unclear) {

        public Decision {
            Objects.requireNonNull(point, "point");
            Objects.requireNonNull(how, "how");
            replacedBy = List.copyOf(replacedBy);
            unclear = List.copyOf(unclear);
        }
    }

    /**
     * One reason.
     *
     * @param record the number of the record that the sentence comes from, which can be the record itself or another
     *     one of the same source; empty if there is no sentence
     */
    public record Why(Cause.Kind kind, OptionalInt record, Optional<String> sentence) {

        public Why {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(record, "record");
            Objects.requireNonNull(sentence, "sentence");
        }
    }
}
