// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The sentences of a part of a record, and the normal form of its text (sections 3.1 and 4 of the contract).
 *
 * <p>A sentence ends with its paragraph, list point, table row or heading. It also ends at a ".", "?" or "!"
 * that is followed by a space or the end, also with closing brackets or quotes between. Such a mark inside a
 * link or inline code ends nothing. A full stop ends nothing before a small letter, nor after a letter between
 * two stops, as in "e.g.". So file names, dates and version numbers stay whole.
 *
 * <p>Code blocks and comments are not read. Marks of emphasis are dropped. Inline code stays as it is written,
 * with its backticks. A no-break space is a space. A sentence has no signs that nobody sees; the normal form keeps
 * them.
 */
final class Sentences {

    /** A link in a sentence: its target as written, and where its own text starts and ends in the sentence. */
    record Link(String target, int start, int end) {}

    /**
     * The text as a reader sees it, a link being only its own text. {@code struck} has the places that are struck out,
     * and is only filled where marks are left out.
     */
    record Sentence(String text, List<Link> links, Point point, BitSet struck) {

        public Sentence {
            links = List.copyOf(links);
        }

        /** Without the marks at its end, and with the targets of its links on lines of their own. Code stays. */
        String words() {
            if (text.startsWith(CODE)) {
                return text;
            }
            int end = text.length();
            while (end > 0 && ".?! ".indexOf(text.charAt(end - 1)) >= 0) {
                end--;
            }
            var words = new StringBuilder(text.substring(0, end));
            links.forEach(link -> words.append('\n').append(link.target()));
            return words.toString();
        }
    }

    private static final Pattern TASK = Pattern.compile("\\[[ xX]] ");
    /** What the sentence for a line of code begins with. */
    private static final String CODE = "```\n";

    private Sentences() {}

    /** {@code points} has the number of each block that stands in a numbered point. */
    static List<Sentence> of(List<Markdown.Block> part, Map<String, String> definitions,
            Map<Markdown.Block, Integer> points) {
        var sentences = new ArrayList<Sentence>();
        for (var block : part) {
            if (block.kind != Markdown.Kind.CODE && block.kind != Markdown.Kind.BREAK) {
                var inline = new Inline(text(block), known(block, definitions));
                new Plain(inline).split(point(points.get(block)), sentences);
            }
        }
        return sentences;
    }

    /**
     * What the part says, whatever marks stand around its words: they are left out before the text is cut into
     * sentences, and so is the box of a task. The lines of the code blocks that are not blank come too, each as a
     * sentence that no other text can have.
     */
    static List<Sentence> said(List<Markdown.Block> part, Map<String, String> definitions,
            Map<Markdown.Block, Integer> points) {
        var said = new ArrayList<Sentence>();
        for (var block : part) {
            var point = point(points.get(block));
            if (block.kind == Markdown.Kind.CODE) {
                code(block.text.toString()).forEach(line ->
                        said.add(new Sentence(CODE + line, List.of(), point, new BitSet())));
            } else if (block.kind != Markdown.Kind.BREAK) {
                var text = text(block);
                var words = block.marker != null && TASK.matcher(text).lookingAt() ? text.substring(3) : text;
                new Plain(Inline.withoutMarks(words, known(block, definitions))).split(point, said);
            }
        }
        return said;
    }

    /** The line of a definition is no link to itself. */
    private static Map<String, String> known(Markdown.Block block, Map<String, String> definitions) {
        return block.definition ? Map.of() : definitions;
    }

    /**
     * The first line of a block is what stands behind its fence, or is empty. It is left out, as spaces at the end of a
     * line are, unless it is all that the block has.
     */
    private static List<String> code(String block) {
        var lines = block.lines().skip(1).filter(line -> !line.isBlank()).map(String::stripTrailing).toList();
        return lines.isEmpty() ? block.lines().limit(1).filter(line -> !line.isBlank()).map(String::strip).toList()
                : lines;
    }

    private static Point point(Integer number) {
        return number == null ? Point.WHOLE : Point.of(number);
    }

    /** The normal form of one line of text: comments and emphasis dropped, runs of spaces made one. */
    static String normal(String text) {
        var inline = new Inline(text, Map.of());
        var normal = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (!inline.isDropped(i)) {
                append(normal, inline.charAt(i));
            }
        }
        return normal.toString().stripTrailing();
    }

    /**
     * The normal form of blocks. Marks of lists and tables are not part of it. Code blocks stay as they are,
     * on lines of their own.
     */
    static String normal(List<Markdown.Block> blocks) {
        var normal = new StringBuilder();
        Markdown.Kind before = null;
        for (var block : blocks) {
            var piece = switch (block.kind) {
                case CODE -> "\n```" + block.text + "\n```\n";
                case HEADING -> "#".repeat(block.level) + " " + normal(block.text.toString());
                case QUOTE -> (before == Markdown.Kind.QUOTE ? "" : "> ") + normal(block.text.toString());
                default -> normal(text(block));
            };
            before = block.kind;
            if (!piece.isEmpty()) {
                // A code block has its own line breaks, which no other text has.
                if (!normal.isEmpty() && !piece.startsWith("\n") && normal.charAt(normal.length() - 1) != '\n') {
                    normal.append(' ');
                }
                normal.append(piece);
            }
        }
        return normal.toString();
    }

    /** A link label for comparison. */
    static String label(String written) {
        return normal(written).toLowerCase(Locale.ROOT);
    }

    /** Appends so that there is no space at the start and never two together. */
    private static void append(StringBuilder out, char c) {
        if (!Inline.isGap(c)) {
            out.append(c);
        } else if (!out.isEmpty() && out.charAt(out.length() - 1) != ' ') {
            out.append(' ');
        }
    }

    /** The text of a block; in a row of a table the bars between the cells are spaces. */
    private static String text(Markdown.Block block) {
        if (block.kind != Markdown.Kind.TABLE) {
            return block.text.toString();
        }
        var row = new StringBuilder(block.text);
        for (int i = 0; i < row.length(); i++) {
            if (row.charAt(i) == '\\') {
                i++;
            } else if (row.charAt(i) == '|') {
                row.setCharAt(i, ' ');
            }
        }
        return row.toString();
    }

    /** The text of one block as a reader sees it. */
    private static final class Plain {

        private final StringBuilder text = new StringBuilder();
        private final ArrayList<Link> links = new ArrayList<>();
        private final Inline inline;
        /** The places in the text that are part of a link or of inline code. */
        private final BitSet whole = new BitSet();
        private final BitSet struck = new BitSet();

        Plain(Inline inline) {
            this.inline = inline;
            int next = 0;
            int i = 0;
            while (i < inline.source.length()) {
                if (next < inline.links.size() && inline.links.get(next).open() == i) {
                    var span = inline.links.get(next++);
                    int start = text.length();
                    for (int k = span.from(); k < span.to(); k++) {
                        emit(k);
                    }
                    links.add(new Link(span.target(), start, text.length()));
                    whole.set(start, text.length());
                    i = span.end();
                } else {
                    emit(i++);
                }
            }
        }

        private void emit(int i) {
            if (!inline.isMarkup(i)) {
                int before = text.length();
                append(text, inline.charAt(i));
                struck.set(before, text.length(), inline.struck.get(i));
                if (inline.isCode(i)) {
                    whole.set(before, text.length());
                }
            }
        }

        void split(Point point, List<Sentence> sentences) {
            int from = 0;
            int link = 0;
            for (int i = 0; i <= text.length(); i++) {
                int end = i == text.length() ? i : end(i);
                if (end < 0) {
                    continue;
                }
                int to = end;
                while (to > from && text.charAt(to - 1) == ' ') {
                    to--;
                }
                var inside = new ArrayList<Link>();
                while (link < links.size() && links.get(link).start() <= end) {
                    var found = links.get(link++);
                    inside.add(new Link(found.target(), Math.min(found.start(), to) - from,
                            Math.min(found.end(), to) - from));
                }
                if (to > from) {
                    sentences.add(new Sentence(text.substring(from, to), inside, point, struck.get(from, to)));
                }
                from = end < text.length() ? end + 1 : end;
                i = Math.max(i, end);
            }
        }

        /** Where the sentence ends that has a mark at "i": the space after it or the end. Else -1. */
        private int end(int i) {
            char mark = text.charAt(i);
            if (mark != '.' && mark != '?' && mark != '!' || whole.get(i)) {
                return -1;
            }
            int end = i + 1;
            while (end < text.length() && ")]\"'\u201d\u2019".indexOf(text.charAt(end)) >= 0) {
                end++;
            }
            if (end == text.length()) {
                return end;
            }
            boolean goesOn = text.charAt(end) != ' '
                    || mark == '.' && (abbreviates(i)
                            || end + 1 < text.length() && Character.isLowerCase(text.charAt(end + 1)));
            return goesOn ? -1 : end;
        }

        /** A letter between two stops, as the "g" of "e.g.". */
        private boolean abbreviates(int stop) {
            return stop >= 2 && Character.isLetter(text.charAt(stop - 1)) && text.charAt(stop - 2) == '.';
        }
    }
}
