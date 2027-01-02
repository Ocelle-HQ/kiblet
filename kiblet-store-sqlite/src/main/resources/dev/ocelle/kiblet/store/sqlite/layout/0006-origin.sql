-- What rules are made from, and which reports they may name. As in 0001: only added to, three triggers each.

-- One row for each item, added with its first entry. Today an item is a record: a number in a place. The place is the
-- first row of source with these files and this project, whatever the name. Only the program can make the id, so it
-- fills this table after this file has run. Items says how.
CREATE TABLE item (
    seq INTEGER PRIMARY KEY,
    id TEXT NOT NULL UNIQUE,
    kind TEXT NOT NULL,
    place INTEGER NOT NULL REFERENCES source (seq),
    number INTEGER NOT NULL,
    UNIQUE (place, number)
) STRICT;
CREATE TRIGGER item_no_update BEFORE UPDATE ON item
BEGIN SELECT RAISE(ABORT, 'item: a row is never changed'); END;
CREATE TRIGGER item_no_delete BEFORE DELETE ON item
BEGIN SELECT RAISE(ABORT, 'item: a row is never deleted'); END;
CREATE TRIGGER item_no_replace BEFORE INSERT ON item
WHEN EXISTS (SELECT 1 FROM item WHERE seq = NEW.seq OR id = NEW.id OR (place = NEW.place AND number = NEW.number))
BEGIN SELECT RAISE(ABORT, 'item: a row is never replaced'); END;

-- One row for each item that a version was proposed from.
CREATE TABLE version_item (
    version TEXT NOT NULL REFERENCES version (id),
    item INTEGER NOT NULL REFERENCES item (seq),
    PRIMARY KEY (version, item)
) STRICT, WITHOUT ROWID;
CREATE INDEX version_item_by_item ON version_item (item);
CREATE TRIGGER version_item_no_update BEFORE UPDATE ON version_item
BEGIN SELECT RAISE(ABORT, 'version_item: a row is never changed'); END;
CREATE TRIGGER version_item_no_delete BEFORE DELETE ON version_item
BEGIN SELECT RAISE(ABORT, 'version_item: a row is never deleted'); END;
CREATE TRIGGER version_item_no_replace BEFORE INSERT ON version_item
WHEN EXISTS (SELECT 1 FROM version_item WHERE version = NEW.version AND item = NEW.item)
BEGIN SELECT RAISE(ABORT, 'version_item: a row is never replaced'); END;

-- Whether the last report of its record may be named after this entry: what the rule of the core says for both
-- standings. One row for each entry whose record has a report. Of the entries from before there was this table only the
-- last one of each record has a row. The program fills it after this file has run. Offers says how.
CREATE TABLE record_offer (
    entry TEXT PRIMARY KEY REFERENCES record_entry (id),
    may_be_named INTEGER NOT NULL
) STRICT, WITHOUT ROWID;
CREATE TRIGGER record_offer_no_update BEFORE UPDATE ON record_offer
BEGIN SELECT RAISE(ABORT, 'record_offer: a row is never changed'); END;
CREATE TRIGGER record_offer_no_delete BEFORE DELETE ON record_offer
BEGIN SELECT RAISE(ABORT, 'record_offer: a row is never deleted'); END;
CREATE TRIGGER record_offer_no_replace BEFORE INSERT ON record_offer
WHEN EXISTS (SELECT 1 FROM record_offer WHERE entry = NEW.entry)
BEGIN SELECT RAISE(ABORT, 'record_offer: a row is never replaced'); END;

-- For the question for a report, which takes as long for one that is hidden or held back as for one that does not exist.
-- The source first, as it finds nothing of the sources that it is not about. The report last, so that no row is read.
CREATE INDEX record_entry_by_report ON record_entry (source, id, number, report) WHERE report IS NOT NULL;
