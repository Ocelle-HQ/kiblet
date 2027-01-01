// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What the text of one file is. The rules are section 1 of the contract "what Kiblet reads in a record" and the
 * text status of section 2. Every step takes time that grows with the length of the text, not faster.
 * {@code Markdown} splits the text below the fields; only "#" makes a heading there.
 */
public final class RecordReader {

    /** A list with more points has no numbers. */
    private static final int MOST_POINTS = 500;

    /** The value of {@code doc_status}. */
    public enum DocStatus { ACTIVE, DURABLE, DRAFT, SUPERSEDED, DEPRECATED }

    /** The first word of "Status", or the sentence that goes before it. ENDED: deprecated, rejected, withdrawn. */
    public enum TextStatus { ACCEPTED, PROPOSED, DRAFT, SUPERSEDED_BY, ENDED, OTHER }

    /** The text under one heading in the normal form. The text outside all sections has the empty name. */
    public record Section(String name, String text) {}

    /** A point of the numbered list of "Decision", in the normal form, with the number that a reader sees. */
    public record Decision(int number, String text) {}

    sealed interface Reading {}

    /** Another kind of file. */
    record LeftAlone() implements Reading {}

    /** A draft without a number. */
    record Watched() implements Reading {}

    record Faulty(FileFault fault) implements Reading {}

    /**
     * A record. {@code sections} are in the order of the text, the text outside them last. No {@code decisions}
     * means that the whole "Decision" section is one decision without a number. {@code status} and
     * {@code decision} are the sentences of the two sections, {@code top} those of the title, the headings of
     * level 2 and the text above the first of them.
     */
    public record Adr(int number, String title, DocStatus docStatus, TextStatus textStatus,
            List<Section> sections, List<Decision> decisions, List<Sentences.Sentence> status,
            List<Sentences.Sentence> decision, List<Sentences.Sentence> top) implements Reading {

        public Adr {
            sections = List.copyOf(sections);
            decisions = List.copyOf(decisions);
            status = List.copyOf(status);
            decision = List.copyOf(decision);
            top = List.copyOf(top);
        }
    }

    private record Body(String name, List<Markdown.Block> blocks) {}

    /** A record in its blocks. {@code bodies} are the sections, and {@code top} and {@code outside} as in an Adr. */
    private record Parts(int number, String title, DocStatus docStatus, Markdown markdown, List<Body> bodies,
            List<Markdown.Block> outside, List<Markdown.Block> top, List<Markdown.Block> status,
            List<Markdown.Block> decision) implements Reading {}

    private RecordReader() {}

    static Reading read(String text) {
        var reading = parts(text);
        return reading instanceof Parts parts ? adr(parts) : reading;
    }

    /** See {@link Page#words}. */
    static Map<Point, Set<String>> words(String text) {
        return parts(text) instanceof Parts parts ? words(parts) : Map.of();
    }

    private static Adr adr(Parts parts) {
        var sections = new ArrayList<Section>();
        parts.bodies().forEach(body -> sections.add(new Section(body.name(), Sentences.normal(body.blocks()))));
        if (!parts.outside().isEmpty()) {
            sections.add(new Section("", Sentences.normal(parts.outside())));
        }
        var points = points(parts.decision());
        var decisions = new ArrayList<Decision>();
        points.forEach((point, body) -> decisions.add(new Decision(point, Sentences.normal(body))));
        var definitions = parts.markdown().definitions;
        var status = Sentences.of(parts.status(), definitions, Map.of());
        return new Adr(parts.number(), parts.title(), parts.docStatus(), textStatus(status), sections, decisions,
                status, Sentences.of(parts.decision(), definitions, numbers(points)),
                Sentences.of(parts.top(), definitions, Map.of()));
    }

    private static Map<Point, Set<String>> words(Parts parts) {
        var points = points(parts.decision());
        var words = new HashMap<Point, Set<String>>();
        words.put(Point.WHOLE, new HashSet<>());
        points.keySet().forEach(point -> words.put(Point.of(point), new HashSet<>()));
        Sentences.said(parts.markdown(), parts.decision(), numbers(points)).forEach(said -> {
            words.get(Point.WHOLE).add(said.words());
            words.get(said.point()).add(said.words());
        });
        return words;
    }

    private static Map<Markdown.Block, Integer> numbers(Map<Integer, List<Markdown.Block>> points) {
        var numbers = new HashMap<Markdown.Block, Integer>();
        points.forEach((point, body) -> body.forEach(block -> numbers.put(block, point)));
        return numbers;
    }

    private static Reading parts(String text) {
        var lines = lines(text.startsWith("\uFEFF") ? text.substring(1) : text);
        if (!isFence(lines.getFirst())) {
            return new Faulty(FileFault.NO_FIELDS);
        }
        int end = 1;
        while (end < lines.size() && !isFence(lines.get(end))) {
            end++;
        }
        if (end == lines.size()) {
            return new Faulty(FileFault.BROKEN_FIELDS);
        }
        var fields = new HashMap<String, Optional<String>>();
        var twice = new HashSet<String>();
        for (int i = 1; i < end; i++) {
            field(lines, i, end, fields, twice);
        }
        var kind = fields.getOrDefault("kind", Optional.empty());
        if (kind.isPresent() && !twice.contains("kind") && !isLikeAdr(kind.get())) {
            return new LeftAlone();
        }
        if (!kind.equals(Optional.of("ADR")) || !twice.isEmpty() || fields.containsValue(Optional.<String>empty())) {
            return new Faulty(FileFault.BROKEN_FIELDS);
        }
        return record(fields, lines.subList(end + 1, lines.size()));
    }

    /** "ADR" in any letters, also with spaces or signs that nobody sees in it. */
    private static boolean isLikeAdr(String kind) {
        var letters = new StringBuilder();
        Inline.withoutHidden(kind).chars().filter(c -> !Inline.isGap(c)).forEach(c -> letters.append((char) c));
        return letters.toString().equalsIgnoreCase("ADR");
    }

    private static boolean isFence(String line) {
        return line.stripTrailing().equals("---");
    }

    /** At least one line. Windows and old Mac line ends count as line breaks. */
    private static List<String> lines(String text) {
        var unix = text.replace("\r\n", "\n").replace('\r', '\n');
        var lines = new ArrayList<String>();
        int from = 0;
        for (int at = unix.indexOf('\n'); at >= 0; at = unix.indexOf('\n', from)) {
            lines.add(unix.substring(from, at));
            from = at + 1;
        }
        lines.add(unix.substring(from));
        return lines;
    }

    private static void field(List<String> lines, int i, int end, Map<String, Optional<String>> fields,
            Set<String> twice) {
        var line = lines.get(i);
        for (var name : List.of("title", "doc_status", "kind")) {
            int after = behindColon(line, name);
            if (after > 0) {
                var next = i + 1 < end ? lines.get(i + 1) : "";
                boolean goesOn = !next.isBlank() && isSpace(next.charAt(0));
                var value = goesOn ? Optional.<String>empty() : value(trim(line.substring(after)));
                if (fields.containsKey(name)) {
                    twice.add(name);
                }
                fields.put(name, value);
            }
        }
    }

    /** Where the value of the field with this name starts, or -1. The name may stand in quotes, or before spaces. */
    private static int behindColon(String line, String name) {
        int quote = line.startsWith("\"" + name + "\"") || line.startsWith("'" + name + "'") ? 1 : 0;
        if (!line.startsWith(name, quote)) {
            return -1;
        }
        int colon = name.length() + 2 * quote;
        while (colon < line.length() && isSpace(line.charAt(colon))) {
            colon++;
        }
        boolean isField = line.startsWith(":", colon)
                && (colon + 1 == line.length() || isSpace(line.charAt(colon + 1)));
        return isField ? colon + 1 : -1;
    }

    private static boolean isSpace(char c) {
        return c == '\t' || Character.isSpaceChar(c);
    }

    /** Without the spaces of any kind at both ends. */
    private static String trim(String text) {
        int from = 0;
        int to = text.length();
        while (from < to && Inline.isGap(text.charAt(from))) {
            from++;
        }
        while (to > from && Inline.isGap(text.charAt(to - 1))) {
            to--;
        }
        return text.substring(from, to);
    }

    /** Plain or quoted text on one line, or empty for any other form. */
    private static Optional<String> value(String written) {
        if (written.isEmpty() || "[]{}>|&*!%@`,#".indexOf(written.charAt(0)) >= 0) {
            return Optional.empty();
        }
        char quote = written.charAt(0);
        if (quote != '"' && quote != '\'') {
            int comment = 1;
            while (comment < written.length()
                    && !(written.charAt(comment) == '#' && isSpace(written.charAt(comment - 1)))) {
                comment++;
            }
            return Optional.of(trim(written.substring(0, Math.min(comment, written.length()))));
        }
        var value = new StringBuilder();
        for (int i = 1; i < written.length(); i++) {
            char c = written.charAt(i);
            char next = i + 1 < written.length() ? written.charAt(i + 1) : 0;
            if (quote == '"' && c == '\\') {
                if (next != '"' && next != '\\' && next != '/') {
                    return Optional.empty();
                }
                value.append(next);
                i++;
            } else if (quote == '\'' && c == '\'' && next == '\'') {
                value.append('\'');
                i++;
            } else if (c == quote) {
                var rest = written.substring(i + 1);
                boolean clean = trim(rest).isEmpty() || isSpace(rest.charAt(0)) && trim(rest).startsWith("#");
                return clean ? Optional.of(value.toString()) : Optional.empty();
            } else {
                value.append(c);
            }
        }
        return Optional.empty();
    }

    private static Reading record(Map<String, Optional<String>> fields, List<String> body) {
        var written = fields.getOrDefault("doc_status", Optional.empty()).orElse("");
        var docStatus = Arrays.stream(DocStatus.values())
                .filter(s -> s.name().toLowerCase(Locale.ROOT).equals(written)).findFirst();
        if (docStatus.isEmpty()) {
            return new Faulty(FileFault.UNKNOWN_DOC_STATUS);
        }
        var title = fields.getOrDefault("title", Optional.empty()).orElse("");
        int number = number(title);
        if (number < 0) {
            return docStatus.get() == DocStatus.DRAFT ? new Watched() : new Faulty(FileFault.NO_NUMBER);
        }
        return parts(number, title, docStatus.get(), new Markdown(body));
    }

    /** The number of "ADR-0012: ...", or -1. A number of more than nine digits is none. */
    private static int number(String title) {
        if (!title.startsWith("ADR-")) {
            return -1;
        }
        int end = 4;
        while (end < title.length() && Names.isDigit(title.charAt(end))) {
            end++;
        }
        return end > 4 && title.startsWith(":", end) ? Names.number(title.substring(4, end)) : -1;
    }

    private static Reading parts(int number, String title, DocStatus docStatus, Markdown markdown) {
        var bodies = new LinkedHashMap<Markdown.Block, List<Markdown.Block>>();
        var outside = new ArrayList<Markdown.Block>();
        List<Markdown.Block> into = outside;
        var top = new ArrayList<>(new Markdown(List.of(title)).blocks);
        for (var block : markdown.blocks) {
            if (block.kind == Markdown.Kind.HEADING && block.level == 2) {
                into = new ArrayList<>();
                bodies.put(block, into);
                top.add(block);
            } else {
                if (block.kind == Markdown.Kind.HEADING && block.level == 1) {
                    into = outside;
                }
                into.add(block);
                if (bodies.isEmpty()) {
                    top.add(block);
                }
            }
        }
        var named = new ArrayList<Body>();
        var status = new ArrayList<List<Markdown.Block>>();
        var decision = new ArrayList<List<Markdown.Block>>();
        bodies.forEach((heading, body) -> {
            var name = Sentences.normal(heading.text.toString());
            named.add(new Body(name, body));
            var seen = Inline.withoutHidden(name);
            if (seen.equalsIgnoreCase("Status")) {
                status.add(body);
            } else if (seen.equalsIgnoreCase("Decision")) {
                decision.add(body);
            }
        });
        if (status.size() != 1 || decision.size() != 1) {
            return new Faulty(FileFault.SECTIONS);
        }
        return new Parts(number, title, docStatus, markdown, named, outside, top, status.getFirst(),
                decision.getFirst());
    }

    /**
     * The points of the one numbered list of "Decision" with their blocks, or none: no list, more than
     * one, one below a sub-heading, or one that is too long. Also none if the written numbers neither count on
     * nor are all the same: a reader then sees other numbers than the author wrote.
     */
    private static Map<Integer, List<Markdown.Block>> points(List<Markdown.Block> decision) {
        var points = new LinkedHashMap<Integer, List<Markdown.Block>>();
        Markdown.Block point = null;
        boolean ended = false;
        boolean below = false;
        int number = 0;
        boolean countsOn = true;
        boolean same = true;
        for (var block : decision) {
            boolean heading = block.kind == Markdown.Kind.HEADING;
            if (!heading && block.marker != null && block.marker.number() >= 0 && !block.nested) {
                boolean sibling = point != null && block.indent < point.contentColumn;
                if (below || ended || sibling && block.marker.delimiter() != point.marker.delimiter()) {
                    return Map.of();
                }
                if (point == null || sibling) {
                    number = point == null ? block.marker.number() : number + 1;
                    point = block;
                    points.put(number, new ArrayList<>());
                    countsOn &= block.marker.number() == number;
                    same &= block.marker.number() == points.firstEntry().getKey();
                    if (points.size() > MOST_POINTS || !countsOn && !same) {
                        return Map.of();
                    }
                }
            } else if (point == null) {
                below |= heading;
                continue;
            } else if (heading || block.marker != null && !block.nested || block.indent == 0 && leavesTheList(block)) {
                ended = true;
            }
            if (!ended) {
                points.get(number).add(block);
            }
        }
        return points;
    }

    /** For a block that is not indented and has no marker. */
    private static boolean leavesTheList(Markdown.Block block) {
        return block.kind != Markdown.Kind.TEXT || block.afterBlank;
    }

    private static TextStatus textStatus(List<Sentences.Sentence> status) {
        for (var sentence : status) {
            var words = sentence.text().toLowerCase(Locale.ROOT);
            if (begins(words, "superseded by")) {
                return TextStatus.SUPERSEDED_BY;
            }
            if (begins(words, "deprecated") || begins(words, "rejected") || begins(words, "withdrawn")) {
                return TextStatus.ENDED;
            }
        }
        var first = status.isEmpty() ? "" : status.getFirst().text().toLowerCase(Locale.ROOT);
        int end = first.indexOf(' ');
        end = end < 0 ? first.length() : end;
        while (end > 0 && ".,;:!?)".indexOf(first.charAt(end - 1)) >= 0) {
            end--;
        }
        // "Proposed in May. Accepted in June." says both, and no rule tells which one holds.
        boolean acceptedLater = status.stream().skip(1)
                .anyMatch(s -> begins(s.text().toLowerCase(Locale.ROOT), "accepted"));
        return switch (first.substring(0, end)) {
            case "accepted" -> TextStatus.ACCEPTED;
            case "proposed" -> acceptedLater ? TextStatus.OTHER : TextStatus.PROPOSED;
            case "draft" -> acceptedLater ? TextStatus.OTHER : TextStatus.DRAFT;
            default -> TextStatus.OTHER;
        };
    }

    private static boolean begins(String sentence, String words) {
        return sentence.startsWith(words) && (sentence.length() == words.length()
                || !Character.isLetterOrDigit(sentence.charAt(words.length())));
    }
}
