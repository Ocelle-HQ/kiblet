// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteOpenMode;
import org.sqlite.jdbc4.JDBC4Connection;

/**
 * An open database file: one connection, and the lock that keeps a second server out. An access file is opened here
 * too, but let go at once.
 */
final class Database implements AutoCloseable {

    private static final int HEADER_LENGTH = 100;
    private static final String SQLITE_MARK = "SQLite format 3\0";
    private static final long WAIT_SECONDS = 10;
    private static final long PAUSE_MILLIS = 50;

    /**
     * The access files whose plain header this process has read. From then on it may have connections to them that
     * no lock of ours covers, and closing a second handle on the file would drop SQLite's locks for all of them.
     */
    private static final Set<Path> ACCESS_FILES = ConcurrentHashMap.newKeySet();

    /** Each kind of file has a mark of its own, so that none is taken for the other. */
    enum Kind {
        RULES(0x4B49424C, "database"),
        ACCESS(0x4B494241, "access file");

        private final int mark;
        private final String word;

        Kind(int mark, String word) {
            this.mark = mark;
            this.word = word;
        }
    }

    /**
     * The rollback journal and EXTRA are what survives a power cut. On macOS it also needs fullfsync, which does
     * nothing elsewhere. Even so, a power cut there can undo the newest change: SQLite deletes the journal and then
     * syncs the folder without emptying the cache of the disk. The first setting applies while the others wait.
     */
    private static final List<Setting> SETTINGS = List.of(
            new Setting("busy_timeout", "10000"),
            new Setting("journal_mode", "delete"),
            new Setting("synchronous", "3"),
            new Setting("fullfsync", "1"),
            new Setting("foreign_keys", "1"));

    /** SQLite takes no "?" in a PRAGMA, so the names and values are only the constants above. */
    private record Setting(String name, String value) {

        String change() {
            return "PRAGMA " + name + " = " + value;
        }

        String question() {
            return "PRAGMA " + name;
        }
    }

    private final Path path;
    private final Lock lock;
    private Connection connection;

    private Database(Path path, Lock lock) {
        this.path = path;
        this.lock = lock;
    }

    static Database open(Path given) {
        try {
            return open(given, new Files(), Layout.shipped(Layout.RULES), UnaryOperator.identity());
        } catch (IOException e) {
            throw new DatabaseRefused(given, e);
        }
    }

    /** The way in for tests. {@code wrap} gets every connection before its first statement. */
    static Database open(Path given, Files files, Layout layout, UnaryOperator<Connection> wrap) {
        try {
            var path = realPath(given);
            return start(path, lock(path, files), Kind.RULES, files, layout, wrap);
        } catch (IOException | SQLException e) {
            throw new DatabaseRefused(given, e);
        }
    }

    /**
     * Checks, makes or upgrades an access file and closes it again. The lock is held only meanwhile, and waited for,
     * so that a command can work beside a server. The clock is a parameter for tests.
     *
     * @return its real path
     */
    static Path prepareAccessFile(Path given, Files files, Layout layout, UnaryOperator<Connection> wrap,
            LongSupplier nanoTime) {
        try {
            var path = realPath(given);
            start(path, waitForLock(path, files, nanoTime), Kind.ACCESS, files, layout, wrap).close();
            return path;
        } catch (IOException | SQLException e) {
            throw new DatabaseRefused(given, e);
        }
    }

    private static Database start(Path path, Lock lock, Kind kind, Files files, Layout layout,
            UnaryOperator<Connection> wrap) throws IOException, SQLException {
        var database = new Database(path, lock);
        try {
            database.start(kind, files, layout, wrap);
            return database;
        } catch (IOException | SQLException | RuntimeException e) {
            closeAfter(e, database);
            throw e;
        }
    }

    private void start(Kind kind, Files files, Layout layout, UnaryOperator<Connection> wrap)
            throws IOException, SQLException {
        refuseLeftOvers(path);
        if (!Files.exists(path)) {
            create(path, files, layout, wrap);
        }
        if (!ACCESS_FILES.contains(path)) {
            checkHeader(path, kind, layout.newest());
        }
        if (kind == Kind.ACCESS) {
            ACCESS_FILES.add(path);
        }
        connection = connect(path, wrap);
        checkMark(connection, path, kind);
        layout.upgrade(connection, layoutNumber(connection, path, kind, layout.newest()));
        files.end();
    }

    Connection connection() {
        return connection;
    }

    @Override
    public void close() throws IOException, SQLException {
        try (lock) {
            if (connection != null) {
                connection.close();
            }
        }
    }

    /** Step 1. The one real name of the database, which may not exist yet. */
    static Path realPath(Path given) throws IOException {
        if (!java.nio.file.Files.exists(given)) {
            if (java.nio.file.Files.isSymbolicLink(given)) {
                throw new DatabaseRefused(given
                        + ": this is a symbolic link to nothing. A database needs one real name.");
            }
            var folder = given.toAbsolutePath().getParent();
            if (!java.nio.file.Files.isDirectory(folder)) {
                throw new DatabaseRefused(given + ": there is no folder " + folder + ". Make it first.");
            }
            return folder.toRealPath().resolve(given.getFileName());
        }
        var path = given.toRealPath();
        if (!java.nio.file.Files.isRegularFile(path)) {
            throw new DatabaseRefused(path + ": this is a folder or something else that is not a file.");
        }
        refuseSecondName(path);
        return path;
    }

    /** Under two names a database would have two locks. */
    static void refuseSecondName(Path path) throws IOException {
        if (path.getFileSystem().supportedFileAttributeViews().contains("unix")
                && (int) java.nio.file.Files.getAttribute(path, "unix:nlink") > 1) {
            throw new DatabaseRefused(path
                    + ": this file has a second name, a hard link. A database needs one real name.");
        }
    }

    /** Whether this process has the database open or restores it, or may have it open as an access file. */
    static boolean isHeldHere(Path database) {
        return Lock.HELD.contains(database) || ACCESS_FILES.contains(database);
    }

    /** Step 2. Keeps every other server and restore away from this database until it is closed. */
    static Lock lock(Path database, Files files) throws IOException {
        return tryLock(database, files).orElseThrow(() -> new DatabaseRefused(database
                + ": another Kiblet server or a restore is using this database. Stop that server, or wait for the "
                + "restore."));
    }

    private static Lock waitForLock(Path file, Files files, LongSupplier nanoTime) throws IOException {
        var begin = nanoTime.getAsLong();
        while (true) {
            var lock = tryLock(file, files);
            if (lock.isPresent()) {
                return lock.get();
            }
            if (nanoTime.getAsLong() - begin >= TimeUnit.SECONDS.toNanos(WAIT_SECONDS)) {
                throw new DatabaseRefused(file + ": this file was in use for " + WAIT_SECONDS + " seconds. Either "
                        + "another Kiblet server or command is opening it, then try again; or it is the database of a "
                        + "running server, then name another file.");
            }
            try {
                Thread.sleep(PAUSE_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new DatabaseRefused(file, e);
            }
        }
    }

    /** Nothing if this process or another one has it. */
    private static Optional<Lock> tryLock(Path database, Files files) throws IOException {
        if (!Lock.HELD.add(database)) {
            return Optional.empty();
        }
        var lock = new Lock(database);
        try {
            if (lock.take(files)) {
                return Optional.of(lock);
            }
            lock.close();
            return Optional.empty();
        } catch (IOException | RuntimeException e) {
            closeAfter(e, lock);
            throw e;
        }
    }

    /**
     * The lock is on a file of its own: closing any second handle on the database file would drop SQLite's
     * locks. The lock file is never deleted, or two servers could each lock their own.
     */
    static final class Lock implements AutoCloseable {

        /** A second handle on the lock file, closed again, would free the lock. So this process asks here first. */
        private static final Set<Path> HELD = ConcurrentHashMap.newKeySet();

        private final Path database;
        private FileChannel channel;
        private boolean closed;

        private Lock(Path database) {
            this.database = database;
        }

        private boolean take(Files files) throws IOException {
            var file = beside(database, ".lock");
            try {
                files.make(file);
            } catch (FileAlreadyExistsException e) {
                // From an earlier start.
            }
            channel = FileChannel.open(file, StandardOpenOption.WRITE);
            return channel.tryLock() != null;
        }

        @Override
        public void close() throws IOException {
            if (closed) {
                // Since then the database may have been opened again.
                return;
            }
            closed = true;
            try {
                if (channel != null) {
                    channel.close();
                }
            } finally {
                HELD.remove(database);
            }
        }
    }

    /** Step 3. SQLite would use these files, and could destroy data with them. */
    static void refuseLeftOvers(Path database) {
        if (!Files.exists(database)) {
            var found = existing(database, "-journal", "-wal", "-shm");
            if (!found.isEmpty()) {
                throw new DatabaseRefused(names(found) + ": left over from the database that was at " + database
                        + ". Put that database back beside them, or move them away.");
            }
        } else {
            var found = existing(database, "-wal", "-shm");
            if (!found.isEmpty()) {
                throw new DatabaseRefused(names(found) + ": Kiblet never makes such a file. It may hold changes that "
                        + "another program made to " + database + ", so keep it. Kiblet does not start beside it.");
            }
        }
    }

    /** The files beside the database, with one of these endings, that exist. */
    static List<Path> existing(Path database, String... endings) {
        return Arrays.stream(endings).map(ending -> beside(database, ending)).filter(Files::exists).toList();
    }

    static Path beside(Path database, String ending) {
        return database.resolveSibling(database.getFileName() + ending);
    }

    static String names(List<Path> files) {
        return files.stream().map(Path::toString).collect(Collectors.joining(", "));
    }

    private static void create(Path database, Files files, Layout layout, UnaryOperator<Connection> wrap)
            throws IOException, SQLException {
        var unfinished = makeUnfinished(database, files);
        try (var connection = connect(unfinished, wrap)) {
            layout.upgrade(connection, 0);
        }
        giveName(unfinished, database, files);
    }

    /** An empty private file in which a new database is built, under the lock. */
    static Path makeUnfinished(Path database, Files files) throws IOException {
        var unfinished = beside(database, ".new");
        files.delete(unfinished);
        files.delete(beside(database, ".new-journal"));
        files.make(unfinished);
        return unfinished;
    }

    /** Gives a finished and closed database its name, under the lock. */
    static void giveName(Path finished, Path database, Files files) throws IOException {
        files.sync(finished);
        if (Files.exists(database)) {
            throw new DatabaseRefused(database + ": something else made this file just now. It was left as it is.");
        }
        refuseLeftOvers(database);
        files.move(finished, database);
        files.syncFolder(database.getParent());
    }

    /** Step 4. Reads plain bytes, so that a file that is not ours is refused before SQLite touches it. */
    static void checkHeader(Path database, Kind kind, int newest) throws IOException {
        byte[] bytes;
        try (var in = java.nio.file.Files.newInputStream(database)) {
            bytes = in.readNBytes(HEADER_LENGTH);
        }
        var header = ByteBuffer.wrap(bytes);
        if (bytes.length < HEADER_LENGTH
                || !new String(bytes, 0, SQLITE_MARK.length(), StandardCharsets.ISO_8859_1).equals(SQLITE_MARK)
                || header.getInt(68) != kind.mark) {
            throw notKiblet(database, kind);
        }
        if (header.getShort(18) != 0x0101) {
            throw new DatabaseRefused(database + ": another program switched this " + kind.word
                    + " to a write-ahead log, which Kiblet does not use. It was left as it is.");
        }
        checkNumber(database, kind, header.getInt(60), newest);
    }

    private static void checkNumber(Path database, Kind kind, int number, int newest) {
        if (number < 1) {
            throw notKiblet(database, kind);
        }
        if (number > newest) {
            throw new DatabaseRefused(database + ": this " + kind.word + " has layout " + number
                    + ", and this Kiblet knows only up to " + newest + ". Use a newer Kiblet.");
        }
    }

    private static DatabaseRefused notKiblet(Path database, Kind kind) {
        return new DatabaseRefused(database + ": this is not a Kiblet " + kind.word + ". It was left as it is.");
    }

    /** Step 5. The only place that opens a connection. */
    static Connection connect(Path file, UnaryOperator<Connection> wrap) throws SQLException {
        var config = new SQLiteConfig();
        config.resetOpenMode(SQLiteOpenMode.CREATE);
        // As a URI: the driver looks for settings behind a question mark in a plain path.
        var connection = wrap.apply(
                new JDBC4Connection("jdbc:sqlite:", file.toUri().toString(), config.toProperties()));
        try {
            for (var setting : SETTINGS) {
                set(connection, setting);
            }
            return connection;
        } catch (SQLException e) {
            closeAfter(e, connection);
            throw e;
        }
    }

    private static void set(Connection connection, Setting setting) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.executeUpdate(setting.change());
        }
        var value = ask(connection, setting.question());
        if (!setting.value().equals(value)) {
            throw new SQLException("the setting " + setting.name() + " is " + value + " and not " + setting.value());
        }
    }

    /** For a file whose plain header must not be read again. */
    static void checkMark(Connection connection, Path database, Kind kind) throws SQLException {
        if (Integer.parseInt(ask(connection, "PRAGMA application_id")) != kind.mark) {
            throw notKiblet(database, kind);
        }
    }

    /** Step 6. Read through SQLite: opening may have rolled back a killed upgrade, and the header with it. */
    static int layoutNumber(Connection connection, Path database, Kind kind, int newest) throws SQLException {
        var number = Integer.parseInt(ask(connection, "PRAGMA user_version"));
        checkNumber(database, kind, number, newest);
        return number;
    }

    private static String ask(Connection connection, String pragma) throws SQLException {
        try (var statement = connection.createStatement(); var row = statement.executeQuery(pragma)) {
            return row.getString(1);
        }
    }

    private static void closeAfter(Exception failure, AutoCloseable open) {
        try {
            open.close();
        } catch (Exception e) {
            failure.addSuppressed(e);
        }
    }
}
