# Implementation Plan: Kiblet core: rules, versions and approvals, kept safe in SQLite

**Branch**: `feat/kiblet-core` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-core-01MAZD6S/spec.md`

## Summary

The core gets the model, the rules of approval and a storage port. A caller first says for whom it acts and gets a *desk*: a project's desk can only ask and propose, the owner's desk can also decide. The port has the same split, so an unsafe call cannot be written down. Two new modules follow: the shared tests as a library, and the SQLite adapter. The server opens the database at start and offers two commands, `backup` and `restore`.

## Technical Context

**Language/Version**: Java 25
**Primary Dependencies**: as the base; new: `org.xerial:sqlite-jdbc` 3.55.0.0 (Apache-2.0, no required dependency, SQLite 3.55.0), rechecked on 28 December 2026 as the newest release
**Storage**: SQLite, one file, rollback journal, `synchronous=EXTRA`
**Testing**: JUnit 6 as in the base, one shared test library for the port, a seeded random generator, real child processes for crashes
**Target Platform**: Linux; developer machines with Java 25; the database on a local disk
**Project Type**: the base's Gradle build plus two modules
**Performance Goals**: a change takes milliseconds; tests of this mission add about 2 minutes to `verify`, 3 to 4 minutes in all (estimate from measurements, see "Test time")
**Constraints**: the core stays free of I/O; pull request runs stay far below 12 minutes
**Scale/Scope**: thousands of rules, a few changes a minute, one server process

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved, in the version seen | PD-1, PD-2, PD-3 | pass |
| Core free of Spring, storage, I/O; ports | PD-1, PD-4; the base's architecture test applies unchanged | pass |
| Test first, one shared suite per port, 90 percent | PD-9, PD-10, one owner per file | pass |
| Projects apart, nothing revealed | PD-2, PD-4, [rules.md](contracts/rules.md) | pass |
| CI budget, slow checks weekly | PD-11 | pass |
| Adapters by configuration | the port and the shared tests are libraries; choosing one is issue 4 | pass |
| Public repository | made-up test data only | pass |

## Decisions

- **PD-1 Modules.** `kiblet-core` (exists), `kiblet-store-tests` (new: the shared tests and `MemoryStore`), `kiblet-store-sqlite` (new), `kiblet-server` (wires them). `kiblet-store-tests` is a `java-library` with `api` on the core, on `junit-jupiter-api` and on the Spring Boot version list as a platform, because another build must find the JUnit version; its own tests run broken stores with `junit-platform-testkit`. Core tests use `MemoryStore`, so the core's behaviour is tested without SQLite. Packages: `dev.ocelle.kiblet.core`, `.core.store` (the port), `.store.tests`, `.store.sqlite`.
- **PD-2 Desks.** `Kiblet` is built from a `Store`, an `InstantSource` and a `Supplier<UUID>`. `forProject(ProjectId, Identity)` gives a `ProjectDesk`: ask for the rules or for the project itself, propose. `forOwner(Identity)` gives an `OwnerDesk`: everything else. It refuses an identity that is not a person before anything is read. There is no other way in, so every call has an asker, and an agent cannot hold an object that answers. Every question and change of a `ProjectDesk` first reads `project()`. If it is empty, the call is refused as `UnknownProject`, before anything else is read; an unknown project is never treated as a private one. A `ProjectDesk` returns `GivenRule`, `Proposal` and the asker's own `Project`, never `Rule` or `Version`. A test checks that no part of the first two is an `Identity`, a time, a state or a position in the history. Both desks sort lists of rules by priority, then rule id. The owner's versions are sorted by number, the history stays in the order added.
- **PD-3 The rules live in the core, and only there.** The core decides inside the store's transaction, and hands the store one `Act`. Its effects (version X is in force, Y replaced, Z outdated) follow from its fields. The types limit who can write what: a project's side can only `propose`, the owner's side can `add` any act, and the asker of an entry comes from the call. The project's desk checks that a new version applies where the project may propose, and that the outdated version belongs to the same rule. The store keeps the act and does not judge. Later rules about answers change what new entries say, never what old ones did.
- **PD-4 The port.** [contracts/store-port.md](contracts/store-port.md) is the port, [contracts/rules.md](contracts/rules.md) the checks and replies. `Store` has one method to ask and one to change, each for a project and for the owner, with different types. The view for a project cannot return a version of another project. A view has one method for rules. Choosing, sorting and the public filter are core code, so no adapter can get them wrong. Reading 5,000 rules takes about 0.1 s (R-23); if that is ever too slow, a narrower method is added then.
- **PD-5 Refusals.** One exception, `Refused`, with a sealed `Reason` as data (for example `AlreadyAnswered(answer)`, `NotNewest(version)`, `UnknownRule`, `UnknownKinds(list)`, `BadCharacter(field, position)`). Throwing it rolls the transaction back. Later doors translate the reason. Names of hidden things are never in it. A storage failure is another exception, `StoreFailed`. It says whether the outcome is known (PD-7).
- **PD-6 Only added.** Every table is only added to. The state of a version is its newest effect; the settings of a project are its newest entry. So nothing derived can disagree with the history. Every table is `STRICT, WITHOUT ROWID`, except `history` and `project_entry`, whose key is `seq INTEGER PRIMARY KEY`: a table with a hidden row number can be overwritten past the guard (R-17). Every table has three triggers: before update, before delete, and before insert of a row whose primary or other unique key exists. The last one stops `INSERT OR REPLACE` without `recursive_triggers`, also over a foreign connection with default settings (R-3). One test reads the tables from the database itself. Over a foreign connection it tries on each: update, delete, and `INSERT OR REPLACE` through every unique key and through `_rowid_`. It fails for a table of any other form, so a new table is covered without a change to the test. See [data-model.md](data-model.md).
- **PD-7 SQLite settings and transactions.** Rollback journal (`DELETE`) with `synchronous=EXTRA`, no write-ahead log. `FULL` does not sync the folder after the journal is removed; `EXTRA` does (R-4). `fullfsync=ON`, because on macOS a plain sync can leave data in the cache of the disk; elsewhere it does nothing. It does not cover the folder sync after the journal is removed, which SQLite always does as a plain sync; on macOS the newest change can still be lost in a power cut. Reasons against the write-ahead log: one server with few writes gains nothing from it, and it adds files that a restore or a careless copy can mix up. `foreign_keys=ON`, `busy_timeout` 10 seconds for a backup running beside it. One connection behind one lock, for questions and changes, so every question sees one moment. Transactions are `BEGIN`, `BEGIN IMMEDIATE` (changes), `COMMIT` and `ROLLBACK` as statements. After any failure the store rolls back, also if the caller swallowed the error. The first failed statement ends the call: from then on every method of its view or change throws `StoreFailed` without touching SQLite, because SQLite may already have ended the transaction, and a later statement would then be stored on its own (R-25). The answer "no transaction is active" counts as rolled back, because SQLite may already have done it (full disk, R-21). A failure before `COMMIT`, or a `COMMIT` refused as busy and then rolled back, stored nothing. After any other failed `COMMIT` of a change, `outcomeUnknown()` is true. After an unknown outcome, or a rollback that fails for another reason, the store closes its connection, and every later call throws `StoreFailed` and says to restart. Two tests: a second connection holds a read transaction during a change; a page limit fills the disk. Both give `StoreFailed` with a known outcome, the failed change is not there, and the next one works. In a variant of the second the function catches the failure and adds another act that would fit; after opening again neither is there. A call to the store inside a store call is refused.
- **PD-8 Opening, layout, one server.** In this order:
  1. Resolve the real path. Refuse a symbolic link to nothing, and a database with more than one hard link where the system can tell: under two names it would have two locks. Tests: a symbolic link gives the same lock; a hard link is refused.
  2. Refuse a path that this process already has open; then lock `<database>.lock` with an operating-system lock. Never lock the database file itself: closing a second handle on it would drop SQLite's own locks. The lock file is never deleted (R-22).
  3. If there is no database but a `-journal`, `-wal` or `-shm` file, refuse (R-18). If there is a database and a `-wal` or `-shm` file, refuse too: Kiblet never makes one, and SQLite would read it into the database. Nothing is touched; the messages are in [contracts/commands.md](contracts/commands.md).
  4. Read the first 100 bytes as plain bytes: SQLite's mark, our `application_id`, `user_version`, no write-ahead mode. Refuse before SQLite touches anything.
  5. Open through the driver's `SQLiteConfig` without the `CREATE` flag and with the path as a file URI (in a plain path the driver takes what follows a `?` as settings), so that `?`, `#`, `%` and spaces in names work; a test uses a folder and a file with them. Set and read back the settings of PD-7.
  6. Read `user_version` again through SQLite, since opening may have rolled back a killed upgrade (R-26); the number of step 4 only serves to refuse. Then apply missing layout changes, each in one transaction with its `user_version`. A test: a header with the new number beside the journal of the old state is upgraded.

  A new database is built as `<database>.new` while the lock is held. Left-over `<database>.new` and `<database>.new-journal` are deleted first; only the holder of the lock makes them. When it is complete, synced and closed: check again that nothing is in the way, `ATOMIC_MOVE`, sync the folder. So a kill at the first start leaves no half database. A layout change is one file `NNNN-name.sql` in a resource folder; the build writes the list of files. `Layout` gets that list as a parameter and runs a file with `executeUpdate`, which runs every statement (`execute` runs only the first, R-24). Tests upgrade with `0002` and `0003` from test resources: a correct one, one whose second statement fails, and kills between the files and before each commit. They compare the resulting layout, not only its number. A test fails on a double number or a gap; the later of two missions renumbers. No migration library: it would add a dependency for about 60 lines.
- **PD-9 Shared tests.** `StoreContract` is an abstract JUnit class: an adapter extends it and says how to open an empty store and open it again. It tests the sentences of the port marked *shared*; each adapter's own tests prove the others. Two changes at once: the first waits inside its function, with a time limit, while the second starts; the second may not run its function before the first is stored. `MemoryStore` passes, and returns projects, rules and versions in reverse, so that a core that forgets to sort fails. Seven broken stores each fail for their named reason: forgets the history, keeps half a change, forgets links, mixes projects, loses an effect, answers from two moments, runs two changes at once.
  `RandomHistories` runs random sequences through the core against the adapter and compares each step with `Model`, for the owner and for every project. `Model` is written from the spec and [contracts/rules.md](contracts/rules.md) by someone who did not write the desks. Ids and times are made from the seed, the number of the step in the generated list and a counter within the step. The twin run leaves out every step made for another project, and every step of the owner that makes, changes or names another project, its rules or their versions. It keeps the numbers. The compared project's own steps all stay, also those that name something hidden: their refusals must be the same in both runs. The generator makes no step that ties a rule the project can get to a rule of another project (a link, a move); fixed examples cover those. The comparison covers every answer and refusal of each project's desk, for private and public projects, also with hidden and made-up ids. A run counts each act, state, refusal and one-field change, and the run with the fixed seed fails if one never happened. The failure message has the seed of the one sequence. `RandomHistories` reads the same `seed` property as the base's `Property` helper, which stays as it is. With `-Pseed` the runs with a fresh seed do only that one sequence, and the minimum numbers of PD-11 are not checked. The run with the fixed seed stays as it is, with its counters.
  Coverage: each module reaches 90 percent from runs that are the same every time, which are fixed examples and random runs with a fixed seed. Runs with a fresh seed and child processes are not needed for it. The branches of the desks and of the adapter are covered by fixed examples.
- **PD-10 Crash tests.** A child process runs the real adapter with its real settings on a wrapped `java.sql.Connection` that halts the process at statement *n*, for every *n* of an approval and of a replacement, before and after the commit. The parent checks that the child ended with the halt code at the intended statement, and that *n* reached the last one including `COMMIT`. It opens the database again and checks: the old state after a halt before the commit, the new one after it; integrity, foreign keys, confirmed changes present. A second test halts while SQLite has already written pages into the main file (tiny page cache), so that a real rollback from the journal happens; before opening, the parent checks that the journal is not empty and that the main file differs from a copy made before the change. Layout upgrade, backup and restore are cut off in the same way. The same wrapper makes statement *n* fail, in the same process. Backup beside a server: one test holds the store as the server does and writes through the core without a pause while a child process runs `backup`. The backup is restored elsewhere; its rules and history equal the state after one confirmed change, without a gap, and no change of the writer failed. Two yeses for one version through two desks on SQLite: one counts, the other is refused with that answer.
- **PD-11 Weekly run.** `weekly.yml`: Sunday and by hand, `contents: read`, limit 60 minutes, `./gradlew weekly`. Tests tagged `weekly` are left out of `verify`: 20,000 random sequences and 200 kills with `SIGKILL` at random moments. They print how many they did, and fail below these numbers. `-Pseed` works here too. Random runs use `/dev/shm` when it exists, since they do not test durability; crash and durability tests always use the real disk. GitHub mails the maintainer when it fails.
- **PD-12 Backup.** `java -jar kiblet-server.jar backup <database> <backup>`. The command starts no Spring. It checks the database as PD-8 does (1, 3, 4, 5), but takes no server lock, changes no layout and refuses another layout number than its own, read again after opening. It opens the database for writing, because a server that was killed can leave a journal that only a writer may roll back. It runs `VACUUM INTO` a private temporary file in the target folder; temporary names differ for each run. The copy passes the integrity and foreign key checks of `restore`, or there is no backup. The result is packed with gzip, whose checksum covers the whole content (R-6), and synced. It gets its name with `Files.createLink`, which fails if the name exists; then the temporary name is removed and the folder synced. A file system without hard links is refused, and `docs/operating.md` says so. A test makes the target after the first check and before the naming: the backup fails and the target keeps its bytes.
- **PD-13 Restore.** `java -jar kiblet-server.jar restore <backup> <database>`. It takes the server lock and keeps it until the end, so a server or a second restore that starts meanwhile is refused. It refuses if the database or a `-wal`, `-shm` or `-journal` file exists, unpacks into `<database>.new`, and checks: gzip checksum, our `application_id`, layout number not newer, `integrity_check`, `foreign_key_check`. Then it gets its name as a new database does (PD-8). It prints the time of the last change and the reminder of FR-026. An older layout is upgraded at the next start.
- **PD-14 Private files.** Database, backup, lock and temporary files are created with `rw-------` before anything is written; SQLite gives its journal the mode of the database (R-5). One test checks each of them. Without POSIX permissions this step is skipped.
- **PD-15 Server.** Setting `kiblet.database`, default `kiblet.db` in the working folder. `Commands.run(args, out, err)` handles `backup` and `restore`, returns the exit code and is tested in the same process; `main` only passes the code on, or starts Spring. Only `Kiblet` is a bean. `StoreConfiguration` keeps the `Store` in a private field and closes it at the end, so no later door can reach the store past the desks. If the store cannot be opened the server does not start, and prints one clear message. The jar's manifest has `Enable-Native-Access: ALL-UNNAMED`, because the driver loads a native library. The test of the packaged jar starts the server, starts a second one (refused, names the file), runs `backup` beside it, stops it, runs `restore` into an empty folder and starts there. The base's server tests get a temporary database. The walk through `docs/operating.md` (SC-004) is recorded in the pull request.
- **PD-16 Text rules.** The desks check text, limits and paths with `TextRules` before the transaction. Constructors check only what can never change: not null, a known kind, the form of an identifier. So a stricter rule later never makes old history unreadable. The core has its own small table of `Default_Ignorable_Code_Point`, because the JDK has no such property. Times are cut to milliseconds, so that what is stored equals what is returned. File paths are relative, use `/`, and have no empty, `.` or `..` part; patterns stay plain text for issue 8.

## Project Structure

```
kiblet-core/src/main/java/dev/ocelle/kiblet/core/
  Kiblet, OwnerDesk, ProjectDesk, GivenRule, Proposal, Refused, Reason, TextRules
  Identity, Owner, Project, WorkKind, RuleId, VersionId, Content, Priority, Reach, Link, Answer, PublicPermission, State, Rule, Version
  store/   Store, ProjectView, OwnerView, ProjectChanges, OwnerChanges, VisibleRule, VisibleVersion, Entry, Act, Effect, StoreFailed
kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/
  StoreContract, RandomHistories, Model, MemoryStore
kiblet-store-sqlite/
  src/main/java/dev/ocelle/kiblet/store/sqlite/   SqliteStore, Database (open, settings, lock), Layout, Files, Backup, Restore
  src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0001-rules.sql
kiblet-server/   KibletServer, Commands, StoreConfiguration
docs/operating.md
.github/workflows/weekly.yml
sonar-project.properties   lists all five modules
.gitignore                 adds *.db-journal, *.db.lock, *.db.new, *.db.new-journal
```

**Structure Decision**: the shared tests are a library and not a test jar, because issue 4 needs them from another build. The adapter is a module, because the core may not see SQL and an adapter author must not need it.

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| Two modules | A library of tests for other builds; SQL away from the core and the server | One module would give adapter authors SQLite and Spring |
| Different types per asker in the port | A forgotten filter cannot compile | One type with a parameter needs a check in every method |
| Gzip around the backup | A checksum in the same single file, from the JDK | A checksum file beside it gets lost |

## Implementation Concern Map

Seven concerns, one work package each. No split of the mission is needed. Order: 01, 02, then 03 and 04 together, then 05 and 06 together, then 07.

| Concern | Holds | Depends on | Requirements |
|---|---|---|---|
| IC-01 Build, model, port | all build files; values, `TextRules`, `Refused`, `Reason`; `core/store/` with the port types | none | FR-002, FR-003, FR-006, FR-010 (form), FR-014 (types), C-001, C-002, C-003, C-005 |
| IC-02 Contract tests | `StoreContract`, `MemoryStore`, seven broken stores | IC-01 | FR-019, FR-020, SC-005 |
| IC-03 Desks | `Kiblet`, `OwnerDesk`, `ProjectDesk`, `GivenRule`, `Proposal`, with a fixed example for every row of [rules.md](contracts/rules.md) | IC-02 | FR-001, FR-004, FR-005, FR-007 to FR-018 |
| IC-04 SQLite store | `SqliteStore`, `Database` with a seam for the wrapped connection, `Layout`, `Files`, layout `0001`; the statement wrapper and the child-process helper (test sources); failed statements and layout cut-offs | IC-02 | FR-018, FR-019, FR-021 to FR-023, NFR-001, NFR-006, C-003, C-004 |
| IC-05 Random histories | `RandomHistories`, `Model`, their runs on `MemoryStore` and SQLite, the weekly random test | IC-03, IC-04 | FR-009, FR-015, FR-016, FR-027, NFR-003, SC-001, SC-003 |
| IC-06 Crashes, backup, restore | `Backup`, `Restore`, crash and cut-off tests, two answers at once, the weekly kill test | IC-03, IC-04 | FR-007, FR-024, FR-025, FR-027, NFR-001, NFR-002, SC-002, C-004 (plain copy) |
| IC-07 Server and instructions | `KibletServer`, `Commands`, `StoreConfiguration`, `docs/operating.md`, `README.md`, `weekly.yml` | IC-05, IC-06 | FR-022, FR-024 to FR-027, NFR-004, SC-004, C-008 |

Every package: NFR-005, C-006, C-007. The desks are the heart of the product: Opus writes them, another Opus reviews them.

| Files | Only owner |
|---|---|
| `settings.gradle`, root and module `build.gradle`, every lockfile, the `weekly` task and its tag filter, `.gitignore`, the values in `core/`, `core/store/`. Two later owners are named in tasks.md: Sonar's folder list and the list of layout files | IC-01 |
| `kiblet-store-tests/`: `StoreContract`, `MemoryStore`, broken stores | IC-02 |
| `core/`: desks and their replies | IC-03 |
| `kiblet-store-sqlite/` without backup and restore, their tests, `SqliteStoreContractTest`, wrapper and helper | IC-04 |
| `kiblet-store-tests/`: `RandomHistories`, `Model` and their tests; `SqliteRandomHistoriesTest` | IC-05 |
| `kiblet-store-sqlite/`: `Backup`, `Restore`, crash and cut-off tests of both and of changes | IC-06 |
| `kiblet-server/` source and tests, `docs/`, `README.md`, `.github/` | IC-07 |

A later package that needs a change in another's file asks for it in its review and names it in the pull request.

## Test time

Expected on GitHub, from measurements here, doubled or tripled:

| Part of `verify` | Time |
|---|---|
| Base (measured on GitHub: 52 to 85 s) | 1.5 min |
| Compile, contract and value tests, coverage of two more modules | 20 to 30 s |
| Random: 200 sequences of 20 changes, each with its twin | 20 to 40 s |
| About 50 child processes, at most four at a time | 20 to 40 s |
| Packaged jar: server, second server, backup, restore | 20 to 30 s |
| Total | 3 to 4 min |
| `weekly` | 20 to 35 min, limit 60 |

Each package notes its local `verify` time. The time of the draft run goes into the pull request. Above 5 minutes: stop and ask the maintainer.

## What can only be seen after the merge

The first weekly run on schedule. It is started by hand on the branch only if GitHub allows it before the file is on `main`; otherwise its command is run on a computer and recorded. A real power cut is not tried (assumption 10).

## Checked against the base that landed

The base is on `main` at `317df70`. Names of modules, packages and tasks are as planned. Different, and taken over here:

- `Property` in the core's tests is a tested seed helper. It stays; a second helper is not needed.
- `RepositoryTest` compares Sonar's folder list with the folders that hold Java files. So a folder is added by the package that puts the first Java file into it.
- The core may not use `Formatter`, so no `String.format` there; texts are joined.
- A test-fixtures plugin would also carry shared tests to another build. The module stays: it has its own coverage gate, and `MemoryStore` with its tests is no part of the core.
- `PackagedJarTest` and `KibletServerTest` start the server. Both get a temporary database, and the environment names starting with `KIBLET_` are removed too.
