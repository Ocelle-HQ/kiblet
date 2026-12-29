---
affected_files: []
cycle_number: 1
mission_slug: kiblet-core-01MAZD6S
reproduction_command:
reviewed_at: '2026-12-29T04:34:31Z'
reviewer_agent: reviewer-renata
wp_id: WP06
---

# Review of WP06, round 1: crashes, backup and restore

**Verdict: REJECT.** One blocking finding (B1), small to fix. Everything else held.

Reviewed: commit `0d116e6`, on a copy of the lane. Nothing in the lane or the main checkout was changed.

## Blocking

**B1. A backup named `<database>.new-wal` is deleted, by a restore and by a normal start.**
`Backup.java:91` (list of endings), and the same list in `contracts/commands.md`.
The list has `.new` and `.new-journal`, but SQLite also looks for `-wal` beside `<database>.new`.
Tried, with a valid backup each time:

- `Restore.from(kiblet.db.new-wal, kiblet.db)` succeeds, and the backup is gone. The promise "nothing that existed was changed" is broken.
- `Backup.make(kiblet.db, kiblet.db.new-wal)` is accepted. The database is then lost and the server started: a new, empty database is made and the only backup is deleted without a word.

`.new-shm` survived in both cases, but belongs to the same group of names.
Fix: add `.new-wal` and `.new-shm` to the list, to both parameterised tests and to the contract. The contract is the coordinator's to change.
The name is unlikely, but this is the same fault, with the same loss, as `.new`, which was fixed before this review.

## Not blocking

**N1. Names are compared with upper and lower case kept.** `Backup.java:93`. On a file system that ignores case (usual on macOS), a backup `kiblet.db.NEW` is not equal to `kiblet.db.new`, and the restore would delete it. From reading only: no such file system could be mounted here. Fix: compare the file names with `equalsIgnoreCase`, in the same line as B1. The cost is that a few harmless names are refused.

**N2. A damaged database gives a backup that is reported as complete and can never be restored.** `Backup.java:127`. `VACUUM INTO` copies a row that refers to nothing. Tried: the backup succeeds, the restore refuses it. Of 300 databases with 8 flipped bits each, 127 could be backed up, and 55 of those backups were refused by the restore. The operator learns it on the day the backup is needed, perhaps after deleting older good ones. The plan (PD-12) does not ask for a check, so this is a decision for the coordinator. Suggested: run the two checks of `Restore.check` on the unpacked copy before it is packed. Changed content that both checks accept stays unnoticed either way.

**N3. A link that leads through `<database>.new` is deleted.** `l.gz -> kiblet.db.new -> real.gz`: only the first and last names are compared. The link in the middle is deleted, and the message says "it is cut off". The content in `real.gz` is safe. May stay as it is.

**N4. Data after the end of a backup is accepted.** Extra bytes are ignored. Two backups joined in one file restore as the first one, in a file of double size. The content is that of the first backup, so no harm.

**N5. For `docs/operating.md` (WP07).**
- SQLite holds its read lock while it writes the copy into the backup folder. If that takes more than 10 seconds (slow or network disk), changes of the server fail as busy, with nothing stored. From reading; not measured.
- A restore that ends with an error after the database got its name leaves the complete database. The next try then says "in the way".
- A killed backup can leave private `kiblet-backup-*` files.
- A backup is unpacked in full before its content is checked, so a made-up file can fill the disk for a while.

**N6. The limit about power cuts could stand in `CrashTest` too.** It is stated in `CrashChild`, `BackupRestoreCrashTest`, `WeeklyCrashTest` and the log. The first class a reader opens, `CrashTest`, only links to `CrashChild`. The pull request still has to say it.

## What was checked

**Backup.** Tried: a real full disk (nothing left behind), a half database (refused), four backups at once to one name (one made, three refused, the file restores), a target on another file system (works), a link to nothing as target (refused). The name is given last, by hard link, after the sync. The backup takes no server lock and opens the database in its own process. The test beside a writing server compares with the state after exactly one change.

**Restore.** Tried: a real full disk and a 2 GB bomb on a 300 KB disk (error, only the lock file left). On a large disk the bomb was unpacked in 1.7 s, refused and removed; memory use does not grow with the file, because it is copied as a stream. Damaged, cut off, foreign, newer and older backups are covered by the tests, which I read and saw pass.

**Names.** Folder links, file links and relative paths are resolved. What gets round the check is B1, N1 and N3.

**Planted mistakes.**

| Planted | Result |
|---|---|
| reply before the commit (commit on another thread after the reply) | red: `CrashTest`, `TwoAnswersTest`, weekly (`4 changes stored, 6 begun, 5 confirmed`) |
| commit in two parts | red: `CrashTest`, weekly |
| no transaction | red: `CrashTest`, weekly |
| `synchronous` off | red: two tests of `DatabaseTest` that read the setting |
| backup: move instead of link; name before packing; target kept after a failure | red, each |
| restore: no integrity check; no foreign key check; no check of names; name before the checks; lock not held | red, each |
| backup: no sync | green, as the log says openly |

So the crash tests do prove "confirmed is kept, unconfirmed is whole or absent" for a killed process.
With the late commit, `CrashTest` is red because the change's statements do not begin and end as they must, not because of a kill. The kill that shows a lost confirmed change is the weekly one.

**Interpretations.** The section has six entries; all are accepted.
1. Kill before every statement and after `COMMIT`: the same moments as NFR-002 asks for.
2. Settings weekly: follows ruling 7.
3. The journal of a failed backup is deleted: right.
4. A full disk names the backup: right.
5. A database that has its name stays after a late failure: fits FR-025.
6. "Damaged" covers a file that is not gzip: fits the contract.

**`ChildProcess.kill`.** Accepted. It is the smallest fix of a mistake that blocked T028, and the shared-file table allows that. It still sends `SIGKILL` (the weekly test checks exit code 137).

**Scope and text.** Only owned files, plus `ChildProcess` and `HistoryGuardTest`. No suppression, private path or key found.

**Reliability.** Module tests: 10 of 10 green without load from me (15 to 17 s in seven runs; the first three took 38 to 41 s, when the machine was busy with something else). 5 of 5 green with 8 busy loops on 4 CPUs (46 to 50 s). Weekly: 200 kills, 199 in an unconfirmed change, 53 s.

## Time

`verify --rerun-tasks`: 43 s here. Module: 141 tests, 16.0 s of test time. The slowest in that run:

| Seconds | Test |
|---|---|
| 2.2 | `CrashTest`, replacement (13 processes) |
| 1.8 | `CrashTest`, approval (12 processes) |
| 1.6 | `RestoreTest.noFlippedBitGivesAnotherContent` |
| 1.3 | `BackupRestoreCrashTest`, backup, file steps |
| 1.0 | `LayoutCrashTest`, killed upgrade (WP04) |
| 0.7 | `BackupRestoreCrashTest`, restore, file steps |
| 0.7 | `BackupRestoreCrashTest`, restore, statements |
| 0.6 | `DatabaseTest`, first start, file steps (WP04) |
| 0.5 | `DatabaseTest`, first start, statements (WP04) |
| 0.5 | `BackupTest.theChangeOfAKilledServerIsRolledBackFirst` |
| 0.4 | `CrashTest.pagesThatReachedTheMainFile...` |

What can move to the weekly run (savings are estimates):

1. **`CrashTest`: kills before `BEGIN` and before the five `SELECT`s.** Nothing is written there. Keep: before each `INSERT`, before `COMMIT`, after `COMMIT`. That is 13 processes instead of 25 and still all that NFR-002 asks of a pull request. Saves about 2 s.
2. **`noFlippedBit...`: every byte.** Keep the first and last ten bytes with all bits and about every tenth byte between. Saves about 1.3 s.
3. **`BackupRestoreCrashTest`: both statement tests.** All these statements run before the name is given; the file-step kills prove the same, and failures at every statement stay in `BackupTest` and `RestoreTest`. Saves about 1 s.

Together about 4 s of 16 s. Keep all file-step kills, the backup beside a writing server, and the two answers at once.
Outside this package, the largest block is `BrokenStoresTest` (WP02) with 7.0 s.

## Proportion

305 lines of main code for both commands; no option or class beyond the task. The tests are about 1,400 lines, long but asked for item by item. Nothing to remove except the time savings above.
