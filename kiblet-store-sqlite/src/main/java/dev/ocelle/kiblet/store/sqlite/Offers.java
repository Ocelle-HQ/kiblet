// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SqliteStore.insert;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.read;

import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.store.Noticed;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Whether the last report of a record may be named: the table {@code record_offer}. The rule is that of the core. Its
 * answer is kept with each entry, so that no question of a project reads standings for it.
 */
final class Offers {

    private static final String LAST_REPORTED = """
            SELECT standings FROM record_entry WHERE seq = (
                SELECT max(seq) FROM record_entry INDEXED BY record_entry_with_report
                 WHERE source = ? AND number = ? AND report IS NOT NULL)""";

    /** The last entry of each record that has a report, and the last one with a report. All of it is in indexes. */
    static final String RECORDS = """
            SELECT (SELECT max(n.seq) FROM record_entry AS n INDEXED BY record_entry_by_record
                     WHERE n.source = r.source AND n.number = r.number) AS newest, max(r.seq) AS reported
              FROM record_entry AS r INDEXED BY record_entry_with_report
             WHERE r.report IS NOT NULL GROUP BY r.source, r.number ORDER BY newest""";

    private record Ends(long newest, long reported) {}

    private record Says(String id, String standings) {}

    private Offers() {}

    /** With each entry, after it is stored. A record without a report has nothing to offer. */
    static void add(Connection on, long source, Noticed entry) throws SQLException {
        var reported = entry.report().isPresent() ? entry.standings()
                : read(on, LAST_REPORTED, row -> row.getString("standings"), source, entry.number()).stream()
                        .findFirst().orElse(null);
        if (reported != null) {
            add(on, entry.id().value().toString(), reported, entry.standings());
        }
    }

    private static void add(Connection on, String entry, String reported, String newest) throws SQLException {
        insert(on, "record_offer (entry, may_be_named)", entry, Offer.holds(reported, newest));
    }

    /** For the records that came before there was this table. It holds the standings of one record at a time. */
    static void fill(Connection on) throws SQLException {
        var records = read(on, RECORDS, row -> new Ends(row.getLong("newest"), row.getLong("reported")));
        try (var entry = on.prepareStatement("SELECT id, standings FROM record_entry WHERE seq = ?")) {
            for (var record : records) {
                var newest = read(entry, Offers::says, record.newest()).getFirst();
                var reported = record.reported() == record.newest() ? newest
                        : read(entry, Offers::says, record.reported()).getFirst();
                add(on, newest.id(), reported.standings(), newest.standings());
            }
        }
    }

    private static Says says(ResultSet row) throws SQLException {
        return new Says(row.getString("id"), row.getString("standings"));
    }
}
