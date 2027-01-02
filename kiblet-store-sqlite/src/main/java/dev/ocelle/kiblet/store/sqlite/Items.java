// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SqliteStore.insert;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.read;

import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/** What versions are made from: the tables {@code item} and {@code version_item}. */
final class Items {

    /** Of the versions in tables that the caller names. */
    static final String OF_VERSIONS =
            "SELECT version, item.kind, item.id FROM %s ORDER BY version, item.seq";
    /** After {@code version_item}. */
    static final String OF_LINKS = " JOIN item ON item.seq = version_item.item";

    /** The place of a source: its first row with the same files and the same project. */
    private static final String PLACE = "(SELECT min(seq) FROM source AS same WHERE same.project = source.project"
            + " AND same.address = source.address AND same.branch = source.branch AND same.folder = source.folder)";

    /**
     * Each record that has an entry, in the order of the first ones. All of it is in the index, so that no text is
     * read: a database can have some gigabytes of them.
     */
    static final String RECORDS = "SELECT place, number FROM (SELECT seq AS source, " + PLACE
            + " AS place FROM source) CROSS JOIN record_entry INDEXED BY record_entry_by_record USING (source)"
            + " GROUP BY place, number ORDER BY min(seq)";

    private record Numbered(long place, int number) {}

    private Items() {}

    /** With the first entry of a record. */
    static void add(Connection on, long source, SourceKey key, int number) throws SQLException {
        var place = read(on, "SELECT " + PLACE + " FROM source WHERE seq = ?", row -> row.getLong(1), source)
                .getFirst();
        if (read(on, "SELECT 1 FROM item WHERE place = ? AND number = ?", _ -> true, place, number).isEmpty()) {
            add(on, place, ItemId.ofRecord(key, number), number);
        }
    }

    private static void add(Connection on, long place, ItemId id, int number) throws SQLException {
        insert(on, "item (id, kind, place, number)", id.value().toString(), ItemKind.RECORD.name(), place, number);
    }

    /** For the records that came before there was this table. */
    static void fill(Connection on) throws SQLException {
        var places = SourceRecords.readKeys(on, "");
        for (var record : read(on, RECORDS, row -> new Numbered(row.getLong("place"), row.getInt("number")))) {
            add(on, record.place(), ItemId.ofRecord(places.get(record.place()), record.number()), record.number());
        }
    }

    /** An item without a row is a mistake of the caller. Without the exception its link would be lost in silence. */
    static void link(Connection on, String version, Item item) throws SQLException {
        var seq = read(on, "SELECT seq FROM item WHERE id = ? AND kind = ?", row -> row.getLong("seq"),
                item.id().value().toString(), item.kind().name());
        if (seq.isEmpty()) {
            throw new SQLException("a version is made from an item that has no entry");
        }
        insert(on, "version_item (version, item)", version, seq.getFirst());
    }

    static Item item(ResultSet row) throws SQLException {
        return new Item(ItemKind.valueOf(row.getString("kind")), new ItemId(UUID.fromString(row.getString("id"))));
    }
}
