-- What readings, answers and marks store about the records of sources. As in 0001: only added to, three triggers each.

-- One row for each source, made with the first thing that is stored for it. The other tables name it by its seq.
-- project comes first, so that a question of a project reads only its own sources. Empty: for all projects.
CREATE TABLE source (
    seq INTEGER PRIMARY KEY,
    project TEXT NOT NULL,
    name TEXT NOT NULL,
    address TEXT NOT NULL,
    branch TEXT NOT NULL,
    folder TEXT NOT NULL,
    UNIQUE (project, name, address, branch, folder)
) STRICT;
CREATE TRIGGER source_no_update BEFORE UPDATE ON source
BEGIN SELECT RAISE(ABORT, 'source: a row is never changed'); END;
CREATE TRIGGER source_no_delete BEFORE DELETE ON source
BEGIN SELECT RAISE(ABORT, 'source: a row is never deleted'); END;
CREATE TRIGGER source_no_replace BEFORE INSERT ON source
WHEN EXISTS (SELECT 1 FROM source WHERE seq = NEW.seq OR (project = NEW.project AND name = NEW.name
    AND address = NEW.address AND branch = NEW.branch AND folder = NEW.folder))
BEGIN SELECT RAISE(ABORT, 'source: a row is never replaced'); END;

-- The state of a source is its newest row. Times are milliseconds.
CREATE TABLE source_state (
    seq INTEGER PRIMARY KEY,
    source INTEGER NOT NULL REFERENCES source (seq),
    at INTEGER NOT NULL,
    revision TEXT,
    read_since INTEGER,
    failure TEXT,
    failing_since INTEGER,
    messages TEXT NOT NULL
) STRICT;
CREATE INDEX source_state_by_source ON source_state (source, seq);
CREATE TRIGGER source_state_no_update BEFORE UPDATE ON source_state
BEGIN SELECT RAISE(ABORT, 'source_state: a row is never changed'); END;
CREATE TRIGGER source_state_no_delete BEFORE DELETE ON source_state
BEGIN SELECT RAISE(ABORT, 'source_state: a row is never deleted'); END;
CREATE TRIGGER source_state_no_replace BEFORE INSERT ON source_state
WHEN EXISTS (SELECT 1 FROM source_state WHERE seq = NEW.seq)
BEGIN SELECT RAISE(ABORT, 'source_state: a row is never replaced'); END;

-- One row for each entry about a record. No report: nothing to tell. No question: nothing to ask.
-- is_yes and answered_by, always a person: the entry is the answer to its question. Without them a reading made it.
CREATE TABLE record_entry (
    seq INTEGER PRIMARY KEY,
    id TEXT NOT NULL UNIQUE,
    source INTEGER NOT NULL REFERENCES source (seq),
    number INTEGER NOT NULL,
    at INTEGER NOT NULL,
    file TEXT NOT NULL,
    revision TEXT NOT NULL,
    text TEXT NOT NULL,
    standings TEXT NOT NULL,
    report TEXT,
    question TEXT,
    is_yes INTEGER,
    answered_by TEXT
) STRICT;
CREATE INDEX record_entry_by_record ON record_entry (source, number, seq);
-- So the last reports are found without a look at every entry.
CREATE INDEX record_entry_with_report ON record_entry (source, number, seq) WHERE report IS NOT NULL;
-- It has all that is asked about questions and answers, so that no text of an older entry is read for it.
CREATE INDEX record_entry_with_question ON record_entry (source, seq, number, question, is_yes, answered_by, at)
    WHERE question IS NOT NULL;
CREATE TRIGGER record_entry_no_update BEFORE UPDATE ON record_entry
BEGIN SELECT RAISE(ABORT, 'record_entry: a row is never changed'); END;
CREATE TRIGGER record_entry_no_delete BEFORE DELETE ON record_entry
BEGIN SELECT RAISE(ABORT, 'record_entry: a row is never deleted'); END;
CREATE TRIGGER record_entry_no_replace BEFORE INSERT ON record_entry
WHEN EXISTS (SELECT 1 FROM record_entry WHERE seq = NEW.seq OR id = NEW.id)
BEGIN SELECT RAISE(ABORT, 'record_entry: a row is never replaced'); END;

-- That a report was dealt with. Empty project: by the owner.
CREATE TABLE report_mark (
    entry TEXT NOT NULL REFERENCES record_entry (id),
    project TEXT NOT NULL,
    at INTEGER NOT NULL,
    who TEXT NOT NULL,
    who_kind TEXT NOT NULL,
    PRIMARY KEY (entry, project)
) STRICT, WITHOUT ROWID;
CREATE TRIGGER report_mark_no_update BEFORE UPDATE ON report_mark
BEGIN SELECT RAISE(ABORT, 'report_mark: a row is never changed'); END;
CREATE TRIGGER report_mark_no_delete BEFORE DELETE ON report_mark
BEGIN SELECT RAISE(ABORT, 'report_mark: a row is never deleted'); END;
CREATE TRIGGER report_mark_no_replace BEFORE INSERT ON report_mark
WHEN EXISTS (SELECT 1 FROM report_mark WHERE entry = NEW.entry AND project = NEW.project)
BEGIN SELECT RAISE(ABORT, 'report_mark: a row is never replaced'); END;
