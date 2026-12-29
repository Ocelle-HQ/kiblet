---
work_package_id: WP07
title: Server and instructions
dependencies:
- WP04
- WP05
- WP06
requirement_refs:
- FR-001
- FR-002
- FR-017
- FR-018
- FR-019
- FR-021
- FR-023
- NFR-002
- NFR-004
- NFR-005
- NFR-006
- C-005
- C-006
- C-007
planning_base_branch: feat/kiblet-source
merge_target_branch: feat/kiblet-source
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-source. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-source unless the human explicitly redirects the landing branch.
subtasks:
- T030
- T031
- T032
- T033
- T034
- T036
- T037
history:
- at: '2026-12-29T09:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/SourceSettings.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/SettingsRefused.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/SourceRunner.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/SourceConfiguration.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/SourceSettingsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/SourceRunnerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/PackagedSourceTest.java
- docs/sources.md
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/**
- docs/**
- README.md
- examples/**
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/*.java
- .gitignore
role: implementer
tags: []
tracker_refs: []
---

# WP07: Server and instructions

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

An operator writes a source into the settings, starts the server and sees in the log what was noticed. A page explains it.

## Branch Strategy

Planning and merge branch: `feat/kiblet-source`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP07 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what this file asks. No class, option or check beyond it. Comments only where the reason is not visible.
- Strict where the promise depends on it: a decision that is wrongly offered, a report lost or doubled, projects apart, the key, hostile input.
- Only made-up names in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-8, PD-9 (server), PD-10, PD-11. Contract: [settings.md](../contracts/settings.md). Walk: [quickstart.md](../quickstart.md). Requirements for the page: FR-023.

### T030: `SourceSettings`

As PD-8 says: values are read as a map of text through the `Binder`, and checked here. A test for each line of settings.md: right, wrong and missing; and for the environment variables. The key is tried as the value of an unknown name, of `every`, of a source with a number left out, and of `kiblet.sources` itself, once with `--debug`: it is never printed. For an `https` address with the host `github.com` and no `.links`, the form is `https://github.com/<path without .git>/blob/{revision}/{file}`; tested with and without `.git`.

The key from `.key-file` is read again at each reading, without the white space around it. Tested: a changed file gives the new key; a missing one fails that reading only; the key written by mistake as the value of `.key-file` is never printed, so the exception of reading that file is neither logged nor kept as a cause.

`RefusedStartAnalyzer` prints `SettingsRefused` and the refusal of the git module.

### T031: `SourceRunner`

Four threads; a source is never read twice at once; the interval counts from the end of a reading. It remembers the last revision in memory only and forgets it after `StoreFailed` or `SourceFailed`. Every `Throwable` is caught, stored as `OTHER` and tried again. If storing fails too, the log says so once and it goes on. At the end it starts no reading, closes the factory of the git module, which ends the running ones, stores nothing more, and only then the store closes; it waits a few seconds at most. Readings that end because the server stops are not stored as failures. The log lines are those of settings.md, with text from outside escaped, also characters that turn the direction of writing or break lines (U+202E, U+2028). Tests use a clock and a `MemorySource`, no waiting for minutes.

### T032: Wiring

`StoreConfiguration` gives the sources to `Kiblet` and one `ReadingDesk` for each source to the runner. It stays the only class that uses `Kiblet`; nothing else reaches the store. It also tells the runner, once per start and for each source with a project, whether that project exists: `ProjectDesk.project()`, asked as the agent "kiblet", refuses with `UnknownProject`. Then the runner logs the line of settings.md. Tested. Without a source no thread starts. The factory of the git module is made all the same: if the folder of the copies is there, it is locked and old copies are deleted (PD-7); if not, none is made. Tested: the last source is removed, and its copy is gone after the next start. The first statement of the server's `main` calls the method of `GitSources` that keeps the key out of the JDK's log. JGit's own log is fixed to warnings, also when a setting names one of its loggers more exactly or the root is at debug: at debug it writes answers of the host, which may hold the key. There is one `GitSources` in the process. The tests of this module may use JGit to make a repository.

`kiblet-server/build.gradle` gets `implementation project(':kiblet-source-git')`, and for tests `kiblet-source-tests` and JGit with the same version. Then the lock files are written again with the README's command; this change counts as reported.

### T033: The packaged jar

`PackagedSourceTest`, in the way of `PackagedJarTest`: the steps of quickstart.md with a local repository; a second record beside it, which never changes; the change of step 4 is made while the server is off, because no test waits for the interval, and the next start logs 0 reports and 1 question, so nothing is reported again; a backup made while the source is read. A run with a key and `--logging.level.root=debug` against an `HttpsServer` of the test that answers 401, trusted through `-Djavax.net.ssl.trustStore`: log, errors, database and backup are searched for the key and its Base64 form. Share the helper of `PackagedJarTest`; its tests and assertions stay.

### T034: Instructions

`docs/sources.md`: everything that FR-023 names, all settings, an example record. Also: no proxy is used, not even one set for Java; repositories with SHA-256 and paths over 4,096 bytes are not read; `-Djavax.net.debug` prints the key; the folder for copies belongs to Kiblet alone, on a drive that keeps the rights of files; a local repository whose files are pipes or on a network folder that does not answer can hold its reading for ever, but no other; the memory that the server needs for a large folder (a full one of 31 MiB passed with 1 GiB); one deleted file can open two questions, its own and one about a record that says it replaces the deleted one; after a yes to a missing file, a decision that was said to wait is said to be left out only when the file is back; while git packs a local repository, one reading may fail and the next is right. Short, for an operator, in the tone of `docs/operating.md`. In `docs/operating.md`: a link; "A restore undoes" also names records noticed since, answers and marks, and says that a restored Kiblet reports again what it noticed after the backup; the copies need no backup; the row for a refusal of the lock. In `README.md`: a sentence in "Status" and a link. `.gitignore` gets `kiblet-sources/` under local data. If the text that `Commands` prints after a restore is no longer true, correct it.

Then follow your own page once, from an empty folder, with the packaged jar, and note what you saw (SC-007).

### T036: The example adapter and its guide

`main` now has storage adapters. The server opens the store through `StoreAdapters`; the runner uses that store. `examples/memory-store` gets the new port methods and passes `SourceRecordsContract` in a test of its own, in the way of its two others, as small and plain as the rest of the example. `MARKED_STORE` in `AdapterJar` gets them too. `docs/adapters.md`: three classes test a store; the files to copy; the new promises in the table; what an adapter must do that no shared test can see (an older entry is kept; a question of a project takes no longer because others have more); and that records, answers and marks are in the store that `kiblet.store` names. Outside authors read the Javadoc of the port: the new types and methods in `core/store` say, for someone who knows only `Store`, what to store and what to give back. Only comments change there.

This part is built first, apart from the others; the dispatch message says where its patch is.

### T037: Since when a report or a question waits

The owner's interface (a later mission) shows how long nobody has acted. The time of an entry is stored, but nothing gives it back.

- Port: `KnownRecord` gets `Optional<Instant> reportedAt`, the time given with the entry `reported`, and `Optional<Instant> askedAt`, the time given with the first entry that has the question of `newest`. No new column, no new layout. Each is there exactly if the report or the question is.
- `WaitingReport` at the owner's desk and `SourceView.Question` show it as `since`. A project's desk does not get it.
- Shared tests: both times come back to the millisecond; the time of a question stays when a newer entry has the same question; another question or report has its own time. One broken store that gives the time of the newest entry must fail. `MemoryStore`, SQLite, the example adapter and the promise table in `docs/adapters.md` go along.
- An old question that comes back with its file has the time when it was first asked.

## Definition of Done

- [ ] Quickstart followed once, with the log lines in the Activity Log.
- [ ] Two sources, one of them hanging: the other is read.
- [ ] `verify` is green; its time is compared with the time before this mission, and measured once with `org.gradle.parallel=true` (not committed).
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.

## Reviewer guidance

Start the server with every wrong setting that you can think of and look for the key. Follow docs/sources.md as someone who knows nothing. Take the source away and bring it back, and count the log lines.

## Activity Log

### WP07 done (implementer), T030 to T034

**Files.** New in `kiblet-server`: `SourceSettings`, `SettingsRefused`, `SourceRunner`, `QuietJGit`; tests `SourceSettingsTest`, `SourceRunnerTest`, `SourceWiringTest`, `PackagedSourceTest`, `Repositories`. Changed: `StoreConfiguration`, `KibletServer`, `RefusedStartAnalyzer`, `build.gradle`, lock file (JGit, JavaEWAH, commons-codec; kiblet-source-tests and JGit for tests). `docs/sources.md` new; `docs/operating.md`, `README.md`, `.gitignore`. No `SourceConfiguration`: `StoreConfiguration` owns runner and store, so the order at the end is plain. `Commands` unchanged: its text after a restore is still true. Outside owned: nothing.

**Gates.** `./gradlew --offline verify --rerun-tasks`: green, 151 s with load 8 to 10 on 4 CPUs (includes check-memory-store). Tests / failed: core 1022/0 (1 skipped), server 132/0, source-git 127/0, store-sqlite 194/0, store-tests 56/0, source-tests 20/0, checks 140/0, example 42/0. Server coverage 98.6 line, 96.7 branch. `:kiblet-server:test` alone 52 s; `PackagedSourceTest` is the largest new part.
With `-Dorg.gradle.parallel=true` (not committed): 154 s, red: two cases of `RecordReaderTest.aHostileTextEndsInTime` passed their 2 s limit under load 13. It also showed two races in `SourceRunnerTest`, now fixed (three runs beside busy loops green).

**Red first.** `SourceSettings`: 43 of 43 red against an empty `read`; analyzer and key-file tests red before their change. Runner and wiring were written before their tests, so red is by planting in a copy:

| Planted | Red |
|---|---|
| no turbo filter for JGit | `jgitLogsNoLessThanWarnings...` |
| stopping reading stored; reading stored after close | `aReadingThatEnds...`; `closingWaits...` |
| revision kept after a failure | `aFailureIsSaidAtItsStartAndAtItsEnd...` |
| no escaping | two escape tests |
| only `Exception` caught | `anythingThrown...` |
| fixed rate; one thread | `theTimeBetween...`; `aSourceThatHangs...` |
| store failure said every time | `afterAStoreFailure...` |
| project never missing | `aSourceIsReadAtTheStart` |
| no filter on the JDK's logger (both places); key logged at debug | `theKeyIsInNoLog...` |
| runner not closed | `theEndOfTheServerEndsAReading...` |
| settings read after the store | `aSourceThatTheGitModuleRefuses...` |

Not seen red: the call of `keepKeyOutOfLogs` in `main` alone (the adapter makes the same call at its first use); the order runner before store. Both by reading.

**Changed assertions.** Only in `SourceSettingsTest` of part 1: `Configured` now holds a `core.source.Source`; same values compared.

**The page, followed with the packaged jar, from an empty folder** (the example `properties` and record taken from the page):
- quickstart: `Source team: read revision 8fdb3573..., 1 reports, 0 questions`; after the change of `doc_status`, one interval later: `... 353fc6fa..., 0 reports, 1 questions`
- repository moved away for two intervals and back: `cannot be read: NOT_REACHED, There is no repository at this path.` once, then `can be read again` once, then `0 reports, 0 questions`
- the record of the page beside a record 1: `1 reports, 0 questions`; `every=5s`: exit 1, `kiblet.sources[0].every must be a time of at least 1 minute, for example 5m.`
- DocKitty at `fc51234`, `docs/adr`: `77 reports, 16 questions`, no file messages (as the trial of the spec: 74 + 3, and 3 + 13); the clone unchanged

**Interpretations.**
- An unknown setting name is not shown: it can be a pasted key. Gaps in the numbers are accepted.
- The log gives a failure as its `Failure` name, then the adapter's message; for anything unexpected only the class name.
- "The project does not exist" is asked once when the server is built and logged when reading starts, after the server is ready.
- JGit is held at warnings by a logback turbo filter, not by a level in `application.properties`.
- A failed start does not close the git module: the process ends.

**For later.** `Copies` does not keep the `FileLock` object, so within one process a second `GitSources` can open the same folder after a garbage collection. One server per process uses it, and other processes are still refused.

### T037 (implementer), since when a report or a question waits
- Port: `KnownRecord.reportedAt`, `askedAt`. MemoryStore, SQLite (no new column; the answers query now reads every entry with a question, so the number of statements is the same), example adapter, `docs/adapters.md` row. Core: `since` on `SourceView.Question` and on `WaitingReport` (empty at a project's desk).
- N-6 of WP04: a missing file's question says "A yes gives agents nothing." where it does.
- Also: `aHostileTextEndsInTime` 2 s -> 20 s (with a pattern planted in `RecordReader` that starts again at every place, all 27 cases still fail). `docs/sources.md`: a missing file's question shows the earlier open reasons.
- `Copies` NOT changed, no test: the JDK keeps a strong set of the locks of each channel (`FileLockTable.locks`), and `Copies` holds the channel. A second open after `System.gc()` was refused with the old code, in a test and in a small program (also `-Xint`).
- Red first: new shared time tests failed with stores that gave no times; broken store `givesTheTimeOfTheNewestEntry` fails exactly the new test; core `since` test red with no time given; "nothing" sentence: 4 tests red.
- Changed assertions: RecordsTest, owner's reports equal the project's apart from `since` (planted: another report kind for the owner, red). ReadingDeskTest (2) and the model of RandomReadingsTest now expect "gives agents nothing" (planted: always "again", red). Contract helpers compare only whether a time is there; the two new tests compare the times. PortTest: constructors, and two more nulls.

### After review 1 (implementer)
- B1: `RefusedStartAnalyzer` answers any YAMLException with "A settings file is not valid YAML, at line N. ..." and no cause. For an unclosed quote N is the line where it opens.
- B2, B3a, B3b, B3d: `docs/sources.md` (the example record is now ADR-0001 without "Supersedes"; "Supersedes" is shown under replacing). New `KeyFileNotReadable` (no message, no cause).
- B3c: `SourceRunner` says a failure once after each start, also if it began before.
- B4: tests for fetch size, fetch time, `every`, the order at the end, and line break and ESC. For them `store`, `runner`, `sources`, `threads` and `stopping` are no longer private.
- N1: the store double now breaks and recovers only at the start of a reading (race gone by construction; the old race was not reproduced by me). N4 done. N2: nothing, the contract has the exception.
- N3: `runner.start()` in the constructor now has a test. Not done: `keepKeyOutOfLogs` in `main` has no test (needs a process whose JDK logger is fetched early; not cheap).
- Red first: restart line (1 line, not 2), KeyFileNotReadable, 5 YAML slips, the log line of a missing key file. Planted, each red: fetch size, fetch time, `every` ignored; store closed first; CONTROL not escaped; start in the constructor; revision kept after a store failure; cause on the key file exception; cause on the YAML analysis.
- Changed assertions: key file (message "The key file cannot be read." -> type, no message, no cause: cause planted, red). Escape test (more characters). `awaitLine` waits with `until` (a line that never comes fails: the size plant). PackagedSourceTest host takes its status and speaks some of git's protocol; the key test passes 401 as before.
- Walk of `docs/sources.md` with the built jar (port 0): first record "1 reports, 0 questions"; newer record "2 reports, 0 questions"; missing key file named, and said again after a restart; YAML slip with `--trace`: line 4, key 0 times.
- Gates: `verify --offline --rerun-tasks` green with check-memory-store (161 s). Tests/failed: core 1038/0 (1 skipped), server 145/0, source-git 127/0, source-tests 20/0, store-sqlite 196/0, store-tests 59/0, checks 140/0, example 44/0. Server coverage 98.7% line, 97.5% branch.

### Last round (implementer), in lane-g
- B1b: broken `SPRING_APPLICATION_JSON` and `!!int`/`!!float` in YAML give a message without text or cause (3 cases red first). Two cosmetic notes done.
- PR-L3: R1 to R4 applied, R5 not; README sentence for J1. For R2 planted: "not accepted yet has not ended" (4 red), proposed records speak too (4 red), wrong entry id (84 red).
- F11: at most 20 file lines per reading, then the number of the others. A changed failure reason is logged once. Red first: reason change, 21 and 25 files.
- `docs/sources.md`: the new limits, the line lost at a stop, the "Superseded by" exception.
- Gates: `:kiblet-server:check` (151/0), `:kiblet-checks:check` (140/0), `check-memory-store` (44/0) green. The whole verify is run by the coordinator.

### After the review of the whole: reading rules (implementer)
- F1: a list of more than 500 points has no numbers (`RecordReader`). 72 records of 250 KB, 17 MiB, 1 GiB heap: second reading 55.6 s -> 9.3 s, `project.reports()` 14.5 s -> 2.3 s. Another caller still waits up to 6.2 s in the store.
- F2: one place, `Inline.isHidden`. A sentence has no such signs any more; link texts, titles, `kind` and section names are compared without them. The normal form (contract 4) keeps them: such a sign is a change of the text. Checked with a browser: every one of variation selectors and fillers in a word left its width as it was, but U+1160 and U+FFA0.
- F3: `Markdown` keeps the columns of all open points, so fences and indented code belong to the innermost one; a tab behind a marker counts as columns; a fence more than 4 columns behind a marker starts nothing. What stands between `--!>` and `-->` is text, without Markdown. Compared with markdown-it, 3 x 80,000 texts: visible "Superseded by" lost in 70, 51, 53 -> 3, 0, 0. The three left: a fence behind odd mixes of empty points or quotes, comments and wrapped lines.
- F5: titles, file names and folders are made once per record. 25 records of links to a title of 200 KB: 28.0 s -> 1.1 s; long paths 3.8 s -> 1.0 s.
- F6: index `record_entry_with_report`; the query stays as it was, SQLite takes the index (test with the query plan). 800,000 rows: 1,259 ms -> 116 ms. 200 revisions of 2,000 records: 299 ms. Stepping from number to number would take 13 ms; not done.
- F7: `Standings.goOn` gets the earlier text (one call in `ReadingDesk.next`). Both `REPLACED` and `HAD_REPLACED` go to a number that has these words now and had others before; otherwise the second renumbering offers it again. `RandomReadingsTest` turns lists. 300,000 random sequences in a program: no replaced words offered again while they stay in the text.
- F8, F9, F10 as section 1 says. A bullet of two columns under "1. a" ends the list too.
- The words for `ITSELF`: "Its sentence is not clear, or the record that it names is missing or cannot be read."
- **For the planner (H-1), not covered:** the words leave the text and come back, or change and come back, in two readings while decision 1 stays replaced: "1. a 2. b", "1. b", "1. b 2. a" offers "a" as 2 without a question. The newest entry does not have the old words any more.
- Red first: 55 new cases (54 core, 1 store). Planted: 26 mistakes, all red but one (the top column popped too), which showed that the special case was not needed; it is gone.
- Changed assertions: `aPointHoldsEverything...` has its bullet inside the point now, two columns end the list (planted: a comment ends the list, red). `manyReasonsAreOne` has 500 decisions, not 1,000 to 10,000, which have no numbers now (planted: no limit of reasons, red). The test of `kind` in other letters has more cases and a new name. Two texts for `ITSELF` (planted: other words, red).
- Real records: 74 clean / 3 in part / 13 whole / 9 not accepted, 0 messages. All 223 states: 203 reports, 35 questions, 28 messages, line by line as before; only the words for `ITSELF` differ.
- Gate: `verify` green (2 m 51 s). Tests/failed: core 1085/0 (1 skipped), store-sqlite 197/0, store-tests 59/0, server 151/0, example 44/0. Core lines 99.7 %, branches 95.8 %.
