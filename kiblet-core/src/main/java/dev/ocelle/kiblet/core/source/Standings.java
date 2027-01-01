// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import dev.ocelle.kiblet.core.source.RecordReader.Adr;
import dev.ocelle.kiblet.core.source.RecordReader.DocStatus;
import dev.ocelle.kiblet.core.source.Standing.How;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * What the files of one revision say about how each decision stands (sections 2 and 3 of the contract "what Kiblet
 * reads in a record"). The order of the files has no effect.
 *
 * <p>{@code records} has each number that exactly one readable file gives. A number that is not there has no file,
 * a broken one, or two. {@code messages} has one entry for each file with a fault, in the order of the paths.
 */
public record Standings(SortedMap<Integer, Found> records, List<Message> messages) {

    /** A record, and why its points do not simply count by the files of this revision alone. */
    public record Found(Page page, Adr adr, Map<Point, List<Cause>> reasons) {

        public Found {
            Objects.requireNonNull(page, "page");
            Objects.requireNonNull(adr, "adr");
            reasons = Map.copyOf(reasons);
        }

        /** What the two statuses of the record say together: WAITS if they do not agree. */
        public How statuses() {
            return Standings.statuses(adr);
        }
    }

    public record Message(String file, FileFault fault) {

        public Message {
            Objects.requireNonNull(file, "file");
            Objects.requireNonNull(fault, "fault");
        }
    }

    public Standings {
        records = Collections.unmodifiableSortedMap(new TreeMap<>(records));
        messages = List.copyOf(messages);
    }

    public static Standings of(FolderAt folder) {
        var pages = new TreeMap<Integer, Page>();
        var records = new TreeMap<Integer, Adr>();
        var twice = new TreeSet<Integer>();
        var messages = new ArrayList<Message>();
        for (var file : folder.files()) {
            switch (file) {
                case FileAt.UnreadableFile unreadable ->
                    messages.add(new Message(unreadable.path(), FileFault.valueOf(unreadable.why().name())));
                case FileAt.TextFile text -> {
                    var reading = RecordReader.read(text.text());
                    if (reading instanceof RecordReader.Faulty faulty) {
                        messages.add(new Message(text.path(), faulty.fault()));
                    } else if (reading instanceof Adr adr) {
                        var before = pages.put(adr.number(), new Page(text.path(), folder.revision(), text.text()));
                        records.put(adr.number(), adr);
                        if (before != null) {
                            twice.add(adr.number());
                            messages.add(new Message(before.file(), FileFault.NUMBER_TWICE));
                        }
                    }
                }
            }
        }
        for (int number : twice) {
            messages.add(new Message(pages.remove(number).file(), FileFault.NUMBER_TWICE));
            records.remove(number);
        }
        messages.sort(Comparator.comparing(Message::file));
        var said = Replacements.of(records,
                new Names(folder.files().stream().map(FileAt::path).toList(), pages, records));
        var found = new TreeMap<Integer, Found>();
        records.forEach((number, adr) ->
            found.put(number, new Found(pages.get(number), adr, lists(said.getOrDefault(number, Map.of())))));
        return new Standings(found, messages);
    }

    private static Map<Point, List<Cause>> lists(Map<Point, Set<Cause>> reasons) {
        var lists = new HashMap<Point, List<Cause>>();
        reasons.forEach((point, causes) -> lists.put(point, List.copyOf(causes)));
        return lists;
    }

    /** The table of section 2: COUNTS, NOT_ACCEPTED_YET, NO_LONGER_COUNTS, or WAITS for a question. */
    static How statuses(Adr adr) {
        var page = adr.docStatus();
        return switch (adr.textStatus()) {
            case ACCEPTED -> page == DocStatus.ACTIVE || page == DocStatus.DURABLE ? How.COUNTS : How.WAITS;
            case PROPOSED -> page == DocStatus.ACTIVE || page == DocStatus.DRAFT ? How.NOT_ACCEPTED_YET : How.WAITS;
            case DRAFT -> page == DocStatus.DRAFT ? How.NOT_ACCEPTED_YET : How.WAITS;
            case SUPERSEDED_BY -> page == DocStatus.SUPERSEDED || page == DocStatus.DEPRECATED
                    ? How.NO_LONGER_COUNTS : How.WAITS;
            case ENDED -> page == DocStatus.DEPRECATED ? How.NO_LONGER_COUNTS : How.WAITS;
            case OTHER -> How.WAITS;
        };
    }

    /**
     * The reasons of a record of this revision together with those that go on from its newest entry (section 3.8 of
     * the contract, "Reasons go on" in the data model). The reasons of a decision that is no longer in the text go
     * to the whole record. A replaced decision whose words stand under another number now makes that one a question;
     * {@code earlierText} is empty if there is no newest entry or if its text cannot be read. If the reasons are too
     * many together, one reason stands for those that go on. A second reading of the same files gives the same.
     */
    public Map<Point, List<Cause>> goOn(int number, List<Standing> earlier, Optional<Adr> earlierText) {
        var found = records.get(number);
        var now = found.reasons();
        if (now.getOrDefault(Point.WHOLE, List.of()).stream().anyMatch(c -> c.kind() == Cause.Kind.MANY)) {
            return now;
        }
        var before = new HashMap<Point, Set<Cause>>();
        var wordsBefore = earlierText.map(Standings::words).orElse(Map.of());
        var wordsNow = words(found.adr());
        for (var standing : earlier) {
            var point = isThere(found.adr(), standing.point()) ? standing.point() : Point.WHOLE;
            var moved = movedTo(standing.point(), wordsBefore, wordsNow);
            for (var cause : standing.reasons()) {
                boolean replaced = cause.kind() == Cause.Kind.REPLACED || cause.kind() == Cause.Kind.HAD_REPLACED;
                var goesTo = new ArrayList<>(replaced ? moved : List.of());
                goesTo.add(point);
                for (var to : goesTo) {
                    if (goesOn(cause, to, now)) {
                        before.computeIfAbsent(to, p -> new TreeSet<>()).add(replaced
                                ? new Cause(Cause.Kind.HAD_REPLACED, cause.other(), cause.sentence()) : cause);
                    }
                }
            }
        }
        if (size(now) + size(before) > Cause.LIMIT) {
            if (size(now) == Cause.LIMIT) {
                return Map.of(Point.WHOLE, List.of(many(now)));
            }
            before = new HashMap<>(Map.of(Point.WHOLE, Set.of(many(before))));
        }
        var reasons = new HashMap<Point, Set<Cause>>();
        now.forEach((point, causes) -> reasons.put(point, new TreeSet<>(causes)));
        before.forEach((point, causes) -> reasons.computeIfAbsent(point, p -> new TreeSet<>()).addAll(causes));
        return lists(reasons);
    }

    /** The words of each decision as a reader sees them. */
    private static Map<Point, String> words(Adr adr) {
        var words = new HashMap<Point, String>();
        adr.decisions().forEach(d -> words.put(Point.of(d.number()), Inline.withoutHidden(d.text())));
        return words;
    }

    /** The other numbers that have the words of a decision now and had others before. */
    private static List<Point> movedTo(Point point, Map<Point, String> before, Map<Point, String> now) {
        var words = before.get(point);
        return now.keySet().stream().filter(to -> !to.equals(point) && now.get(to).equals(words)
                && !now.get(to).equals(before.get(to))).toList();
    }

    private static int size(Map<Point, ? extends Collection<Cause>> reasons) {
        return reasons.values().stream().mapToInt(Collection::size).sum();
    }

    private static Cause many(Map<Point, ? extends Collection<Cause>> reasons) {
        var lines = new TreeSet<String>();
        reasons.forEach((point, causes) -> causes.forEach(cause -> lines.add(point + " " + cause)));
        return Cause.many(lines.size(), lines);
    }

    private static boolean isThere(Adr adr, Point point) {
        var decisions = adr.decisions();
        return point.decision().isEmpty() || !decisions.isEmpty()
                && point.decision().getAsInt() >= decisions.getFirst().number()
                && point.decision().getAsInt() <= decisions.getLast().number();
    }

    /** Whether a reason goes on that this reading does not give anyway. */
    private boolean goesOn(Cause cause, Point point, Map<Point, List<Cause>> now) {
        return switch (cause.kind()) {
            case REPLACED, HAD_REPLACED -> !isReplaced(now, point, cause) && !isReplaced(now, Point.WHOLE, cause);
            case ASKED -> {
                var other = records.get(cause.other().orElseThrow());
                yield (other == null || other.statuses() != How.COUNTS)
                        && !now.getOrDefault(point, List.of()).contains(cause);
            }
            case MANY -> true;
            case STATUSES, ITSELF, NO_FILE, LEFT_OUT_BEFORE -> false;
        };
    }

    private static boolean isReplaced(Map<Point, List<Cause>> now, Point point, Cause by) {
        return now.getOrDefault(point, List.of()).stream()
                .anyMatch(c -> c.kind() == Cause.Kind.REPLACED && c.other().equals(by.other()));
    }

    /**
     * How a point stands. {@code reasons} are those of the point and of the whole record. The answer, if there is
     * one, says whether a point that waits counts.
     */
    static How how(How statuses, Collection<Cause> reasons, Optional<Boolean> answer) {
        if (statuses == How.NOT_ACCEPTED_YET || statuses == How.NO_LONGER_COUNTS) {
            return statuses;
        }
        if (reasons.stream().anyMatch(cause -> cause.kind() == Cause.Kind.REPLACED)) {
            return How.NO_LONGER_COUNTS;
        }
        return reasons.isEmpty() ? How.COUNTS
                : answer.map(yes -> yes ? How.COUNTS : How.LEFT_OUT).orElse(How.WAITS);
    }

    /** The standings of a record: the whole first, then each decision. {@code given} is false in all of them. */
    public static List<Standing> stand(Adr adr, Map<Point, List<Cause>> reasons, Optional<Boolean> answer) {
        var statuses = statuses(adr);
        var whole = reasons.getOrDefault(Point.WHOLE, List.of());
        var standings = new ArrayList<Standing>();
        standings.add(new Standing(Point.WHOLE, how(statuses, whole, answer), whole, false));
        for (var decision : adr.decisions()) {
            var own = reasons.getOrDefault(Point.of(decision.number()), List.of());
            var both = new ArrayList<>(whole);
            both.addAll(own);
            standings.add(new Standing(Point.of(decision.number()), how(statuses, both, answer), own, false));
        }
        return standings;
    }
}
