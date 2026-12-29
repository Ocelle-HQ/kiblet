// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.Reason.Field;
import java.util.Arrays;

/** What text, lists and file paths a desk accepts. */
public final class TextRules {

    private static final int MAX_CHARACTERS = 10_000;
    private static final int MAX_ENTRIES = 50;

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
    }

    public static void check(Project project) {
        atMost(MAX_ENTRIES, Field.KINDS, project.kinds().size());
        text(Field.PROJECT_NAME, project.name());
    }

    public static void check(Identity identity) {
        text(Field.IDENTITY_NAME, identity.name());
    }

    static boolean isDefaultIgnorable(int codePoint) {
        return Arrays.stream(DEFAULT_IGNORABLE).anyMatch(range -> codePoint >= range[0] && codePoint <= range[1]);
    }

    private static void atMost(int limit, Field field, int entries) {
        if (entries > limit) {
            throw new Refused(new Reason.TooMany(field, limit));
        }
    }

    /** Length, then characters, then blank: a person sees nothing in it, not only no letters. */
    private static void text(Field field, String text) {
        if (text.codePointCount(0, text.length()) > MAX_CHARACTERS) {
            throw new Refused(new Reason.TooLong(field, MAX_CHARACTERS));
        }
        var position = 1;
        for (var index = 0; index < text.length(); position++) {
            var codePoint = text.codePointAt(index);
            index += Character.charCount(codePoint);
            // A carriage return is accepted only as part of a line end.
            if (isRefused(codePoint) && !(codePoint == '\r' && text.startsWith("\n", index))) {
                throw new Refused(new Reason.BadCharacter(field, position, codePoint));
            }
        }
        if (text.codePoints().allMatch(TextRules::isInvisible)) {
            throw new Refused(new Reason.Blank(field));
        }
    }

    /** White space of any kind, also what does not break a line, and the joiners and selectors accepted below. */
    private static boolean isInvisible(int codePoint) {
        return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint) || isDefaultIgnorable(codePoint);
    }

    private static boolean isRefused(int codePoint) {
        return switch (codePoint) {
            // Tab and line feed; the joiners and two variation selectors, which scripts and emoji need.
            case '\t', '\n', 0x200C, 0x200D, 0xFE0E, 0xFE0F -> false;
            case 0x2028, 0x2029, 0xFFF9, 0xFFFA, 0xFFFB -> true;
            // A surrogate is a code point of its own only when it has no partner.
            default -> Character.isISOControl(codePoint) || Character.getType(codePoint) == Character.SURROGATE
                    || isDefaultIgnorable(codePoint);
        };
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
