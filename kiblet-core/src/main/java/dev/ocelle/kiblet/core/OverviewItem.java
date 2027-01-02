// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.map.Item;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Something a rule can be made from. {@code rules}: how many current rules come from it. */
public record OverviewItem(Item item, int rules, OfRecord record) {

    public OverviewItem {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(record, "record");
    }

    /**
     * What only a record has, as its newest entry says.
     *
     * @param source the name of the source that the entry came by, which can be an earlier name
     * @param inSettings whether a source in the settings reads its place
     * @param link leads to exactly this text; empty if no source in the settings reads its place
     * @param text the whole file; empty in a list
     */
    public record OfRecord(int number, String source, boolean inSettings, String title, String file,
            Optional<String> link, List<WaitingReport.Decision> decisions, String revision, Optional<String> text) {

        public OfRecord {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(title, "title");
            Objects.requireNonNull(file, "file");
            Objects.requireNonNull(link, "link");
            decisions = List.copyOf(decisions);
            Objects.requireNonNull(revision, "revision");
            Objects.requireNonNull(text, "text");
        }
    }
}
