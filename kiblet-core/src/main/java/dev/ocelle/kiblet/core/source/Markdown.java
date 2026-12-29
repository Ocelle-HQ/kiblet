// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Splits the lines of a text into paragraphs, list points, table rows, headings and code blocks, in one pass.
 * It reads only what the contract needs.
 *
 * <p>Only "#" makes a heading. A comment that starts a line ends at the next {@code -->}, also lines later; no
 * code block starts behind it on that line. A comment that is never closed is text, so that it hides nothing.
 * So is what stands in a comment behind {@code --!>}, where it ends in a browser.
 * The line of a link definition is also text, so that no line is hidden by its form.
 */
final class Markdown {

    enum Kind { TEXT, QUOTE, TABLE, HEADING, CODE, BREAK }

    /** The number is -1 for a bullet. */
    record Marker(int number, char delimiter, int width) {}

    static final class Block {
        final Kind kind;
        final StringBuilder text = new StringBuilder();
        final boolean afterBlank;
        int indent;
        int level;
        /** The first marker on the first line, or null. */
        Marker marker;
        /** How far a point of the list may be indented to still be in this one. */
        int contentColumn;
        /** Whether the marker stands inside another point. */
        boolean nested;
        /** A link definition. */
        boolean definition;

        private Block(Kind kind, int indent, boolean afterBlank, String text) {
            this.kind = kind;
            this.indent = indent;
            this.afterBlank = afterBlank;
            this.text.append(text);
        }
    }

    final List<Block> blocks = new ArrayList<>();
    /** The targets of the link definitions by label. The first definition of a label holds. */
    final Map<String, String> definitions = new HashMap<>();

    private final List<String> lines;
    private int at;
    /** The block that the next line may go on with, or null. */
    private Block open;
    private boolean blank;
    private boolean table;
    /** Where the texts of the open list points start, the top one first. Empty outside a list. */
    private final TreeSet<Integer> columns = new TreeSet<>();
    /** Whether a numbered list has started since the last heading. */
    private boolean numbered;
    /** The open code block, its fence, and where its list point starts. An indented block has no fence. */
    private Block code;
    private String fence;
    private int codeIndent;
    private int codeBase;
    /** Whether no fence can start here: behind a comment, or far behind a marker. */
    private boolean unfenced;
    /** The next line with the end of a comment, as last searched. */
    private int closer = -1;

    Markdown(List<String> lines) {
        this.lines = lines;
        for (at = 0; at < this.lines.size(); at++) {
            line(this.lines.get(at));
        }
        closeCode();
    }

    private static boolean isSpace(char c) {
        return c == ' ' || c == '\t';
    }

    private static int skipSpaces(String line, int from) {
        while (from < line.length() && isSpace(line.charAt(from))) {
            from++;
        }
        return from;
    }

    /** Whether a line that is indented so far stands inside a list point. */
    private boolean isInPoint(int indent) {
        return !columns.isEmpty() && indent >= columns.first();
    }

    /** Where the text of the innermost point starts that such a line stands in, or 0. */
    private int innermost(int indent) {
        var column = columns.floor(indent);
        return column == null ? 0 : column;
    }

    private void line(String line) {
        int start = 0;
        int indent = 0;
        while (start < line.length() && isSpace(line.charAt(start))) {
            indent += line.charAt(start) == '\t' ? 4 - indent % 4 : 1;
            start++;
        }
        boolean empty = line.isBlank();
        if (code != null && continuesCode(line, start, indent, empty)) {
            return;
        }
        if (empty) {
            open = null;
            table = false;
            blank = true;
            return;
        }
        content(line, start, indent);
    }

    private boolean continuesCode(String line, int start, int indent, boolean empty) {
        if (fence == null) {
            if (empty || indent >= codeIndent) {
                code.text.append('\n').append(strip(line, codeIndent));
                return true;
            }
        } else if (empty || indent >= codeBase) {
            if (!empty && indent < codeBase + 4 && closes(line.substring(start))) {
                closeCode();
            } else {
                code.text.append('\n').append(strip(line, codeIndent));
            }
            return true;
        }
        closeCode();
        return false;
    }

    private boolean closes(String rest) {
        var end = rest.stripTrailing();
        return end.startsWith(fence) && end.chars().allMatch(c -> c == fence.charAt(0));
    }

    private void closeCode() {
        if (code == null) {
            return;
        }
        if (fence == null) {
            // Empty lines after an indented block are not part of it.
            int end = code.text.length();
            while (end > 0 && code.text.charAt(end - 1) == '\n') {
                end--;
            }
            blank = end < code.text.length();
            code.text.setLength(end);
        }
        code = null;
    }

    private static String strip(String line, int columns) {
        int i = 0;
        int column = 0;
        while (i < line.length() && column < columns && isSpace(line.charAt(i))) {
            column += line.charAt(i) == '\t' ? 4 - column % 4 : 1;
            i++;
        }
        return line.substring(i);
    }

    private void content(String line, int start, int indent) {
        int base = innermost(indent);
        if (indent >= base + 4) {
            if (open != null) {
                join(line.substring(start));
            } else {
                code = add(Kind.CODE, indent, "\n" + strip(line, base + 4));
                fence = null;
                codeIndent = base + 4;
            }
            return;
        }
        int from = commentEnd(line, start, indent);
        line = lines.get(at);
        if (from == line.length()) {
            return;
        }
        var marker = isBreak(line.substring(from)) ? null : marker(line, from);
        if (marker != null && !interrupts(marker, line, from)) {
            marker = null;
        }
        if (marker == null) {
            rest(line, from, indent);
        } else {
            point(line, from, indent, marker);
        }
    }

    /** Where the line goes on after the comments that start it. Moves on over the lines of a comment. */
    private int commentEnd(String line, int from, int indent) {
        unfenced = false;
        while (line.startsWith("<!--", from)) {
            var inside = new StringBuilder();
            int start = from + 4;
            int end = line.indexOf("-->", from + 2);
            if (end < 0) {
                if (closer <= at) {
                    closer = at + 1;
                    while (closer < lines.size() && !lines.get(closer).contains("-->")) {
                        closer++;
                    }
                }
                if (closer == lines.size()) {
                    return from;
                }
                inside.append(line, start, line.length());
                while (++at < closer) {
                    inside.append(' ').append(lines.get(at));
                }
                inside.append(' ');
                line = lines.get(at);
                start = 0;
                end = line.indexOf("-->");
            }
            inside.append(line, start, Math.max(start, end));
            int shown = inside.indexOf("--!>");
            if (shown >= 0 && !inside.substring(shown + 4).isBlank()) {
                add(Kind.TEXT, indent, inside.substring(shown + 4).strip());
                open = null;
                table = false;
            }
            unfenced = true;
            from = skipSpaces(line, end + 3);
        }
        return from;
    }

    private static Marker marker(String line, int from) {
        int end = from;
        while (end < line.length() && end - from < 9 && line.charAt(end) >= '0' && line.charAt(end) <= '9') {
            end++;
        }
        boolean number = end > from;
        char delimiter = end < line.length() ? line.charAt(end) : 0;
        boolean known = number ? delimiter == '.' || delimiter == ')' : "-*+".indexOf(delimiter) >= 0;
        if (!known || end + 1 < line.length() && !isSpace(line.charAt(end + 1))) {
            return null;
        }
        return new Marker(number ? Integer.parseInt(line, from, end, 10) : -1, delimiter, end + 1 - from);
    }

    /**
     * In a paragraph outside a list only a bullet or a 1 with text starts a list. Once a numbered list has
     * started, every number does.
     */
    private boolean interrupts(Marker marker, String line, int from) {
        boolean paragraph = open != null && open.kind == Kind.TEXT && columns.isEmpty()
                && !(numbered && marker.number() >= 0);
        return !paragraph
                || skipSpaces(line, from + marker.width()) < line.length()
                        && (marker.number() == -1 || marker.number() == 1);
    }

    private void point(String line, int from, int indent, Marker first) {
        boolean nested = isInPoint(indent);
        columns.tailSet(indent, false).clear();
        int column = indent;
        int contentColumn = 0;
        boolean far = false;
        for (var marker = first; marker != null; marker = marker(line, from)) {
            from += marker.width();
            column += marker.width();
            int text = column;
            for (; from < line.length() && isSpace(line.charAt(from)); from++) {
                text += line.charAt(from) == '\t' ? 4 - text % 4 : 1;
            }
            far = text > column + 4;
            column = far || from == line.length() ? column + 1 : text;
            columns.add(column);
            contentColumn = contentColumn == 0 ? column : contentColumn;
        }
        numbered |= !nested && first.number() >= 0;
        open = null;
        table = false;
        int count = blocks.size();
        from = commentEnd(line, from, column);
        unfenced |= far;
        line = lines.get(at);
        if (from < line.length()) {
            // What follows the markers stands inside the point.
            rest(line, from, column);
        }
        if (blocks.size() == count) {
            open = add(Kind.TEXT, column, "");
        }
        var block = blocks.get(count);
        block.indent = indent;
        block.marker = first;
        block.contentColumn = contentColumn;
        block.nested = nested;
    }

    /** Three or more of "-", "*" or "_", with spaces or without. */
    private static boolean isBreak(String rest) {
        var marks = rest.replace(" ", "").replace("\t", "");
        return marks.length() >= 3 && "-*_".indexOf(marks.charAt(0)) >= 0
                && marks.chars().allMatch(c -> c == marks.charAt(0));
    }

    /** A line without its markers and leading comments. */
    private void rest(String line, int from, int indent) {
        var rest = line.substring(from).stripTrailing();
        if (rest.isEmpty() || startsFence(rest, indent) || startsHeading(rest, indent)) {
            return;
        }
        if (isBreak(rest)) {
            add(Kind.BREAK, indent, "---");
            open = null;
        } else if (rest.charAt(0) == '>') {
            quote(rest, indent);
        } else if (rest.indexOf('|') >= 0 && (table || startsTable())) {
            add(Kind.TABLE, indent, rest);
            open = null;
            table = true;
        } else {
            text(rest, indent);
        }
    }

    private void text(String rest, int indent) {
        boolean defines = (open == null || open.definition) && defines(rest);
        if (open == null || defines) {
            table = false;
            open = add(Kind.TEXT, indent, rest);
            open.definition = defines;
        } else {
            join(rest);
        }
    }

    /** A block ends the points that it does not stand in. */
    private Block add(Kind kind, int indent, String text) {
        columns.tailSet(indent, false).clear();
        var block = new Block(kind, indent, blank, text);
        blocks.add(block);
        blank = false;
        return block;
    }

    /** A backslash at the end of a line only marks the line break. */
    private void join(String text) {
        int end = open.text.length();
        int slashes = 0;
        while (slashes < end && open.text.charAt(end - 1 - slashes) == '\\') {
            slashes++;
        }
        open.text.setLength(end - slashes % 2);
        open.text.append(' ').append(text);
        blank = false;
    }

    private boolean startsFence(String rest, int indent) {
        char mark = rest.charAt(0);
        int length = 0;
        while (length < rest.length() && rest.charAt(length) == mark) {
            length++;
        }
        if (unfenced || mark != '`' && mark != '~' || length < 3 || mark == '`' && rest.indexOf('`', length) >= 0) {
            return false;
        }
        open = null;
        table = false;
        code = add(Kind.CODE, indent, rest.substring(length).strip());
        fence = rest.substring(0, length);
        codeIndent = indent;
        codeBase = innermost(indent);
        return true;
    }

    private boolean startsHeading(String rest, int indent) {
        int level = 0;
        while (level < rest.length() && level < 7 && rest.charAt(level) == '#') {
            level++;
        }
        if (level == 0 || level > 6 || level < rest.length() && !isSpace(rest.charAt(level))) {
            return false;
        }
        // A heading inside a list point is no section.
        boolean inPoint = isInPoint(indent);
        if (!inPoint) {
            columns.clear();
            numbered = false;
        }
        int end = rest.length();
        while (end > level && rest.charAt(end - 1) == '#') {
            end--;
        }
        var name = end == level || isSpace(rest.charAt(end - 1)) ? rest.substring(level, end) : rest.substring(level);
        var block = add(Kind.HEADING, indent, name.strip());
        block.level = inPoint ? Math.max(level, 3) : level;
        open = null;
        table = false;
        return true;
    }

    private void quote(String rest, int indent) {
        int from = 0;
        while (from < rest.length() && (rest.charAt(from) == '>' || isSpace(rest.charAt(from)))) {
            from++;
        }
        var marker = marker(rest, from);
        var text = rest.substring(marker == null ? from : skipSpaces(rest, from + marker.width()));
        table = false;
        if (text.isEmpty()) {
            open = null;
        } else if (open != null && open.kind == Kind.QUOTE && marker == null) {
            join(text);
        } else {
            open = add(Kind.QUOTE, indent, text);
        }
    }

    /** The next line is the delimiter row of a table. It is passed over. */
    private boolean startsTable() {
        var next = at + 1 < lines.size() ? lines.get(at + 1).strip() : "";
        boolean delimiter = next.indexOf('-') >= 0 && next.indexOf('|') >= 0
                && next.chars().allMatch(c -> "|:- \t".indexOf(c) >= 0);
        if (delimiter) {
            at++;
        }
        return delimiter;
    }

    /** "[label]: target". What follows the target is not looked at. A footnote is none. */
    private boolean defines(String rest) {
        int end = rest.indexOf("]:");
        if (!rest.startsWith("[") || rest.startsWith("[^") || end < 2) {
            return false;
        }
        var label = rest.substring(1, end);
        int from = skipSpaces(rest, end + 2);
        int to = from;
        if (rest.startsWith("<", from)) {
            from++;
            to = rest.indexOf('>', from);
        } else {
            while (to < rest.length() && !isSpace(rest.charAt(to))) {
                to++;
            }
        }
        if (label.indexOf('[') >= 0 || label.indexOf(']') >= 0 || to <= from) {
            return false;
        }
        definitions.putIfAbsent(Sentences.label(label), rest.substring(from, to));
        return true;
    }
}
