CREATE TABLE made_up_mark (note TEXT NOT NULL PRIMARY KEY REFERENCES made_up_note (id)) STRICT, WITHOUT ROWID;
INSERT INTO made_up_mark SELECT id FROM made_up_note;
