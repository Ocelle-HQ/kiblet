-- Unlike in the rules database, rows here are changed and removed: a history of sign-ins is not asked for.
-- Times are milliseconds. A fingerprint is that of a secret, never the secret.

-- "KIBA", the mark of a Kiblet access file.
PRAGMA application_id = 1263092289;

-- At most one row.
CREATE TABLE owner (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    name TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    password_set_at INTEGER NOT NULL
) STRICT;

-- No proven_at: the owner has given no proof since signing in.
CREATE TABLE sign_in (
    id TEXT NOT NULL PRIMARY KEY,
    fingerprint TEXT NOT NULL UNIQUE,
    app TEXT NOT NULL,
    begins_at INTEGER NOT NULL,
    ends_at INTEGER NOT NULL,
    proven_at INTEGER
) STRICT;

-- One row for each sign-in, written with it and kept after its end. Only for counting wrong passwords.
CREATE TABLE earlier_sign_in (
    id TEXT NOT NULL PRIMARY KEY,
    fingerprint TEXT NOT NULL UNIQUE,
    begins_at INTEGER NOT NULL
) STRICT;

-- A row is never deleted. No withdrawn_at: not withdrawn.
CREATE TABLE agent_key (
    id TEXT NOT NULL PRIMARY KEY,
    fingerprint TEXT NOT NULL UNIQUE,
    project TEXT NOT NULL,
    name TEXT NOT NULL,
    begins_at INTEGER NOT NULL,
    ends_at INTEGER NOT NULL,
    withdrawn_at INTEGER
) STRICT;
CREATE INDEX agent_key_by_project ON agent_key (project);
