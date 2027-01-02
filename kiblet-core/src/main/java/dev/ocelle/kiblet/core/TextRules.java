// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.Reason.Field;
import java.util.List;
import java.util.stream.Stream;

/** What text, lists and file paths a desk accepts, and how much together. Only what is new is checked. */
public final class TextRules {

    private static final int MAX_CHARACTERS = 10_000;
    private static final int MAX_WORK_CHARACTERS = 200;
    private static final int MAX_PLACE_CHARACTERS = 500;
    private static final int MAX_WRONG_CHARACTERS = 500;
    private static final int MAX_CHARACTERS_OF_A_REQUEST = 2_000;
    private static final int MAX_ENTRIES = 50;
    private static final int MAX_SEARCH_WORDS = 40;
    private static final int MAX_CHARACTERS_OF_A_SEARCH_WORD = 60;
    /** So that an app can send a whole content back in one request of 262,144 bytes: JSON needs up to 6 for a char. */
    private static final int MAX_CHARS_IN_ALL = 40_000;
    /** The longest row that emoji and scripts need. A longer one can carry text that nobody sees. */
    private static final int MAX_INVISIBLE_IN_A_ROW = 2;

    /**
     * First and last code point of each range of Default_Ignorable_Code_Point in Unicode 16.0.0, the
     * version of Java 25. The property is defined in DerivedCoreProperties.txt of the Unicode Character
     * Database. The ranges here were not read from that file but from the npm package
     * {@code @unicode/unicode-16.0.0} 2.1.1, which is generated from the database.
     */
    private static final int[][] DEFAULT_IGNORABLE = {
        {0x00AD, 0x00AD}, {0x034F, 0x034F}, {0x061C, 0x061C}, {0x115F, 0x1160}, {0x17B4, 0x17B5},
        {0x180B, 0x180F}, {0x200B, 0x200F}, {0x202A, 0x202E}, {0x2060, 0x206F}, {0x3164, 0x3164},
        {0xFE00, 0xFE0F}, {0xFEFF, 0xFEFF}, {0xFFA0, 0xFFA0}, {0xFFF0, 0xFFF8}, {0x1BCA0, 0x1BCA3},
        {0x1D173, 0x1D17A}, {0xE0000, 0xE0FFF}};

    private TextRules() {}

    public static void check(Content content) {
        check(content, List.of());
    }

    /**
     * As {@link #check(Content)}, and after the links the search words. They do not count for the size of a proposal.
     *
     * @return the search words without white space around them, each once
     */
    static List<String> check(Content content, List<String> searchWords) {
        text(Field.TEXT, content.text());
        text(Field.REASON, content.reason());
        var sources = content.links().stream()
                .filter(Link.ComesFrom.class::isInstance).map(Link.ComesFrom.class::cast).toList();
        atMost(1, Field.SOURCE, sources.size());
        sources.forEach(source -> text(Field.SOURCE, source.text()));
        for (var link : content.links()) {
            if (link instanceof Link.Replaces replaces) {
                replaces.part().ifPresent(part -> text(Field.PART, part));
            }
        }
        atMost(MAX_ENTRIES, Field.PATHS, content.paths().size());
        content.paths().stream().sorted().forEach(TextRules::path);
        atMost(MAX_ENTRIES, Field.KINDS, content.kinds().size());
        atMost(MAX_ENTRIES, Field.LINKS, content.links().size());
        var words = searchWords.stream().map(String::strip).distinct().toList();
        atMost(MAX_SEARCH_WORDS, Field.SEARCH_WORDS, words.size());
        words.forEach(word -> text(Field.SEARCH_WORDS, word, MAX_CHARACTERS_OF_A_SEARCH_WORD));
        if (charsIn(content) > MAX_CHARS_IN_ALL) {
            throw new Refused(new Reason.ProposalTooLong(MAX_CHARS_IN_ALL));
        }
        return words;
    }

    public static void check(Project project) {
        atMost(MAX_ENTRIES, Field.KINDS, project.kinds().size());
        text(Field.PROJECT_NAME, project.name());
    }

    public static void check(Identity identity) {
        text(Field.IDENTITY_NAME, identity.name());
    }

    static void check(DriftReport report) {
        line(Field.WORK, report.about().work(), MAX_WORK_CHARACTERS);
        line(Field.PLACE, report.about().place(), MAX_PLACE_CHARACTERS);
        text(Field.WRONG, report.wrong(), MAX_WRONG_CHARACTERS);
    }

    /** All texts of a request, in the order of {@link Field}. */
    static void check(DriftReport about, RequestTexts texts) {
        text(Field.REASON, texts.reason(), MAX_CHARACTERS_OF_A_REQUEST);
        check(about);
        text(Field.SIDE_EFFECTS, texts.sideEffects(), MAX_CHARACTERS_OF_A_REQUEST);
        texts.refutation().ifPresent(refutation ->
                text(Field.REFUTATION, refutation, MAX_CHARACTERS_OF_A_REQUEST));
    }

    public static boolean isDefaultIgnorable(int codePoint) {
        // Called very often, so without a stream. The ranges stand in order: the first that does not end below decides.
        for (var range : DEFAULT_IGNORABLE) {
            if (codePoint <= range[1]) {
                return codePoint >= range[0];
            }
        }
        return false;
    }

    /** All that the asker wrote, in UTF-16 units. */
    static int charsIn(Content content) {
        var links = content.links().stream().map(link -> switch (link) {
            case Link.ComesFrom(var text) -> text;
            case Link.Replaces(_, var part) -> part.orElse("");
            case Link.Contradicts _ -> "";
        });
        return Stream.of(Stream.of(content.text(), content.reason()), content.kinds().stream().map(WorkKind::value),
                        content.paths().stream(), links)
                .flatMap(texts -> texts).mapToInt(String::length).sum();
    }

    private static void atMost(int limit, Field field, int entries) {
        if (entries > limit) {
            throw new Refused(new Reason.TooMany(field, limit));
        }
    }

    private static void text(Field field, String text) {
        text(field, text, MAX_CHARACTERS);
    }

    private static void text(Field field, String text, int limit) {
        check(field, text, limit, false);
    }

    /** As a text, but without a line end. */
    private static void line(Field field, String text, int limit) {
        check(field, text, limit, true);
    }

    /** Length, then characters, then blank: a person sees nothing in it, not only no letters. */
    private static void check(Field field, String text, int limit, boolean isOneLine) {
        if (text.codePointCount(0, text.length()) > limit) {
            throw new Refused(new Reason.TooLong(field, limit));
        }
        characters(field, text, isOneLine);
        if (text.codePoints().allMatch(TextRules::isInvisible)) {
            throw new Refused(new Reason.Blank(field));
        }
    }

    private static void characters(Field field, String text, boolean isOneLine) {
        var position = 1;
        var invisibleInARow = 0;
        for (var index = 0; index < text.length(); position++) {
            var codePoint = text.codePointAt(index);
            index += Character.charCount(codePoint);
            if (isDefaultIgnorable(codePoint)) {
                invisibleInARow++;
            } else if (!isInvisible(codePoint)) {
                // What draws nothing does not end the row: a person does not see what stands around it either.
                invisibleInARow = 0;
            }
            // A carriage return is accepted only as part of a line end. All other line ends are refused everywhere.
            var isLineEnd = codePoint == '\n' || codePoint == '\r' && text.startsWith("\n", index);
            var isBad = isLineEnd ? isOneLine : isRefused(codePoint);
            if (isBad || invisibleInARow > MAX_INVISIBLE_IN_A_ROW) {
                throw new Refused(new Reason.BadCharacter(field, position, codePoint));
            }
        }
    }

    /**
     * White space of any kind, also what does not break a line; the joiners and selectors accepted below; and three
     * characters that draw nothing although Unicode does not call them ignorable.
     */
    public static boolean isInvisible(int codePoint) {
        return switch (codePoint) {
            // The empty braille pattern, the filler of the Khitan small script, the null note head.
            case 0x2800, 0x16FE4, 0x1D159 -> true;
            default -> Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)
                    || isDefaultIgnorable(codePoint);
        };
    }

    /** Whether no text may have this character, but for a line end, which some texts may have. */
    public static boolean isRefused(int codePoint) {
        return switch (codePoint) {
            // Tab and line feed; the joiners and two variation selectors, which scripts and emoji need.
            case '\t', '\n', 0x200C, 0x200D, 0xFE0E, 0xFE0F -> false;
            case 0x2028, 0x2029, 0xFFF9, 0xFFFA, 0xFFFB -> true;
            // A surrogate is a code point of its own only when it has no partner.
            default -> Character.isISOControl(codePoint) || Character.getType(codePoint) == Character.SURROGATE
                    || isDefaultIgnorable(codePoint) || isHieroglyphControl(codePoint)
                    || isNoncharacter(codePoint);
        };
    }

    /** The 66 code points that Unicode never gives a meaning. */
    static boolean isNoncharacter(int codePoint) {
        return codePoint >= 0xFDD0 && codePoint <= 0xFDEF || (codePoint & 0xFFFE) == 0xFFFE;
    }

    /** They arrange Egyptian hieroglyphs. A program can show nothing for them. */
    static boolean isHieroglyphControl(int codePoint) {
        return codePoint >= 0x13430 && codePoint <= 0x1343F;
    }

    private static void path(String path) {
        text(Field.PATHS, path);
        // A leading, trailing or double slash leaves an empty part.
        for (var part : path.split("/", -1)) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) {
                throw new Refused(new Reason.BadPath(path));
            }
        }
    }
}
