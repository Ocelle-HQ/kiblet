-- Which version is which, without a look into the texts of the others.
-- As in 0001, proposal and approved_version are only added to, three triggers each. waiting_version is a copy of what
-- effect says, not history: its rows go.
-- reach: the project that a version is for. Empty: for all projects.

-- One row for each version. asker_project: the project that proposed it. None: the owner did. digest: the core finds
-- the same rule again by it. Only the core can make it, so the program fills this table after this file has run.
CREATE TABLE proposal (
    version TEXT NOT NULL PRIMARY KEY REFERENCES version (id),
    rule TEXT NOT NULL,
    number INTEGER NOT NULL,
    seq INTEGER NOT NULL REFERENCES history (seq),
    asker_project TEXT,
    reach TEXT NOT NULL,
    digest TEXT NOT NULL
) STRICT, WITHOUT ROWID;
CREATE INDEX proposal_by_digest ON proposal (asker_project, digest);
CREATE INDEX proposal_in_order ON proposal (asker_project, seq);
-- A question of a project looks into these two only for itself and for all projects, and reads the rest of a row only
-- for what it finds there. So a rule or a version of others takes as long as one that does not exist.
CREATE INDEX proposal_by_rule ON proposal (rule, reach, number);
CREATE INDEX proposal_by_reach ON proposal (reach, version);
CREATE TRIGGER proposal_no_update BEFORE UPDATE ON proposal
BEGIN SELECT RAISE(ABORT, 'proposal: a row is never changed'); END;
CREATE TRIGGER proposal_no_delete BEFORE DELETE ON proposal
BEGIN SELECT RAISE(ABORT, 'proposal: a row is never deleted'); END;
CREATE TRIGGER proposal_no_replace BEFORE INSERT ON proposal
WHEN EXISTS (SELECT 1 FROM proposal WHERE version = NEW.version)
BEGIN SELECT RAISE(ABORT, 'proposal: a row is never replaced'); END;

-- One row for each version that ever had a yes, with a copy of what it says. Beside the long texts of others, a look
-- for one row of version or version_link takes longer. A look by a number does not. The short columns stand before the
-- long ones, so that SQLite does not go through the text for them. kinds, paths and links: JSON.
CREATE TABLE approved_version (
    seq INTEGER NOT NULL PRIMARY KEY REFERENCES history (seq),
    reach TEXT NOT NULL,
    version TEXT NOT NULL REFERENCES version (id),
    priority TEXT NOT NULL,
    kinds TEXT NOT NULL,
    paths TEXT NOT NULL,
    links TEXT NOT NULL,
    reason TEXT NOT NULL,
    text TEXT NOT NULL
) STRICT;
CREATE INDEX approved_version_by_reach ON approved_version (reach, version);
-- Every version as a row of approved_version. The rows of this table and of waiting_version are made from it, those of
-- today and those that a trigger adds later.
CREATE VIEW version_to_copy AS
    SELECT seq, coalesce(reach_project, '') AS reach, id AS version, priority,
        (SELECT json_group_array(value ORDER BY value) FROM version_kind WHERE version_kind.version = version.id)
            AS kinds,
        (SELECT json_group_array(value ORDER BY value) FROM version_path WHERE version_path.version = version.id)
            AS paths,
        (SELECT json_group_array(json_array(kind, target_rule, target_version, text) ORDER BY position)
            FROM version_link WHERE version_link.version = version.id) AS links,
        reason, text
    FROM version;
INSERT INTO approved_version
    SELECT * FROM version_to_copy WHERE version IN (SELECT version FROM answer WHERE is_yes = 1);
CREATE TRIGGER approved_version_no_update BEFORE UPDATE ON approved_version
BEGIN SELECT RAISE(ABORT, 'approved_version: a row is never changed'); END;
CREATE TRIGGER approved_version_no_delete BEFORE DELETE ON approved_version
BEGIN SELECT RAISE(ABORT, 'approved_version: a row is never deleted'); END;
CREATE TRIGGER approved_version_no_replace BEFORE INSERT ON approved_version
WHEN EXISTS (SELECT 1 FROM approved_version WHERE seq = NEW.seq)
BEGIN SELECT RAISE(ABORT, 'approved_version: a row is never replaced'); END;

-- One row for each version that waits now, with the project that proposed it and the same copy.
CREATE TABLE waiting_version (
    asker_project TEXT,
    seq INTEGER NOT NULL PRIMARY KEY REFERENCES history (seq),
    reach TEXT NOT NULL,
    version TEXT NOT NULL UNIQUE REFERENCES version (id),
    priority TEXT NOT NULL,
    kinds TEXT NOT NULL,
    paths TEXT NOT NULL,
    links TEXT NOT NULL,
    reason TEXT NOT NULL,
    text TEXT NOT NULL
) STRICT;
INSERT INTO waiting_version
    SELECT history.asker_project, version_to_copy.* FROM version_to_copy JOIN history USING (seq)
    WHERE (SELECT state FROM effect WHERE effect.version = version_to_copy.version ORDER BY effect.seq DESC LIMIT 1)
        = 'WAITING';
CREATE INDEX waiting_version_by_project ON waiting_version (asker_project);
CREATE TRIGGER waiting_version_no_update BEFORE UPDATE ON waiting_version
BEGIN SELECT RAISE(ABORT, 'waiting_version: a row is never changed'); END;
CREATE TRIGGER waiting_version_no_delete BEFORE DELETE ON waiting_version
WHEN (SELECT state FROM effect WHERE version = OLD.version ORDER BY seq DESC LIMIT 1) = 'WAITING'
BEGIN SELECT RAISE(ABORT, 'waiting_version: this version still waits'); END;
CREATE TRIGGER waiting_version_no_replace BEFORE INSERT ON waiting_version
WHEN EXISTS (SELECT 1 FROM waiting_version WHERE seq = NEW.seq OR version = NEW.version)
BEGIN SELECT RAISE(ABORT, 'waiting_version: a row is never replaced'); END;

-- These keep the two tables right, whatever act stores a yes or an effect.
CREATE TRIGGER answer_approves AFTER INSERT ON answer WHEN NEW.is_yes = 1
BEGIN
    INSERT INTO approved_version SELECT * FROM version_to_copy WHERE version = NEW.version;
END;
CREATE TRIGGER effect_waits AFTER INSERT ON effect WHEN NEW.state = 'WAITING'
BEGIN
    INSERT INTO waiting_version
        SELECT history.asker_project, version_to_copy.* FROM version_to_copy JOIN history USING (seq)
        WHERE version = NEW.version;
END;
CREATE TRIGGER effect_ends AFTER INSERT ON effect WHEN NEW.state <> 'WAITING'
BEGIN
    DELETE FROM waiting_version WHERE version = NEW.version;
END;
