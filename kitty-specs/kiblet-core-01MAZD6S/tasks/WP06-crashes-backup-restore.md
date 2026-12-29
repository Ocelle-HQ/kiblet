---
work_package_id: WP06
title: Crashes, backup and restore
dependencies:
- WP03
- WP04
requirement_refs:
- FR-007
- FR-024
- FR-025
- FR-027
- NFR-001
- NFR-002
- NFR-006
- C-004
planning_base_branch: feat/kiblet-core
merge_target_branch: feat/kiblet-core
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-core. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-core unless the human explicitly redirects the landing branch.
subtasks:
- T024
- T025
- T026
- T027
- T028
history:
- at: '2026-12-29T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-sqlite/
create_intent:
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Backup.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Restore.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/CrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/CrashChild.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/RestoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupRestoreCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupWhileWritingTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/TwoAnswersTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/WeeklyCrashTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Backup.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Restore.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/CrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/CrashChild.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/RestoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupRestoreCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupWhileWritingTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/TwoAnswersTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/WeeklyCrashTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP06: Crashes, backup and restore

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

Proof that a kill never leaves half a change, and a way back for the operator that never makes things worse.

## Branch Strategy

Planning and merge branch: `feat/kiblet-core`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP06 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what the issue asks. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: approval, projects apart, transactions, files.
- Only made-up names and rules in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time per agent. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-10, PD-12, PD-13. Use `Statements` and `ChildProcess` of WP04. At most four child processes at a time. Crash tests use the real disk. For an older layout, use a `Layout` that also has the first made-up layout of WP04's test resources (ruling 3 in tasks.md).

### T024: Kills

As PD-10 says: every statement of an approval and of a replacement, `COMMIT` included, before and after it, and after the commit before the reply. The parent checks the halt code, that *n* reached the last statement, old state before and new state after, integrity, foreign keys, and that confirmed changes are there. The approval is a yes to version 2 while version 1 is in force. The replacement is a yes that replaces another rule as a whole while a newer version of that rule waits, so all three effects are written. The rollback test with a tiny page cache checks before opening that the journal is not empty and that the main file has changed.

### T025: `Backup`

PD-12, with the refusals of [contracts/commands.md](../contracts/commands.md). A static method or small class that takes two paths and throws `DatabaseRefused` with the finished message. Tests: complete content; target exists; target made between the first check and the naming keeps its bytes; no database (nothing is made); older and newer layout; not a Kiblet database; `-wal` beside it; a killed server left a journal; private files; a folder without hard links: of the failures at each step, thrown as `FileSystemException`, the one at the link gives the refusal about hard links; every refusal leaves a database without a journal beside it as it was, byte by byte. At each file step (the action of `Files`) and each statement (`Statements`): a kill in a child process leaves no file under the target name or, after the link, the complete backup; a failure at any step, also after the link, leaves nothing under that name and is an error. The next try with a free name works. The test fails if a step is not reached.

A backup that fails after the link deletes the target it made (FR-024). Any failure of the link other than an existing name is the refusal about hard links; it names the folder and the cause. The plain copy that misses content (C-004) is proven here.

### T026: `Restore`

PD-13. Tests: each file in the way is named; damaged in each part (flipped bits, cut off, not gzip, gzip of something else, wrong mark, newer layout, broken integrity, broken foreign key); an older layout is restored and upgraded at the next start; a kill in a child process at each file step and each statement: then either there is no database and the next try works, or it is complete. While a restore in a child process waits in the action of `Files`, once at the first and once at the last step after it took the lock, a server and a second restore started here are refused, and nothing is overwritten. Returns the time of the last entry in the order added, or nothing if there is no entry.

Flip one bit in every byte of a small backup, and every bit of the first and last ten bytes. Each time the restore is either refused and leaves no database, or gives exactly the original content; some bits of a gzip file mean nothing. No flip gives another content.

Backup and restore open every connection through the one method of `Database` that sets the settings and reads them back; a test sees this on the wrapped connection. In one run of each in the same process, the test looks before every file step at all files of both folders: each is `rw-------`.

### T027: At once

One test holds the store as the server does and writes through the core without a pause while a child process runs the backup. The test fails if the writer confirmed no change while the child ran. The restored backup equals the state after one confirmed change, without a gap; no change of the writer failed. Two threads, released together, say yes to one version through two desks on SQLite, 20 times with a new version each: one counts, the other gets `AlreadyAnswered` with that answer. That a desk decides inside one change is proven in WP03.

### T028: Weekly

200 kills with `SIGKILL` at random moments, each after the first confirmed change of its round. A child writes proposals, yeses and whole replacements through the core and prints a line before and after each change. After each kill: integrity, foreign keys, and the state equals the last confirmed change or the one after it. It prints how many kills hit a change that had begun and was not confirmed, and fails if there was none. Prints the number and fails below it; the seed for the moments is printed. Tag `weekly`.

## Definition of Done

- [ ] Red shown for: the reply sent before the commit; half a change without the transaction; the target overwritten with a plain move. The Activity Log says that no test here shows what a power cut would lose, neither for `synchronous` nor for the order of syncs in a backup, and the pull request says the same (assumption 10).
- [ ] One full `./gradlew weekly` of the kills on this machine, with number and time.
- [ ] Added time of `verify` in the Activity Log; at most about 40 seconds here.
- [ ] `./gradlew verify` passes; `Backup` and `Restore` reach 90 percent in the same process.

## Reviewer guidance

Check that the kills really happen where the test says. Remove a check of `Restore` one at a time and see a test fail. Look for a moment in which a crash leaves a file that the next try takes for complete.

## Activity Log



### Implementation (java-jenny)

Files, all in `kiblet-store-sqlite/src`: new `Backup`, `Restore` (main); `CrashChild`, `CrashTest`, `BackupTest`, `RestoreTest`, `BackupRestoreCrashTest`, `BackupWhileWritingTest`, `TwoAnswersTest`, `WeeklyCrashTest` (test). Changed files of WP04: `HistoryGuardTest` (the reference of `target_version`, as asked) and `ChildProcess` (one line, see below).

**What no test here shows**: what a power cut would lose. A killed process leaves everything it gave to the system, synced or not. So no test notices a missing sync, neither `synchronous` nor the order of syncs in a backup or restore. Removing the sync of the packed backup left all tests green. The pull request must say the same (assumption 10).

Gates: `verify --rerun-tasks` green in 44 to 45 s, three times (64 s once, with other builds running); 29 s before on a quieter machine, so about 15 s more. Module: 127 tests, 0 skipped, 16 to 21 s of test time (86 tests, 4.7 s before). It starts 53 child processes more than before, at most four at a time. 10 more runs of the final module: 0 failures, 17 to 22 s each. Module: 98 % lines, 100 % branches; `Backup` 95 % lines, `Restore` 93 %, both 100 % branches.

Weekly: `./gradlew weekly` green three times, 30 to 42 s, each with 200 kills: 198, 199 and 199 of them in a change that was not confirmed.

Red first, `:kiblet-store-sqlite:test` with both commands not built: `120 tests completed, 29 failed` (`UnsupportedOperationException: not built yet`). The crash tests check code of WP04 that was already there, so they were shown red with mistakes planted in a copy:

| Planted | Red |
|---|---|
| the reply sent before the commit | `CrashTest`, `BackupWhileWritingTest`; weekly: `9 changes stored, 11 begun, 10 confirmed` |
| no transaction, so half a change | `CrashTest` and `WeeklyCrashTest` (the store cannot even be read) |
| journal mode `off` | `CrashTest`, `BackupTest`: pages in the main file are not rolled back |
| the target overwritten with a plain move | `aTargetThatAppears...`: `Expected DatabaseRefused to be thrown, but nothing was thrown` |
| backup: refusals removed (target exists, older layout, header, left-over files); files not private; named before it is packed; name or temporary files kept after a failure; plain copy | `BackupTest`, one of them also `BackupRestoreCrashTest` |
| restore: each check removed (files in the way, checksum, header, integrity, foreign keys); no lock; lock freed before the end; unpacked in place; latest instead of last time | `RestoreTest` |
| a yes decided outside its change | `TwoAnswersTest` |
| `target_version` without its reference | `HistoryGuardTest` |

Mistake in `ChildProcess` that blocked T028: `Process.destroyForcibly` also closes the output of the child, so its last lines could be lost. The first weekly run failed with `12 changes stored, 10 begun, 9 confirmed`. A separate probe lost lines in 9 of 40 kills, and in 0 of 40 when the kill goes through the process handle. `kill()` does that now; the weekly test is its proof.

Interpretations:
- Pull request run of T024: before every statement, and after `COMMIT`. The kills after each other statement run weekly, because nothing happens between "after one" and "before the next".
- Kills of a backup and a restore at statements: from the first one after the settings, as in ruling 7; the settings run weekly. Failures in the same process cover every statement.
- `VACUUM INTO` keeps a journal beside its file. On a real full disk it stayed there, so a failed backup deletes it too. A killed backup can leave `kiblet-backup-*.tmp`, its `-journal` and `kiblet-backup-*.gz.tmp` in the folder of the backup; they are never in the way and may be deleted (for `docs/operating.md`).
- A full disk names the backup, any other failure of SQLite the database.
- A restore that fails after the database has its name is an error, but the complete database stays, as after a kill (FR-025).
- "Damaged" covers every fault of the gzip file, also one that is not gzip at all.

### Names beside the database (decided by the coordinator before the review)

A restore whose backup was called `<database>.new` deleted that backup (tried). Now both commands refuse a backup that is the database itself or has its name plus `.new`, `.new-journal`, `.lock`, `-journal`, `-wal` or `-shm`, before anything is made or deleted, the lock included. One method, `Backup.refuseNameOfDatabase`, compares real paths. For a restore a link counts with its own name and with that of its file. If the target of a backup exists already, the answer stays "this file exists already".

Red first, one parameterised test per command: `45 tests completed, 13 failed` (for example `Expected DatabaseRefused to be thrown, but nothing was thrown`). The 14th case, a backup onto the database itself, was refused before. Planted and red: the file of a link ignored, the own name of a link ignored, the folder not resolved.

Gates: `verify --rerun-tasks` green in 42 s; module 141 tests, 0 skipped, 15 s of test time, 98 % lines, 100 % branches; 3 more runs of the module: 0 failures. These numbers replace the ones above.


### Review round 1

Changed: `Backup`, `Restore`, `BackupTest`, `RestoreTest`, `CrashTest`, `BackupRestoreCrashTest`.

- B1, N1: `.new-wal` and `.new-shm` are on the list; upper and lower case count as the same. The same name in another folder stays fine, with a test.
- N2, ruling 8: `Restore.damage` runs both checks for both commands. A backup runs it on its copy before packing. The message names the database and the check that failed, and says that no backup was made. A page that SQLite cannot read at all stops the copy itself; that gives the same message with "SQLite cannot read it".
- N3: solved in one condition: a file beside the database that is the same file as the backup (`isSameFile`). It replaces the comparison of the real name of a link.
- N4: left. N6: the sentence stands in `CrashTest`.
- Ruling 9: each pull request run kills a change before each statement that writes, before `COMMIT` and after it. "After a write" is "before the next one", so NFR-002 stays fulfilled there. Weekly: all other moments of a change, every statement of backup and restore, one bit of every byte of a backup. In a pull request run: all bits of the first and last ten bytes and one bit of every tenth byte between.

Red first: `55 tests completed, 18 failed` (`Expected DatabaseRefused to be thrown, but nothing was thrown` for the damaged databases and the new names). Planted and red: copy not checked, each of the two checks left out, case kept, `.new-wal` or `.new-shm` missing, links not found, folder ignored, half a change.

Changed assertions: a backup now opens two connections, so the test of the settings compares the whole list of statements of each command; each of the three connections opened without the settings makes it fail (planted). The count of refused flips became a limit for the harmless ones, because fewer bytes are tried; a checksum that is not checked makes the test fail (planted).

Gates: `verify` green. Module: 151 tests, 0 skipped, 98 % lines, 100 % branches. The machine was busy (load 8 on 4 CPUs), so the module's test time was measured in turns with the commit before: 20.7, 12.8 and 13.3 s, against 25.6, 27.4 and 18.5 s. 5 runs of the final module: 0 failures. `weekly` green: 200 kills, 199 in a change that was not confirmed, 67 s under that load.
