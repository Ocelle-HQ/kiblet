// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.PublicPermission;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.Signed;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.search.Question;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Effect;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.core.store.VisibleReport;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.sqlite.SQLiteErrorCode;

/**
 * A store in one SQLite file. A change that was confirmed survives a killed process and a power cut, with one
 * exception: on macOS a power cut just after the confirmation can undo the newest change, because SQLite does not
 * ask the disk to empty its cache after it deletes the journal.
 *
 * <p>One connection behind one lock serves questions and changes, so each of them sees one moment.
 */
public final class SqliteStore implements Store {

    private static final String COMES_FROM = "comes-from";
    private static final String REPLACES = "replaces";
    private static final String CONTRADICTS = "contradicts";

    private final Database database;
    private final Connection connection;
    private final ReentrantLock lock = new ReentrantLock();
    private boolean closed;
    private boolean givenUp;

    /** Opens the database, or makes it if there is none. Throws {@link DatabaseRefused} if it cannot be used. */
    public static SqliteStore open(Path database) {
        return new SqliteStore(Database.open(database));
    }

    SqliteStore(Database database) {
        this.database = database;
        this.connection = database.connection();
    }

    @Override
    public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
        return call(false, transaction -> question.apply(new ForProject(transaction, asker)));
    }

    @Override
    public <T> T ask(Owner asker, Function<OwnerView, T> question) {
        return call(false, transaction -> question.apply(new ForOwner(transaction, asker.person())));
    }

    @Override
    public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
        return call(true, transaction -> change.apply(new ForProject(transaction, asker)));
    }

    @Override
    public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
        return call(true, transaction -> change.apply(new ForOwner(transaction, asker.person())));
    }

    @Override
    public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
        return call(true, transaction -> change.apply(new SourceRecords.ForReader(transaction, reader)));
    }

    @Override
    public void close() {
        enter();
        try {
            if (!closed) {
                closed = true;
                database.close();
            }
        } catch (IOException | SQLException e) {
            throw new StoreFailed("the database could not be closed", false, e);
        } finally {
            lock.unlock();
        }
    }

    private void enter() {
        if (lock.isHeldByCurrentThread()) {
            throw new IllegalStateException("a call to the store from inside a call to the store");
        }
        lock.lock();
    }

    private <T> T call(boolean isChange, Function<Transaction, T> function) {
        enter();
        try {
            if (closed) {
                throw new IllegalStateException("the store is closed");
            }
            if (givenUp) {
                throw new StoreFailed("the database failed earlier. Restart Kiblet", false, null);
            }
            return inTransaction(isChange, function);
        } finally {
            lock.unlock();
        }
    }

    private <T> T inTransaction(boolean isChange, Function<Transaction, T> function) {
        var transaction = new Transaction(connection);
        T result;
        try {
            transaction.run(on -> execute(on, isChange ? "BEGIN IMMEDIATE" : "BEGIN"));
            result = function.apply(transaction);
            // The function may have caught a failure and gone on.
            transaction.throwIfFailed();
        } catch (Throwable thrown) {
            rollBack(false, transaction.failed == null ? thrown : transaction.failed);
            transaction.throwIfFailed();
            throw thrown;
        } finally {
            transaction.over = true;
        }
        if (isChange) {
            commit();
        } else {
            rollBack(false, null);
        }
        return result;
    }

    private void commit() {
        try {
            execute(connection, "COMMIT");
        } catch (SQLException e) {
            if ((e.getErrorCode() & 0xFF) != SQLiteErrorCode.SQLITE_BUSY.code) {
                throw giveUp(true, e);
            }
            // The transaction is still open. Left like this, a later commit would store it.
            rollBack(true, e);
            throw new StoreFailed("the database was busy for too long; nothing was stored", false, e);
        }
    }

    /** {@code first}: why it is rolled back, or null at the end of a question. */
    private void rollBack(boolean outcomeUnknown, Throwable first) {
        try {
            execute(connection, "ROLLBACK");
        } catch (SQLException e) {
            // After some failures, such as a full disk, SQLite has already rolled back.
            if (!e.getMessage().contains("no transaction is active")) {
                var failed = giveUp(outcomeUnknown, e);
                if (first != null) {
                    failed.addSuppressed(first);
                }
                throw failed;
            }
        }
    }

    private StoreFailed giveUp(boolean outcomeUnknown, SQLException cause) {
        givenUp = true;
        var failed = new StoreFailed(outcomeUnknown
                ? "the database failed, and it is not known whether the change was stored. Restart Kiblet"
                : "the database failed; nothing was stored. Restart Kiblet", outcomeUnknown, cause);
        try {
            connection.close();
        } catch (SQLException e) {
            failed.addSuppressed(e);
        }
        return failed;
    }

    interface Work<T> {
        T on(Connection connection) throws SQLException;
    }

    /**
     * What the views of one call use. After the first failure, nothing in this call reaches SQLite any more.
     * Only for the thread that made it: a statement of another one could run after the end of the transaction,
     * and would then be stored alone.
     */
    static final class Transaction {

        private final Connection connection;
        private final Thread thread = Thread.currentThread();
        /** What a project has read in this call, so that no long text is read twice. */
        final Map<VersionId, StoredVersion> read = new HashMap<>();
        private StoreFailed failed;
        private boolean over;

        private Transaction(Connection connection) {
            this.connection = connection;
        }

        <T> T run(Work<T> work) {
            if (Thread.currentThread() != thread || over) {
                throw new IllegalStateException("a view is used after its call or on another thread");
            }
            throwIfFailed();
            try {
                return work.on(connection);
            } catch (Throwable e) {
                // An Error too: the function may catch it and go on, and half an act must not be stored.
                throw fail(e);
            }
        }

        /**
         * Hands over the rows of a query one after the other and never holds them all. {@code each} runs outside of
         * {@link #run}: what it throws is no failure of the database.
         */
        <T> void forEach(String sql, Column<T> column, Consumer<T> each, Object... values) {
            try (var statement = run(on -> prepare(on, sql, values));
                    var rows = run(_ -> statement.executeQuery())) {
                while (run(_ -> rows.next())) {
                    each.accept(run(_ -> column.of(rows)));
                }
            } catch (SQLException e) {
                // From closing the query; everything else went through run.
                throw fail(e);
            }
        }

        private StoreFailed fail(Throwable cause) {
            failed = new StoreFailed("the database failed; nothing was stored", false, cause);
            return failed;
        }

        private void throwIfFailed() {
            if (failed != null) {
                throw failed;
            }
        }
    }

    private record ForProject(Transaction transaction, ProjectId asker) implements ProjectChanges {

        @Override
        public Optional<Project> project() {
            return transaction.run(on -> readProjectEntries(on, NEWEST_OF_PROJECT, asker.value())).values().stream()
                    .findFirst();
        }

        @Override
        public List<VisibleRule> approved() {
            return Proposals.approved(transaction, asker);
        }

        @Override
        public List<VisibleRule> waiting() {
            return Proposals.waiting(transaction, asker);
        }

        @Override
        public List<VisibleRule> settled(int most) {
            return Proposals.settled(transaction, asker, most);
        }

        @Override
        public Optional<VisibleRule> closedLike(String digest) {
            return Proposals.closedLike(transaction, asker, digest);
        }

        @Override
        public Optional<VisibleRule> rule(RuleId rule) {
            return Proposals.rule(transaction, asker, rule);
        }

        @Override
        public Optional<VisibleRule> version(VersionId version) {
            return Proposals.version(transaction, asker, version);
        }

        @Override
        public List<VisibleRule> alike(String question, RuleId without, int most) {
            return Proposals.alike(transaction, asker, Question.of(question), without, most);
        }

        @Override
        public void propose(Instant at, Identity by, Act.Proposed proposed) {
            write(transaction, new Entry(at, by, Optional.of(asker), proposed));
        }

        @Override
        public List<VisibleReport> reports() {
            return SourceRecords.reports(transaction, asker);
        }

        @Override
        public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
            return SourceRecords.report(transaction, among, report);
        }

        @Override
        public Map<SourceKey, Set<Integer>> refusedRecords() {
            return SourceRecords.refused(transaction, asker);
        }

        @Override
        public void dealtWith(Instant at, Identity by, EntryId report) {
            SourceRecords.mark(transaction, report, new Mark(Optional.of(asker), by, at));
        }

        @Override
        public List<ExceptionRequest> exceptions() {
            return ExceptionRecords.requestsOf(transaction, asker);
        }

        @Override
        public Optional<RequestTexts> texts(ExceptionId request) {
            return ExceptionRecords.textsOf(transaction, asker, request);
        }

        @Override
        public boolean hasDrift(String digest) {
            return ExceptionRecords.hasDrift(transaction, asker, digest);
        }

        @Override
        public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
                String digest) {
            ExceptionRecords.ask(transaction, asker, at, by, request, about, texts, digest);
        }

        @Override
        public void drift(Instant at, Identity by, DriftReport report, String digest) {
            ExceptionRecords.drift(transaction, asker, at, by, report, digest);
        }
    }

    private record ForOwner(Transaction transaction, Identity owner) implements OwnerChanges {

        @Override
        public List<Project> projects() {
            return transaction.run(SqliteStore::readProjects);
        }

        @Override
        public List<Rule> rules() {
            return transaction.run(on -> SqliteStore.rules(readVersions(on, AskedBy.OWNER, "", "")));
        }

        @Override
        public List<Rule> approved() {
            return Proposals.approved(transaction);
        }

        @Override
        public Optional<Rule> rule(RuleId rule) {
            return Proposals.rule(transaction, rule);
        }

        @Override
        public Optional<Rule> now(RuleId rule) {
            return Proposals.now(transaction, rule);
        }

        @Override
        public Optional<Rule> version(VersionId version) {
            return Proposals.version(transaction, version);
        }

        @Override
        public void waiting(Consumer<Rule> each) {
            Proposals.waiting(transaction, each);
        }

        @Override
        public List<RuleId> find(String question) {
            return SearchIndex.find(transaction, Question.of(question));
        }

        @Override
        public Optional<Noticed> newest(SourceKey source, int number) {
            return SourceRecords.newest(transaction, source, number);
        }

        @Override
        public MapView map(List<SourceKey> configured) {
            return new SqliteMap(transaction, configured);
        }

        @Override
        public Part since(List<SourceKey> configured, FeedPosition after, int most) {
            return new SqliteFeed(transaction, configured).since(after, most);
        }

        @Override
        public List<Entry> history() {
            return transaction.run(SqliteStore::readHistory);
        }

        @Override
        public void add(Instant at, Act act) {
            write(transaction, new Entry(at, owner, Optional.empty(), act));
        }

        @Override
        public List<KnownSource> sources() {
            return SourceRecords.sources(transaction);
        }

        @Override
        public void dealtWith(Instant at, EntryId report) {
            SourceRecords.mark(transaction, report, new Mark(Optional.empty(), owner, at));
        }

        @Override
        public void answer(Instant at, SourceKey source, Noticed now, boolean yes) {
            SourceRecords.answer(transaction, source, now, new Answer(yes, owner, at));
        }

        @Override
        public List<ExceptionRequest> exceptions() {
            return ExceptionRecords.requests(transaction);
        }

        @Override
        public Optional<RequestTexts> texts(ExceptionId request) {
            return ExceptionRecords.texts(transaction, request);
        }

        @Override
        public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
            return ExceptionRecords.drift(transaction, project, before, most);
        }

        @Override
        public void answer(Instant at, ExceptionId request, boolean yes) {
            ExceptionRecords.answer(transaction, request, new Answer(yes, owner, at));
        }

        @Override
        public void withdraw(Instant at, ExceptionId request) {
            ExceptionRecords.withdraw(transaction, request, new Signed(owner, at));
        }
    }

    // Writing

    private static void write(Transaction transaction, Entry entry) {
        transaction.run(on -> {
            var seq = nextSeq(on);
            var by = entry.by();
            insert(on, "history (seq, at, who, who_kind, asker_project, act)", seq, entry.at().toEpochMilli(),
                    by.name(), by.kind().name(), entry.project().map(ProjectId::value).orElse(null),
                    nameOf(entry.act()));
            switch (entry.act()) {
                case Act.ProjectMade(var project) -> insertProject(on, seq, project);
                case Act.ProjectChanged(var project) -> insertProject(on, seq, project);
                case Act.Proposed proposed -> insertVersion(on, seq, entry.project(), proposed);
                case Act.Approved approved -> insertAnswer(on, seq, approved.version(), true);
                case Act.Rejected(var version) -> insertAnswer(on, seq, version, false);
                case Act.Withdrawn _ -> { /* only effects */ }
                case Act.AllowedInPublic(var version) ->
                        insert(on, "public_permission (version, seq)", text(version), seq);
            }
            for (var effect : entry.act().effects()) {
                insert(on, "effect (version, seq, state)", text(effect.version()), seq, effect.state().name());
                transaction.read.remove(effect.version());
            }
            SearchIndex.write(on, seq, entry.act());
            return null;
        });
    }

    private static String nameOf(Act act) {
        return switch (act) {
            case Act.ProjectMade _ -> "project-made";
            case Act.ProjectChanged _ -> "project-changed";
            case Act.Proposed _ -> "proposed";
            case Act.Approved _ -> "approved";
            case Act.Rejected _ -> "rejected";
            case Act.Withdrawn _ -> "withdrawn";
            case Act.AllowedInPublic _ -> "allowed-in-public";
        };
    }

    private static long nextSeq(Connection on) throws SQLException {
        try (var statement = on.createStatement();
                var row = statement.executeQuery("SELECT coalesce(max(seq), 0) + 1 FROM history")) {
            return row.getLong(1);
        }
    }

    private static void insertProject(Connection on, long seq, Project project) throws SQLException {
        insert(on, "project_entry (seq, project, name, is_public)", seq, project.id().value(), project.name(),
                project.isPublic());
        for (var kind : project.kinds()) {
            insert(on, "project_kind (seq, kind)", seq, kind.value());
        }
    }

    private static void insertVersion(Connection on, long seq, Optional<ProjectId> asker, Act.Proposed proposed)
            throws SQLException {
        var id = text(proposed.version());
        var content = proposed.content();
        var reach = switch (content.reach()) {
            case Reach.AllProjects() -> null;
            case Reach.OneProject(var project) -> project.value();
        };
        insert(on, "version (id, rule, number, seq, text, reason, priority, reach_project)", id,
                proposed.rule().value().toString(), proposed.number(), seq, content.text(), content.reason(),
                content.priority().name(), reach);
        Proposals.insert(on, id, proposed.rule().value().toString(), proposed.number(), seq,
                asker.map(ProjectId::value).orElse(null), reach, content);
        for (var kind : content.kinds()) {
            insert(on, "version_kind (version, value)", id, kind.value());
        }
        for (var path : content.paths()) {
            insert(on, "version_path (version, value)", id, path);
        }
        try (var statement = on.prepareStatement(insertion("version_search_word (version, position, word)", 3))) {
            for (var index = 0; index < proposed.searchWords().size(); index++) {
                insert(statement, id, index + 1, proposed.searchWords().get(index));
            }
        }
        for (var item : proposed.madeFrom()) {
            Items.link(on, id, item);
        }
        var position = 0;
        for (var link : content.links()) {
            position++;
            switch (link) {
                case Link.ComesFrom(var text) -> insertLink(on, id, position, COMES_FROM, null, null, text);
                case Link.Replaces(var version, var part) ->
                        insertLink(on, id, position, REPLACES, null, text(version), part.orElse(null));
                case Link.Contradicts(var rule) ->
                        insertLink(on, id, position, CONTRADICTS, rule.value().toString(), null, null);
            }
        }
    }

    private static void insertLink(Connection on, String version, int position, String kind, String targetRule,
            String targetVersion, String text) throws SQLException {
        insert(on, "version_link (version, position, kind, target_rule, target_version, text)",
                version, position, kind, targetRule, targetVersion, text);
    }

    private static void insertAnswer(Connection on, long seq, VersionId version, boolean yes) throws SQLException {
        insert(on, "answer (version, seq, is_yes)", text(version), seq, yes);
    }

    static void insert(Connection on, String tableAndColumns, Object... values) throws SQLException {
        try (var statement = on.prepareStatement(insertion(tableAndColumns, values.length))) {
            insert(statement, values);
        }
    }

    private static void insert(PreparedStatement statement, Object... values) throws SQLException {
        for (var i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
        statement.executeUpdate();
    }

    /** The table and its columns are constants of our code. The values go through "?". */
    private static String insertion(String tableAndColumns, int values) {
        return "INSERT INTO " + tableAndColumns + " VALUES (" + "?, ".repeat(values - 1) + "?)";
    }

    private static int execute(Connection on, String sql) throws SQLException {
        try (var statement = on.createStatement()) {
            return statement.executeUpdate(sql);
        }
    }

    private static String text(VersionId version) {
        return version.value().toString();
    }

    // Reading. What the owner reads of all rules and of the history are a few queries over whole tables: a store holds
    // some thousand rules. What a project or the owner reads of some rules is in Proposals.

    private static final String NEWEST_OF_PROJECT =
            " WHERE seq = (SELECT max(seq) FROM project_entry WHERE project = ?1)";

    /** The entry that made the project public: the first one after it was last private. Null if it is private now. */
    private static final String MADE_PUBLIC = """
            SELECT min(seq) FROM project_entry WHERE project = ?1 AND seq >
                (SELECT coalesce(max(seq), 0) FROM project_entry WHERE project = ?1 AND is_public = 0)""";

    /** Of the versions in a table that the caller names. */
    static final String SEARCH_WORDS = "SELECT version, word FROM %s ORDER BY version, position";

    /**
     * Who asks for versions. A project gets neither their search words nor what they were made from nor who answered.
     * So these are not read for it, and what it does get takes no longer for them.
     */
    enum AskedBy { OWNER, PROJECT }

    record StoredVersion(long seq, RuleId rule, Version version) {}

    interface Column<T> {
        T of(ResultSet row) throws SQLException;
    }

    private static List<Project> readProjects(Connection on) throws SQLException {
        var newest = new LinkedHashMap<ProjectId, Project>();
        for (var project : readProjectEntries(on, "").values()) {
            newest.put(project.id(), project);
        }
        return List.copyOf(newest.values());
    }

    private static Map<Long, Project> readProjectEntries(Connection on, String which, Object... values)
            throws SQLException {
        var kinds = readGroups(on, "SELECT seq, kind FROM project_kind" + which,
                row -> new WorkKind(row.getString("kind")), values);
        var entries = new LinkedHashMap<Long, Project>();
        read(on, "SELECT seq, project, name, is_public FROM project_entry" + which + " ORDER BY seq",
                row -> entries.put(row.getLong("seq"), new Project(new ProjectId(row.getString("project")),
                        row.getString("name"), row.getBoolean("is_public"),
                        Set.copyOf(group(kinds, row.getString("seq"))))), values);
        return entries;
    }

    /** The proposals of a project are its own after this entry. 0 if all of them are: it is private. */
    static long readOwnSince(Connection on, ProjectId asker) throws SQLException {
        return read(on, MADE_PUBLIC, row -> row.getLong(1), asker.value()).getFirst();
    }

    private static boolean isByAsker(StoredVersion stored, ProjectId asker, long ownSince) {
        return stored.seq() > ownSince && stored.version().proposedFor().equals(Optional.of(asker));
    }

    static VisibleVersion visible(StoredVersion stored, ProjectId asker, long ownSince) {
        var version = stored.version();
        return new VisibleVersion(version.id(), version.number(), version.content(), version.state(),
                isByAsker(stored, asker, ownSince), version.publicPermission().isPresent());
    }

    static List<Rule> rules(List<StoredVersion> versions) {
        return byRule(versions).entrySet().stream()
                .map(rule -> new Rule(rule.getKey(), rule.getValue().stream().map(StoredVersion::version).toList()))
                .toList();
    }

    static Map<RuleId, List<StoredVersion>> byRule(List<StoredVersion> versions) {
        return versions.stream()
                .collect(Collectors.groupingBy(StoredVersion::rule, LinkedHashMap::new, Collectors.toList()));
    }

    /** {@code which} chooses the versions, and {@code whose} the kinds, paths and links of the same versions. */
    static List<StoredVersion> readVersions(Connection on, AskedBy askedBy, String which, String whose,
            Object... values) throws SQLException {
        return readVersions(on, askedBy, "version", which, new PartsOf(
                "SELECT version, value FROM version_kind" + whose,
                "SELECT version, value FROM version_path" + whose,
                "SELECT version, kind, target_rule, target_version, text FROM version_link" + whose
                        + " ORDER BY version, position",
                SEARCH_WORDS.formatted("version_search_word" + whose),
                Items.OF_VERSIONS.formatted("version_item" + Items.OF_LINKS + whose)), values);
    }

    /** The queries for what a version has several of. The first column of each is the id of the version. */
    record PartsOf(String kinds, String paths, String links, String searchWords, String items) {}

    /** {@code from} has the columns of the table version. */
    static List<StoredVersion> readVersions(Connection on, AskedBy askedBy, String from, String which, PartsOf parts,
            Object... values) throws SQLException {
        var kinds = readGroups(on, parts.kinds(), row -> new WorkKind(row.getString("value")), values);
        var paths = readGroups(on, parts.paths(), row -> row.getString("value"), values);
        var links = readGroups(on, parts.links(), SqliteStore::link, values);
        var searchWords = askedBy == AskedBy.PROJECT ? Map.<String, List<String>>of()
                : readGroups(on, parts.searchWords(), row -> row.getString("word"), values);
        var items = askedBy == AskedBy.PROJECT ? Map.<String, List<Item>>of()
                : readGroups(on, parts.items(), Items::item, values);
        var versions = read(on, """
                SELECT version.*, proposal.at, proposal.who, proposal.who_kind, proposal.asker_project,
                    (SELECT state FROM effect WHERE effect.version = version.id ORDER BY seq DESC LIMIT 1) AS state,
                    answer.is_yes, answered.at AS answered_at, answered.who AS answered_who,
                    answered.who_kind AS answered_who_kind,
                    allowed.at AS allowed_at, allowed.who AS allowed_who, allowed.who_kind AS allowed_who_kind
                FROM\s""" + from + """
                \sJOIN history AS proposal ON proposal.seq = version.seq
                LEFT JOIN answer ON answer.version = version.id"""
                + (askedBy == AskedBy.PROJECT ? " AND FALSE" : "") + """
                \sLEFT JOIN history AS answered ON answered.seq = answer.seq
                LEFT JOIN public_permission ON public_permission.version = version.id
                LEFT JOIN history AS allowed ON allowed.seq = public_permission.seq""" + which, row -> {
            var id = row.getString("id");
            var reach = Optional.ofNullable(row.getString("reach_project")).map(ProjectId::new)
                    .<Reach>map(Reach.OneProject::new).orElseGet(Reach.AllProjects::new);
            var content = new Content(row.getString("text"), row.getString("reason"),
                    Priority.valueOf(row.getString("priority")), reach,
                    Set.copyOf(group(kinds, id)), Set.copyOf(group(paths, id)), group(links, id));
            Optional<Answer> answer = row.getString("answered_who") == null ? Optional.empty()
                    : Optional.of(new Answer(row.getBoolean("is_yes"), who(row, "answered_"), at(row, "answered_")));
            Optional<PublicPermission> permission = row.getString("allowed_who") == null ? Optional.empty()
                    : Optional.of(new PublicPermission(who(row, "allowed_"), at(row, "allowed_")));
            var version = new Version(version(id), row.getInt("number"), content, who(row, ""), at(row, ""),
                    askerProject(row), State.valueOf(row.getString("state")), answer, permission,
                    group(searchWords, id), group(items, id));
            return new StoredVersion(row.getLong("seq"), new RuleId(UUID.fromString(row.getString("rule"))), version);
        }, values);
        // Not by SQLite, which would copy every text once more to put the rows in order.
        versions.sort(Comparator.comparingLong(StoredVersion::seq));
        return versions;
    }

    private static Link link(ResultSet row) throws SQLException {
        var kind = row.getString("kind");
        var text = row.getString("text");
        return switch (kind) {
            case COMES_FROM -> new Link.ComesFrom(text);
            case REPLACES -> new Link.Replaces(version(row.getString("target_version")), Optional.ofNullable(text));
            case CONTRADICTS -> new Link.Contradicts(new RuleId(UUID.fromString(row.getString("target_rule"))));
            default -> throw new SQLException("unknown kind of link: " + kind);
        };
    }

    private static List<Entry> readHistory(Connection on) throws SQLException {
        var projects = readProjectEntries(on, "");
        var proposals = new HashMap<Long, StoredVersion>();
        readVersions(on, AskedBy.OWNER, "", "").forEach(stored -> proposals.put(stored.seq(), stored));
        var effects = readGroups(on, "SELECT seq, version, state FROM effect",
                row -> new Effect(versionIn(row), State.valueOf(row.getString("state"))));
        var allowed = readGroups(on, "SELECT seq, version FROM public_permission",
                SqliteStore::versionIn);
        return read(on, "SELECT seq, at, who, who_kind, asker_project, act FROM history ORDER BY seq", row -> {
            var seq = row.getLong("seq");
            var own = group(effects, row.getString("seq"));
            var name = row.getString("act");
            var act = switch (name) {
                case "project-made" -> new Act.ProjectMade(projects.get(seq));
                case "project-changed" -> new Act.ProjectChanged(projects.get(seq));
                case "proposed" -> {
                    var stored = proposals.get(seq);
                    var version = stored.version();
                    yield new Act.Proposed(stored.rule(), version.id(), version.number(), version.content(),
                            with(own, State.OUTDATED).stream().findFirst(), version.searchWords(),
                            version.madeFrom());
                }
                case "approved" -> new Act.Approved(only(with(own, State.IN_FORCE)), with(own, State.REPLACED),
                        with(own, State.OUTDATED));
                case "rejected" -> new Act.Rejected(only(with(own, State.REJECTED)));
                case "withdrawn" -> new Act.Withdrawn(only(with(own, State.WITHDRAWN)),
                        with(own, State.OUTDATED).stream().findFirst());
                case "allowed-in-public" -> new Act.AllowedInPublic(group(allowed, row.getString("seq")).getFirst());
                default -> throw new SQLException("unknown act: " + name);
            };
            return new Entry(at(row, ""), who(row, ""), askerProject(row), act);
        });
    }

    private static Set<VersionId> with(List<Effect> effects, State state) {
        return effects.stream().filter(effect -> effect.state() == state).map(Effect::version)
                .collect(Collectors.toSet());
    }

    private static VersionId only(Set<VersionId> versions) {
        return versions.iterator().next();
    }

    private static VersionId version(String id) {
        return new VersionId(UUID.fromString(id));
    }

    private static VersionId versionIn(ResultSet row) throws SQLException {
        return version(row.getString("version"));
    }

    static Identity who(ResultSet row, String prefix) throws SQLException {
        return new Identity(row.getString(prefix + "who"), Identity.Kind.valueOf(row.getString(prefix + "who_kind")));
    }

    static Instant at(ResultSet row, String prefix) throws SQLException {
        return Instant.ofEpochMilli(row.getLong(prefix + "at"));
    }

    private static Optional<ProjectId> askerProject(ResultSet row) throws SQLException {
        return Optional.ofNullable(row.getString("asker_project")).map(ProjectId::new);
    }

    static <T> List<T> read(Connection on, String sql, Column<T> column, Object... values)
            throws SQLException {
        try (var statement = on.prepareStatement(sql)) {
            return read(statement, column, values);
        }
    }

    /** For a query that is asked many times: SQLite reads its text once. */
    static <T> List<T> read(PreparedStatement statement, Column<T> column, Object... values) throws SQLException {
        set(statement, values);
        try (var rows = statement.executeQuery()) {
            var found = new ArrayList<T>();
            while (rows.next()) {
                found.add(column.of(rows));
            }
            return found;
        }
    }

    private static void set(PreparedStatement statement, Object... values) throws SQLException {
        for (var i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
    }

    static PreparedStatement prepare(Connection on, String sql, Object... values) throws SQLException {
        var statement = on.prepareStatement(sql);
        try {
            set(statement, values);
            return statement;
        } catch (SQLException | RuntimeException e) {
            statement.close();
            throw e;
        }
    }

    /** The values of all rows, by the text of the first column. */
    static <T> Map<String, List<T>> readGroups(Connection on, String sql, Column<T> column, Object... values)
            throws SQLException {
        var groups = new HashMap<String, List<T>>();
        read(on, sql, row -> groups.computeIfAbsent(row.getString(1), key -> new ArrayList<>()).add(column.of(row)),
                values);
        return groups;
    }

    private static <T> List<T> group(Map<String, List<T>> groups, String key) {
        return groups.getOrDefault(key, List.of());
    }
}
