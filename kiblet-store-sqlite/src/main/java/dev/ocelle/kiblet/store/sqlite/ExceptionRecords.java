// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SqliteStore.at;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.insert;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.read;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.who;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Signed;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.store.sqlite.SqliteStore.Transaction;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What {@link SqliteStore} keeps about exceptions and drift: writes and reads it inside the transaction of a call. */
final class ExceptionRecords {

    /**
     * The newest entry that made the project public from private, also if it is private again now; 0 if there is none.
     * What was stored before it has a smaller {@code after_history}.
     */
    static final String BECAME_PUBLIC = """
            SELECT coalesce(max(e.seq), 0) FROM project_entry e
            WHERE e.project = ?1 AND e.is_public = 1 AND
                (SELECT p.is_public FROM project_entry p WHERE p.project = e.project AND p.seq < e.seq
                 ORDER BY p.seq DESC LIMIT 1) = 0""";

    /** Every column of a request but the long texts. */
    private static final String REQUESTS = """
            SELECT r.id, r.project, r.after_history, r.at, r.who, r.who_kind, r.version, r.work, r.place, r.digest,
                r.wrong, a.is_yes, a.at AS answered_at, a.who AS answered_who, w.at AS withdrawn_at,
                w.who AS withdrawn_who
            FROM exception_request r
            LEFT JOIN exception_answer a ON a.exception = r.id
            LEFT JOIN exception_withdrawal w ON w.exception = r.id
            """;

    private static final String TEXTS = "SELECT reason, side_effects, refutation FROM exception_request ";

    private ExceptionRecords() {}

    // Writing

    static void ask(Transaction transaction, ProjectId asker, Instant at, Identity by, ExceptionId request,
            DriftReport about, RequestTexts texts, String digest) {
        transaction.run(on -> {
            insert(on, "exception_request (id, project, after_history, at, who, who_kind, version, work, place, digest,"
                            + " wrong, reason, side_effects, refutation)",
                    text(request), asker.value(), lastEntry(on), at.toEpochMilli(), by.name(), by.kind().name(),
                    about.version().value().toString(), about.about().work(), about.about().place(), digest,
                    about.wrong(), texts.reason(), texts.sideEffects(), texts.refutation().orElse(null));
            return null;
        });
    }

    static void drift(Transaction transaction, ProjectId asker, Instant at, Identity by, DriftReport report,
            String digest) {
        transaction.run(on -> {
            insert(on, "drift_report (project, after_history, at, who, who_kind, version, work, place, digest, wrong)",
                    asker.value(), lastEntry(on), at.toEpochMilli(), by.name(), by.kind().name(),
                    report.version().value().toString(), report.about().work(), report.about().place(), digest,
                    report.wrong());
            return null;
        });
    }

    static void answer(Transaction transaction, ExceptionId request, Answer answer) {
        transaction.run(on -> {
            insert(on, "exception_answer (exception, is_yes, at, who)", text(request), answer.yes(),
                    answer.at().toEpochMilli(), answer.by().name());
            return null;
        });
    }

    static void withdraw(Transaction transaction, ExceptionId request, Signed withdrawn) {
        transaction.run(on -> {
            insert(on, "exception_withdrawal (exception, at, who)", text(request), withdrawn.at().toEpochMilli(),
                    withdrawn.by().name());
            return null;
        });
    }

    private static long lastEntry(Connection on) throws SQLException {
        return read(on, "SELECT coalesce(max(seq), 0) FROM history", row -> row.getLong(1)).getFirst();
    }

    private static String text(ExceptionId request) {
        return request.value().toString();
    }

    // Reading for a project: only its own rows, so that the time of a reply does not grow with those of others. The
    // answers of all projects share pages, which can still cost a project with 1,000 requests about 1 ms.

    static List<ExceptionRequest> requestsOf(Transaction transaction, ProjectId asker) {
        return transaction.run(on -> read(on, REQUESTS + """
                WHERE r.project = ?1 AND r.after_history >= ?2
                ORDER BY r.after_history DESC, r.seq DESC""", row -> request(row, false),
                asker.value(), becamePublic(on, asker)));
    }

    /** The index on {@code id} would also read a row of another project, and take longer than for no request. */
    static Optional<RequestTexts> textsOf(Transaction transaction, ProjectId asker, ExceptionId request) {
        return transaction.run(on -> read(on, TEXTS + """
                INDEXED BY exception_request_by_project
                WHERE project = ?1 AND after_history >= ?2 AND id = ?3""", ExceptionRecords::texts,
                asker.value(), becamePublic(on, asker), text(request))).stream().findFirst();
    }

    static boolean hasDrift(Transaction transaction, ProjectId asker, String digest) {
        return transaction.run(on -> !read(on, """
                SELECT 1 FROM drift_report WHERE project = ?1 AND digest = ?2 AND after_history >= ?3 LIMIT 1""",
                row -> true, asker.value(), digest, becamePublic(on, asker)).isEmpty());
    }

    private static long becamePublic(Connection on, ProjectId project) throws SQLException {
        return read(on, BECAME_PUBLIC, row -> row.getLong(1), project.value()).getFirst();
    }

    // Reading for the owner

    static List<ExceptionRequest> requests(Transaction transaction) {
        return transaction.run(on -> {
            var becamePublic = new HashMap<String, Long>();
            for (var project : read(on, "SELECT DISTINCT project FROM project_entry", row -> row.getString(1))) {
                becamePublic.put(project, becamePublic(on, new ProjectId(project)));
            }
            return read(on, REQUESTS + "ORDER BY r.seq DESC", row -> request(row,
                    row.getLong("after_history") < becamePublic.getOrDefault(row.getString("project"), 0L)));
        });
    }

    static Optional<RequestTexts> texts(Transaction transaction, ExceptionId request) {
        return transaction.run(on -> read(on, TEXTS + "WHERE id = ?1", ExceptionRecords::texts, text(request)))
                .stream().findFirst();
    }

    static List<StoredDrift> drift(Transaction transaction, Optional<ProjectId> project, Optional<Long> before,
            int most) {
        var where = new ArrayList<String>();
        var values = new ArrayList<Object>();
        project.ifPresent(id -> {
            where.add("project = ?");
            values.add(id.value());
        });
        before.ifPresent(number -> {
            where.add("seq < ?");
            values.add(number);
        });
        values.add(most);
        return transaction.run(on -> read(on, "SELECT * FROM drift_report"
                        + (where.isEmpty() ? "" : " WHERE " + String.join(" AND ", where))
                        + " ORDER BY seq DESC LIMIT ?",
                row -> new StoredDrift(row.getLong("seq"), new ProjectId(row.getString("project")), about(row),
                        who(row, ""), at(row, "")), values.toArray()));
    }

    // Rows

    private static ExceptionRequest request(ResultSet row, boolean fromBefore) throws SQLException {
        var about = about(row);
        Optional<Answer> answer = row.getString("answered_who") == null ? Optional.empty()
                : Optional.of(new Answer(row.getBoolean("is_yes"), person(row, "answered_"), at(row, "answered_")));
        Optional<Signed> withdrawn = row.getString("withdrawn_who") == null ? Optional.empty()
                : Optional.of(new Signed(person(row, "withdrawn_"), at(row, "withdrawn_")));
        return new ExceptionRequest(new ExceptionId(UUID.fromString(row.getString("id"))),
                new ProjectId(row.getString("project")), about.version(), about.about(), about.wrong(), who(row, ""),
                at(row, ""), row.getString("digest"), answer, withdrawn, fromBefore);
    }

    private static DriftReport about(ResultSet row) throws SQLException {
        return new DriftReport(new VersionId(UUID.fromString(row.getString("version"))),
                new Case(row.getString("work"), row.getString("place")), row.getString("wrong"));
    }

    private static Identity person(ResultSet row, String prefix) throws SQLException {
        return new Identity(row.getString(prefix + "who"), Identity.Kind.PERSON);
    }

    private static RequestTexts texts(ResultSet row) throws SQLException {
        return new RequestTexts(row.getString("reason"), row.getString("side_effects"),
                Optional.ofNullable(row.getString("refutation")));
    }
}
