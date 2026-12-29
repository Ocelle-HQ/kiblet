// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.source.QuestionId;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Everything that is kept about one number of a source.
 *
 * <p>Shared: {@code newest} is the entry of the number that was added last, {@code reported} the last one added with a
 * report, whatever their times and identifiers. {@code answers} has every answer that the record ever got, by the
 * question of the entry that {@link OwnerChanges#answer} stored with it. {@code marks} are those of
 * {@code reported}, in no promised order.
 *
 * <p>Shared: {@code reportedAt} is the time that was given with the entry {@code reported}, and {@code askedAt} the
 * time given with the first entry of the number that has the question of {@code newest}, also if entries without it
 * came in between. A question belongs to one number: the core never gives it to another. Each time is there exactly
 * if the report or the question is, and comes back to the millisecond.
 */
public record KnownRecord(Noticed newest, Optional<Noticed> reported, Optional<Instant> reportedAt,
        Optional<Instant> askedAt, Map<QuestionId, Answer> answers, List<Mark> marks) {

    public KnownRecord {
        Objects.requireNonNull(newest, "newest");
        Objects.requireNonNull(reported, "reported");
        Objects.requireNonNull(reportedAt, "reportedAt");
        Objects.requireNonNull(askedAt, "askedAt");
        answers = Map.copyOf(answers);
        marks = List.copyOf(marks);
    }
}
