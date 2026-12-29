---
work_package_id: WP03
title: Guide
dependencies:
- WP02
requirement_refs:
- FR-015
- C-007
planning_base_branch: feat/kiblet-adapter
merge_target_branch: feat/kiblet-adapter
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-adapter. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-adapter unless the human explicitly redirects the landing branch.
subtasks:
- T010
- T011
- T012
history:
- at: '2026-12-29T08:10:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: docs/
create_intent:
- docs/adapters.md
execution_mode: code_change
model: sonnet
owned_files:
- 'docs/adapters.md'
- 'docs/operating.md'
- 'README.md'
role: implementer
tags: []
tracker_refs: []
---

# WP03: Guide

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Branch Strategy

Planning and merge branch: `feat/kiblet-adapter`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log, short.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code in the style of the files around it. No class, option or check beyond this file. Comments only where the reason is not visible.
- Only made-up names. No private paths, no email addresses, no names of tools or people behind this work.
- Plain, short English in messages, comments and pages.
- No git writes and no GitHub writes. Scratch files only in the folder that the dispatch message names. One build at a time. While you work, run only the tests you need; run `verify` at the end.

## Objective

Someone who never saw Kiblet's source writes, tests and runs a storage adapter with one page.

## Subtasks

Decision: PD-11. Content: FR-015 in [spec.md](../spec.md), [contracts/](../contracts/), BD-1.

### T010: `docs/adapters.md`

First for authors, then for operators. Commands to copy. In this order:

1. What an adapter is, what you need (Java 25, a clone of Kiblet at the version you run), and `./gradlew adapterKit`.
2. A new folder with a complete `settings.gradle` and `build.gradle`, the adapter class and its service file. The build file has a task that puts the adapter's jar and its `runtimeClasspath` into one folder. The rules of [contracts/adapter.md](../contracts/adapter.md) in plain words: the form of the name, that `sqlite` is taken, and that an adapter does nothing before it is opened. The clone's `gradlew -p <folder>` runs the build. For the store itself the page explains the port in a few sentences and points to `Store` and to the example. `-PkibletKit=<folder>` with a full path names the kit, because a relative one counts from the folder of the adapter.
3. How the adapter reads its own settings: a prefix of its own, as argument, environment or file. No secret in the log or in an error.
4. The shared tests: the two classes to extend. `newPlace()` gives a new, empty place as a supplier: each `get()` opens a store at that same place, so a second one finds the data of the first. Two places share nothing, because the random histories use several at the same time. A table of the port's promises: tested by the shared tests, or to be proven by the author. For the author remain: surviving a killed process and a power cut, what happens when storage fails, and two servers on one storage. Take the sentences from `Store`, `OwnerView` and `ProjectView`, and the one about two servers from contracts/adapter.md. Promise nothing that these do not say.
5. Libraries: those of the server are used from the server and not packed, and their versions come from the kit; others lie beside the adapter. Load a JDBC driver by its class or use its `DataSource`: `DriverManager` looks for drivers only once, at its first use, so whether it finds one in the folder depends on who used it first. The context class loader. Build the adapter again for another Kiblet.
6. For operators: one folder for the adapter and its libraries, suggested `adapters/`, copied from the folder that the build made; the start command; every way to give the two settings: argument, `KIBLET_STORE` and `KIBLET_ADAPTERS`, a settings file; the log line to look for. The folder setting is off until it is given. A jar there has all rights of the server, so only the operator may write there. To upgrade, empty the folder first.
7. What `kiblet.store` covers (BD-1), that a change of it moves no data, that `backup` and `restore` are for SQLite only. One sentence that data outside the storage port, such as an owner's account later on, stays in a file of its own with every adapter and is not in a backup. It does not name a setting or a file that does not exist yet.
8. The refusals of settings.md, with what to do. A mistyped setting name, or a list where one name belongs, counts as "not set": then SQLite is used, and the log line shows it.

### T011: The other pages

- `docs/operating.md`: one link and two sentences: `backup` and `restore` are for SQLite only, and a change of `kiblet.store` moves no data. The table of refusals points to the guide for messages about adapters.
- `README.md`: the two settings with one example, a link to the guide, `./gradlew adapterKit`, one sentence on `examples/`.

### T012: The walk

From an empty folder, only with the page, copying every command and file literally: build, test, start, see the log line and that no `kiblet.db` is there; then one refusal. Take the store from the example, as the page tells the reader. Do it once more with one small library that the server does not have, used in the adapter, to see that the folder holds what is needed. Correct the page wherever you needed something that is not on it. The commands and their decisive lines go into the Activity Log, with made-up paths.

## Definition of Done

- [ ] Both walks are recorded and needed nothing that the page does not name.
- [ ] Every sentence that FR-015 asks for is there, and every way to give the folder setting (FR-002); the Activity Log maps them in one table.
- [ ] Every message on the page is the one the server prints.
- [ ] `./gradlew verify` passes.

## Reviewer guidance

Follow the page yourself, literally, from an empty folder. Compare its promises with the comments of the port. Read the second half as an operator who does not write Java.

## Activity Log

- 2026-12-29 implementer: T010 to T012 done. Files: `docs/adapters.md` (new), `docs/operating.md` (+3 lines), `README.md` (+2 lines). No code, no new tests, no assertion changed. `./gradlew verify` BUILD SUCCESSFUL in 1m 33s. Tests, all without failure or skip: core 273, store-tests 28, store-sqlite 159, server 63, checks 140, example 20. Line/branch coverage: core 99.2/100, store-tests 98.9/98.6, store-sqlite 98.2/99.5, server 94.3/94.4, checks 98.9/99.1.

  **Walk 1** (from an empty folder holding only a copy of the tree as `kiblet`; files and commands cut from the page by a script; here `/srv/work`):

  ```
  kiblet/gradlew -p kiblet adapterKit                  BUILD SUCCESSFUL
  (the mkdir and cp block)
  kiblet/gradlew -p acme-store build adapterFolder -PkibletKit="$PWD/kiblet/build/adapter-kit"
                                                       BUILD SUCCESSFUL; AcmeStoreTest 16, AcmeRandomHistoriesTest 2, no failure
  (the kiblet-run block)
  java -jar kiblet-server.jar --kiblet.adapters=adapters --kiblet.store=acme
                                                       Storage adapter in use: acme ; no kiblet.db
  same with KIBLET_STORE and KIBLET_ADAPTERS           Storage adapter in use: acme
  same with application.properties                     Storage adapter in use: acme ; no kiblet.db
  ... --kiblet.adapters=adapters --kiblet.store=acmee  exit 1, "... there is none with this name. There is: acme, sqlite. ... it is 'adapters'."
  ```

  **Walk 2** (fresh folder; `implementation 'org.apache.commons:commons-text:1.14.0'` on the page's library line, one call to it in `open`, and the page's `acme.url` lines):

  ```
  build/adapter: acme-store.jar, commons-text-1.14.0.jar, commons-lang3-3.18.0.jar
  ACME_URL=memory: java -jar kiblet-server.jar --kiblet.adapters=adapters --kiblet.store=acme
                                     Storage adapter in use: acme ; no kiblet.db
  without ACME_URL                   cannot open its store: java.lang.IllegalStateException: acme.url is not set
  commons-lang3 jar taken out        cannot open its store: java.lang.NoClassDefFoundError: org/apache/commons/lang3/StringUtils
  ```

  Neither walk needed anything that is not on the page. One difference from the page: the server got `SERVER_PORT=0` to use a free port. The download of libraries into an empty Gradle cache was not tried.

  Also run on the real server: two jars with one adapter, a damaged jar, an empty folder value, `${nope}` in `acme.url`, a YAML list for `kiblet.store` (starts with `sqlite`). Messages as on the page; the `${...}` one stands after `cannot open its store:` when the adapter's setting has it, and the page says so. Not run: the bad file name, the unreadable server file, the bad or null name (taken from `StoreAdapters.java`, `BadFileName.java`).

  | Asked (FR-015, FR-002) | Where in `docs/adapters.md` |
  |---|---|
  | port, shared tests, packaging | "The store", "The shared tests", "The folder of your adapter", "Build and test" |
  | settings; an adapter's own | "Run an adapter" table; "Your settings" |
  | commands to copy; suggested folder | throughout; "Run an adapter" (`adapters/`) |
  | shared libraries, server's version, build again | "Libraries" |
  | promises the shared tests do not prove | table in "The shared tests", rows marked **you** |
  | nothing before opened; no secrets in log or errors | "The rules of an adapter"; "Your settings" |
  | rights of the server, only the operator writes | start of "Run an adapter" |
  | change moves no data; what is covered and not; that file, not in a backup | "What the setting covers" |
  | `backup` and `restore` for SQLite only | "What the setting covers" |
  | folder setting: argument, environment, file | "Run an adapter", "Each can be given in three ways" |

  Choices: the first command is `kiblet/gradlew -p kiblet adapterKit`, so that all commands start in one folder. The example's store keeps its package, so no line of it has to change. In `docs/operating.md` the refusal pointer is one extra row in the table, apart from the two sentences. In `README.md` all is one paragraph under "For developers".

- 2026-12-29 implementer, round 2: review findings 1 to 7 and squad points A to D done in `docs/adapters.md`, `docs/operating.md`, `README.md`. `./gradlew verify` BUILD SUCCESSFUL in 49s; core 273, store-tests 28, store-sqlite 159, server 63, checks 140, example 20; no failure or skip. No code, no assertion.

  **Walk 1** (empty folder in scratch, a copy of the tree as `kiblet`, blocks cut from the page): adapterKit, mkdir/cp, the `unzip -p` command (101 lines, the three interfaces with their comments), build (16 + 2 tests), `kiblet-run`: `Storage adapter in use: acme` by argument, environment, `application.properties`, `-D` and `SPRING_APPLICATION_JSON`.

  **Walk 2** (own package `com.example.acme`, own setting `acme.url`, a log line in `ExampleStore`, `HikariCP:6.3.0` and `h2:2.3.232`, one added test that opens the adapter):

  | page's build file, and | test sees | folder | server sees |
  |---|---|---|---|
  | as written | H2 2.5.252, HikariCP 7.1.0 | the same | the same |
  | `!!` on both | H2 2.3.232, HikariCP 6.3.0 | the same | the same |

  19 tests pass both times. The folder also holds `slf4j-api`, brought by HikariCP; the page says such a copy is not used. With `jdbc:nothing` the start is refused with exit 1 and no `Caused by`; with `--debug` the causes are printed.

  The server got `SERVER_PORT=0` in both walks. In "Libraries" two bullets replace three sentences and more; the sentence on building again for another Kiblet stays in the two places the review asks for (author, operator).
