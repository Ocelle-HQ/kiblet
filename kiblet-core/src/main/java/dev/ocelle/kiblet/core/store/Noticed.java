// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import java.util.Objects;
import java.util.Optional;

/**
 * One entry about one record: what Kiblet noticed when it read a source. A store keeps every field and gives it back
 * as given.
 *
 * <p>Entries of one source with the same {@code number} are about one record. {@code id} is the entry's own; a mark
 * names the entry by it. {@code file}, {@code revision} and {@code text} are the record as read; {@code standings}
 * is text of the core, which a store only hands to {@link Offer}. An entry with a {@code report} has something to tell
 * the projects. An entry with a {@code question} asks the owner; several entries may ask the same one.
 */
public record Noticed(EntryId id, int number, String file, String revision, String text, String standings,
        Optional<ReportKind> report, Optional<QuestionId> question) {

    public Noticed {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(revision, "revision");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(standings, "standings");
        Objects.requireNonNull(report, "report");
        Objects.requireNonNull(question, "question");
    }
}
