// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Where code, comments, links, marks of emphasis and no-break spaces are in the text of one block. */
final class Inline {

    /** A link from "open" to "end" whose own text is from "from" to "to". */
    record Span(int open, int from, int to, int end, String target) {}

    private static final String NO_BREAK_SPACE = "&nbsp;";

    final String source;
    private final Map<String, String> definitions;
    private final boolean[] dropped;
    /** A backslash that only takes the meaning from the next character. */
    private final boolean[] escape;
    private final boolean[] code;
    /** Where {@value #NO_BREAK_SPACE} stands for a space. */
    private final boolean[] entity;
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
        this.source = source;
        this.definitions = definitions;
        dropped = new boolean[source.length()];
        escape = new boolean[source.length()];
        code = new boolean[source.length()];
        entity = new boolean[source.length()];
        for (int i = 0; i < source.length(); i += Math.max(1, run(i))) {
            if (source.charAt(i) == '`') {
                ticks.computeIfAbsent(run(i), length -> new ArrayDeque<>()).add(i);
            }
        }
        int i = 0;
        while (i < source.length()) {
            i = step(i);
        }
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
        return entity[i] ? ' ' : source.charAt(i);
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
        if ("`*_".indexOf(source.charAt(i)) < 0) {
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
            case '<' -> comment(i);
            case '&' -> noBreakSpace(i);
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
        for (int at = i; at < end; at++) {
            code[at] = true;
        }
        return end;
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
        entity[i] = true;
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
        while (".,;:!?)'\"*_".indexOf(source.charAt(last - 1)) >= 0) {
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
