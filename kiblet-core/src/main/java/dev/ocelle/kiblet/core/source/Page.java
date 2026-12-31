// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Objects;
import java.util.Optional;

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

    /** The title of what {@link #adr} gave. A text that cannot be read has its number as title. */
    public static String title(Optional<RecordReader.Adr> adr, int number) {
        return adr.map(RecordReader.Adr::title).orElseGet(() -> String.valueOf(number));
    }
}
