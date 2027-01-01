// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** The text of one file at one revision. */
public record Page(String file, String revision, String text) {

    public Page {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(revision, "revision");
        Objects.requireNonNull(text, "text");
    }

    /** Empty if today's rules cannot read the text. */
    public Optional<RecordReader.Adr> adr() {
        return RecordReader.read(text) instanceof RecordReader.Adr adr ? Optional.of(adr) : Optional.empty();
    }

    /**
     * What the section "Decision" and each decision of its list say, to tell whether two texts are the same: the
     * sentences as a reader sees them, each with the targets of its links, and the lines of code. Marks around
     * words and at the end of a sentence, the order and repetitions are left out. {@code Point.WHOLE} has all of
     * the section. Before a sentence of which a part is struck out stands a note of that part, see
     * {@link #withoutStrikes}. Empty if {@link #adr} is. It is read anew each time: kept for all records of a folder
     * it would take as much memory as their texts.
     */
    public Map<Point, Set<String>> words() {
        return RecordReader.words(text);
    }

    /** The same words as if nothing were struck out. */
    public static String withoutStrikes(String words) {
        return Sentences.withoutStrikes(words);
    }

    /** The title of what {@link #adr} gave. A text that cannot be read has its number as title. */
    public static String title(Optional<RecordReader.Adr> adr, int number) {
        return adr.map(RecordReader.Adr::title).orElseGet(() -> String.valueOf(number));
    }
}
