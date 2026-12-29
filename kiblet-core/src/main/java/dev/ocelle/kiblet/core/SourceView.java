// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Report;
import dev.ocelle.kiblet.core.source.Standings;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What the owner sees of one source. {@code revision} is the last one that was read, {@code readSince} when it was
 * first read. {@code failure} and {@code failingSince} are there while the source cannot be read.
 */
public record SourceView(String name, Optional<String> revision, Optional<Instant> readSince,
        Optional<Failure> failure, Optional<Instant> failingSince, List<Standings.Message> messages,
        List<Question> questions, List<WaitingReport> reports) {

    public SourceView {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(revision, "revision");
        Objects.requireNonNull(readSince, "readSince");
        Objects.requireNonNull(failure, "failure");
        Objects.requireNonNull(failingSince, "failingSince");
        messages = List.copyOf(messages);
        questions = List.copyOf(questions);
        reports = List.copyOf(reports);
    }

    /**
     * An open question with all its reasons. {@code entry} is what the owner sees here, and an answer must name it.
     * An answer is about the points in {@code about} and nothing else. {@code differs} is what differs from the last
     * report. For a file that is gone or broken, the text is the last one that could be read. The reasons that were
     * still open before are shown too, as a yes is about all of them; those with an answer are not.
     *
     * @param yesGives only without a file: the last report as agents get it again after a yes, if its text is not the
     *     one in {@code record}
     * @param since when the question was first asked
     */
    public record Question(QuestionId id, EntryId entry, List<Point> about, List<Why> reasons,
            Report.Differs differs, WaitingReport.Shown record, Optional<WaitingReport.Shown> yesGives,
            Instant since) {

        public Question {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(entry, "entry");
            about = List.copyOf(about);
            reasons = List.copyOf(reasons);
            Objects.requireNonNull(differs, "differs");
            Objects.requireNonNull(record, "record");
            Objects.requireNonNull(yesGives, "yesGives");
            Objects.requireNonNull(since, "since");
        }
    }

    /** A reason in plain words, and the sentence of a record that caused it, if there is one. */
    public record Why(Point point, String words, Optional<String> sentence) {

        public Why {
            Objects.requireNonNull(point, "point");
            Objects.requireNonNull(words, "words");
            Objects.requireNonNull(sentence, "sentence");
        }
    }
}
