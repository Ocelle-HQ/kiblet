// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

/** The numbered changes of the database layout, each in a file of its own. They only go forward. */
final class Layout {

    /** Gives the text of a layout file. */
    interface Source {
        String read(String file) throws IOException;
    }

    private static final System.Logger LOG = System.getLogger(Layout.class.getName());

    /** The folders of the layout files, one for each kind of file. */
    static final String RULES = "layout";
    static final String ACCESS = "access-layout";

    /** The file whose tables need the digest of the core, which SQL cannot make. */
    private static final String PROPOSALS = "0004-proposals.sql";
    /** The file whose table needs the words of the core. */
    private static final String SEARCH = "0005-search.sql";
    /** The file whose tables need the identifiers of the core and its rule about reports. */
    private static final String ORIGIN = "0006-origin.sql";

    private final List<String> files;
    private final Source source;

    Layout(List<String> files, Source source) {
        for (var i = 0; i < files.size(); i++) {
            if (!files.get(i).matches(String.format(Locale.ROOT, "%04d-[a-z0-9-]+\\.sql", i + 1))) {
                throw new IllegalArgumentException(
                        "layout files are named 0001-name.sql, 0002-name.sql and so on, each number once: " + files);
            }
        }
        this.files = List.copyOf(files);
        this.source = source;
    }

    /** The layout of this Kiblet. The build writes the list of files. */
    static Layout shipped(String folder) throws IOException {
        return new Layout(resource(folder + "/files.txt").lines().toList(), file -> resource(folder + "/" + file));
    }

    int newest() {
        return files.size();
    }

    /**
     * Applies what is missing. If it fails, the caller closes the connection, which rolls back. A file can add tables
     * and columns. It cannot rebuild a table that others refer to: foreign keys stay on inside a transaction.
     */
    void upgrade(Connection connection, int from) throws IOException, SQLException {
        // A new database has no layout yet, and its making takes no time.
        if (from > 0 && from < newest()) {
            LOG.log(System.Logger.Level.INFO, "An older database is changed from layout " + from + " to layout "
                    + newest() + ". This can take minutes. Do not stop Kiblet; it answers when this is done.");
        }
        for (var number = from + 1; number <= newest(); number++) {
            var file = files.get(number - 1);
            var script = source.read(file);
            try (var statement = connection.createStatement()) {
                statement.executeUpdate("BEGIN IMMEDIATE");
                // Not execute, which runs only the first statement of a script.
                statement.executeUpdate(script);
                switch (file) {
                    case PROPOSALS -> Proposals.fill(connection);
                    case SEARCH -> SearchIndex.fill(connection);
                    case ORIGIN -> {
                        Items.fill(connection);
                        Offers.fill(connection);
                    }
                    default -> { /* SQL alone */ }
                }
                statement.executeUpdate("PRAGMA user_version = " + number);
                statement.executeUpdate("COMMIT");
            }
        }
    }

    private static String resource(String name) throws IOException {
        try (var in = Layout.class.getResourceAsStream(name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
