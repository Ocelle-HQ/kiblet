// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SqliteStore.at;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.insert;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.read;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.who;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.VisibleReport;
import dev.ocelle.kiblet.store.sqlite.SqliteStore.Transaction;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** What {@link SqliteStore} keeps about sources: writes and reads it inside the transaction of a call. */
final class SourceRecords {

    /** In the column {@code project}: a source for all projects, or a mark of the owner. */
    private static final String NO_PROJECT = "";

    /** For each record of a source its last entry and its last one with a report, in the order added. */
    private static final String NEWEST_AND_REPORTED = """
             FROM record_entry WHERE seq IN (
                SELECT max(seq) FROM record_entry WHERE source = ?1 GROUP BY number
                UNION ALL
                SELECT max(seq) FROM record_entry WHERE source = ?1 AND report IS NOT NULL GROUP BY number)
            ORDER BY seq""";

    /**
     * The same, but only of the records whose last report may be named. Of the others only the identifier is read,
     * which is before the text.
     */
    private static final String NEWEST_AND_REPORTED_IF_NAMED = """
            WITH named AS MATERIALIZED (
                SELECT r.seq AS reported, n.seq AS newest FROM (
                    SELECT number, max(seq) AS seq FROM record_entry INDEXED BY record_entry_with_report
                     WHERE source = ?1 AND report IS NOT NULL GROUP BY number) AS r
                CROSS JOIN record_entry AS n ON n.seq = (
                    SELECT max(seq) FROM record_entry INDEXED BY record_entry_by_record
                     WHERE source = ?1 AND number = r.number)
                CROSS JOIN record_offer AS o ON o.entry = n.id
                WHERE o.may_be_named = 1)
            SELECT * FROM record_entry WHERE seq IN (SELECT reported FROM named UNION ALL SELECT newest FROM named)
            ORDER BY seq""";

    /**
     * For the sources whose rows are listed in ?1: each number that ever got a no, with the last entry added for it in
     * all of them. Of an entry only the id is read.
     */
    private static final String LEFT_OUT = """
            SELECT n.number AS number, e.id AS id FROM (
                SELECT r.number AS number, max(r.seq) AS seq
                  FROM json_each(?1) AS s CROSS JOIN record_entry AS r ON r.source = s.value
                 WHERE r.number IN (
                    SELECT q.number FROM json_each(?1) AS t CROSS JOIN record_entry AS q
                        INDEXED BY record_entry_with_question ON q.source = t.value
                     WHERE q.question IS NOT NULL AND q.is_yes = 0)
                 GROUP BY r.number) AS n
            CROSS JOIN record_entry AS e ON e.seq = n.seq""";

    /**
     * The entries of one number in the sources whose rows are listed in ?1, in the order added. The inner query finds
     * their rows by an index alone; written as a join, SQLite sorts whole rows with their texts first.
     */
    private static final String PAST = """
            SELECT * FROM record_entry WHERE seq IN (
                SELECT r.seq FROM json_each(?1) AS s CROSS JOIN record_entry AS r ON r.source = s.value
                 WHERE r.number = ?2)
            ORDER BY seq""";

    /**
     * For each source whose row is listed in ?1 the first number that has a report, and the number of the report ?2 if
     * it is one of this source. The identifier is only ever compared for being equal, and both are looked for each
     * time: a row comes, with the same steps, whether ?2 is there or not. The index must be named, or SQLite
     * may choose another way.
     */
    static final String FIRST_AND_NAMED = """
            SELECT s.value AS source, (SELECT min(number) FROM record_entry INDEXED BY record_entry_with_report
                     WHERE source = s.value AND report IS NOT NULL) AS first, r.number AS named
              FROM json_each(?1) AS s LEFT JOIN record_entry AS r INDEXED BY record_entry_by_report
                ON r.source = s.value AND r.id = ?2 AND r.report IS NOT NULL
             ORDER BY s.value""";

    /**
     * The last report of record ?2 of source ?1, and what is kept with its last entry. Of a row only the identifier is
     * read, which is before the text. Without the plus signs SQLite looks at the values when it plans, and for some of
     * them it plans twice.
     */
    static final String LAST_REPORT = """
            SELECT r.id AS id, o.may_be_named AS may_be_named
              FROM record_entry AS r CROSS JOIN record_entry AS n CROSS JOIN record_offer AS o ON o.entry = n.id
             WHERE r.seq = (SELECT max(seq) FROM record_entry INDEXED BY record_entry_with_report
                     WHERE source = +?1 AND number = +?2 AND report IS NOT NULL)
               AND n.seq = (SELECT max(seq) FROM record_entry INDEXED BY record_entry_by_record
                     WHERE source = +?1 AND number = +?2)""";

    private SourceRecords() {}

    record ForReader(Transaction transaction, SourceKey reader) implements SourceChanges {

        @Override
        public KnownSource known() {
            return transaction.run(on -> {
                var seq = find(on, reader);
                return seq.isPresent() ? readSource(on, seq.get(), reader)
                        : new KnownSource(reader, Optional.empty(), List.of());
            });
        }

        @Override
        public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
            return transaction.run(on -> {
                var left = new HashMap<Integer, EntryId>();
                read(on, LEFT_OUT, row -> left.put(row.getInt("number"),
                        new EntryId(UUID.fromString(row.getString("id")))), list(siblings(on, which).keySet()));
                return left;
            });
        }

        @Override
        public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
            var siblings = transaction.run(on -> siblings(on, which));
            transaction.forEach(PAST, row -> new Past(siblings.get(row.getLong("source")), entry(row), yes(row)), each,
                    list(siblings.keySet()), number);
        }

        private Map<Long, SourceKey> siblings(Connection on, Predicate<SourceKey> which) throws SQLException {
            var siblings = readKeys(on, " WHERE project = ?", text(reader.project()));
            siblings.values().removeIf(which.negate());
            return siblings;
        }

        @Override
        public void noticed(Instant at, Noticed entry) {
            add(transaction, at, reader, entry, null, null);
        }

        @Override
        public void state(Instant at, SourceState state) {
            transaction.run(on -> {
                insert(on, "source_state (source, at, revision, read_since, failure, failing_since, messages)",
                        findOrAdd(on, reader), at.toEpochMilli(), state.revision().orElse(null),
                        state.readSince().map(Instant::toEpochMilli).orElse(null),
                        state.failure().map(Failure::name).orElse(null),
                        state.failingSince().map(Instant::toEpochMilli).orElse(null), state.messages());
                return null;
            });
        }
    }

    /** As an array in JSON. */
    private static String list(Set<Long> sources) {
        return sources.toString();
    }

    // Writing

    static void answer(Transaction transaction, SourceKey source, Noticed now, Answer answer) {
        if (now.question().isEmpty()) {
            throw new IllegalArgumentException("an answer needs an entry with a question");
        }
        add(transaction, answer.at(), source, now, answer.yes(), answer.by().name());
    }

    private static void add(Transaction transaction, Instant at, SourceKey source, Noticed entry, Boolean yes,
            String answeredBy) {
        transaction.run(on -> {
            var seq = findOrAdd(on, source);
            insert(on, "record_entry (id, source, number, at, file, revision, text, standings, report, question,"
                            + " is_yes, answered_by)",
                    entry.id().value().toString(), seq, entry.number(), at.toEpochMilli(),
                    entry.file(), entry.revision(), entry.text(), entry.standings(),
                    entry.report().map(ReportKind::name).orElse(null),
                    entry.question().map(question -> question.value().toString()).orElse(null), yes, answeredBy);
            Items.add(on, seq, source, entry.number());
            Offers.add(on, seq, entry);
            return null;
        });
    }

    /** A second mark of the same asker changes nothing. */
    static void mark(Transaction transaction, EntryId report, Mark mark) {
        transaction.run(on -> {
            var entry = report.value().toString();
            var project = text(mark.project());
            if (read(on, "SELECT 1 FROM report_mark WHERE entry = ? AND project = ?", row -> true, entry, project)
                    .isEmpty()) {
                insert(on, "report_mark (entry, project, at, who, who_kind)", entry, project,
                        mark.at().toEpochMilli(), mark.by().name(), mark.by().kind().name());
            }
            return null;
        });
    }

    private static long findOrAdd(Connection on, SourceKey key) throws SQLException {
        var found = find(on, key);
        if (found.isPresent()) {
            return found.get();
        }
        insert(on, "source (project, name, address, branch, folder)", text(key.project()), key.name(), key.address(),
                key.branch(), key.folder());
        return find(on, key).orElseThrow();
    }

    private static Optional<Long> find(Connection on, SourceKey key) throws SQLException {
        return read(on, "SELECT seq FROM source WHERE project = ? AND name = ? AND address = ? AND branch = ?"
                        + " AND folder = ?", row -> row.getLong("seq"),
                text(key.project()), key.name(), key.address(), key.branch(), key.folder()).stream().findFirst();
    }

    private static String text(Optional<ProjectId> project) {
        return project.map(ProjectId::value).orElse(NO_PROJECT);
    }

    // Reading. A few queries for each source; there are only a few sources.

    static List<KnownSource> sources(Transaction transaction) {
        return transaction.run(on -> {
            var sources = new ArrayList<KnownSource>();
            for (var source : readKeys(on, "").entrySet()) {
                sources.add(readSource(on, source.getKey(), source.getValue()));
            }
            return sources;
        });
    }

    static Optional<Noticed> newest(Transaction transaction, SourceKey source, int number) {
        return transaction.run(on -> {
            var seq = find(on, source);
            return seq.isEmpty() ? Optional.empty() : read(on, "SELECT * FROM record_entry WHERE seq ="
                    + " (SELECT max(seq) FROM record_entry WHERE source = ? AND number = ?)", SourceRecords::entry,
                    seq.get(), number).stream().findFirst();
        });
    }

    /**
     * Reads only what may concern the asker, so that the time of a reply does not show what others have, and no text
     * or standings of a report that is held back.
     */
    static List<VisibleReport> reports(Transaction transaction, ProjectId asker) {
        return transaction.run(on -> {
            var reports = new ArrayList<VisibleReport>();
            try (var entries = on.prepareStatement(NEWEST_AND_REPORTED_IF_NAMED)) {
                for (var source : readKeysFor(on, asker).entrySet()) {
                    var dealtWith = new HashSet<EntryId>();
                    for (var project : List.of(NO_PROJECT, asker.value())) {
                        dealtWith.addAll(readMarks(on, " AND project = ?2", source.getKey(), project).keySet());
                    }
                    readLatest(entries, source.getKey()).forEach(latest -> latest.reported()
                            .ifPresent(reported -> reports.add(new VisibleReport(source.getValue(), reported,
                                    latest.newest(), dealtWith.contains(reported.id())))));
                }
            }
            return reports;
        });
    }

    /** A record of a source that has a report. */
    private record Place(long source, int number) {}

    /** The record that comes first, and that of the identifier. Empty if it has none. */
    private record Places(Optional<Place> first, Optional<Place> named) {

        static Places of(ResultSet row) throws SQLException {
            return new Places(place(row, "first"), place(row, "named"));
        }

        private static Optional<Place> place(ResultSet row, String column) throws SQLException {
            var number = row.getInt(column);
            return row.wasNull() ? Optional.empty() : Optional.of(new Place(row.getLong("source"), number));
        }
    }

    /**
     * The same statements and the same steps for every identifier: what comes in its place is read each time. That is
     * the record with the lowest number in the source that was stored first.
     */
    static Optional<LastReport> report(Transaction transaction, Set<SourceKey> among, EntryId report) {
        return transaction.run(on -> {
            var sources = new HashMap<Long, SourceKey>();
            for (var source : among) {
                find(on, source).ifPresent(seq -> sources.put(seq, source));
            }
            var places = read(on, FIRST_AND_NAMED, Places::of, list(sources.keySet()), report.value().toString());
            var first = places.stream().flatMap(place -> place.first().stream()).findFirst();
            if (first.isEmpty()) {
                return Optional.empty();
            }
            var other = lastReport(on, sources, first.get());
            var named = lastReport(on, sources,
                    places.stream().flatMap(place -> place.named().stream()).findFirst().orElse(first.get()));
            return Optional.of(named.id().equals(report) ? named : other);
        });
    }

    private static LastReport lastReport(Connection on, Map<Long, SourceKey> sources, Place place)
            throws SQLException {
        return read(on, LAST_REPORT, row -> new LastReport(sources.get(place.source()), place.number(),
                new EntryId(UUID.fromString(row.getString("id"))), row.getBoolean("may_be_named")),
                place.source(), place.number()).getFirst();
    }

    /** The numbers of the records that ever got a no, by source. As for the reports, nothing of others is read. */
    static Map<SourceKey, Set<Integer>> refused(Transaction transaction, ProjectId asker) {
        return transaction.run(on -> {
            var refused = new HashMap<SourceKey, Set<Integer>>();
            for (var source : readKeysFor(on, asker).entrySet()) {
                // With DISTINCT, or without the name of the index, SQLite may take another one and read the rows.
                var numbers = read(on, "SELECT number FROM record_entry INDEXED BY record_entry_with_question"
                                + " WHERE source = ? AND question IS NOT NULL AND is_yes = 0",
                        row -> row.getInt("number"), source.getKey());
                if (!numbers.isEmpty()) {
                    refused.put(source.getValue(), new HashSet<>(numbers));
                }
            }
            return refused;
        });
    }

    private static Map<Long, SourceKey> readKeysFor(Connection on, ProjectId asker) throws SQLException {
        return readKeys(on, " WHERE project IN (?, ?)", NO_PROJECT, asker.value());
    }

    static Map<Long, SourceKey> readKeys(Connection on, String which, Object... values) throws SQLException {
        var keys = new LinkedHashMap<Long, SourceKey>();
        read(on, "SELECT * FROM source" + which, row -> keys.put(row.getLong("seq"),
                new SourceKey(row.getString("name"), row.getString("address"), row.getString("branch"),
                        row.getString("folder"), project(row))), values);
        return keys;
    }

    private static KnownSource readSource(Connection on, long source, SourceKey key) throws SQLException {
        var state = read(on, "SELECT * FROM source_state WHERE source = ? ORDER BY seq DESC LIMIT 1",
                row -> new SourceState(Optional.ofNullable(row.getString("revision")), time(row, "read_since"),
                        Optional.ofNullable(row.getString("failure")).map(Failure::valueOf),
                        time(row, "failing_since"), row.getString("messages")), source);
        var answers = new HashMap<Integer, Map<QuestionId, Answer>>();
        var asked = new HashMap<QuestionId, Instant>();
        read(on, "SELECT number, question, is_yes, answered_by, at FROM record_entry"
                        + " WHERE source = ? AND question IS NOT NULL ORDER BY seq", row -> {
                    var question = question(row).orElseThrow();
                    asked.putIfAbsent(question, at(row, ""));
                    var by = row.getString("answered_by");
                    if (by != null) {
                        answers.computeIfAbsent(row.getInt("number"), number -> new HashMap<>()).put(question,
                                new Answer(row.getBoolean("is_yes"), new Identity(by, Identity.Kind.PERSON),
                                        at(row, "")));
                    }
                    return null;
                }, source);
        var marks = readMarks(on, "", source);
        List<Latest> newest;
        try (var entries = on.prepareStatement("SELECT *" + NEWEST_AND_REPORTED)) {
            newest = readLatest(entries, source);
        }
        var records = newest.stream()
                .map(latest -> new KnownRecord(latest.newest(), latest.reported(), latest.reportedAt(),
                        latest.newest().question().map(asked::get),
                        answers.getOrDefault(latest.newest().number(), Map.of()),
                        latest.reported().map(reported -> marks.get(reported.id())).orElse(List.of())))
                .toList();
        return new KnownSource(key, state.stream().findFirst(), records);
    }

    private record Latest(Noticed newest, Optional<Noticed> reported, Optional<Instant> reportedAt) {}

    private record Timed(Noticed entry, Instant at) {}

    private static List<Latest> readLatest(PreparedStatement entries, long source) throws SQLException {
        var latest = new LinkedHashMap<Integer, Latest>();
        for (var timed : read(entries, row -> new Timed(entry(row), at(row, "")), source)) {
            var entry = timed.entry();
            if (entry.report().isPresent()) {
                latest.put(entry.number(), new Latest(entry, Optional.of(entry), Optional.of(timed.at())));
            } else {
                var before = Optional.ofNullable(latest.get(entry.number()));
                latest.put(entry.number(), new Latest(entry, before.flatMap(Latest::reported),
                        before.flatMap(Latest::reportedAt)));
            }
        }
        return List.copyOf(latest.values());
    }

    /** The marks of the entries that {@link #readLatest} gives. */
    private static Map<EntryId, List<Mark>> readMarks(Connection on, String which, Object... values)
            throws SQLException {
        var marks = new HashMap<EntryId, List<Mark>>();
        read(on, "SELECT * FROM report_mark WHERE entry IN (SELECT id" + NEWEST_AND_REPORTED + ")" + which,
                row -> marks.computeIfAbsent(new EntryId(UUID.fromString(row.getString("entry"))),
                        entry -> new ArrayList<>()).add(new Mark(project(row), who(row, ""), at(row, ""))), values);
        return marks;
    }

    private static Noticed entry(ResultSet row) throws SQLException {
        return new Noticed(new EntryId(UUID.fromString(row.getString("id"))), row.getInt("number"),
                row.getString("file"), row.getString("revision"), row.getString("text"), row.getString("standings"),
                Optional.ofNullable(row.getString("report")).map(ReportKind::valueOf), question(row));
    }

    /** Empty for an entry that no answer of the owner added. */
    private static Optional<Boolean> yes(ResultSet row) throws SQLException {
        var yes = row.getBoolean("is_yes");
        return row.wasNull() ? Optional.empty() : Optional.of(yes);
    }

    private static Optional<QuestionId> question(ResultSet row) throws SQLException {
        return Optional.ofNullable(row.getString("question")).map(UUID::fromString).map(QuestionId::new);
    }

    private static Optional<ProjectId> project(ResultSet row) throws SQLException {
        return Optional.of(row.getString("project")).filter(project -> !project.equals(NO_PROJECT))
                .map(ProjectId::new);
    }

    private static Optional<Instant> time(ResultSet row, String column) throws SQLException {
        var millis = row.getLong(column);
        return row.wasNull() ? Optional.empty() : Optional.of(Instant.ofEpochMilli(millis));
    }
}
