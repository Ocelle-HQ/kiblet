// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The paths of one rule, divided once. How they match a file is section 3 of the contract
 * {@code kitty-specs/kiblet-agents-01MB0V5J/contracts/choosing.md}; the numbers of the rules here are its numbers.
 * In doubt a file matches. The work for one file grows with the product of the lengths, never faster.
 */
final class PathPattern {

    private static final int MAX_CHARACTERS = 4_000;
    private static final String ANY_DEPTH = "**";
    /** As in {@code src/...}. */
    private static final String ANY_BELOW_IN_GO = "...";
    /** As in {@code A.java#L42} and {@code A.java#42}. */
    private static final Pattern LINE = Pattern.compile("#[lL]?\\d");
    /** The last ones are the curly double quotes, and the wide forms of the comma, the semicolon and the colon. */
    private static final String UNCLEAR = ";|:<>\"`\u201C\u201D\u3001\uFF0C\uFF1B\uFF1A";
    /** An apostrophe can be inside a name. */
    private static final String SINGLE_QUOTES = "'\u2018\u2019";
    private static final String ANY_ONE = "*";
    private static final List<String> EVERY_FILE = List.of(ANY_DEPTH);

    /**
     * A file, divided once.
     *
     * @param canBeFolder rule 4: something below it could be meant
     */
    record Target(List<String> names, boolean canBeFolder) {

        static Target of(String file) {
            var path = file.endsWith("/") ? file.substring(0, file.length() - 1) : file;
            var names = List.of(lowerAscii(path).split("/", -1));
            return new Target(names, !path.equals(file) || names.getLast().indexOf('.', 1) < 0);
        }
    }

    private final List<List<String>> patterns;

    private PathPattern(List<List<String>> patterns) {
        this.patterns = patterns;
    }

    static PathPattern of(Collection<String> paths) {
        if (paths.stream().mapToLong(String::length).sum() > MAX_CHARACTERS) {
            return new PathPattern(List.of(EVERY_FILE));
        }
        return new PathPattern(paths.stream().map(PathPattern::divide).toList());
    }

    boolean matches(Target file) {
        return patterns.stream().anyMatch(pattern -> matches(pattern, file));
    }

    private static List<String> divide(String pattern) {
        var written = pattern.split("/", -1);
        if (hasCommaOutsideBraces(pattern) || isUnclear(pattern)) {
            return EVERY_FILE;
        }
        var parts = new ArrayList<String>();
        // Rule 2.
        if (written.length == 1) {
            parts.add(ANY_DEPTH);
        }
        for (var part : written) {
            // Rule 7: this part and everything after it.
            if (canGoFurther(part)) {
                parts.add(ANY_DEPTH);
                return parts;
            }
            parts.add(read(part));
        }
        return parts;
    }

    /**
     * Whether an entry, a pattern or a file that an agent names, can mean something else than one path. White space
     * and some signs can part several entries or stand around one, and a character that nobody sees can stand at the
     * end. A colon also comes before a place in a file, and in {@code C:/a} and an address.
     */
    static boolean isUnclear(String entry) {
        return entry.codePoints().anyMatch(character -> UNCLEAR.indexOf(character) >= 0
                        || TextRules.isInvisible(character))
                || !entry.isEmpty() && ("~@" + SINGLE_QUOTES).indexOf(entry.charAt(0)) >= 0
                || !entry.isEmpty() && SINGLE_QUOTES.indexOf(entry.charAt(entry.length() - 1)) >= 0
                || LINE.matcher(entry).find() || hasAnchor(entry)
                || List.of(entry.split("/")).contains(ANY_BELOW_IN_GO);
    }

    /** As in {@code guide.md#limits}, but not in {@code C#} or {@code a#b.c}: there no {@code .} is before it. */
    private static boolean hasAnchor(String entry) {
        var name = entry.substring(entry.lastIndexOf('/') + 1);
        var dot = name.indexOf('.');
        return dot >= 0 && name.lastIndexOf('#') > dot;
    }

    /** A comma is between braces only if both braces are there. */
    private static boolean hasCommaOutsideBraces(String pattern) {
        // Whether there is a comma: one entry for outside of all braces, and one for each open brace.
        var commas = new ArrayDeque<Boolean>();
        commas.push(false);
        for (var index = 0; index < pattern.length(); index++) {
            var character = pattern.charAt(index);
            if (character == '{') {
                commas.push(false);
            } else if (character == ',') {
                commas.pop();
                commas.push(true);
            } else if (character == '}' && commas.size() > 1) {
                commas.pop();
            }
        }
        return commas.contains(true);
    }

    /** Rule 7: such a part can go over a {@code /}, or say the opposite. */
    private static boolean canGoFurther(String part) {
        return part.chars().anyMatch(character -> "\\!".indexOf(character) >= 0)
                || part.contains("{,") || part.contains(",,") || part.contains(",}")
                || !isBalanced(part);
    }

    private static boolean isBalanced(String part) {
        var expected = new ArrayDeque<Character>();
        for (var index = 0; index < part.length(); index++) {
            var character = part.charAt(index);
            if (character == '{') {
                expected.push('}');
            } else if (character == '(') {
                expected.push(')');
            } else if ((character == '}' || character == ')')
                    && (expected.isEmpty() || expected.pop() != character)) {
                return false;
            }
        }
        return expected.isEmpty();
    }

    private static String read(String part) {
        // Rule 1, before rule 6.
        if (part.contains(ANY_DEPTH)) {
            return ANY_DEPTH;
        }
        // Rule 6: tools read these differently.
        if (part.chars().anyMatch(character -> character > 127 || "?[]{}()".indexOf(character) >= 0)) {
            return ANY_ONE;
        }
        return lowerAscii(part);
    }

    /** Rule 5: only {@code A} to {@code Z}. */
    private static String lowerAscii(String text) {
        var characters = text.toCharArray();
        for (var index = 0; index < characters.length; index++) {
            if (characters[index] >= 'A' && characters[index] <= 'Z') {
                characters[index] += 'a' - 'A';
            }
        }
        return new String(characters);
    }

    /** Follows all places in the pattern that the names of the file read so far can reach, side by side. */
    private static boolean matches(List<String> pattern, Target file) {
        var reached = new BitSet();
        reached.set(0);
        passAnyDepth(pattern, reached);
        for (var name : file.names()) {
            // Rule 3: the pattern matches a folder above the file.
            if (reached.get(pattern.size())) {
                return true;
            }
            reached = after(pattern, reached, name);
            if (reached.isEmpty()) {
                return false;
            }
        }
        return file.canBeFolder() || reached.get(pattern.size());
    }

    private static BitSet after(List<String> pattern, BitSet reached, String name) {
        var next = new BitSet();
        // The end of the pattern is not among them: whoever reaches it has matched.
        for (var at = reached.nextSetBit(0); at >= 0; at = reached.nextSetBit(at + 1)) {
            var part = pattern.get(at);
            if (ANY_DEPTH.equals(part)) {
                next.set(at);
            } else if (fits(part, name)) {
                next.set(at + 1);
            }
        }
        passAnyDepth(pattern, next);
        return next;
    }

    /** {@code **} can also stand for no part. */
    private static void passAnyDepth(List<String> pattern, BitSet reached) {
        for (var at = reached.nextSetBit(0); at >= 0 && at < pattern.size(); at = reached.nextSetBit(at + 1)) {
            if (ANY_DEPTH.equals(pattern.get(at))) {
                reached.set(at + 1);
            }
        }
    }

    /** Whether the name fits a part, in which {@code *} stands for any characters. */
    private static boolean fits(String part, String name) {
        var star = part.indexOf('*');
        if (star < 0) {
            return part.equals(name);
        }
        var lastStar = part.lastIndexOf('*');
        // Where the text after the last star has to begin.
        var end = name.length() - (part.length() - lastStar - 1);
        if (end < star || !name.startsWith(part.substring(0, star)) || !name.endsWith(part.substring(lastStar + 1))) {
            return false;
        }
        // Each text between two stars is taken where it comes first, which leaves the most for the others.
        var from = star;
        while (star < lastStar) {
            var next = part.indexOf('*', star + 1);
            var between = part.substring(star + 1, next);
            var found = name.indexOf(between, from, end);
            if (found < 0) {
                return false;
            }
            from = found + between.length();
            star = next;
        }
        return true;
    }
}
