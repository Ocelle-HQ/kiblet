// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.LeftOut.isLeftOutBefore;

import dev.ocelle.kiblet.core.Records.Kept;
import dev.ocelle.kiblet.core.Records.Next;
import dev.ocelle.kiblet.core.source.Cause;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.RecordReader.Adr;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.source.Standing;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.source.Standings;
import dev.ocelle.kiblet.core.source.StandingsText;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.Store;
import java.time.Instant;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Where the readings of one source come in. Made by {@link Kiblet#forSource}. Nothing here can change a rule, answer
 * a question or mark a report.
 *
 * <p>Each call is one change of the store: it is stored as a whole or not at all, so a reading that was cut off is
 * simply done again. Only what differs from the newest entry is stored. The rules are in
 * {@code kitty-specs/kiblet-source-01MAZQEN/data-model.md}. That a text which was left out never counts again without
 * a question is a later rule; {@link LeftOut} says which texts these are.
 */
public final class ReadingDesk {

    /**
     * What a call did, for a log. {@code reports} and {@code questions} count the new ones. {@code newMessages} are
     * those that the reading before did not have.
     */
    public record Outcome(boolean stored, int reports, int questions, List<Standings.Message> newMessages,
            boolean failureBegan, boolean failureEnded) {

        public Outcome {
            newMessages = List.copyOf(newMessages);
        }
    }

    private static final Cause LEFT_OUT_BEFORE = Cause.of(Cause.Kind.LEFT_OUT_BEFORE);

    private final Store store;
    private final InstantSource clock;
    private final Supplier<UUID> ids;
    private final SourceKey source;
    private final Map<Integer, Memory> memories = new HashMap<>();

    /** What the past of a record says as long as {@code last} is its last entry in all siblings. */
    private record Memory(EntryId last, LeftOut found) {}

    ReadingDesk(Store store, InstantSource clock, Supplier<UUID> ids, SourceKey source) {
        this.store = store;
        this.clock = clock;
        this.ids = ids;
        this.source = source;
    }

    /** Compares all files of one revision with what is known, and stores what differs. */
    public Outcome read(FolderAt folder) {
        var standings = Standings.of(folder);
        return store.change(source, changes -> {
            var known = changes.known();
            var leftOut = changes.leftOutRecords();
            var at = now();
            var records = new HashMap<Integer, KnownRecord>();
            known.records().forEach(record -> records.put(record.newest().number(), record));
            var numbers = new TreeSet<>(records.keySet());
            numbers.addAll(standings.records().keySet());
            var entries = new ArrayList<Noticed>();
            for (int number : numbers) {
                compare(changes, standings, number, Optional.ofNullable(records.get(number)), leftOut.get(number))
                        .ifPresent(entries::add);
            }
            entries.forEach(entry -> changes.noticed(at, entry));
            var before = known.state();
            var revision = Optional.of(folder.revision());
            var state = new SourceState(revision,
                    before.filter(s -> s.revision().equals(revision)).flatMap(SourceState::readSince)
                            .or(() -> Optional.of(at)),
                    Optional.empty(), Optional.empty(), StandingsText.writeMessages(standings.messages()));
            boolean stateDiffers = !before.equals(Optional.of(state));
            if (stateDiffers) {
                changes.state(at, state);
            }
            var messages = new ArrayList<>(standings.messages());
            before.ifPresent(s -> messages.removeAll(StandingsText.readMessages(s.messages())));
            int reports = (int) entries.stream().filter(entry -> entry.report().isPresent()).count();
            int questions = (int) entries.stream()
                    .filter(entry -> isNew(entry, Optional.ofNullable(records.get(entry.number())))).count();
            return new Outcome(!entries.isEmpty() || stateDiffers, reports, questions, messages, false,
                    before.flatMap(SourceState::failure).isPresent());
        });
    }

    /**
     * The next entry of one record, if there is one.
     *
     * @param last the last entry of the record in all siblings, or null if it never got a no
     */
    private Optional<Noticed> compare(SourceChanges changes, Standings standings, int number,
            Optional<KnownRecord> record, EntryId last) {
        var past = past(changes, number, last);
        var next = standings.records().containsKey(number) ? next(standings, number, record, past)
                : withoutFile(record.orElseThrow(), past);
        next.filter(_ -> last != null).ifPresent(entry -> {
            // Not kept while it changes. If the store fails, it has another last entry, and the past is read again.
            memories.remove(number);
            past.add(new Past(source, entry, Optional.empty()));
            memories.put(number, new Memory(entry.id(), past));
        });
        return next;
    }

    /** The source could not be read. Everything that is known of its records stays. */
    public Outcome failed(Failure failure) {
        return store.change(source, changes -> {
            var before = changes.known().state().orElseGet(() -> new SourceState(Optional.empty(), Optional.empty(),
                    Optional.empty(), Optional.empty(), StandingsText.writeMessages(List.of())));
            boolean differs = !before.failure().equals(Optional.of(failure));
            if (differs) {
                var at = now();
                changes.state(at, new SourceState(before.revision(), before.readSince(), Optional.of(failure),
                        before.failingSince().or(() -> Optional.of(at)), before.messages()));
            }
            return new Outcome(differs, 0, 0, List.of(), before.failure().isEmpty(), false);
        });
    }

    /** @param last the last entry of the record, or null if it never got a no: then its past does not matter */
    private LeftOut past(SourceChanges changes, int number, EntryId last) {
        if (last == null) {
            return new LeftOut(source);
        }
        var memory = memories.get(number);
        if (memory == null || !memory.last().equals(last)) {
            memory = new Memory(last, LeftOut.of(source, each -> changes.past(number, each)));
            memories.put(number, memory);
        }
        return memory.found();
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    /** A question that comes back with a file that was missing is not new. */
    private static boolean isNew(Noticed entry, Optional<KnownRecord> record) {
        return entry.question().isPresent() && record.map(KnownRecord::newest)
                .filter(newest -> newest.question().equals(entry.question())
                        || Kept.of(newest).says().earlierQuestion().equals(entry.question())).isEmpty();
    }

    /** The entry of a record that has a file, if it differs from the newest one. */
    private Optional<Noticed> next(Standings standings, int number, Optional<KnownRecord> record, LeftOut past) {
        var found = standings.records().get(number);
        var newest = record.map(r -> Kept.of(r.newest()));
        // The whole store waits meanwhile, so a text that is the same is not read once more.
        var before = newest.flatMap(kept -> kept.page().text().equals(found.page().text())
                ? Optional.of(found.adr()) : kept.page().adr());
        var reasons = new HashMap<>(standings.goOn(number, newest.map(Kept::standings).orElse(List.of()), before));
        past.refused(found.adr()).forEach(point -> reasons.merge(point, List.of(LEFT_OUT_BEFORE),
                (others, one) -> Stream.concat(others.stream(), one.stream()).toList()));
        var open = Standings.stand(found.adr(), reasons, Optional.empty());
        var now = open;
        var question = Optional.<QuestionId>empty();
        if (open.stream().anyMatch(standing -> standing.how() == How.WAITS)) {
            var same = newest.flatMap(kept -> sameQuestion(kept, before, found.adr(), open, past));
            var answer = same.map(id -> record.orElseThrow().answers().get(id)).map(Answer::yes);
            if (answer.orElse(false) && open.stream().anyMatch(s -> s.how() == How.WAITS && isLeftOutBefore(s))) {
                // The last answer about these words was a no, so the yes is older.
                same = Optional.empty();
                answer = Optional.empty();
            }
            question = same.or(() -> Optional.of(new QuestionId(ids.get())));
            now = Standings.stand(found.adr(), reasons, answer);
        }
        var next = Next.of(found.page(), now, Optional.empty(), record.flatMap(KnownRecord::reported));
        boolean same = next.report().isEmpty() && newest.isPresent()
                && newest.get().page().file().equals(next.page().file())
                && newest.get().page().text().equals(next.page().text())
                && !differ(newest.get().standings(), now)
                // A yes to a text that was left out before has ended its question.
                && (question.isEmpty() || newest.get().entry().question().equals(question));
        return same ? Optional.empty() : Optional.of(next.entry(ids, number, question));
    }

    /**
     * Whether a record stands otherwise than in its newest entry. Whether a decision that counts or got a no was left
     * out before is no difference: else each answer would make one more entry.
     */
    private static boolean differ(List<Standing> newest, List<Standing> now) {
        return !compared(newest).equals(compared(now));
    }

    private static List<Standing> compared(List<Standing> standings) {
        return standings.stream().map(standing -> standing.how() == How.COUNTS
                || standing.how() == How.LEFT_OUT ? with(standing, standing.how(), false, false) : standing)
                .toList();
    }

    /**
     * The same standing with what Kiblet itself notes. That it was left out before is set anew; {@code noFile} only
     * adds its reason, and one that is there stays.
     */
    private static Standing with(Standing standing, How how, boolean noFile, boolean leftOut) {
        var reasons = new ArrayList<>(standing.reasons());
        reasons.remove(LEFT_OUT_BEFORE);
        if (noFile) {
            reasons.add(Cause.of(Cause.Kind.NO_FILE));
        }
        if (leftOut) {
            reasons.add(LEFT_OUT_BEFORE);
        }
        return new Standing(standing.point(), how, reasons, false);
    }

    /**
     * The entry of a record that no file gives any more. There is a question if something of it counted or waited until
     * now, and again if a yes to it gives agents a text that a sibling left out later.
     */
    private Optional<Noticed> withoutFile(KnownRecord record, LeftOut past) {
        var newest = Kept.of(record.newest());
        boolean known = newest.hasNoFile();
        boolean reportRefused = past.isReportRefused();
        boolean asks = asksWithoutFile(newest.standings(), known, reportRefused);
        var refused = past.refusedInNewest();
        var now = newest.standings().stream().map(standing -> {
            boolean ofReport = standing.point().equals(Point.WHOLE) && (asks || known);
            return with(standing, asks && countsOrWaits(standing) ? How.WAITS : standing.how(), ofReport && !known,
                    ofReport ? reportRefused : refused.contains(standing.point()));
        }).toList();
        if (!asks && !differ(newest.standings(), now)) {
            return Optional.empty();
        }
        var earlier = known ? newest.says().earlierQuestion() : newest.entry().question().filter(_ -> asks);
        var question = asks ? Optional.of(new QuestionId(ids.get())) : newest.entry().question();
        return Optional.of(Next.of(newest.page(), now, earlier, record.reported())
                .entry(ids, newest.entry().number(), question));
    }

    /**
     * If the file was missing already, what counts is about the last report, also if nothing of the newest text does.
     * If not, the line of the whole record beside a list can count while all of the list is left out: then nothing
     * of the record counts.
     */
    private static boolean asksWithoutFile(List<Standing> standings, boolean known, boolean reportRefused) {
        if (known) {
            return reportRefused && standings.stream().anyMatch(standing -> standing.how() == How.COUNTS);
        }
        boolean isListLeftOut = standings.size() > 1
                && standings.stream().skip(1).allMatch(standing -> standing.how() == How.LEFT_OUT);
        return !isListLeftOut && standings.stream().anyMatch(ReadingDesk::countsOrWaits);
    }

    private static boolean countsOrWaits(Standing standing) {
        return standing.how() == How.COUNTS || standing.how() == How.WAITS;
    }

    /**
     * The question of the newest entry, or the one it had before its file was gone, if it is the same: the same
     * points with the same reasons, the same two statuses, and the same text of these points. That a point was left out
     * before is not compared, unless this is its only reason: then its words must have been in the question for it,
     * whatever their number. If no point has another reason, the statuses and the text are not compared.
     */
    private static Optional<QuestionId> sameQuestion(Kept newest, Optional<Adr> before, Adr now,
            List<Standing> open, LeftOut past) {
        var asked = asked(open);
        var question = newest.hasNoFile() ? newest.says().earlierQuestion() : newest.entry().question();
        return question.filter(id -> past.wereAsked(id, now, open) && asked.equals(asked(newest.standings())))
                .filter(_ -> asked.isEmpty() || before.filter(adr -> adr.docStatus() == now.docStatus()
                        && adr.textStatus() == now.textStatus()
                        && texts(adr, asked.keySet()).equals(texts(now, asked.keySet()))).isPresent());
    }

    /**
     * The points that a question is about, answered or not, each with its reasons. That a file was missing is no
     * reason of the question before it. A point that was only left out before is not among them.
     */
    private static Map<Point, Set<Cause>> asked(List<Standing> standings) {
        var asked = new LinkedHashMap<Point, Set<Cause>>();
        var whole = LeftOut.otherReasons(standings.getFirst());
        for (var standing : standings) {
            var own = LeftOut.otherReasons(standing);
            if (!LeftOut.hasEnded(standing) && !(own.isEmpty() && whole.isEmpty())) {
                asked.put(standing.point(), own);
            }
        }
        return asked;
    }

    /** The texts of these decisions; for the whole record that of its section "Decision". */
    private static Map<Point, String> texts(Adr adr, Set<Point> points) {
        var texts = new HashMap<Point, String>();
        adr.sections().stream().filter(section -> section.name().equalsIgnoreCase("Decision"))
                .forEach(section -> texts.put(Point.WHOLE, section.text()));
        adr.decisions().forEach(decision -> texts.put(Point.of(decision.number()), decision.text()));
        texts.keySet().retainAll(points);
        return texts;
    }
}
