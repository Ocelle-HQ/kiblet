// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SortedSet;
import java.util.UUID;

/** Why a point does not simply count: the other record if there is one, and the sentence if there is one. */
public record Cause(Kind kind, OptionalInt other, Optional<String> sentence) implements Comparable<Cause> {

    /**
     * REPLACED: another record replaces it for certain. HAD_REPLACED: it did so once. ASKED: another record's
     * sentence is not clear. STATUSES: the two statuses do not agree. ITSELF: the record's own sentence.
     * NO_FILE: the file is gone or broken, or two files have the number. MANY: more than {@link #LIMIT} reasons;
     * the sentence gives their number and a fingerprint. LEFT_OUT_BEFORE: the owner said no to the same text, here or
     * in a source whose answers count here too, and gave no later yes to it. No report has it.
     */
    public enum Kind {
        REPLACED, HAD_REPLACED, ASKED, STATUSES, ITSELF, NO_FILE, MANY, LEFT_OUT_BEFORE;

        /**
         * What the owner reads about it, in a question and in a report. Agents get other words.
         *
         * @param number of the other record; only the first three kinds name it
         */
        public String words(OptionalInt number) {
            var other = number.isPresent() ? "ADR-" + number.getAsInt() : "Another record";
            return switch (this) {
                case REPLACED -> other + " replaces it.";
                case HAD_REPLACED -> other + " replaced it before, but does not any more.";
                case ASKED -> other + " says something about it that is not clear.";
                case STATUSES -> "The page status and the text of \"Status\" do not agree.";
                case ITSELF -> "Its sentence is not clear, or the record that it names is missing or cannot be read.";
                case NO_FILE -> "Its file is gone or broken, or two files have its number.";
                case MANY -> "There are too many reasons to show each.";
                case LEFT_OUT_BEFORE -> "You left out this text" + BEFORE
                        + " A yes lets it count, a no leaves it out again.";
            };
        }
    }

    private static final String BEFORE = ", or a sentence in it, before, here or in a source whose answers also "
            + "count here. So Kiblet asks before it counts again.";
    /** What a question about a missing file says, which itself says what a yes does. */
    public static final String REPORT_LEFT_OUT = "You left out the text that was last reported" + BEFORE;
    /** So many reasons a record can have, over all its points. */
    static final int LIMIT = 20;
    private static final int KEPT = 1000;
    private static final Comparator<Cause> ORDER = Comparator.comparing(Cause::kind)
            .thenComparing(cause -> cause.other().orElse(-1))
            .thenComparing(cause -> cause.sentence().orElse(""));

    public Cause {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(other, "other");
        Objects.requireNonNull(sentence, "sentence");
    }

    /** A cause without another record and without a sentence. */
    public static Cause of(Kind kind) {
        return new Cause(kind, OptionalInt.empty(), Optional.empty());
    }

    /**
     * One reason for the whole record in place of more than {@link #LIMIT}. The lines say what these reasons are,
     * so that another reason among them gives another fingerprint.
     */
    static Cause many(long number, SortedSet<String> lines) {
        var print = "";
        for (var line : lines) {
            print = fingerprint(print + "\n" + line);
        }
        return new Cause(Kind.MANY, OptionalInt.empty(), Optional.of(number + " reasons (" + print + ")"));
    }

    /**
     * What a reason keeps of a sentence, without control characters. A sentence that names many records is stored
     * for each of them, so a long one is cut. Its length and fingerprint follow, so that a changed sentence is still
     * another reason.
     */
    static String kept(String sentence) {
        var kept = sentence;
        if (sentence.length() > KEPT) {
            int end = Character.isHighSurrogate(sentence.charAt(KEPT - 1)) ? KEPT - 1 : KEPT;
            kept = sentence.substring(0, end) + " [...] (" + sentence.length() + " characters, "
                    + fingerprint(sentence) + ")";
        }
        var clean = new StringBuilder(kept);
        for (int i = 0; i < clean.length(); i++) {
            if (Character.isISOControl(clean.charAt(i))) {
                clean.setCharAt(i, '\ufffd');
            }
        }
        return clean.toString();
    }

    /** 128 bits over the two bytes of each character. */
    public static String fingerprint(String text) {
        var bytes = new byte[2 * text.length()];
        for (int i = 0; i < text.length(); i++) {
            bytes[2 * i] = (byte) (text.charAt(i) >> 8);
            bytes[2 * i + 1] = (byte) text.charAt(i);
        }
        return UUID.nameUUIDFromBytes(bytes).toString();
    }

    @Override
    public int compareTo(Cause that) {
        return ORDER.compare(this, that);
    }
}
