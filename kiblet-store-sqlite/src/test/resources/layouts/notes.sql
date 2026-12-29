CREATE TABLE made_up_note (id TEXT NOT NULL PRIMARY KEY, text TEXT NOT NULL) STRICT, WITHOUT ROWID;
ALTER TABLE version ADD COLUMN made_up TEXT;
INSERT INTO made_up_note VALUES ('first', 'from a made-up layout');
