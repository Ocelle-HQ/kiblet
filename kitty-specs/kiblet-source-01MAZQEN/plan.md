# Implementation Plan: Kiblet source: notice new, changed and replaced decision records

**Branch**: `feat/kiblet-source` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-source-01MAZQEN/spec.md`

**Condition**: written against the contracts of the core mission (issue 3) and compared with what landed at `1b82bd4`. The result is in "What the core mission landed".

## Summary

A small adapter fetches one folder of one branch with JGit and hands the core plain texts of one revision. The core reads each record, works out how each decision stands, compares that with what the store remembers, and adds one entry for each record that changed. A report and a question are parts of that entry, so nothing is lost or doubled. The store keeps the entries behind the existing storage port. The server reads each source at an interval.

## Technical Context

**Language/Version**: Java 25
**Primary Dependencies**: new, in one module only: `org.eclipse.jgit:org.eclipse.jgit` 8.0.0.202612020050-r with JavaEWAH and commons-codec ([research.md](research.md))
**Storage**: the storage port of the core mission, extended; SQLite layout `0002`
**Testing**: as in the core mission; a second shared test library for the source port; test repositories made by JGit, a test server from the JDK, no network
**Target Platform**: Linux; developer machines with Java 25; nothing else to install, also no git
**Project Type**: the existing Gradle build plus two modules
**Performance Goals**: DocKitty the first time in a few seconds (measured: 2 to 6), later about 1 s; working out 100 records well under a second
**Constraints**: the core stays free of I/O; `verify` grows by at most 90 seconds
**Scale/Scope**: a few sources, up to 2,000 files each, some changes a day

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved is a rule | PD-4: the way in for readings cannot write a rule or an answer | pass |
| Core free of Spring, storage, I/O; ports | PD-1, PD-2, PD-3 | pass |
| Test first, one shared suite per port, 90 percent | PD-9 | pass |
| Projects apart, nothing revealed | PD-6 | pass |
| CI budget | PD-10 | pass |
| Public repository | PD-9: made-up records, and three of DocKitty with their notice | pass |

## Decisions

- **PD-1 Modules.** `kiblet-core` gets the package `core.source`: source port, values, the reading of records, and what follows from it. New: `kiblet-source-tests` (a library as `kiblet-store-tests` is: `SourceContract`, `MemorySource`) and `kiblet-source-git` (the adapter). SQL stays in `kiblet-store-sqlite`. `kiblet-server` wires them. JGit is seen by `kiblet-source-git` and the tests of `kiblet-server` only.
- **PD-2 The source port only carries.** [contracts/source-port.md](contracts/source-port.md). One method: the newest revision with its files, or nothing if the caller knows it. It decides nothing about records, so a second adapter cannot read them differently. It gives text, not bytes, because the core may not touch character sets.
- **PD-3 Reading is pure code.** `RecordReader` (fields, sections, numbered list, normal form), `Sentences` and `Replacements` (contract, section 3), `Standings` (sections 2, 3.7 and 3.8, and how a point stands). Input: all files of a folder. Output: one result per number, and messages. No library for YAML or Markdown. Every row of [contracts/reading.md](contracts/reading.md), section 6, is a test, and so is every row of the two tables of statuses.
- **PD-4 A way in of its own.** `Kiblet.forSource(SourceKey)` gives a `ReadingDesk` with two methods: `read(FolderAt)` and `failed(Failure)`. Both return what the log needs: reports, questions, new messages, and whether a failure began or ended. It uses the third asker of the port, `Store.change(SourceKey, ...)`, whose type has no rule, no answer and no mark. So a reading cannot change a rule even through a mistake. It refuses a source that is not configured.
- **PD-5 One entry, one transaction.** `ReadingDesk.read` works out the standing of every record inside one `change`: it takes what is remembered, compares, and adds one `Noticed` for each record that differs, then the new state of the source ([data-model.md](data-model.md)). Before a commit nothing is stored, after it everything; so a cut-off reading is simply done again and gives the same. Fetching and splitting the text happen before, outside the lock of the store. The runner keeps the last revision in memory only: after a start everything is compared once more. That adds nothing if nothing changed, and it applies newer rules of reading to old records. After `StoreFailed` or `SourceFailed` the runner forgets the revision, so the next good reading is a complete one and also stores that the failure is over.
- **PD-6 Lists and answers at the existing desks.** `ProjectDesk`: `reports()`, `dealtWith(EntryId)`. `OwnerDesk`: `sources()` (records, open questions, messages, state of each source), `dealtWith(EntryId)`, `answer(QuestionId, EntryId seen, boolean)`, where `seen` is the entry that the owner was shown with the question; if it is not the newest one of the record, the answer is refused (`RecordChanged`). The work is done in a new class `Records`; the desks only call it. `Kiblet` gets a second constructor with the configured `Source`s; the present one stays and has none. The filter for public projects is core code and uses the setting as it is now. A report that a project cannot list is `UnknownReport`, whatever the cause. `reports()` returns `WaitingReport`: what FR-006 names, the source by its name, and for a replaced decision the record that replaced it, but no reasons. `sources()` returns `SourceView`: the name and what FR-017 lists, each open question as FR-011 says. Neither holds the settings of the source. New refusals: `UnknownReport`, `UnknownSource`, `UnknownQuestion` (also an old or closed one), `QuestionAnswered(answer)`. No project ever gets the reasons of a question; it sees only that a decision waits for a person.
- **PD-7 The git adapter.** A **local** repository (working folder or bare) is opened where it is and only read; there is no copy. For each source over **HTTPS** there is one bare private copy in `kiblet.source-copies`, named by a hash of the `SourceKey`, mode `rwx------`. A copy with a file `fetching` in it, with more than 50 packs, or larger than twice the size of one fetch, is deleted at the start of a reading, `fetching` last; a copy without that file gets it first. So whatever a killed or failed fetch leaves, also a lock file, is gone.
  1. Ask for this one branch. The answer has at most 10 MiB. If the caller knows the revision, stop. If the copy has it, go to 3.
  2. Make the folder of the copy if it is missing and put the empty file `fetching` into it before anything else, fetch with depth 1, no tags and no filter, and delete `fetching`. If the branch moved in between, its new revision is read. If the copy has neither the one nor the other, the fetch has failed.
  3. Walk the tree of exactly that revision below the folder. Links to other repositories are passed over. For each `.md` file: name, kind, size, and only then the text, decoded strictly. More than 1,000,000 entries or 50 levels is `TOO_MUCH`.

  A name that is not UTF-8, has a control character, or has a part `.` or `..`, is given as unreadable (`BAD_NAME`), with each such byte or part as `%XX`. The same path twice ends the reading (`OTHER`).

  `Door`, our own `HttpConnectionFactory`, opens only two addresses: the configured one, without the one slash that may end it, with `/info/refs?service=git-upload-pack` or `/git-upload-pack` behind it. So it refuses any other scheme, host or port, and git's old protocol of plain files, which passes by the limit for one object. It refuses every answer 3xx (`MOVED`). It sets the key itself as `Basic` with the name `x-access-token`. The JDK writes request headers into its own log at debug; a filter on that logger, held by `Door`, stops this whatever the log levels are. `Door` sends `Accept-Encoding: identity` and refuses an answer with another `Content-Encoding`, so the bytes that it counts are the bytes that JGit reads. The limit for one object is set on JGit's pack reader.

  One time limit holds for the whole reading, which runs on a virtual thread of its own. When the time is over, or the server stops, a flag is set and the thread is interrupted. On a virtual thread this ends at once any wait on a connection, not the look-up of the host name, which the system ends itself; on another thread it does not, and `disconnect()` waits for a slow body. The flag is set by a thread that is not virtual: with one processor a virtual one may not run while the reading computes. With the flag set, every failure is `TOO_SLOW`. `Door`, the walk and the progress monitor of the fetch look at the flag and throw; the monitor does so in `update`, because JGit does not ask `isCancelled` while it unpacks. The caller waits for the thread to end, so a copy never has two users.

  JGit reads no settings of the computer: `NoSettings` replaces its `SystemReader`, once for the process. It also gives the time resolution of the file system as 2 seconds; otherwise JGit measures it by writing files into the source.

  If a source over HTTPS is configured, or the folder exists, the server holds an operating-system lock on `kiblet.source-copies/lock` from start to end; a second server with the same folder does not start. Then it deletes copies of sources that are no longer configured, but only folders with a name of our form.
- **PD-8 The server.** `SourceSettings` is no `@ConfigurationProperties` class, because Spring prints the value of a wrong setting. It calls `Binder.get(environment).bind("kiblet.sources", Bindable.mapOf(String.class, String.class))`, gets every value as text, and checks names, numbers and forms of [contracts/settings.md](contracts/settings.md) itself. After the number, a name is compared without hyphens, dots and case, so environment variables work too; the same setting under two spellings is wrong. Any exception of the `Binder` is replaced by our own `SettingsRefused`, with the name, without a value and without the Spring exception as its cause. A `FailureAnalyzer` prints it. The key goes from there only into the adapter. `SourceRunner` has four threads; a source is never read twice at once, and one that hangs holds only one thread for at most its time limit. The runner calls `failed` at every failure; the desk stores it when it begins or its reason changes. The runner catches every `Throwable`, stores `OTHER` and reads again at the next interval. At the end it stops before the store closes. Text from a source is escaped before it is logged. The level of JGit's own log is fixed to warnings.
- **PD-9 Tests.**
  - *Core*: examples as said in PD-3; every row of the tables of the data model; the two texts of the core written and read back, and one fixed example of each; every scenario of the spec, with `MemoryStore` and folders made in the test; the sequences of contract 3.8, each read twice after every step, also after an answer; the three real records with their notice in the test resources.
  - *Random* (fixed seed): short sequences of edits to a small folder, among them removing, breaking, renaming, answering and reading twice. Checked after each step: reading again adds nothing; the order of the files changes nothing; stopping after any reading and going on gives the same reports; the rules and their history are untouched. The generator knows what it wrote, and from that, never from `Standings`, it expects: every record whose own file says accepted and that no file has named so far is on the list with its newest words; every decision that a project was given is on the list, waits for a person, or was reported as ended; nothing is offered that the newest text gives as replaced or not accepted; what was once replaced never counts again without a yes. Nothing is marked as dealt with in these runs.
  - *Store*: `SourceRecordsContract`, four broken stores. On SQLite one reading, one answer and one mark are cut off at each statement with the core mission's wrapper; compared before and after. A question of a project takes the same number of steps however many sources, records and marks other projects have.
  - *Git*: `SourceContract` twice, on a local repository and over HTTPS; five broken sources; each trial of [research.md](research.md) as a test. The HTTPS server is the JDK's, with a certificate that the test makes with `keytool`; `GitSource` takes what it trusts through a package-private way in. Also: a source that allows no filter; both lock files put there by hand; a redirect on the same host; a packed answer; the tree with 10^9 paths; bad names; a local source unchanged and without a write; the mode of the copy; a child process stopped after asking, during the transfer, and before `fetching` is deleted. The test with a key searches log, errors and copy for it, also after a good reading.
  - *Server*: each wrong setting; the key as the value of an unknown name, of `every`, of a source with a number left out and of `kiblet.sources` itself, once with `--debug`; two sources, one of them hanging: the other is read; a failure is logged once at its start and once at its end, also if the revision is still the same; after `StoreFailed` the next run reads again; the log names a project that does not exist; a run with a key and all logs at debug against an HTTPS server of the test that answers 401, where log, errors, database and backup are searched for it; the packaged jar with a local repository as in [quickstart.md](quickstart.md).
  - *Real records*: `RealRecordsTest` runs only with `-Precords`, and then fails if it finds no record. Its numbers go into the pull request.
- **PD-10 Time.** Expected in `verify`: core 5 s, store 15 to 25 s, git 15 s, server 10 to 15 s, build and coverage of two modules 10 s. Together about 60 to 70 s on GitHub, limit 90. The rest of `verify` takes 1:45 to 2:25 there. At the end `org.gradle.parallel` is measured once more. If a draft run passes 5 minutes, stop and ask the maintainer.
- **PD-11 Instructions.** `docs/sources.md`: everything that FR-023 names, the settings, and an example record. `docs/operating.md` and `README.md` get a link and one sentence each. `docs/operating.md` also says that the copies need no backup.

## Project Structure

```
kiblet-core/.../core/source/        SourceFolder, FolderAt, FileAt, SourceFailed, Failure, SourceKey, Source, LinkForm
                                    RecordReader, Sentences, Replacements, Standings, Compare, StandingsText
                                    Page, Point, Standing, Cause, Report, FileFault, EntryId, QuestionId
kiblet-core/.../core/store/         SourceChanges, Noticed, SourceState, KnownRecord, KnownSource, VisibleReport, Mark, ReportKind
kiblet-core/.../core/               ReadingDesk, Records; small additions to Kiblet, ProjectDesk, OwnerDesk, Reason
kiblet-store-tests/                 SourceRecordsContract; MemoryStore extended
kiblet-store-sqlite/                SourceRecords, layout/0002-sources.sql; SqliteStore calls it
kiblet-source-tests/                SourceContract, MemorySource                             new
kiblet-source-git/                  GitSource, Door, NoSettings, Copies                      new
kiblet-server/                      SourceSettings, SourceRunner, SourceConfiguration
docs/sources.md                     new
```

## Shared files

| File | Change here | Also changed by |
|---|---|---|
| `Store`, `ProjectView`, `OwnerView`, `ProjectChanges`, `OwnerChanges` | one more asker in `Store` and five methods in the others, see [contracts/store-port.md](contracts/store-port.md) | nobody planned |
| `Kiblet`, `ProjectDesk`, `OwnerDesk`, `Reason` | a second constructor, `forSource`, five methods, five refusals | issue 6 turns each `Reason` into an answer: whoever merges later adds the new ones |
| `MemoryStore`, `SqliteStore` | the new methods, by a class of their own | issue 4 only adds a class beside |
| list of layout files | `0002-sources.sql`, the next number | issue 6 gives `Database`, `Layout` and `Files` parameters; this mission does not touch these classes |
| `StoreConfiguration` | gives the sources to `Kiblet` and makes one `ReadingDesk` for each source. It stays the only class outside `server.access` that uses `Kiblet`, as the architecture test of issue 6 asks | issue 4 changes how the store opens; issue 6 |
| `settings.gradle`, `sonar-project.properties` | two modules | nobody planned |
| `build.gradle` (root) | passes the property `records` to the tests, beside `seed` | issue 4 |
| `kiblet-server/build.gradle`, lock files, `application.properties` | two dependencies, one log level; lock files are written again, never merged by hand | issues 4 and 6 |
| `README.md`, `docs/operating.md` | a link and a sentence each | issues 4 and 6 |
| the example adapter of issue 4 | needs the new methods if it is on `main` | whoever merges later |

**Database**: one new layout file, `0002`, with four tables. No existing table changes. After the first start with it, an older Kiblet refuses the database, as the core mission planned; a backup from before can still be restored.

## What the core mission landed

Compared with `main` at `1b82bd4`. The design holds. What follows from it:

| Landed | Here |
|---|---|
| `new Kiblet(store, clock, ids)` stands in 13 places | it stays, and means "no sources". A second constructor takes the sources (IC-04) |
| `Store` is also implemented by two test classes, `OneCallTest.Counting` and `BrokenStores.Wrapper` | IC-01 adds the third asker to both. IC-04 adds its desk methods to `OneCallTest` |
| `ValuesTest` lists every `Reason`, and `RandomHistories` demands that each one happens | IC-01 adds the four new ones to `Reason` and to the list. `RandomHistories` leaves out exactly these four, by name, so that a fifth is still noticed |
| `HistoryGuardTest` knows one table with a number of its own, `history`, and fills tables only by acts | IC-05 names the tables that number themselves and fills the new ones by a reading, an answer and a mark. Every other check stays, for the new tables too |
| `call`, `Transaction`, `insert`, `read` in `SqliteStore` are private | IC-05 makes them visible in the package, nothing more |
| A project's question reads only what may concern it (`ProjectQuestionTest`) | the same holds for records: index over `project` in `source`, and a test that counts steps (IC-05). `ProjectDesk` says what the time of a reply can show (IC-04) |
| `Restore` tells the time of the last entry of `history` | after a reading, an answer or a mark that is too old. It becomes the latest of the last entry of `history`, `source_state` and `record_entry` and the latest mark; a backup with layout `0001` has only `history` (IC-05). "A restore undoes" in `docs/operating.md` names records, answers and marks (IC-07) |
| Made-up layouts of the tests take the next free numbers | nothing to do |
| The lock command and the list of modules in `README.md` | IC-06 adds its two modules |

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| A third asker in the port | a reading that cannot write a rule | the owner's way in could approve |
| A library of tests for the source port | the issue asks for it; another adapter needs it | tests inside the git module cannot be used by others |
| Own small readers of fields and Markdown | the core may have no library, and must say no when unsure | full parsers accept far more than is needed |
| Two small texts that the core writes and the store only keeps | every adapter would otherwise map three more tables and six more types that only the core reads | typed columns stay where a person's decision is stored: the answer and the mark |
| Own connection for JGit | key, redirect, size, time | JGit has no setting for total size, and would hold the key |

## Implementation Concern Map

Seven concerns, one work package each. No split is needed. Order: 01; then 02, 05 and 06 together; then 03; then 04; then 07.

| Concern | Holds | Depends on | Requirements |
|---|---|---|---|
| IC-01 Values and storage port | the property `records`; all types of `core.source` that a port names; the four new `Reason`s; the additions to the storage port; `MemoryStore`, `SourceRecordsContract` and its broken stores. `SqliteStore` throws "not yet" in the new methods until IC-05 | nothing | FR-006, FR-014 (types), FR-022 (types), FR-024, C-001, C-003 |
| IC-02 Reading one record | `RecordReader`, `Sentences`, normal form, what differs, `LinkForm` | IC-01 | FR-003 (kind), FR-004, FR-006 (link), FR-007, FR-018 (faults of a text) |
| IC-03 How decisions stand | `Replacements`, `Standings`, what goes on from earlier readings, `StandingsText`, all examples of the contract, the three real records, `RealRecordsTest` | IC-02 | FR-005 (the two texts), FR-008, FR-009, FR-010, FR-012 (what an answer does to a point), FR-018 (messages), NFR-001, SC-001 |
| IC-04 Reports, questions, answers | `ReadingDesk`, `Records`, desks, refusals, random sequences | IC-03 | FR-001 (who sees), FR-005, FR-006, FR-011 to FR-017, FR-018, SC-002, SC-004 |
| IC-05 SQLite | layout `0002`, `SourceRecords`, cut-off tests, upgrade of a filled database, guard test, steps of a project's question, last time in `Restore` | IC-01 | FR-005, FR-015 (nothing shown), FR-024, NFR-002, SC-003 |
| IC-06 Git | two modules in the build with their lock files; `SourceContract`, `MemorySource`, broken sources, `GitSource` and its parts | IC-01 | FR-002, FR-003, FR-019 to FR-022, NFR-002 (fetch), NFR-003, NFR-004, NFR-007, SC-005, SC-006 |
| IC-07 Server and instructions | settings, runner, log, packaged jar, `docs/sources.md`, the walk | IC-04, IC-05, IC-06 | FR-001, FR-002, FR-017, FR-019, FR-021, FR-023, NFR-004, SC-005, SC-007 |

All packages: NFR-005, NFR-006, C-002, C-005 to C-007. IC-03 and IC-04 are the heart: Opus writes them, another Opus reviews them. IC-06 gets one more review that looks only at security.

| Files | Only owner |
|---|---|
| root `build.gradle`, port types, `Reason` and `ValuesTest`, `MemoryStore`, `kiblet-store-tests` | IC-01 |
| `settings.gradle`, `sonar-project.properties`, and the lock command and list of modules in `README.md` | IC-06 |
| `core/source/`: `RecordReader`, `Markdown`, `Inline`, `Sentences`, `Compare`, `Page`, `Point`, `Report`, `FileFault`, `LinkForm` with the encoding of a path | IC-02 |
| `core/source/`: `Names`, `Replacements`, `Standings`, `Standing`, `Cause`, `StandingsText`; test resources with the real records | IC-03 |
| `core/`: `ReadingDesk`, `Records`, `Kiblet`, desks; `Source` | IC-04 |
| `kiblet-store-sqlite/` | IC-05 |
| `kiblet-source-tests/`, `kiblet-source-git/` | IC-06 |
| `kiblet-server/` with its build and lock file, `docs/`, the rest of `README.md`, `.gitignore`, `examples/` if it is there | IC-07 |

## What can only be seen after the merge

Nothing of the mission's own. The lists get their addresses with issues 7 and 8; until then the tests and the log show them.
