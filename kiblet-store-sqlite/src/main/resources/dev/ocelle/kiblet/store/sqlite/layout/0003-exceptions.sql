-- Requests for an exception with their answers and withdrawals, and drift reports. As in 0001: only added to, three
-- triggers each. at: milliseconds.
-- after_history: the last seq of history when the row was stored. A project that becomes public starts afresh, and this
-- says what was before. The order decides, because times can be equal or go back.

-- One row for each request. digest: the core finds the same request again by it. No refutation: nobody tried.
-- The long texts come last, so that a list of requests does not read them.
CREATE TABLE exception_request (
    seq INTEGER PRIMARY KEY,
    id TEXT NOT NULL UNIQUE,
    project TEXT NOT NULL,
    after_history INTEGER NOT NULL,
    at INTEGER NOT NULL,
    who TEXT NOT NULL,
    who_kind TEXT NOT NULL,
    version TEXT NOT NULL REFERENCES version (id),
    work TEXT NOT NULL,
    place TEXT NOT NULL,
    digest TEXT NOT NULL,
    wrong TEXT NOT NULL,
    reason TEXT NOT NULL,
    side_effects TEXT NOT NULL,
    refutation TEXT
) STRICT;
-- A question of a project reads only its own rows, and only those since it last became public. The index holds all but
-- the long texts, so a list reads no page of the table, where the rows of other projects lie in between.
CREATE INDEX exception_request_by_project ON exception_request
    (project, after_history, seq, id, at, who, who_kind, version, work, place, digest, wrong);
CREATE TRIGGER exception_request_no_update BEFORE UPDATE ON exception_request
BEGIN SELECT RAISE(ABORT, 'exception_request: a row is never changed'); END;
CREATE TRIGGER exception_request_no_delete BEFORE DELETE ON exception_request
BEGIN SELECT RAISE(ABORT, 'exception_request: a row is never deleted'); END;
CREATE TRIGGER exception_request_no_replace BEFORE INSERT ON exception_request
WHEN EXISTS (SELECT 1 FROM exception_request WHERE seq = NEW.seq OR id = NEW.id)
BEGIN SELECT RAISE(ABORT, 'exception_request: a row is never replaced'); END;

-- Always by a person.
CREATE TABLE exception_answer (
    exception TEXT NOT NULL PRIMARY KEY REFERENCES exception_request (id),
    is_yes INTEGER NOT NULL,
    at INTEGER NOT NULL,
    who TEXT NOT NULL
) STRICT, WITHOUT ROWID;
CREATE TRIGGER exception_answer_no_update BEFORE UPDATE ON exception_answer
BEGIN SELECT RAISE(ABORT, 'exception_answer: a row is never changed'); END;
CREATE TRIGGER exception_answer_no_delete BEFORE DELETE ON exception_answer
BEGIN SELECT RAISE(ABORT, 'exception_answer: a row is never deleted'); END;
CREATE TRIGGER exception_answer_no_replace BEFORE INSERT ON exception_answer
WHEN EXISTS (SELECT 1 FROM exception_answer WHERE exception = NEW.exception)
BEGIN SELECT RAISE(ABORT, 'exception_answer: a row is never replaced'); END;

-- That a yes was taken back, always by a person. The answer stays.
CREATE TABLE exception_withdrawal (
    exception TEXT NOT NULL PRIMARY KEY REFERENCES exception_request (id),
    at INTEGER NOT NULL,
    who TEXT NOT NULL
) STRICT, WITHOUT ROWID;
CREATE TRIGGER exception_withdrawal_no_update BEFORE UPDATE ON exception_withdrawal
BEGIN SELECT RAISE(ABORT, 'exception_withdrawal: a row is never changed'); END;
CREATE TRIGGER exception_withdrawal_no_delete BEFORE DELETE ON exception_withdrawal
BEGIN SELECT RAISE(ABORT, 'exception_withdrawal: a row is never deleted'); END;
CREATE TRIGGER exception_withdrawal_no_replace BEFORE INSERT ON exception_withdrawal
WHEN EXISTS (SELECT 1 FROM exception_withdrawal WHERE exception = NEW.exception)
BEGIN SELECT RAISE(ABORT, 'exception_withdrawal: a row is never replaced'); END;

CREATE TABLE drift_report (
    seq INTEGER PRIMARY KEY,
    project TEXT NOT NULL,
    after_history INTEGER NOT NULL,
    at INTEGER NOT NULL,
    who TEXT NOT NULL,
    who_kind TEXT NOT NULL,
    version TEXT NOT NULL REFERENCES version (id),
    work TEXT NOT NULL,
    place TEXT NOT NULL,
    digest TEXT NOT NULL,
    wrong TEXT NOT NULL
) STRICT;
CREATE INDEX drift_report_by_project ON drift_report (project, after_history);
CREATE INDEX drift_report_by_digest ON drift_report (project, digest, after_history);
-- For the owner's pages of one project: its entries are in the order of seq.
CREATE INDEX drift_report_in_order ON drift_report (project);
CREATE TRIGGER drift_report_no_update BEFORE UPDATE ON drift_report
BEGIN SELECT RAISE(ABORT, 'drift_report: a row is never changed'); END;
CREATE TRIGGER drift_report_no_delete BEFORE DELETE ON drift_report
BEGIN SELECT RAISE(ABORT, 'drift_report: a row is never deleted'); END;
CREATE TRIGGER drift_report_no_replace BEFORE INSERT ON drift_report
WHEN EXISTS (SELECT 1 FROM drift_report WHERE seq = NEW.seq)
BEGIN SELECT RAISE(ABORT, 'drift_report: a row is never replaced'); END;
