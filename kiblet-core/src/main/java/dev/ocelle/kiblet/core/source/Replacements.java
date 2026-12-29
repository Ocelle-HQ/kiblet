// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import dev.ocelle.kiblet.core.source.Names.Kind;
import dev.ocelle.kiblet.core.source.Names.Word;
import dev.ocelle.kiblet.core.source.RecordReader.Adr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * What the records say about replacements, and what follows from it (sections 3.2 to 3.6 of the contract). First
 * everything that every record says is collected, then it is decided. So the order of the records has no effect.
 */
final class Replacements {

    /**
     * Why the points of a record do not simply count, as "by" says it (-1: there is no other record). REPLACED is
     * only sure after everything is collected. {@code points} is empty for the whole record. The points are not
     * listed one by one, because many sentences can name many decisions.
     */
    private record Said(Cause.Kind kind, int by, List<Range> points, Text text) {}

    /** A sentence as a reason keeps it, and the fingerprint of the whole. */
    private record Text(String kept, String print) {

        static Text of(String sentence) {
            return new Text(Cause.kept(sentence), Cause.fingerprint(sentence));
        }
    }

    /** "Supersedes [record]." or "Supersedes decision 2 of [record].", with the numbers as they are written. */
    private record Exact(int older, List<Range> numbers) {}

    /** The decisions from one number to another. */
    private record Range(int from, int to) {}

    private static final List<Range> WHOLE = List.of();
    private static final Set<String> LIMITS = Set.of("all", "any", "but", "not", "only", "rest", "apart", "without",
            "unless");
    /** What stands before text that is struck out. */
    private static final Pattern STRUCK = Pattern.compile("~~|<(del|s|strike)[ >]", Pattern.CASE_INSENSITIVE);
    private static final String MONTHS = "jan feb mar apr may jun jul aug sep oct nov dec";

    private final Map<Integer, Adr> records;
    private final Names names;
    /** By the number of the record that it is said about. */
    private final Map<Integer, List<Said>> said = new HashMap<>();
    /** The records that another record touches or that say something about themselves. */
    private final Set<Integer> touched = new HashSet<>();

    private Replacements(Map<Integer, Adr> records, Names names) {
        this.records = records;
        this.names = names;
    }

    /** The reasons of each record that has some: at most {@link Cause#LIMIT}, or one that stands for all. */
    static Map<Integer, Map<Point, Set<Cause>>> of(Map<Integer, Adr> records, Names names) {
        var replacements = new Replacements(records, names);
        records.values().stream().filter(adr -> Standings.statuses(adr) != Standing.How.NOT_ACCEPTED_YET)
                .forEach(replacements::collect);
        var causes = new HashMap<Integer, Map<Point, Set<Cause>>>();
        replacements.said.forEach((number, all) -> causes.put(number, replacements.decided(all)));
        return causes;
    }

    private Map<Point, Set<Cause>> decided(List<Said> all) {
        // The lines give the fixed order for the fingerprint, and the same reason twice is one.
        var lines = new TreeMap<String, Said>();
        long number = 0;
        for (var s : all) {
            var kind = s.kind() == Cause.Kind.REPLACED && !replaces(s.by()) ? Cause.Kind.ASKED : s.kind();
            var line = kind + " " + s.by() + " " + s.text().print() + " " + s.points();
            if (lines.put(line, new Said(kind, s.by(), s.points(), s.text())) == null) {
                number += Math.max(1, s.points().stream().mapToLong(r -> r.to() - r.from() + 1).sum());
            }
        }
        var causes = new HashMap<Point, Set<Cause>>();
        if (number > Cause.LIMIT) {
            causes.put(Point.WHOLE, Set.of(Cause.many(number, lines.navigableKeySet())));
            return causes;
        }
        for (var s : lines.values()) {
            var cause = new Cause(s.kind(), s.by() < 0 ? OptionalInt.empty() : OptionalInt.of(s.by()),
                    s.kind() == Cause.Kind.STATUSES ? Optional.empty() : Optional.of(s.text().kept()));
            points(s.points()).forEach(p -> causes.computeIfAbsent(p, q -> new TreeSet<>()).add(cause));
        }
        return causes;
    }

    /** Whether what this record replaces is replaced for certain: it counts as a whole. */
    private boolean replaces(int by) {
        return !touched.contains(by) && Standings.statuses(records.get(by)) == Standing.How.COUNTS;
    }

    private static List<Point> points(List<Range> ranges) {
        return ranges.isEmpty() ? List.of(Point.WHOLE) : ranges.stream()
                .flatMapToInt(r -> IntStream.rangeClosed(r.from(), r.to())).mapToObj(Point::of).toList();
    }

    private void add(int number, Said one) {
        said.computeIfAbsent(number, n -> new ArrayList<>()).add(one);
    }

    private void aboutItself(Adr adr, Point point, Text text) {
        touched.add(adr.number());
        var points = point.decision().isEmpty() ? WHOLE
                : List.of(new Range(point.decision().getAsInt(), point.decision().getAsInt()));
        add(adr.number(), new Said(Cause.Kind.ITSELF, -1, points, text));
    }

    private void aboutOlder(Cause.Kind kind, int by, int older, List<Range> points, Text text) {
        touched.add(older);
        add(older, new Said(kind, by, points, text));
    }

    private void collect(Adr adr) {
        if (Standings.statuses(adr) == Standing.How.WAITS) {
            add(adr.number(), new Said(Cause.Kind.STATUSES, -1, WHOLE, Text.of("")));
        }
        boolean onlyExactFollow = true;
        for (var sentence : adr.status().reversed()) {
            var words = names.words(adr.number(), sentence);
            var exact = exact(words);
            var points = exact == null || exact.older() == adr.number() ? null
                    : points(exact.older(), exact.numbers());
            if (points != null && onlyExactFollow) {
                aboutOlder(Cause.Kind.REPLACED, adr.number(), exact.older(), points, Text.of(sentence.text()));
            } else {
                inStatus(adr, sentence, words, false);
            }
            onlyExactFollow &= exact != null;
        }
        for (var sentence : adr.top()) {
            inStatus(adr, sentence, names.words(adr.number(), sentence), true);
        }
        Point before = null;
        for (var sentence : adr.decision()) {
            boolean struck = !sentence.point().equals(before) && STRUCK.matcher(sentence.text()).lookingAt();
            if (struck || isAboutItsPoint(names.words(adr.number(), sentence), adr.number())) {
                aboutItself(adr, sentence.point(), Text.of(sentence.text()));
            }
            before = sentence.point();
        }
    }

    // Section 3.2

    static boolean isChange(Word word) {
        var text = word.text();
        return word.kind() == Kind.TEXT && (text.startsWith("superse") || text.startsWith("superce")
                || text.startsWith("withdraw") || text.startsWith("revok") || text.startsWith("repeal")
                || text.startsWith("obsolet")
                || word.is("replace", "replaces", "replaced", "replacing", "replacement", "replacements",
                        "withdrew", "reverse", "reverses", "reversed", "reversing", "reversal", "revocation",
                        "deprecated", "rejected"));
    }

    private static boolean isPast(Word word) {
        return isChange(word) && (word.text().endsWith("ed") || word.is("withdrawn", "obsolete"));
    }

    /** Whether the word at "i" is that of "does not supersede" with nothing but names up to the end or a ";". */
    private static boolean isDenied(List<Word> words, int i) {
        int not = i - 1;
        if (not >= 2 && words.get(not).is("or") && words.get(not - 1).is("amend")) {
            not -= 2;
        }
        if (!words.get(i).is("supersede", "supercede", "replace")
                || not < 1 || !words.get(not).is("not") || !words.get(not - 1).is("does")) {
            return false;
        }
        int end = i + 1;
        while (end < words.size() && (isName(words.get(end))
                || words.get(end).is("it", "them", "either", "and", "or", ","))) {
            end++;
        }
        if (end < words.size() && words.get(end).is(";")) {
            return true;
        }
        while (end < words.size() && words.get(end).is(".", "!", ")", "]", "\"", "'", "\u201d", "\u2019")) {
            end++;
        }
        return end == words.size();
    }

    private static boolean isName(Word word) {
        return word.kind() == Kind.RECORD || word.kind() == Kind.UNKNOWN;
    }

    // Section 3.4

    /**
     * {@code onlyItself}: only what the record says about itself in a past form is taken, and not "rejected",
     * because "Considered and rejected" is a usual heading.
     */
    private void inStatus(Adr adr, Sentences.Sentence sentence, List<Word> words, boolean onlyItself) {
        int self = adr.number();
        int first = -1;
        boolean past = false;
        boolean about = false;
        var newer = new HashSet<Integer>();
        // "Superseded, see ADR-3" and "Superseded ADR-1" look alike. "Replaced by this one" is about the older one.
        boolean mayBeThis = !saysByThis(words) || words.stream().anyMatch(w -> w.isOther(self));
        boolean otherBefore = false;
        boolean thisWasBefore = false;
        for (int i = 0; i < words.size(); i++) {
            if (isChange(words.get(i)) && !isDenied(words, i) && !(onlyItself && words.get(i).is("rejected"))) {
                first = first < 0 ? i : first;
                if (isPast(words.get(i))) {
                    about |= mayBeThis && (!otherBefore || thisWasBefore);
                    past = true;
                    about |= newerThan(words, i, self, newer);
                }
            }
            otherBefore |= words.get(i).isOther(self);
            thisWasBefore |= thisWas(words, i) > 0;
        }
        if (first < 0 || onlyItself && !past) {
            return;
        }
        var older = named(words, past ? 0 : first);
        if (past) {
            older.remove(self);
            older.removeAll(newer);
        } else if (older.isEmpty()) {
            older = named(words, 0);
        }
        about |= older.remove(self) || supersedesWithoutAName(words) || isMoreThanItsNames(words);
        if (onlyItself) {
            older.clear();
        }
        if (!about && older.isEmpty()) {
            return;
        }
        var text = Text.of(sentence.text());
        if (about) {
            aboutItself(adr, sentence.point(), text);
        }
        var numbers = numbers(words, older);
        older.forEach(o -> aboutOlder(Cause.Kind.ASKED, self, o, points(o, numbers), text));
    }

    /** The records that are named from "from" on. */
    private static Set<Integer> named(List<Word> words, int from) {
        var named = new TreeSet<Integer>();
        words.subList(from, words.size()).stream().filter(w -> w.kind() == Kind.RECORD)
                .forEach(w -> named.add(w.number()));
        return named;
    }

    /**
     * Whether another record, or one that is not there, is named behind the "by" (or "with") that belongs to the
     * past form at "i". If it stands directly behind the "by", it and those joined to it are the newer ones.
     */
    private static boolean newerThan(List<Word> words, int i, int self, Set<Integer> newer) {
        int by = i + 1;
        while (by < words.size() && !words.get(by).is("by", "with", ";") && !isName(words.get(by))
                && !isChange(words.get(by))) {
            by++;
        }
        if (by == words.size() || !words.get(by).is("by", "with")) {
            return false;
        }
        int at = by + 1;
        while (at < words.size() && !isName(words.get(at)) && !words.get(at).is(";")
                && !isChange(words.get(at))) {
            at++;
        }
        if (at == words.size() || !isName(words.get(at)) || words.get(at).number() == self) {
            return false;
        }
        if (words.get(by).is("by") && (at == by + 1 || at == by + 2 && words.get(by + 1).is("the"))) {
            while (at < words.size() && isName(words.get(at))) {
                newer.add(words.get(at).number());
                at++;
                while (at < words.size() && words.get(at).is(",", "and")) {
                    at++;
                }
            }
        }
        return true;
    }

    private static boolean saysByThis(List<Word> words) {
        for (int i = 1; i < words.size(); i++) {
            if (words.get(i).is("this") && words.get(i - 1).is("by")) {
                return true;
            }
        }
        return false;
    }

    /** Where the first word stands behind signs and a box as "[x]". */
    private static int start(List<Word> words) {
        int i = 0;
        while (i < words.size() && words.get(i).kind() == Kind.MARK) {
            i++;
        }
        boolean box = i > 0 && i + 1 < words.size() && words.get(i - 1).is("[") && words.get(i).is("x")
                && words.get(i + 1).is("]");
        return box ? i + 2 : i;
    }

    /** "Supersedes" or "This record replaces" without a record, also behind "Accepted". */
    private static boolean supersedesWithoutAName(List<Word> words) {
        int i = start(words);
        if (i < words.size() && words.get(i).is("accepted")) {
            i++;
            while (i < words.size() && (words.get(i).kind() == Kind.MARK || words.get(i).kind() == Kind.NUMBER
                    || words.get(i).is("and"))) {
                i++;
            }
        }
        if (i < words.size() && words.get(i).is("this")) {
            // "This", "this record", "this decision also"
            int last = Math.min(i + 3, words.size() - 1);
            while (i < last && !isChange(words.get(i))) {
                i++;
            }
        }
        return i < words.size() && words.get(i).is("supersedes", "supercedes", "replaces")
                && named(words, 0).isEmpty();
    }

    /** A name that is no record of the source, "ADRs", "ADR-1 and 3", "ADR-8/11" or "ADR-1 to ADR-3". */
    private static boolean isMoreThanItsNames(List<Word> words) {
        for (int i = 0; i < words.size(); i++) {
            if (words.get(i).kind() == Kind.UNKNOWN || words.get(i).is("adrs")) {
                return true;
            }
            if (words.get(i).kind() == Kind.RECORD) {
                int next = i + 1;
                boolean range = false;
                while (next < words.size() && (isRange(words.get(next))
                        || words.get(next).is(",", "and", "or", "/", "&", "+"))) {
                    range |= isRange(words.get(next));
                    next++;
                }
                if (next > i + 1 && next < words.size() && (words.get(next).kind() == Kind.NUMBER
                        || range && words.get(next).kind() == Kind.RECORD)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isRange(Word word) {
        return word.is("to", "through", "-", "\u2013", "\u2014");
    }

    // Section 3.5

    /** Null if the sentence is not exact or the name is not sure. */
    private static Exact exact(List<Word> words) {
        int end = words.size();
        if (end > 0 && words.get(end - 1).is(".")) {
            end--;
        }
        if (end < 2 || !words.getFirst().is("supersedes", "supercedes", "replaces") || !words.get(end - 1).sure()) {
            return null;
        }
        int older = words.get(end - 1).number();
        if (end == 2) {
            return new Exact(older, List.of());
        }
        var numbers = new ArrayList<Range>();
        boolean isExact = isDecision(words.get(1)) && numbers(words, 2, numbers) == end - 2
                && words.get(end - 2).is("of");
        return isExact && !numbers.isEmpty() ? new Exact(older, numbers) : null;
    }

    private static boolean isDecision(Word word) {
        return word.is("decision", "decisions");
    }

    /** Reads "2", "1 and 3", "1, 2, and 4 to 6" from "from" on. Returns where it ends. */
    private static int numbers(List<Word> words, int from, List<Range> numbers) {
        int end = from;
        int at = from;
        while (at < words.size() && words.get(at).kind() == Kind.NUMBER) {
            int first = words.get(at).number();
            boolean range = at + 2 < words.size() && words.get(at + 1).is("to", "-", "\u2013")
                    && words.get(at + 2).kind() == Kind.NUMBER;
            at += range ? 2 : 0;
            numbers.add(new Range(first, words.get(at).number()));
            end = ++at;
            if (at < words.size() && words.get(at).is(",")) {
                at++;
            }
            if (at < words.size() && words.get(at).is("and")) {
                at++;
            }
            if (at == end) {
                break;
            }
        }
        return end;
    }

    /**
     * The numbers of decisions that the sentence gives for each record by the third row. None at all if it has a
     * word that limits, or mentions a decision in another way.
     */
    private static Map<Integer, List<Range>> numbers(List<Word> words, Set<Integer> older) {
        var given = new TreeMap<Integer, List<Range>>();
        var its = new ArrayList<Range>();
        for (int i = 0; i < words.size(); i++) {
            var word = words.get(i);
            if (LIMITS.contains(word.text()) || word.text().startsWith("every") || word.text().startsWith("except")
                    || word.text().startsWith("other")) {
                return Map.of();
            }
            if (isDecision(word)) {
                var numbers = new ArrayList<Range>();
                int end = numbers(words, i + 1, numbers);
                int record = numbers.isEmpty() ? -1 : recordOf(words, i, end);
                if (record >= 0) {
                    given.computeIfAbsent(words.get(record).number(), n -> new ArrayList<>()).addAll(numbers);
                } else if (!numbers.isEmpty() && i > 0 && words.get(i - 1).is("its")) {
                    its.addAll(numbers);
                } else {
                    return Map.of();
                }
            }
        }
        if (!its.isEmpty()) {
            if (older.size() != 1 || !given.keySet().containsAll(older)) {
                return Map.of();
            }
            given.get(older.iterator().next()).addAll(its);
        }
        return given;
    }

    /** The place of the name in "decision 2 of [record]" or "[record] (decision 2)", or -1. */
    private static int recordOf(List<Word> words, int decision, int end) {
        if (end + 1 < words.size() && words.get(end).is("of") && words.get(end + 1).kind() == Kind.RECORD) {
            return end + 1;
        }
        boolean behind = decision >= 2 && words.get(decision - 1).is("(")
                && words.get(decision - 2).kind() == Kind.RECORD && end < words.size() && words.get(end).is(")");
        return behind ? decision - 2 : -1;
    }

    /** What the third row gives for a record: its decisions, or the whole record if one does not exist. */
    private List<Range> points(int record, Map<Integer, List<Range>> numbers) {
        var points = points(record, numbers.getOrDefault(record, List.of()));
        return points == null ? WHOLE : points;
    }

    /** The numbers without doubles, or null if one does not exist. The decisions of a record have no gap. */
    private List<Range> points(int record, List<Range> numbers) {
        var decisions = records.get(record).decisions();
        var points = new ArrayList<Range>();
        for (var range : numbers.stream().sorted(Comparator.comparingInt(Range::from)).toList()) {
            if (decisions.isEmpty() || range.from() > range.to() || range.from() < decisions.getFirst().number()
                    || range.to() > decisions.getLast().number()) {
                return null;
            }
            if (points.isEmpty() || points.getLast().to() < range.from()) {
                points.add(range);
            } else {
                var last = points.removeLast();
                points.add(new Range(last.from(), Math.max(last.to(), range.to())));
            }
        }
        return points;
    }

    // Section 3.6

    private static boolean isAboutItsPoint(List<Word> words, int self) {
        int start = behindIntroduction(words, start(words));
        if (start < words.size() && isPast(words.get(start)) && !words.get(start).is("rejected")
                && standsAlone(words, start + 1)) {
            return true;
        }
        for (int i = 0; i < words.size() && !words.get(i).isOther(self); i++) {
            if (isPast(words.get(i)) && newerThan(words, i, self, new HashSet<>())) {
                return true;
            }
        }
        return false;
    }

    /** Where the first word stands behind a date, "now" and "this decision was". */
    private static int behindIntroduction(List<Word> words, int start) {
        int i = start;
        while (i < words.size()) {
            var word = words.get(i);
            if (word.kind() == Kind.MARK || word.kind() == Kind.NUMBER || word.is("now", "on") || isMonth(word)) {
                i++;
            } else if (thisWas(words, i) > 0) {
                i += thisWas(words, i);
            } else {
                break;
            }
        }
        return i;
    }

    /** How many words "this decision was" or "this record has been" has at "i", or 0. */
    private static int thisWas(List<Word> words, int i) {
        if (i + 2 >= words.size() || !words.get(i).is("this")
                || !words.get(i + 1).is("decision", "point", "record", "adr")) {
            return 0;
        }
        boolean hasBeen = i + 3 < words.size() && words.get(i + 2).is("has") && words.get(i + 3).is("been");
        return hasBeen ? 4 : words.get(i + 2).is("is", "was") ? 3 : 0;
    }

    private static boolean isMonth(Word word) {
        return word.text().length() >= 3 && MONTHS.contains(word.text().substring(0, 3));
    }

    /**
     * Whether behind the past form there is nothing, or a sign, "in", "partly", "since", a date, "by" a record, the
     * name of a link "[Superseded](2.md)", or after "superseded" any "by".
     */
    private static boolean standsAlone(List<Word> words, int i) {
        if (words.get(i - 1).text().startsWith("supe") && i < words.size() && words.get(i).is("by")
                || i + 1 < words.size() && words.get(i).is("by") && isName(words.get(i + 1))) {
            return true;
        }
        if (i == words.size() || words.get(i).kind() == Kind.MARK || isName(words.get(i))
                || words.get(i).is("in", "partly", "since")) {
            return true;
        }
        int at = i;
        while (at < words.size() && words.get(at).is("on", "as", "of")) {
            at++;
        }
        at += at < words.size() && isMonth(words.get(at)) ? 1 : 0;
        return at < words.size() && words.get(at).kind() == Kind.NUMBER;
    }
}
