-- Every table is only added to. Three triggers on each table refuse the rest, over any connection.
-- WITHOUT ROWID: INSERT OR REPLACE through a hidden row number would get past them. A table with the key
-- "seq INTEGER PRIMARY KEY" has no hidden number.

-- "KIBL", the mark of a Kiblet database.
PRAGMA application_id = 1263092300;

-- One row for each act, in the order added. at: milliseconds. No asker_project: the owner asked.
CREATE TABLE history (
    seq INTEGER PRIMARY KEY,
    at INTEGER NOT NULL,
    who TEXT NOT NULL,
    who_kind TEXT NOT NULL,
    asker_project TEXT,
    act TEXT NOT NULL
) STRICT;
CREATE TRIGGER history_no_update BEFORE UPDATE ON history
BEGIN SELECT RAISE(ABORT, 'history: a row is never changed'); END;
CREATE TRIGGER history_no_delete BEFORE DELETE ON history
BEGIN SELECT RAISE(ABORT, 'history: a row is never deleted'); END;
CREATE TRIGGER history_no_replace BEFORE INSERT ON history
WHEN EXISTS (SELECT 1 FROM history WHERE seq = NEW.seq)
BEGIN SELECT RAISE(ABORT, 'history: a row is never replaced'); END;

-- A project is as its newest entry says.
CREATE TABLE project_entry (
    seq INTEGER PRIMARY KEY REFERENCES history (seq),
    project TEXT NOT NULL,
    name TEXT NOT NULL,
    is_public INTEGER NOT NULL
) STRICT;
CREATE INDEX project_entry_by_project ON project_entry (project);
CREATE TRIGGER project_entry_no_update BEFORE UPDATE ON project_entry
BEGIN SELECT RAISE(ABORT, 'project_entry: a row is never changed'); END;
CREATE TRIGGER project_entry_no_delete BEFORE DELETE ON project_entry
BEGIN SELECT RAISE(ABORT, 'project_entry: a row is never deleted'); END;
CREATE TRIGGER project_entry_no_replace BEFORE INSERT ON project_entry
WHEN EXISTS (SELECT 1 FROM project_entry WHERE seq = NEW.seq)
BEGIN SELECT RAISE(ABORT, 'project_entry: a row is never replaced'); END;

CREATE TABLE project_kind (
    seq INTEGER NOT NULL REFERENCES history (seq),
    kind TEXT NOT NULL,
    PRIMARY KEY (seq, kind)
) STRICT, WITHOUT ROWID;
CREATE TRIGGER project_kind_no_update BEFORE UPDATE ON project_kind
BEGIN SELECT RAISE(ABORT, 'project_kind: a row is never changed'); END;
CREATE TRIGGER project_kind_no_delete BEFORE DELETE ON project_kind
BEGIN SELECT RAISE(ABORT, 'project_kind: a row is never deleted'); END;
CREATE TRIGGER project_kind_no_replace BEFORE INSERT ON project_kind
WHEN EXISTS (SELECT 1 FROM project_kind WHERE seq = NEW.seq AND kind = NEW.kind)
BEGIN SELECT RAISE(ABORT, 'project_kind: a row is never replaced'); END;

-- No reach_project: for all projects.
CREATE TABLE version (
    id TEXT NOT NULL PRIMARY KEY,
    rule TEXT NOT NULL,
    number INTEGER NOT NULL,
    seq INTEGER NOT NULL REFERENCES history (seq),
    text TEXT NOT NULL,
    reason TEXT NOT NULL,
    priority TEXT NOT NULL,
    reach_project TEXT,
    UNIQUE (rule, number)
) STRICT, WITHOUT ROWID;
-- A question of a project must not read the rules of others.
CREATE INDEX version_by_reach ON version (reach_project);
CREATE TRIGGER version_no_update BEFORE UPDATE ON version
BEGIN SELECT RAISE(ABORT, 'version: a row is never changed'); END;
CREATE TRIGGER version_no_delete BEFORE DELETE ON version
BEGIN SELECT RAISE(ABORT, 'version: a row is never deleted'); END;
CREATE TRIGGER version_no_replace BEFORE INSERT ON version
WHEN EXISTS (SELECT 1 FROM version WHERE id = NEW.id OR (rule = NEW.rule AND number = NEW.number))
BEGIN SELECT RAISE(ABORT, 'version: a row is never replaced'); END;

CREATE TABLE version_kind (
    version TEXT NOT NULL REFERENCES version (id),
    value TEXT NOT NULL,
    PRIMARY KEY (version, value)
) STRICT, WITHOUT ROWID;
CREATE TRIGGER version_kind_no_update BEFORE UPDATE ON version_kind
BEGIN SELECT RAISE(ABORT, 'version_kind: a row is never changed'); END;
CREATE TRIGGER version_kind_no_delete BEFORE DELETE ON version_kind
BEGIN SELECT RAISE(ABORT, 'version_kind: a row is never deleted'); END;
CREATE TRIGGER version_kind_no_replace BEFORE INSERT ON version_kind
WHEN EXISTS (SELECT 1 FROM version_kind WHERE version = NEW.version AND value = NEW.value)
BEGIN SELECT RAISE(ABORT, 'version_kind: a row is never replaced'); END;

CREATE TABLE version_path (
    version TEXT NOT NULL REFERENCES version (id),
    value TEXT NOT NULL,
    PRIMARY KEY (version, value)
) STRICT, WITHOUT ROWID;
CREATE TRIGGER version_path_no_update BEFORE UPDATE ON version_path
BEGIN SELECT RAISE(ABORT, 'version_path: a row is never changed'); END;
CREATE TRIGGER version_path_no_delete BEFORE DELETE ON version_path
BEGIN SELECT RAISE(ABORT, 'version_path: a row is never deleted'); END;
CREATE TRIGGER version_path_no_replace BEFORE INSERT ON version_path
WHEN EXISTS (SELECT 1 FROM version_path WHERE version = NEW.version AND value = NEW.value)
BEGIN SELECT RAISE(ABORT, 'version_path: a row is never replaced'); END;

-- kind: comes-from (text), replaces (target_version, text: only this part), contradicts (target_rule).
CREATE TABLE version_link (
    version TEXT NOT NULL REFERENCES version (id),
    position INTEGER NOT NULL,
    kind TEXT NOT NULL,
    target_rule TEXT,
    target_version TEXT REFERENCES version (id),
    text TEXT,
    PRIMARY KEY (version, position)
) STRICT, WITHOUT ROWID;
CREATE TRIGGER version_link_no_update BEFORE UPDATE ON version_link
BEGIN SELECT RAISE(ABORT, 'version_link: a row is never changed'); END;
CREATE TRIGGER version_link_no_delete BEFORE DELETE ON version_link
BEGIN SELECT RAISE(ABORT, 'version_link: a row is never deleted'); END;
CREATE TRIGGER version_link_no_replace BEFORE INSERT ON version_link
WHEN EXISTS (SELECT 1 FROM version_link WHERE version = NEW.version AND position = NEW.position)
BEGIN SELECT RAISE(ABORT, 'version_link: a row is never replaced'); END;

CREATE TABLE answer (
    version TEXT NOT NULL PRIMARY KEY REFERENCES version (id),
    seq INTEGER NOT NULL REFERENCES history (seq),
    is_yes INTEGER NOT NULL
) STRICT, WITHOUT ROWID;
CREATE TRIGGER answer_no_update BEFORE UPDATE ON answer
BEGIN SELECT RAISE(ABORT, 'answer: a row is never changed'); END;
CREATE TRIGGER answer_no_delete BEFORE DELETE ON answer
BEGIN SELECT RAISE(ABORT, 'answer: a row is never deleted'); END;
CREATE TRIGGER answer_no_replace BEFORE INSERT ON answer
WHEN EXISTS (SELECT 1 FROM answer WHERE version = NEW.version)
BEGIN SELECT RAISE(ABORT, 'answer: a row is never replaced'); END;

-- The state of a version is its newest effect.
CREATE TABLE effect (
    version TEXT NOT NULL REFERENCES version (id),
    seq INTEGER NOT NULL REFERENCES history (seq),
    state TEXT NOT NULL,
    PRIMARY KEY (version, seq)
) STRICT, WITHOUT ROWID;
CREATE TRIGGER effect_no_update BEFORE UPDATE ON effect
BEGIN SELECT RAISE(ABORT, 'effect: a row is never changed'); END;
CREATE TRIGGER effect_no_delete BEFORE DELETE ON effect
BEGIN SELECT RAISE(ABORT, 'effect: a row is never deleted'); END;
CREATE TRIGGER effect_no_replace BEFORE INSERT ON effect
WHEN EXISTS (SELECT 1 FROM effect WHERE version = NEW.version AND seq = NEW.seq)
BEGIN SELECT RAISE(ABORT, 'effect: a row is never replaced'); END;

CREATE TABLE public_permission (
    version TEXT NOT NULL PRIMARY KEY REFERENCES version (id),
    seq INTEGER NOT NULL REFERENCES history (seq)
) STRICT, WITHOUT ROWID;
CREATE TRIGGER public_permission_no_update BEFORE UPDATE ON public_permission
BEGIN SELECT RAISE(ABORT, 'public_permission: a row is never changed'); END;
CREATE TRIGGER public_permission_no_delete BEFORE DELETE ON public_permission
BEGIN SELECT RAISE(ABORT, 'public_permission: a row is never deleted'); END;
CREATE TRIGGER public_permission_no_replace BEFORE INSERT ON public_permission
WHEN EXISTS (SELECT 1 FROM public_permission WHERE version = NEW.version)
BEGIN SELECT RAISE(ABORT, 'public_permission: a row is never replaced'); END;
