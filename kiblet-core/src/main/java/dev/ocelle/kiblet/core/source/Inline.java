// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Where code, comments, links, marks of emphasis and no-break spaces are in the text of one block. To compare what two
 * texts say, more marks are dropped: see {@link #withoutMarks}.
 */
final class Inline {

    /** A link from "open" to "end" whose own text is from "from" to "to". */
    record Span(int open, int from, int to, int end, String target) {}

    private static final String NO_BREAK_SPACE = "&nbsp;";
    /** The tags that only change how words look. */
    private static final Set<String> LOOKS = Set.of("b", "strong", "i", "em", "u", "ins", "s", "del", "strike", "mark",
            "kbd", "code", "samp", "tt", "var", "small", "big", "sub", "sup", "span", "font", "dfn", "cite", "q",
            "abbr", "wbr");
    private static final Set<String> STRIKING = Set.of("s", "del", "strike");
    /** The tags that also part words. */
    private static final Set<String> PARTS = Set.of("br", "p", "div", "center", "blockquote", "h1", "h2", "h3", "h4",
            "h5", "h6");
    /** What the usual names of characters stand for. */
    private static final Map<String, Integer> NAMES = Map.ofEntries(Map.entry("nbsp", 0xa0), Map.entry("ensp", 0x2002),
            Map.entry("emsp", 0x2003), Map.entry("thinsp", 0x2009), Map.entry("shy", 0xad), Map.entry("zwnj", 0x200c),
            Map.entry("zwj", 0x200d), Map.entry("amp", (int) '&'), Map.entry("lt", (int) '<'),
            Map.entry("gt", (int) '>'), Map.entry("quot", (int) '"'), Map.entry("apos", (int) '\''),
            Map.entry("ndash", 0x2013), Map.entry("mdash", 0x2014), Map.entry("hellip", 0x2026),
            Map.entry("lsquo", 0x2018), Map.entry("rsquo", 0x2019), Map.entry("ldquo", 0x201c),
            Map.entry("rdquo", 0x201d));
    private static final int LONGEST_NAME = 10;

    final String source;
    private final Map<String, String> definitions;
    private final boolean[] dropped;
    /** A backslash that only takes the meaning from the next character. */
    private final boolean[] escape;
    private final boolean[] code;
    /** The text with a space where {@value #NO_BREAK_SPACE} starts, and the like. */
    private final char[] shownAs;
    private final boolean marksGo;
    /** What stands between marks of strike-through. */
    final BitSet struck = new BitSet();
    /** Whether a "~" or "~~" is open. */
    private boolean isStriking;
    /** How many tags for strike-through are open, by name. Only they reach into the next block. */
    private final Map<String, Integer> openStrikes;
    final ArrayList<Span> links = new ArrayList<>();
    /** Where the "[" stand that are not closed yet, and the last "[" at all. */
    private final Deque<Integer> brackets = new ArrayDeque<>();
    private int lastBracket;
    /** Where the runs of backticks of each length start. */
    private final Map<Integer, Deque<Integer>> ticks = new HashMap<>();
    /** The next end of a comment, as last searched, and the next "--!>", where it ends in a browser. */
    private int closer;
    private int shown;

    Inline(String source, Map<String, String> definitions) {
        this(source, definitions, false, Map.of());
    }

    /**
     * Also without strike-through, the backticks of code and the usual tags for the look of words, and with the
     * characters that names and numbers such as {@code &amp;} stand for.
     *
     * @param openStrikes how many tags for strike-through are open at the start, by name
     */
    static Inline withoutMarks(String source, Map<String, String> definitions,
            Map<String, Integer> openStrikes) {
        return new Inline(source, definitions, true, openStrikes);
    }

    private Inline(String source, Map<String, String> definitions, boolean marksGo,
            Map<String, Integer> openStrikes) {
        this.source = source;
        this.openStrikes = new HashMap<>(openStrikes);
        this.marksGo = marksGo;
        this.definitions = definitions;
        dropped = new boolean[source.length()];
        escape = new boolean[source.length()];
        code = new boolean[source.length()];
        shownAs = source.toCharArray();
        for (int i = 0; i < source.length(); i += Math.max(1, run(i))) {
            if (source.charAt(i) == '`') {
                ticks.computeIfAbsent(run(i), length -> new ArrayDeque<>()).add(i);
            }
        }
        int i = 0;
        while (i < source.length()) {
            int next = step(i);
            struck.set(i, next, isStriking || !this.openStrikes.isEmpty());
            i = next;
        }
    }

    /** How many tags for strike-through are open at the end, by name. */
    Map<String, Integer> openStrikes() {
        return openStrikes;
    }

    /** Whether the character at "i" is not part of the text that a reader sees. */
    boolean isMarkup(int i) {
        return dropped[i] || escape[i] || isHidden(Character.isLowSurrogate(source.charAt(i))
                ? source.codePointBefore(i + 1) : source.codePointAt(i));
    }

    boolean isDropped(int i) {
        return dropped[i];
    }

    boolean isCode(int i) {
        return code[i];
    }

    char charAt(int i) {
        return shownAs[i];
    }

    /** A space of any kind, also one that does not break a line. */
    static boolean isGap(int c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }

    /** A sign that nobody sees: a format character, a variation selector or a filler. */
    static boolean isHidden(int c) {
        return Character.getType(c) == Character.FORMAT || c >= 0xfe00 && c <= 0xfe0f || c >= 0xe0100 && c <= 0xe01ef
                || "\u034f\u115f\u1160\u17b4\u17b5\u180b\u180c\u180d\u180f\u3164\uffa0".indexOf(c) >= 0;
    }

    static String withoutHidden(String text) {
        var seen = new StringBuilder();
        text.codePoints().filter(c -> !isHidden(c)).forEach(seen::appendCodePoint);
        return seen.toString();
    }

    /** How often the character at "i" stands there in a row. */
    private int run(int i) {
        if ("`*_~".indexOf(source.charAt(i)) < 0) {
            return 1;
        }
        int end = i;
        while (end < source.length() && source.charAt(end) == source.charAt(i)) {
            end++;
        }
        return end - i;
    }

    private int step(int i) {
        return switch (source.charAt(i)) {
            case '\\' -> escaped(i);
            case '`' -> code(i);
            case '<' -> marksGo && !source.startsWith("<!--", i) ? tag(i) : comment(i);
            case '&' -> marksGo ? character(i) : noBreakSpace(i);
            case '~' -> strike(i);
            case 'h' -> address(i);
            case '[' -> {
                brackets.push(i);
                lastBracket = i;
                yield i + 1;
            }
            case ']' -> bracketEnd(i);
            case '*', '_' -> emphasis(i);
            default -> i + 1;
        };
    }

    private int escaped(int i) {
        if (i + 1 < source.length() && isMark(source.charAt(i + 1))) {
            escape[i] = true;
            return i + 2;
        }
        return i + 1;
    }

    private static boolean isMark(char c) {
        return c > ' ' && c < 127 && !Character.isLetterOrDigit(c);
    }

    private int code(int i) {
        int length = run(i);
        var starts = ticks.get(length);
        while (starts != null && !starts.isEmpty() && starts.peek() <= i) {
            starts.poll();
        }
        if (starts == null || starts.isEmpty()) {
            return i + length;
        }
        int end = starts.poll() + length;
        if (marksGo) {
            drop(i, i + length);
            drop(end - length, end);
            return end;
        }
        for (int at = i; at < end; at++) {
            code[at] = true;
        }
        return end;
    }

    private void drop(int from, int to) {
        for (int at = from; at < to; at++) {
            dropped[at] = true;
        }
    }

    /** Drops one or two "~". One that stands alone in the text means "about". */
    private int strike(int i) {
        int end = i + run(i);
        if (marksGo && end - i <= 2 && source.indexOf('~') != source.lastIndexOf('~')) {
            drop(i, end);
            isStriking = !isStriking;
        }
        return end;
    }

    /** Drops a tag that only changes how words look, with all that stands in it. */
    private int tag(int i) {
        int from = source.startsWith("/", i + 1) ? i + 2 : i + 1;
        int to = from;
        while (to < source.length() && Character.isLetterOrDigit(source.charAt(to))) {
            to++;
        }
        var name = source.substring(from, to).toLowerCase(Locale.ROOT);
        boolean parts = PARTS.contains(name);
        int end = tagEnd(to);
        if (!parts && !LOOKS.contains(name) || !source.startsWith(">", end)
                || to < end && source.charAt(to) != '/' && !isGap(source.charAt(to))) {
            return i + 1;
        }
        drop(parts ? i + 1 : i, end + 1);
        if (STRIKING.contains(name)) {
            // A closing tag closes only a tag of its own name.
            openStrikes.merge(name, from == i + 1 ? 1 : -1, Integer::sum);
            openStrikes.values().removeIf(open -> open <= 0);
        }
        if (parts) {
            shownAs[i] = ' ';
        }
        return end + 1;
    }

    /** The next "<" or ">" that does not stand in quotes, or the end. */
    private int tagEnd(int i) {
        while (i < source.length() && "<>".indexOf(source.charAt(i)) < 0) {
            int close = "\"'".indexOf(source.charAt(i)) < 0 ? i : source.indexOf(source.charAt(i), i + 1);
            i = close < 0 ? source.length() : close + 1;
        }
        return i;
    }

    /** A character that is written as its name or number. */
    private int character(int i) {
        int end = source.substring(i, Math.min(source.length(), i + LONGEST_NAME)).indexOf(';') + i;
        int found = end < i ? -1 : character(source.substring(i + 1, end));
        if (found < 0) {
            return i + 1;
        }
        var signs = isHidden(found) ? new char[0] : Character.toChars(found);
        System.arraycopy(signs, 0, shownAs, i, signs.length);
        drop(i + signs.length, end + 1);
        return end + 1;
    }

    /** The character for "amp", "#38" or "#x26", or -1. */
    private static int character(String name) {
        if (!name.startsWith("#")) {
            return NAMES.getOrDefault(name, -1);
        }
        boolean hex = name.startsWith("x", 1) || name.startsWith("X", 1);
        try {
            int found = Integer.parseInt(name.substring(hex ? 2 : 1), hex ? 16 : 10);
            return found > 0 && Character.isValidCodePoint(found)
                    && Character.getType(found) != Character.SURROGATE ? found : -1;
        } catch (NumberFormatException _) {
            return -1;
        }
    }

    private int comment(int i) {
        if (!source.startsWith("<!--", i)) {
            return i + 1;
        }
        if (closer >= 0 && closer < i + 2) {
            closer = source.indexOf("-->", i + 2);
        }
        if (closer < 0) {
            return i + 4;
        }
        if (shown >= 0 && shown < i + 4) {
            shown = source.indexOf("--!>", i + 4);
        }
        int end = shown >= 0 && shown < closer ? shown + 4 : closer + 3;
        for (int at = i; at < end; at++) {
            dropped[at] = true;
        }
        return end;
    }

    private int noBreakSpace(int i) {
        if (!source.startsWith(NO_BREAK_SPACE, i)) {
            return i + 1;
        }
        shownAs[i] = ' ';
        for (int at = i + 1; at < i + NO_BREAK_SPACE.length(); at++) {
            dropped[at] = true;
        }
        return i + NO_BREAK_SPACE.length();
    }

    /** A web address is a link to itself. Angle brackets around it are not part of the text. */
    private int address(int i) {
        if (!source.startsWith("http://", i) && !source.startsWith("https://", i)
                || i > 0 && Character.isLetterOrDigit(source.charAt(i - 1))) {
            return i + 1;
        }
        int end = i;
        while (end < source.length() && !isGap(source.charAt(end)) && "<>]`".indexOf(source.charAt(end)) < 0) {
            end++;
        }
        int last = end;
        while (".,;:!?)'\"*_~".indexOf(source.charAt(last - 1)) >= 0) {
            last--;
        }
        links.add(new Span(i, i, last, last, source.substring(i, last)));
        if (i > 0 && source.charAt(i - 1) == '<' && source.startsWith(">", last)) {
            dropped[i - 1] = true;
            dropped[last] = true;
        }
        return last;
    }

    private int bracketEnd(int i) {
        var open = brackets.poll();
        if (open == null) {
            return i + 1;
        }
        var link = source.startsWith("(", i + 1) ? destination(open, i) : null;
        if (link == null) {
            link = reference(open, i);
        }
        if (link == null) {
            return i + 1;
        }
        // A link holds no other link.
        while (!links.isEmpty() && links.getLast().open() > open) {
            links.removeLast();
        }
        links.add(link);
        if (open == 0 || source.charAt(open - 1) != '!') {
            brackets.clear();
        }
        return link.end();
    }

    /**
     * "(target)" or "(target "title")" after the "]" at "close", or null. A target and a title end at a square
     * bracket, so that the same text is not read again and again.
     */
    private Span destination(int open, int close) {
        int from = spaces(close + 2);
        int to;
        int i;
        if (source.startsWith("<", from)) {
            to = until(++from, "<>[]");
            if (!source.startsWith(">", to)) {
                return null;
            }
            i = to + 1;
        } else {
            int depth = 0;
            to = from;
            while (to < source.length() && !isGap(source.charAt(to)) && "[]".indexOf(source.charAt(to)) < 0
                    && (source.charAt(to) != ')' || depth > 0)) {
                depth += source.charAt(to) == '(' ? 1 : source.charAt(to) == ')' ? -1 : 0;
                to++;
            }
            i = to;
        }
        int title = spaces(i);
        if (title > i && title < source.length() && "\"'(".indexOf(source.charAt(title)) >= 0) {
            char end = source.charAt(title) == '(' ? ')' : source.charAt(title);
            i = until(title + 1, "[]" + end);
            if (i == source.length() || source.charAt(i) != end) {
                return null;
            }
            i++;
        }
        i = spaces(i);
        return source.startsWith(")", i)
                ? new Span(open, open + 1, close, i + 1, source.substring(from, to)) : null;
    }

    private int until(int i, String stops) {
        while (i < source.length() && stops.indexOf(source.charAt(i)) < 0) {
            i++;
        }
        return i;
    }

    private int spaces(int i) {
        while (i < source.length() && isGap(source.charAt(i))) {
            i++;
        }
        return i;
    }

    /** "[text][label]", "[label][]" or "[label]" with a definition of the label, or null. */
    private Span reference(int open, int close) {
        int end = close + 1;
        var label = "";
        if (source.startsWith("[", end)) {
            int at = end + 1;
            while (at < source.length() && at - end <= 1000 && "[]".indexOf(source.charAt(at)) < 0) {
                at++;
            }
            if (source.startsWith("]", at)) {
                label = source.substring(end + 1, at);
                end = at + 1;
            }
        }
        if (label.isEmpty()) {
            // A label holds no bracket.
            if (open != lastBracket || close - open > 1000) {
                return null;
            }
            label = source.substring(open + 1, close);
        }
        var target = definitions.get(Sentences.label(label));
        return target == null ? null : new Span(open, open + 1, close, end, target);
    }

    /**
     * Drops a run of "*" unless spaces stand on both sides, and a run of "_" at the edge of a word. Marks are
     * not paired.
     */
    private int emphasis(int i) {
        int end = i + run(i);
        int before = i == 0 ? ' ' : source.codePointBefore(i);
        int after = end == source.length() ? ' ' : source.codePointAt(end);
        boolean mark = !(isGap(before) && isGap(after)) && (source.charAt(i) == '*'
                || !(Character.isLetterOrDigit(before) && Character.isLetterOrDigit(after)));
        for (int at = i; mark && at < end; at++) {
            dropped[at] = true;
        }
        return end;
    }
}
