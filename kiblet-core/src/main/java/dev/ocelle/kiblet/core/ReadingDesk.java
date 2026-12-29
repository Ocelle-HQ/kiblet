// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.Records.Kept;
import dev.ocelle.kiblet.core.Records.Next;
import dev.ocelle.kiblet.core.source.Cause;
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
import java.util.stream.Collectors;

/**
 * Where the readings of one source come in. Made by {@link Kiblet#forSource}. Nothing here can change a rule, answer
 * a question or mark a report.
 *
 * <p>Each call is one change of the store: it is stored as a whole or not at all, so a reading that was cut off is
 * simply done again. Only what differs from the newest entry is stored. The rules are in
 * {@code kitty-specs/kiblet-source-01MAZQEN/data-model.md}.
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

    private final Store store;
    private final InstantSource clock;
    private final Supplier<UUID> ids;
    private final SourceKey source;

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
            var at = now();
            var records = new HashMap<Integer, KnownRecord>();
            known.records().forEach(record -> records.put(record.newest().number(), record));
            var numbers = new TreeSet<>(records.keySet());
            numbers.addAll(standings.records().keySet());
            int entries = 0;
            int reports = 0;
            int questions = 0;
            for (int number : numbers) {
                var record = Optional.ofNullable(records.get(number));
                var next = standings.records().containsKey(number) ? next(standings, number, record)
                        : withoutFile(record.orElseThrow());
                if (next.isPresent()) {
                    var entry = next.get();
                    changes.noticed(at, entry);
                    entries++;
                    reports += entry.report().isPresent() ? 1 : 0;
                    questions += isNew(entry, record) ? 1 : 0;
                }
            }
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
            return new Outcome(entries > 0 || stateDiffers, reports, questions, messages, false,
                    before.flatMap(SourceState::failure).isPresent());
        });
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
    private Optional<Noticed> next(Standings standings, int number, Optional<KnownRecord> record) {
        var found = standings.records().get(number);
        var newest = record.map(r -> Kept.of(r.newest()));
        // The whole store waits meanwhile, so a text that is the same is not read once more.
        var before = newest.flatMap(kept -> kept.page().text().equals(found.page().text())
                ? Optional.of(found.adr()) : kept.page().adr());
        var reasons = standings.goOn(number, newest.map(Kept::standings).orElse(List.of()), before);
        var open = Standings.stand(found.adr(), reasons, Optional.empty());
        var now = open;
        var question = Optional.<QuestionId>empty();
        if (open.stream().anyMatch(standing -> standing.how() == How.WAITS)) {
            var same = newest.flatMap(kept -> sameQuestion(kept, before, found.adr(), open));
            question = same.or(() -> Optional.of(new QuestionId(ids.get())));
            var answer = same.map(id -> record.orElseThrow().answers().get(id));
            now = Standings.stand(found.adr(), reasons, answer.map(Answer::yes));
        }
        var next = Next.of(found.page(), now, Optional.empty(), record.flatMap(KnownRecord::reported));
        boolean same = next.report().isEmpty() && newest.isPresent()
                && newest.get().page().file().equals(next.page().file())
                && newest.get().page().text().equals(next.page().text())
                && newest.get().standings().equals(now) && newest.get().entry().question().equals(question);
        return same ? Optional.empty() : Optional.of(next.entry(ids, number, question));
    }

    /** The entry of a record that no file gives any more, if something of it counted or waited until now. */
    private Optional<Noticed> withoutFile(KnownRecord record) {
        var newest = Kept.of(record.newest());
        if (newest.hasNoFile() || newest.standings().stream().noneMatch(ReadingDesk::countsOrWaits)) {
            return Optional.empty();
        }
        var now = new ArrayList<Standing>();
        for (var standing : newest.standings()) {
            var reasons = new ArrayList<>(standing.reasons());
            if (standing.point().equals(Point.WHOLE)) {
                reasons.add(Cause.of(Cause.Kind.NO_FILE));
            }
            now.add(new Standing(standing.point(), countsOrWaits(standing) ? How.WAITS : standing.how(), reasons,
                    false));
        }
        return Optional.of(Next.of(newest.page(), now, newest.entry().question(), record.reported())
                .entry(ids, newest.entry().number(), Optional.of(new QuestionId(ids.get()))));
    }

    private static boolean countsOrWaits(Standing standing) {
        return standing.how() == How.COUNTS || standing.how() == How.WAITS;
    }

    /**
     * The question of the newest entry, or the one it had before its file was gone, if it is the same: the same
     * points with the same reasons, the same two statuses, and the same text of these points.
     */
    private static Optional<QuestionId> sameQuestion(Kept newest, Optional<Adr> before, Adr now,
            List<Standing> open) {
        var asked = asked(open);
        var question = newest.hasNoFile() ? newest.says().earlierQuestion() : newest.entry().question();
        return question.filter(_ -> asked.equals(asked(newest.standings())))
                .filter(_ -> before.filter(adr -> adr.docStatus() == now.docStatus()
                        && adr.textStatus() == now.textStatus()
                        && texts(adr, asked.keySet()).equals(texts(now, asked.keySet()))).isPresent());
    }

    /**
     * The points that a question is about, answered or not, each with its reasons. That a file was missing is no
     * reason of the question before it.
     */
    private static Map<Point, Set<Cause>> asked(List<Standing> standings) {
        var asked = new LinkedHashMap<Point, Set<Cause>>();
        var whole = reasons(standings.getFirst());
        for (var standing : standings) {
            var own = reasons(standing);
            boolean ended = standing.how() == How.NO_LONGER_COUNTS || standing.how() == How.NOT_ACCEPTED_YET;
            if (!ended && !(own.isEmpty() && whole.isEmpty())) {
                asked.put(standing.point(), own);
            }
        }
        return asked;
    }

    private static Set<Cause> reasons(Standing standing) {
        return standing.reasons().stream().filter(cause -> cause.kind() != Cause.Kind.NO_FILE)
                .collect(Collectors.toSet());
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
