# Research

Throwaway programs outside the repository, 28 December 2026: Temurin 25.0.5+8, sqlite-jdbc 3.55.0.0 (SQLite 3.55.0), Linux. Each result becomes a test.

| # | Question | Result | Used in |
|---|---|---|---|
| R-1 | Defaults of a new connection | `foreign_keys` 0, journal `delete`, `synchronous` 2 (`FULL`) | PD-7 |
| R-2 | Read first, write later, while another writes | Write-ahead log: `SQLITE_BUSY_SNAPSHOT` at once. With `BEGIN IMMEDIATE` it works and the other one waits | PD-7 |
| R-3 | Protecting the history | `UPDATE` and `DELETE` triggers work. `INSERT OR REPLACE` still overwrote a row. A trigger before insert that fails when the key exists stops it with `recursive_triggers` off, also for a second unique key, an upsert and `UPDATE OR REPLACE` | PD-6 |
| R-4 | What is synced at a commit (`strace`) | `FULL`: journal, folder, journal, database, then the journal is deleted. `EXTRA`: also the folder after that | PD-7 |
| R-5 | File modes | A database made with `rw-------` gives its journal the same mode. `VACUUM INTO` makes a file others can read, but keeps the mode of an empty file that is already there | PD-12, PD-14 |
| R-6 | Damage in a gzip file | One flipped bit at each of 148 positions after the header, and a missing last byte: all found | PD-12 |
| R-7 | Plain copy with a write-ahead log | 0 of 50 rows in the copy. `VACUUM INTO`: 50 of 50 | FR-026 |
| R-8 | Backup by a second connection while another process writes | 10 MB in 156 ms, integrity `ok`, the writer went on; its slowest commit took 19 ms | PD-12 |
| R-9 | Killed after pages reached the main file | The journal stays. A read-only connection is refused with `SQLITE_READONLY_ROLLBACK`. A writing one rolls back; the file is then the same byte for byte | PD-8, PD-10, PD-12 |
| R-10 | Layout number without SQLite | `application_id` at byte 68, `user_version` at byte 60, write-ahead mode at bytes 18 and 19 of the file | PD-8 |
| R-11 | Layout script in one transaction | Several statements with triggers run in one call; after a rollback also `user_version` and `application_id` are back | PD-8 |
| R-12 | Lock file | A second process gets no lock. In the same process Java throws `OverlappingFileLockException`. Free again after the holder ends | PD-8 |
| R-13 | Full disk (page limit) | The statement fails with `SQLITE_FULL`, but the transaction stays open: a later commit would store the rest. So the store must roll back itself | PD-7 |
| R-14 | Unpaired surrogate | Comes back changed. So the core refuses it | PD-16 |
| R-15 | Native library on Java 25 | A warning without `--enable-native-access`; it will be blocked in a later Java | PD-15 |
| R-16 | Time of one change | about 0.8 ms on this machine with `EXTRA`; GitHub's disks are slower, so the time is measured there | NFR-004 |
| R-17 | `INSERT OR REPLACE` through the hidden row number (`_rowid_`) | Gets past the guard: a yes moved to another version. `WITHOUT ROWID` stops it. A table with `seq INTEGER PRIMARY KEY` has no second number | PD-6 |
| R-18 | New database beside the journal of an old one | It came up with 200 old versions, integrity check failed, journal gone. An old `-wal` beside a database shows old data with integrity `ok` | PD-8 |
| R-19 | Naming a finished file | `ATOMIC_MOVE` replaces an existing file without a word. `Files.createLink` fails when the name exists. Check plus move under the lock: right after kills at three points and with six processes at once | PD-8, PD-12 |
| R-20 | `COMMIT` refused as busy | The transaction stays open; a later `COMMIT` stored the change that was reported as failed | PD-7 |
| R-21 | Full disk during one insert | SQLite sometimes rolls back by itself; `ROLLBACK` then says that no transaction is active | PD-7 |
| R-22 | Two locks in one process | Closing a second handle on the lock file frees the first lock | PD-8 |
| R-23 | Reading all rules | 5,000 rules with 3 versions each: 97 ms | PD-4 |
| R-24 | `execute` with several statements | Runs only the first. `executeUpdate` runs all, also triggers with `;` inside; when the second fails, a rollback leaves nothing | PD-8 |
| R-25 | Going on after a full disk | The transaction was gone; the next insert was stored alone, and `ROLLBACK` found nothing to undo | PD-7 |
| R-26 | Kill inside the commit of a layout upgrade | The plain header said 2; opened through SQLite, after its rollback, the database had number 1 and the old tables | PD-8 |

**Migration library**: Flyway and Liquibase were not tried. What is needed is an ordered list of files, one number and one transaction each.

**Supply chain**: `org.xerial:sqlite-jdbc:3.55.0.0`, released 9 December 2026, SHA-1 `d736fb889f08bd9c0fd66154dc45f3609e41e710` equals the one Maven Central publishes. Only optional dependencies. It brings native libraries for Linux, macOS and Windows. The base's lock files pin it.

## Contested findings of the plan squad

| Finding | Disposition |
|---|---|
| Guard without `WITHOUT ROWID`; start beside left-over files; naming files; open transaction after a failed commit | changed |
| Narrow questions in the port | changed: one method for rules, all choosing in the core |
| Run-time checks in the store for a project's entries | changed: the types cannot say it |
| Forbidding calls to the clock and random ids with the architecture test | rejected: a review point, the desks get both from outside |
| Driver `sqlite-jdbc` with native code | accepted: newest release, checksum compared, no required dependency, install runs no script |
