---
work_package_id: WP07
title: Server, commands and instructions
dependencies:
- WP05
- WP06
requirement_refs:
- FR-022
- FR-024
- FR-025
- FR-026
- FR-027
- NFR-004
- C-008
planning_base_branch: feat/kiblet-core
merge_target_branch: feat/kiblet-core
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-core. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-core unless the human explicitly redirects the landing branch.
subtasks:
- T029
- T030
- T031
- T032
- T033
history:
- at: '2026-12-29T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/
create_intent:
- docs/operating.md
- .github/workflows/weekly.yml
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/build.gradle
- 'kiblet-server/src/**'
- docs/operating.md
- README.md
- .github/workflows/weekly.yml
role: implementer
tags: []
tracker_refs: []
---

# WP07: Server, commands and instructions

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

A server that keeps its data in one file, two commands for the operator, and one page that explains them.

## Branch Strategy

Planning and merge branch: `feat/kiblet-core`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP07 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what the issue asks. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: approval, projects apart, transactions, files.
- Only made-up names and rules in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time per agent. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-11, PD-15. Texts: [contracts/commands.md](../contracts/commands.md).

### T029: Setting and beans

`kiblet.database`, default `kiblet.db` in the working folder. `StoreConfiguration` opens the store, keeps it in a private field, offers only `Kiblet` as a bean (system clock, random UUIDs) and closes the store at the end. If the database is refused, the server does not start, exits with an error and ends its output with the message of `DatabaseRefused`, without a stack trace (a Spring Boot `FailureAnalyzer` does this). For a server start this report stands for the one line of commands.md.

### T030: `Commands`

`Commands.run(args, out, err)` returns the exit code for `backup` and `restore`, wrong use included, and is tested in the same process. `main` starts Spring when there is no argument or the first one starts with `--`. Everything else goes to `Commands`, and its code to `System.exit`. A first word that is not `backup` or `restore` is wrong use: exit 2, and no database is made. The choice between the two is a method that a test calls, with no argument, `--server.port=0`, `backup` and `bakup`. Tests of `Commands`: success of both; one refusal of each with exit 1 and one line on the error output; wrong use with exit 2 and the three lines. The other refusals are tested in WP04 and WP06. A restore prints the time of the last change, or that there is none yet, and the reminder of FR-026.

### T031: Packaged jar

Existing tests: `KibletServerTest` and `PackagedJarTest` get a temporary database, and `PackagedJarTest` also removes environment names that start with `KIBLET_`. Their assertions stay as they are. New: start the server, a second one is refused and names the file, `backup` beside it, stop, `restore` into an empty folder, start there. The output has no native-access warning.

### T032: Instructions

`docs/operating.md` in plain, short English: where the database is and how to move it, that it must be on a local disk, backup and restore step by step with commands to copy, everything FR-026 lists, that a backup folder needs hard links (many USB sticks have none), what each refusal means and what to do. Say what can be lost, in plain words. README: status, start with a database, link to this page, `./gradlew weekly`. Walk through the page once from an empty folder and put the output into the Activity Log. There is no door for rules yet, so the walk shows the commands on a database without rules. T027 proves that rules and history come back after a backup during writes; the pull request says so for SC-004.

### T033: Weekly workflow

`weekly.yml`: Sunday and by hand, `contents: read`, 60 minutes, same actions and pins as `ci.yml`, cache read only, `./gradlew weekly --no-daemon`. No secrets, no Sonar.

## Definition of Done

- [ ] `./gradlew verify` passes; no `kiblet.db` appears in the repository after it.
- [ ] Red shown once after the change: `byDefaultOnlyLoopbackAnswers` fails with `server.address` removed.
- [ ] After a green and a red run no server process is left.
- [ ] The walk through `docs/operating.md` is recorded with its output.
- [ ] Every sentence FR-026 asks for is in the page; the Activity Log maps them.

## Reviewer guidance

Follow the page yourself, literally. Start with a folder that does not exist, a database from a made-up newer layout, and a name with a space. Check that no bean is a `Store`. Read the page as an operator who does not know SQLite.

## Activity Log

### Implementation (WP07)

**Files.** New: `kiblet-server/src/main/java/.../server/{Commands,StoreConfiguration,BadFileName,RefusedStartAnalyzer}.java`, `src/main/resources/META-INF/spring.factories`, `src/test/java/.../server/{CommandsTest,StoreConfigurationTest}.java`, `docs/operating.md`, `.github/workflows/weekly.yml`. Changed: `KibletServer.java`, `application.properties`, `KibletServerTest.java`, `PackagedJarTest.java`, `kiblet-server/build.gradle`, `README.md`.

**Tests and coverage.** Server module: 16 tests (13 new), line 95.0 % (38/40), branch 90.0 % (18/20). All modules: 620 tests, 0 failures. `./gradlew --offline clean verify --no-build-cache`: green, 50 s. `:kiblet-server:test`: 14.7 s, 7.9 s at the start of the package, so about 7 s more (the operator walk takes 6 s). No `kiblet.db` in the repository and no server process left, after red and green runs.

**Red first.**
- `./gradlew --offline :kiblet-server:test` with empty `Commands.run` and `startsServer`: "16 tests completed, 11 failed", e.g. `expected: <1> but was: <-1>`, `Expected java.lang.RuntimeException to be thrown, but nothing was thrown`, `the default database ==> expected: <true> but was: <false>`.
- `server.address` removed in a copy, `:kiblet-server:test --tests '*PackagedJarTest'`: `byDefaultOnlyLoopbackAnswers() FAILED ... the server must refuse a connection on 192.0.2.2`.

**FR-026 in `docs/operating.md`.** Where the database is: "Where the data is". Backup: "Backup". Restore: "Restore". Not encrypted: "Backup", first point. A plain copy is not a backup: first sentence of "Backup". Checksum finds damage, not a deliberate change: "Backup", second point. Local disk: "Where the data is". A restore brings back what was taken back: bold sentence in "Restore". Hard links: "Backup", third point. What can be lost: its own section.

**Interpretations.**
- The setting's default is in `application.properties`.
- A file name that the system's character set cannot hold has its own message, in the commands and at a server start.
- `PackagedJarTest` also removes `*JAVA_OPTIONS` variables (Java announces them in the output) and checks in every server run that Java prints no warning. The two old tests keep their assertions.

**Walk through `docs/operating.md`** from an empty folder with only the jar, folder name made up. `--server.port=0` was added to each server start, because the machine is shared. Each server was stopped before the next one, except where the second one is shown. The database holds no rules: there is no door yet.

```text
$ java -jar kiblet-server.jar  --server.port=0
warnings: 0
Started KibletServer
$ ls
kiblet-server.jar
kiblet.db
kiblet.db.lock
[exit 0]
$ java -jar kiblet-server.jar --kiblet.database=data/kiblet.db --server.port=0
warnings: 0
Started KibletServer
$ ls data
kiblet.db
kiblet.db.lock
[exit 0]
$ java -jar kiblet-server.jar --kiblet.database=moved/kiblet.db --server.port=0
warnings: 0
Started KibletServer
$ java -jar kiblet-server.jar  --server.port=0
warnings: 0
Started KibletServer
# second server beside it
***************************
APPLICATION FAILED TO START
***************************

Description:

/srv/kiblet-try/kiblet.db: another Kiblet server is using this database. Stop that server first.

[exit 1]
$ java -jar kiblet-server.jar backup kiblet.db backups/kiblet-monday.kiblet.gz
Backup made: backups/kiblet-monday.kiblet.gz
[exit 0]
$ ls -l backups
total 4
-rw------- 1 root root 2985 Dec 29 05:32 kiblet-monday.kiblet.gz
[exit 0]
$ java -jar kiblet-server.jar backup kiblet.db backups/kiblet-monday.kiblet.gz
/srv/kiblet-try/backups/kiblet-monday.kiblet.gz: this file exists already. It was left as it is. Choose another name.
[exit 1]
$ java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz kiblet.db
/srv/kiblet-try/kiblet.db: another Kiblet server is using this database. Stop that server first.
[exit 1]
$ java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz restored/kiblet.db
Restored: restored/kiblet.db
There is no change in it yet.
Rules, public permissions and public projects that were taken back after this backup are back too. Check them.
[exit 0]
$ java -jar kiblet-server.jar --kiblet.database=restored/kiblet.db --server.port=0
warnings: 0
Started KibletServer
$ mv kiblet.db kiblet.db-journal kiblet.db-wal kiblet.db-shm old/
mv: cannot stat 'kiblet.db-journal': No such file or directory
mv: cannot stat 'kiblet.db-wal': No such file or directory
mv: cannot stat 'kiblet.db-shm': No such file or directory
[exit 1]
$ java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz kiblet.db
Restored: kiblet.db
There is no change in it yet.
Rules, public permissions and public projects that were taken back after this backup are back too. Check them.
[exit 0]
$ java -jar kiblet-server.jar  --server.port=0
warnings: 0
Started KibletServer
$ java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz no folder/kiblet.db
no folder/kiblet.db: there is no folder /srv/kiblet-try/no folder. Make it first.
[exit 1]
$ java -jar kiblet-server.jar backup other file backups/x.gz
/srv/kiblet-try/other file: this is not a Kiblet database. It was left as it is.
[exit 1]
$ java -jar kiblet-server.jar bakup kiblet.db x
java -jar kiblet-server.jar
java -jar kiblet-server.jar backup <database> <backup>
java -jar kiblet-server.jar restore <backup> <database>
[exit 2]
# LC_ALL=C, name with a letter outside ASCII
$ java -jar kiblet-server.jar backup kiblet.db backups/café.gz
backups/caf??.gz: this computer cannot use this file name. If it has letters with accents, set a UTF-8 character set, for example LC_ALL=C.UTF-8.
[exit 1]
Description:

caf??.db: this computer cannot use this file name. If it has letters with accents, set a UTF-8 character set, for example LC_ALL=C.UTF-8.

[exit 1]
$ ls . backups
.:
backups
data
kiblet-server.jar
kiblet.db
kiblet.db.lock
moved
old
other file
restored

backups:
kiblet-monday.kiblet.gz
[exit 0]
```

### After review round 1 (WP07)

- B1: every restore over a database in use now moves the old files into a new folder (`mkdir old-1 &&`, without `-p`). The page says why, and to take `old-2` next time.
- 1: the move commands take the journal along and use a new folder. 2: the page says that a start makes a new, empty database, with no message (checked in the server output), also after a mistyped option. 3: `anotherFailureKeepsItsOwnExplanation`; red in a copy where the analyzer claims every failure: `expected: <null> but was: <...FailureAnalysis@...>`, 4 tests, 1 failed. 4: character set hint in both rows. Remark: a line for SQLite's library that cannot load (tried with a missing `org.sqlite.tmpdir`).
- Rest of the page: the server start after a restore into a new folder is now its own block, so a refused restore does not lead to a start on an older database. Advice to "move files away" names a new folder.
- `./gradlew --offline verify`: green, 621 tests, 0 failures; server module 17 tests, line 39/40, branch 19/20. No `kiblet.db`, no server process left.

Walk of the two blocks, each pasted twice (`--server.port=0` for the servers, made-up folder name, inode numbers show which file is which; the first original stays `966869` with the same checksum):

```text
# Move the database, the block of the page twice
Started KibletServer
$ mkdir moved &&
$ mv data/kiblet.db data/kiblet.db-journal moved/
mv: cannot stat 'data/kiblet.db-journal': No such file or directory
[exit 1]
$ ls -i moved/kiblet.db
966963 moved/kiblet.db
[exit 0]
Started KibletServer
$ mkdir moved &&
$ mv data/kiblet.db data/kiblet.db-journal moved/
mkdir: cannot create directory 'moved': File exists
[exit 1]
$ ls -i moved/kiblet.db data/kiblet.db
967123 data/kiblet.db
966963 moved/kiblet.db
[exit 0]
# Restore over a database in use, the blocks of the page twice
Started KibletServer
$ java -jar kiblet-server.jar backup kiblet.db backups/kiblet-monday.kiblet.gz
Backup made: backups/kiblet-monday.kiblet.gz
[exit 0]
first original: 966869 kiblet.db
a79bb0e8d84be00c
## first restore
$ mkdir old-1 &&
$ mv kiblet.db kiblet.db-journal kiblet.db-wal kiblet.db-shm old-1/
mv: cannot stat 'kiblet.db-journal': No such file or directory
mv: cannot stat 'kiblet.db-wal': No such file or directory
mv: cannot stat 'kiblet.db-shm': No such file or directory
[exit 1]
$ java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz kiblet.db
Restored: kiblet.db
There is no change in it yet.
Rules, public permissions and public projects that were taken back after this backup are back too. Check them.
[exit 0]
Started KibletServer
$ ls -i old-1/kiblet.db kiblet.db
966933 kiblet.db
966869 old-1/kiblet.db
[exit 0]
## second restore, the same commands
$ mkdir old-1 &&
$ mv kiblet.db kiblet.db-journal kiblet.db-wal kiblet.db-shm old-1/
mkdir: cannot create directory 'old-1': File exists
[exit 1]
$ java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz kiblet.db
/srv/kiblet-try/kiblet.db: in the way. A backup is restored only where there is no database and none of these files. Choose another place, or move them away.
[exit 1]
$ ls -i old-1/kiblet.db kiblet.db
966933 kiblet.db
966869 old-1/kiblet.db
[exit 0]
a79bb0e8d84be00c
## as the page says then: old-2
$ mkdir old-2 &&
$ mv kiblet.db kiblet.db-journal kiblet.db-wal kiblet.db-shm old-2/
mv: cannot stat 'kiblet.db-journal': No such file or directory
mv: cannot stat 'kiblet.db-wal': No such file or directory
mv: cannot stat 'kiblet.db-shm': No such file or directory
[exit 1]
$ java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz kiblet.db
Restored: kiblet.db
There is no change in it yet.
Rules, public permissions and public projects that were taken back after this backup are back too. Check them.
[exit 0]
Started KibletServer
$ ls -i old-1/kiblet.db old-2/kiblet.db kiblet.db
966773 kiblet.db
966869 old-1/kiblet.db
966933 old-2/kiblet.db
[exit 0]
a79bb0e8d84be00c
```
