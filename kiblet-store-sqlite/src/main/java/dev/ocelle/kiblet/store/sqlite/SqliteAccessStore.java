// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.Fingerprint;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.UnaryOperator;
import org.sqlite.SQLiteErrorCode;

/**
 * An access store in one SQLite file of its own. A server and a command can use the file at the same time: each call
 * has its own connection and one transaction, so it sees what others stored before, and nothing has to be closed or
 * repaired. What survives a crash is as for {@link SqliteStore}.
 */
public final class SqliteAccessStore implements AccessStore {

    private static final Duration EARLIER_KEPT = Duration.ofDays(90);

    private final Path file;
    private final int layoutNumber;
    private final UnaryOperator<Connection> wrap;

    /** For a file that is open already. */
    SqliteAccessStore(Path file, int layoutNumber, UnaryOperator<Connection> wrap) {
        this.file = file;
        this.layoutNumber = layoutNumber;
        this.wrap = wrap;
    }

    /**
     * Opens the access file, or makes it if there is none. Waits up to 10 seconds while another process opens it.
     *
     * @throws DatabaseRefused if it cannot be used
     */
    public static SqliteAccessStore open(Path file) {
        return open(file, new Files(), UnaryOperator.identity(), System::nanoTime);
    }

    /** The way in for tests. */
    static SqliteAccessStore open(Path given, Files files, UnaryOperator<Connection> wrap, LongSupplier nanoTime) {
        try {
            var layout = Layout.shipped(Layout.ACCESS);
            var file = Database.prepareAccessFile(given, files, layout, wrap, nanoTime);
            return new SqliteAccessStore(file, layout.newest(), wrap);
        } catch (IOException e) {
            throw new DatabaseRefused(given, e);
        }
    }

    // The account of the owner

    @Override
    public Optional<OwnerAccount> owner() {
        return ask("SELECT name, password_hash, password_set_at FROM owner", row -> new OwnerAccount(
                row.getString("name"), row.getString("password_hash"), at(row, "password_set_at")))
                .stream().findFirst();
    }

    @Override
    public boolean makeOwner(OwnerAccount account) {
        return change(on -> update(on, """
                INSERT INTO owner (id, name, password_hash, password_set_at) VALUES (1, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING""", account.name(), account.passwordHash(), account.passwordSetAt()) == 1);
    }

    @Override
    public boolean newPassword(String hash, Instant at) {
        return change(on -> {
            var isChanged = update(on, "UPDATE owner SET password_hash = ?, password_set_at = ?", hash, at) == 1;
            update(on, "DELETE FROM sign_in");
            return isChanged;
        });
    }

    // Sign-ins

    @Override
    public boolean addSignIn(SignIn signIn, String checkedHash) {
        return change(on -> {
            if (read(on, "SELECT id FROM owner WHERE password_hash = ?", row -> true, checkedHash).isEmpty()) {
                return false;
            }
            // Before anything is removed, so that a fingerprint which this call would forget is still taken.
            update(on, """
                    INSERT INTO sign_in (id, fingerprint, app, begins_at, ends_at, proven_at)
                    VALUES (?, ?, ?, ?, ?, ?)""", signIn.id(), signIn.fingerprint().value(), signIn.app(),
                    signIn.begin(), signIn.end(), signIn.provenAt().orElse(null));
            update(on, "INSERT INTO earlier_sign_in (id, fingerprint, begins_at) VALUES (?, ?, ?)", signIn.id(),
                    signIn.fingerprint().value(), signIn.begin());
            update(on, "DELETE FROM sign_in WHERE ends_at <= ? AND id <> ?", signIn.begin(), signIn.id());
            update(on, "DELETE FROM earlier_sign_in WHERE begins_at < ?", signIn.begin().minus(EARLIER_KEPT));
            return true;
        });
    }

    @Override
    public Optional<SignIn> signIn(Fingerprint fingerprint) {
        return readSignIns(" WHERE fingerprint = ?", fingerprint.value()).stream().findFirst();
    }

    @Override
    public List<SignIn> signIns() {
        return readSignIns("");
    }

    @Override
    public boolean prove(UUID signIn, Instant at, String checkedHash) {
        return change(on -> update(on, """
                UPDATE sign_in SET proven_at = ?
                WHERE id = ? AND EXISTS (SELECT 1 FROM owner WHERE password_hash = ?)""",
                at, signIn, checkedHash) == 1);
    }

    @Override
    public void endSignIn(UUID signIn) {
        change(on -> update(on, "DELETE FROM sign_in WHERE id = ?", signIn));
    }

    @Override
    public Optional<UUID> earlierSignIn(Fingerprint fingerprint) {
        return ask("SELECT id FROM earlier_sign_in WHERE fingerprint = ?", SqliteAccessStore::id, fingerprint.value())
                .stream().findFirst();
    }

    private List<SignIn> readSignIns(String which, Object... values) {
        return ask("SELECT id, fingerprint, app, begins_at, ends_at, proven_at FROM sign_in" + which,
                row -> new SignIn(id(row), fingerprint(row), row.getString("app"), at(row, "begins_at"),
                        at(row, "ends_at"), maybeAt(row, "proven_at")), values);
    }

    // Keys

    @Override
    public boolean addKey(AgentKey key, UUID signIn, Instant provenAfter) {
        return change(on -> update(on, """
                INSERT INTO agent_key (id, fingerprint, project, name, begins_at, ends_at, withdrawn_at)
                SELECT ?, ?, ?, ?, ?, ?, ?
                WHERE EXISTS (SELECT 1 FROM sign_in WHERE id = ? AND ends_at > ? AND proven_at > ?)""", key.id(),
                key.fingerprint().value(), key.project().value(), key.name(), key.begin(), key.end(),
                key.withdrawnAt().orElse(null), signIn, key.begin(), provenAfter) == 1);
    }

    @Override
    public Optional<AgentKey> key(Fingerprint fingerprint) {
        return readKeys("fingerprint", fingerprint.value()).stream().findFirst();
    }

    @Override
    public List<AgentKey> keys(ProjectId project) {
        return readKeys("project", project.value());
    }

    /** The first time of withdrawal stays. */
    @Override
    public boolean withdrawKey(ProjectId project, UUID key, Instant at) {
        return change(on -> update(on,
                "UPDATE agent_key SET withdrawn_at = coalesce(withdrawn_at, ?) WHERE project = ? AND id = ?",
                at, project.value(), key) == 1);
    }

    @Override
    public void withdrawKeys(ProjectId project, Instant at) {
        change(on -> update(on, "UPDATE agent_key SET withdrawn_at = coalesce(withdrawn_at, ?) WHERE project = ?",
                at, project.value()));
    }

    private List<AgentKey> readKeys(String column, String value) {
        return ask("SELECT id, fingerprint, project, name, begins_at, ends_at, withdrawn_at FROM agent_key WHERE "
                + column + " = ?", row -> new AgentKey(id(row), fingerprint(row),
                        new ProjectId(row.getString("project")), row.getString("name"), at(row, "begins_at"),
                        at(row, "ends_at"), maybeAt(row, "withdrawn_at")), value);
    }

    // One call

    private interface Work<T> {
        T on(Connection connection) throws SQLException;
    }

    private interface Column<T> {
        T of(ResultSet row) throws SQLException;
    }

    private <T> List<T> ask(String sql, Column<T> column, Object... values) {
        return call(false, on -> read(on, sql, column, values));
    }

    private <T> T change(Work<T> work) {
        return call(true, work);
    }

    /** Closing the connection rolls back what was not committed. */
    private <T> T call(boolean isChange, Work<T> work) {
        var commitBegan = false;
        try (var connection = Database.connect(file, wrap)) {
            // Not a plain BEGIN for a change: two that have both read could not both write.
            execute(connection, isChange ? "BEGIN IMMEDIATE" : "BEGIN");
            Database.checkMark(connection, file, Database.Kind.ACCESS);
            var number = Database.layoutNumber(connection, file, Database.Kind.ACCESS, layoutNumber);
            if (number != layoutNumber) {
                throw new SQLException("the layout is " + number + " and not " + layoutNumber);
            }
            var result = work.on(connection);
            commitBegan = isChange;
            execute(connection, isChange ? "COMMIT" : "ROLLBACK");
            return result;
        } catch (SQLException | RuntimeException e) {
            throw failed(commitBegan, e);
        }
    }

    private StoreFailed failed(boolean commitBegan, Exception cause) {
        // A busy commit has stored nothing.
        var isUnknown = commitBegan && !(cause instanceof SQLException sql
                && (sql.getErrorCode() & 0xFF) == SQLiteErrorCode.SQLITE_BUSY.code);
        return new StoreFailed(file + (isUnknown
                ? ": the access file failed, and it is not known whether the change was stored"
                : ": the access file failed; nothing was stored"), isUnknown, cause);
    }

    private static void execute(Connection on, String sql) throws SQLException {
        try (var statement = on.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static int update(Connection on, String sql, Object... values) throws SQLException {
        try (var statement = on.prepareStatement(sql)) {
            set(statement, values);
            return statement.executeUpdate();
        }
    }

    private static <T> List<T> read(Connection on, String sql, Column<T> column, Object... values)
            throws SQLException {
        try (var statement = on.prepareStatement(sql)) {
            set(statement, values);
            try (var rows = statement.executeQuery()) {
                var found = new ArrayList<T>();
                while (rows.next()) {
                    found.add(column.of(rows));
                }
                return found;
            }
        }
    }

    private static void set(PreparedStatement statement, Object... values) throws SQLException {
        for (var i = 0; i < values.length; i++) {
            statement.setObject(i + 1, switch (values[i]) {
                case Instant at -> at.toEpochMilli();
                case UUID id -> id.toString();
                case null, default -> values[i];
            });
        }
    }

    private static UUID id(ResultSet row) throws SQLException {
        return UUID.fromString(row.getString("id"));
    }

    private static Fingerprint fingerprint(ResultSet row) throws SQLException {
        return new Fingerprint(row.getString("fingerprint"));
    }

    private static Instant at(ResultSet row, String column) throws SQLException {
        return Instant.ofEpochMilli(row.getLong(column));
    }

    private static Optional<Instant> maybeAt(ResultSet row, String column) throws SQLException {
        return row.getString(column) == null ? Optional.empty() : Optional.of(at(row, column));
    }
}
