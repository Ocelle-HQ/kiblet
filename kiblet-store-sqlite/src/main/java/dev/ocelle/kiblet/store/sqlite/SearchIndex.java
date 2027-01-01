// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SqliteStore.read;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.search.Question;
import dev.ocelle.kiblet.core.search.Ranking;
import dev.ocelle.kiblet.core.search.Standing;
import dev.ocelle.kiblet.core.search.Words;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.store.sqlite.SqliteStore.Transaction;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The table {@code search}. Each word in it begins with the one who may find by it. So SQLite goes to the words of the
 * asker, and what is hidden from it costs no time. A bound on the row number would not do: SQLite reads the rows of a
 * word first and drops them then.
 *
 * <p>A version whose entry is {@code seq} has up to three rows. An identifier of a project has no {@code _}.
 * <ul>
 * <li>{@code 3 * seq}: all its words as {@code o_word} for the owner. If a project proposed it for itself or for all
 *     projects, also as {@code a_project_word}, and if that project was public also as {@code b_project_since_word},
 *     where {@code since} is the entry that had made it public. This row stays.
 * <li>{@code 3 * seq + 1}: while it is in force, the words of the text and the reason as {@code y_reach_word}.
 *     {@code reach} is empty for all projects.
 * <li>{@code 3 * seq + 2}: the same as {@code p_reach_word}, while it is in force and allowed in public.
 * </ul>
 */
final class SearchIndex {

    private static final int ROWS = 3;
    private static final int ROW_GIVEN = 1;
    private static final int ROW_GIVEN_IN_PUBLIC = 2;

    private static final String OWNER = "o_";

    /** The entries that have a word, as one text: a common word has thousands. */
    static final String MATCH = "SELECT group_concat(rowid / " + ROWS + ") FROM search WHERE search MATCH ?1";
    /** The rules of the entries in ?1. CROSS JOIN: SQLite looks for each of them and for no other. */
    static final String RULES_OF_ENTRIES = "SELECT seq, rule FROM json_each(?1)"
            + " CROSS JOIN proposal INDEXED BY proposal_by_seq ON seq = value";

    /** The states that the versions of the rules in ?1 have, for the owner. */
    static final String STATES = "SELECT DISTINCT rule, " + Proposals.STATE + " AS state FROM json_each(?1)"
            + " CROSS JOIN proposal INDEXED BY proposal_by_rule ON rule = value";

    /** One version, and who may find it. {@code asker}: the project that proposed it. */
    private record Stored(String version, Optional<String> asker, String reach, Set<String> words) {}

    private SearchIndex() {}

    // Writing

    /** After the other rows of the act: this reads from them. */
    static void write(Connection on, long seq, Act act) throws SQLException {
        if (act instanceof Act.Proposed) {
            addProposed(on, seq);
        }
        // The effects come in any order. The crash tests need the same statements each time.
        for (var effect : act.effects()) {
            if (effect.state() != State.IN_FORCE && effect.state() != State.WAITING) {
                var ended = seqOf(on, effect.version());
                remove(on, ended, ROW_GIVEN);
                remove(on, ended, ROW_GIVEN_IN_PUBLIC);
            }
        }
        for (var effect : act.effects()) {
            if (effect.state() == State.IN_FORCE) {
                addGiven(on, seqOf(on, effect.version()), ROW_GIVEN);
            }
        }
        if (act instanceof Act.AllowedInPublic(var version)) {
            addGiven(on, seqOf(on, version), ROW_GIVEN_IN_PUBLIC);
        }
        writeNow(on);
        // Each write leaves a new part of the index, and a question looks for each word in every part. This puts parts
        // together, about 16 pages at a time.
        SqliteStore.insert(on, "search (search, rank)", "merge", 16);
    }

    /** The rows that the acts would have given, for a table without rows. One version is in memory at a time. */
    static void fill(Connection on) throws SQLException {
        for (var seq : read(on, "SELECT seq FROM proposal ORDER BY seq", row -> row.getLong(1))) {
            addProposed(on, seq);
            read(on, """
                    SELECT (SELECT state FROM effect WHERE effect.version = proposal.version
                            ORDER BY effect.seq DESC LIMIT 1) = 'IN_FORCE' AS is_given,
                        EXISTS (SELECT 1 FROM public_permission WHERE public_permission.version = proposal.version)
                            AS in_public
                    FROM proposal WHERE seq = ?1""", row -> {
                if (row.getBoolean("is_given")) {
                    var inPublic = row.getBoolean("in_public");
                    addGiven(on, seq, ROW_GIVEN);
                    if (inPublic) {
                        addGiven(on, seq, ROW_GIVEN_IN_PUBLIC);
                    }
                }
                return seq;
            }, seq);
            writeNow(on);
        }
        SqliteStore.insert(on, "search (search)", "optimize");
    }

    /**
     * Else FTS5 writes at the commit, and after a full disk there it is not known whether the change was stored. The
     * filling does it too, so that a full disk shows in the same place.
     */
    private static void writeNow(Connection on) throws SQLException {
        try (var statement = on.createStatement()) {
            statement.executeUpdate("SAVEPOINT search");
            statement.executeUpdate("RELEASE search");
        }
    }

    private static void addProposed(Connection on, long seq) throws SQLException {
        var stored = stored(on, seq);
        var names = new ArrayList<>(List.of(OWNER));
        var asker = stored.asker().filter(project -> stored.reach().isEmpty() || stored.reach().equals(project));
        if (asker.isPresent()) {
            names.add(own(asker.get(), 0));
            var since = publicSince(on, asker.get(), seq);
            if (since > 0) {
                names.add(own(asker.get(), since));
            }
        }
        var words = new LinkedHashSet<>(stored.words());
        read(on, "SELECT word FROM version_search_word WHERE version = ?1", row -> row.getString(1), stored.version())
                .forEach(word -> words.addAll(Words.in(word)));
        add(on, ROWS * seq, names, words);
    }

    private static void addGiven(Connection on, long seq, int row) throws SQLException {
        var stored = stored(on, seq);
        add(on, ROWS * seq + row, List.of(given(stored.reach(), row == ROW_GIVEN_IN_PUBLIC)), stored.words());
    }

    private static void add(Connection on, long row, List<String> names, Set<String> words) throws SQLException {
        SqliteStore.insert(on, "search (rowid, words)", row, names.stream()
                .flatMap(name -> words.stream().map(word -> name + word)).collect(Collectors.joining(" ")));
    }

    private static void remove(Connection on, long seq, int row) throws SQLException {
        try (var statement = on.prepareStatement("DELETE FROM search WHERE rowid = ?1")) {
            statement.setLong(1, ROWS * seq + row);
            statement.executeUpdate();
        }
    }

    private static Stored stored(Connection on, long seq) throws SQLException {
        return read(on, """
                SELECT proposal.version, proposal.asker_project, proposal.reach, version.text, version.reason
                FROM proposal JOIN version ON version.id = proposal.version WHERE proposal.seq = ?1""", row -> {
            var words = new LinkedHashSet<>(Words.in(row.getString("text")));
            words.addAll(Words.in(row.getString("reason")));
            return new Stored(row.getString("version"), Optional.ofNullable(row.getString("asker_project")),
                    row.getString("reach"), words);
        }, seq).getFirst();
    }

    private static long seqOf(Connection on, VersionId version) throws SQLException {
        return read(on, "SELECT seq FROM proposal WHERE version = ?1", row -> row.getLong(1),
                version.value().toString()).getFirst();
    }

    /** The entry that had made the project public when {@code seq} was stored, or 0 if it was private. */
    private static long publicSince(Connection on, String project, long seq) throws SQLException {
        return read(on, """
                SELECT min(seq) FROM project_entry WHERE project = ?1 AND seq < ?2 AND seq >
                    (SELECT coalesce(max(seq), 0) FROM project_entry
                    WHERE project = ?1 AND seq < ?2 AND is_public = 0)""",
                row -> row.getLong(1), project, seq).getFirst();
    }

    // Asking

    /** {@code since}: the entry that made the asker public, or 0 if it is private. */
    static List<RuleId> alike(Transaction transaction, ProjectId asker, long since, Question question, RuleId without,
            int most) {
        var found = transaction.run(on ->
                found(on, names(on, asker, since), question.forAlike(), Optional.of(without)));
        return found.rules(Ranking.alike(question, found.last()::get, equal -> found.standings(transaction, equal,
                (on, rules) -> Proposals.standings(on, asker, since, rules)), most));
    }

    /** The names under which the asker looks for each word. */
    private static List<String> names(Connection on, ProjectId asker, long since) throws SQLException {
        var isPublic = since > 0;
        var names = new ArrayList<>(List.of(own(asker.value(), since)));
        for (var reach : List.of(asker.value(), "")) {
            // A private project may know of every yes for it or for all. A public one may not, so it always asks.
            if (isPublic || hadAYes(on, reach)) {
                names.add(given(reach, isPublic));
            }
        }
        return names;
    }

    private static boolean hadAYes(Connection on, String reach) throws SQLException {
        return !read(on, "SELECT 1 FROM approved_version WHERE reach = ?1 LIMIT 1", row -> true, reach).isEmpty();
    }

    static List<RuleId> find(Transaction transaction, Question question) {
        var found = transaction.run(on -> found(on, List.of(OWNER), question, Optional.empty()));
        return found.rules(Ranking.all(question, found.last()::get,
                equal -> found.standings(transaction, equal, SearchIndex::standings)));
    }

    private static Map<RuleId, Standing> standings(Connection on, String rules) throws SQLException {
        var states = new HashMap<RuleId, Set<State>>();
        read(on, STATES, row -> states.computeIfAbsent(new RuleId(UUID.fromString(row.getString("rule"))),
                _ -> EnumSet.noneOf(State.class)).add(State.valueOf(row.getString("state"))), rules);
        return states.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, rule -> Standing.forOwner(rule.getValue())));
    }

    /** One query, however many rules there are. {@code rules}: their identifiers as JSON. */
    private interface Standings {
        Map<RuleId, Standing> of(Connection on, String rules) throws SQLException;
    }

    /**
     * A common word is in thousands of rules, so here a number stands for each rule: one of its entries.
     *
     * @param last for each word the rules that have it, each with the entry of its last version that has it
     */
    private record Found(Map<Question.Word, Map<Long, Long>> last, Map<Long, RuleId> rules) {

        List<RuleId> rules(List<Long> numbers) {
            return numbers.stream().map(rules::get).toList();
        }

        Map<Long, Standing> standings(Transaction transaction, Set<Long> numbers, Standings read) {
            var identifiers = Proposals.json(numbers.stream().map(number -> rules.get(number).value().toString()));
            var ofRules = transaction.run(on -> read.of(on, identifiers));
            return numbers.stream().collect(Collectors.toMap(Function.identity(),
                    number -> ofRules.get(rules.get(number))));
        }
    }

    /** However much is found, one query asks for the rules of all of it. */
    private static Found found(Connection on, List<String> names, Question question, Optional<RuleId> without)
            throws SQLException {
        var entries = new HashMap<Question.Word, List<Long>>();
        var all = new HashSet<Long>();
        try (var statement = on.prepareStatement(MATCH)) {
            for (var word : question.words()) {
                var ofWord = new ArrayList<Long>();
                for (var name : names) {
                    addMatches(statement, name, word, ofWord);
                }
                entries.put(word, ofWord);
                all.addAll(ofWord);
            }
        }
        var rules = new HashMap<Long, RuleId>();
        var numbers = new HashMap<RuleId, Long>();
        var ruleOf = new HashMap<Long, Long>();
        read(on, RULES_OF_ENTRIES, row -> {
            var entry = row.getLong("seq");
            var rule = new RuleId(UUID.fromString(row.getString("rule")));
            rules.put(entry, rule);
            return ruleOf.put(entry, numbers.computeIfAbsent(rule, _ -> entry));
        }, all.toString());
        var last = new HashMap<Question.Word, Map<Long, Long>>();
        entries.forEach((word, ofWord) -> {
            var ofRules = new HashMap<Long, Long>();
            ofWord.forEach(entry -> ofRules.merge(ruleOf.get(entry), entry, Math::max));
            without.map(numbers::get).ifPresent(ofRules::remove);
            last.put(word, ofRules);
        });
        return new Found(last, rules);
    }

    /** A word has no quote, and in quotes nothing of it means anything to FTS5. */
    private static void addMatches(PreparedStatement statement, String name, Question.Word word, List<Long> to)
            throws SQLException {
        var found = read(statement, row -> row.getString(1),
                "\"" + name + word.text() + "\"" + (word.isBeginning() ? " *" : "")).getFirst();
        int from = 0;
        while (found != null && from < found.length()) {
            int comma = found.indexOf(',', from);
            int end = comma < 0 ? found.length() : comma;
            to.add(Long.parseLong(found, from, end, 10));
            from = end + 1;
        }
    }

    // Who may find by a word

    private static String own(String project, long since) {
        return since == 0 ? "a_" + project + "_" : "b_" + project + "_" + since + "_";
    }

    private static String given(String reach, boolean inPublic) {
        return (inPublic ? "p_" : "y_") + reach + "_";
    }
}
