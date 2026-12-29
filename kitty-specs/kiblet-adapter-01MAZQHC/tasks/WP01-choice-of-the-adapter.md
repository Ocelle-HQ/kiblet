---
work_package_id: WP01
title: Choice of the adapter
dependencies: []
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-004
- FR-005
- FR-006
- FR-007
- FR-008
- FR-009
- FR-010
- FR-016
- NFR-003
- C-001
- C-002
planning_base_branch: feat/kiblet-adapter
merge_target_branch: feat/kiblet-adapter
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-adapter. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-adapter unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-adapter-01MAZQHC
base_commit: 94d9f599bed1a5a35a9305bb19d23a4faee1987c
created_at: '2026-12-29T08:12:27.104098+00:00'
subtasks:
- T001
- T002
- T003
- T004
- T005
history:
- at: '2026-12-29T08:10:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/StoreAdapter.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteAdapter.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/BadFileName.java
- kiblet-store-sqlite/src/main/resources/META-INF/services/dev.ocelle.kiblet.core.store.StoreAdapter
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteAdapterTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/StoreAdapters.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/AdapterRefused.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/StoreAdaptersTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AdapterJarTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AdapterJar.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/StoreAdapter.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteAdapter.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/BadFileName.java
- kiblet-store-sqlite/src/main/resources/META-INF/services/dev.ocelle.kiblet.core.store.StoreAdapter
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteAdapterTest.java
- kiblet-server/src/**
role: implementer
tags: []
tracker_refs: []
---

# WP01: Choice of the adapter

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Branch Strategy

Planning and merge branch: `feat/kiblet-adapter`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log, short.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code in the style of the files around it. No class, option or check beyond this file. Comments only where the reason is not visible.
- Only made-up names. No private paths, no email addresses, no names of tools or people behind this work.
- Plain, short English in messages, comments and pages.
- No git writes and no GitHub writes. Scratch files only in the folder that the dispatch message names. One build at a time. While you work, run only the tests you need; run `verify` at the end.

## Objective

The server uses the storage adapter that the settings name, from its own file or from one folder. In every other case it does not start, says why, and makes no rules database.

## Subtasks

Decisions: PD-1 to PD-6 and PD-9. Texts and order of the refusals: [contracts/settings.md](../contracts/settings.md). The interface: [contracts/adapter.md](../contracts/adapter.md).

### T001: `StoreAdapter`

The interface of contracts/adapter.md in `dev.ocelle.kiblet.core.store`, only `java.util` types. Its comment holds the five sentences of the contract in short form.

### T002: `SqliteAdapter`

- `BadFileName` moves from the server to `dev.ocelle.kiblet.store.sqlite` and becomes public, with its text unchanged. `Commands` and `RefusedStartAnalyzer` only change their import.
- `SqliteAdapter`: public, name `sqlite`, opens `SqliteStore` with `kiblet.database` through `BadFileName.path`. The default stays in `application.properties`. Announced in `META-INF/services`.
- `SqliteAdapterTest`: its name, a store that works at the given place, the two refusals.

### T003: `StoreAdapters`

Package-private, no Spring type except what it cannot do without: it gets the settings as `Function<String, Optional<String>>` and gives back the open store together with what must be closed. Order: folder, announcements, make and name each adapter, double names, choice, `open`.

- `kiblet.adapters` not set: only the server's own class loader. Set: the files `*.jar` directly in it, sorted by name, in one `URLClassLoader` with the server's loader as parent. An empty value is refused before a path is made. A name that the computer cannot use becomes `AdapterRefused` too: the setting, then the text of `BadFileName`, which holds the value. A test checks both.
- `kiblet.store` not set: `sqlite`. An empty value is an unknown name.
- Read the service entries as PD-4 says: those of the server from its class loader without a cached connection, those of the folder by opening each jar with `JarFile`, so a damaged jar is refused with its name. Do not use `ServiceLoader`.
- The class loader of the folder is the context class loader of the thread while adapters are made, named and opened; the old one comes back in `finally`. After a refusal the class loader is closed.
- Whatever is thrown there, also an `Error`, becomes `AdapterRefused` with the text of its row and the cause. `DatabaseRefused` and `BadFileName` from `open` pass unchanged. A `null` store is refused.
- `AdapterRefused` holds a finished text for the operator. The process then ends with code 1 (ruling 2).

Fast tests in `StoreAdaptersTest`, with the full list of PD-9. The helper `AdapterJar` compiles source text with `javax.tools` against the class path of the test and packs a jar, with or without a service entry and further files. No test adapter is a class of the test source folder. Its store answers questions with an empty view, because later the health answer will read through the port.

### T004: Start of the server

`StoreConfiguration` opens the store through `StoreAdapters`, with `Environment.getProperty` as the settings. Its field becomes a `Store`; at the end the store is closed first, then the class loader, also when closing the store fails. Log once after the opening: `Storage adapter in use: <name>`. `RefusedStartAnalyzer` also knows `AdapterRefused`. Only `Kiblet` stays a bean.

### T005: Tests with the packaged server

`AdapterJarTest` with the list of PD-9. The changed class in the jar with foreign settings is a copy of a core class that the jar's adapter uses in `name()`, changed so that it throws when it is loaded; `StoreAdaptersTest` has the same case. One more case: `backup` works with `KIBLET_STORE` set to an unknown name and `KIBLET_ADAPTERS` to a folder that is not there. Take the way of starting and stopping a process from `PackagedJarTest`; what both need goes into one small shared class, and the assertions of `PackagedJarTest` stay as they are. At most four processes at a time. No fixed port, no fixed waiting time where a condition can be awaited. After a green and a red run no process is left.

## Definition of Done

- [ ] `./gradlew verify` passes, coverage of each module at least 90 percent. The time of `:kiblet-server:test` before and after is in the Activity Log.
- [ ] Every row of the table in settings.md has a test that checks its text, and every case of PD-9 is there; the Activity Log maps them in one table.
- [ ] No assertion of an existing test changed.
- [ ] Red shown once by planting, then taken back: the folder is loaded with a loader that asks the folder first (the changed core class then turns red); every adapter is opened; the check for one adapter in two jars is left out.
- [ ] No rules database in the repository after `verify`.

## Reviewer guidance

Try to make the server use SQLite without being asked: wrong case, blanks around the name, an empty value, a folder with a damaged jar. Look for a refusal that shows a stack trace or a secret, and for a process that stays. Check that a jar in the folder cannot change a setting or a class of the server.

## Activity Log


### Implementation (WP01)

**Files.** New: `StoreAdapter` (core); `SqliteAdapter`, `BadFileName` (moved from the server, text unchanged), the service entry, `SqliteAdapterTest` (SQLite module); `StoreAdapters`, `AdapterRefused`, and the tests `StoreAdaptersTest`, `AdapterJarTest`, `AdapterJar`, `PackagedServer` (server). Changed: `StoreConfiguration`, `RefusedStartAnalyzer`, `Commands` (one import), `KibletServer`, `PackagedJarTest` (its way to start a process moved to `PackagedServer`, also the check for Java warnings; no assertion changed), `StoreConfigurationTest` (one test added).

**Tests, coverage, time.** `./gradlew --offline clean verify --no-build-cache`: green, 1 min 20 s. No test failed.

| Module | Tests | Lines | Branches |
|---|---|---|---|
| core | 273 | 99.2 % | 100 % |
| store-sqlite | 159 | 98.2 % | 99.5 % |
| store-tests | 28 | 98.9 % | 98.6 % |
| server | 63 | 94.3 % | 94.4 % |
| checks | 140 | 98.9 % | 99.1 % |

`:kiblet-server:test --rerun`: 20.4 s before, 33.8 s after; `AdapterJarTest` takes about 15 s of it. No `*.db` file in the worktree and no server process left, after green and red runs.

**Deviation from PD-5 and T003: `AdapterRefused` is not an `ExitCodeGenerator`.** Built as planned, the start showed the message and then a stack trace, and a process with a left thread did not end. For an exit code Spring Boot publishes an event in the context that failed to start; a listener of the actuator (`startupTimeMetrics`) is made for it and fails ("has not been refreshed yet"), so the exit code is never set. Now `KibletServer` ends the process with 1 when an `AdapterRefused` stopped the start. The contract (exit 1, message, no stack trace) holds as written.

**Red first.** `./gradlew --offline --continue :kiblet-store-sqlite:test --tests '*SqliteAdapterTest' :kiblet-server:test` with a `StoreAdapters` that always opens SQLite and an empty `SqliteAdapter`: "4 tests completed, 4 failed" and "63 tests completed, 39 failed", mostly `Expected dev.ocelle.kiblet.server.AdapterRefused to be thrown, but nothing was thrown` and `expected: <acme> but was: <sqlite>`.

**Planted, then taken back** (`:kiblet-server:test --tests '*StoreAdaptersTest' --tests '*AdapterJarTest'`):

| Mistake | Red | Decisive line |
|---|---|---|
| the loader asks the folder first | `aJarCannotReplaceAClassOfTheServer`, "a jar with settings, Spring parts and a changed class" | `NumberFormatException: For input string: "the changed class"` |
| every adapter is opened | 19 cases | `a rules database ==> expected: <false> but was: <true>` |
| one adapter in two jars not checked | `oneAdapterInTwoJarsIsRefused`, "one adapter in two jars: refused" | `Expected ...AdapterRefused to be thrown, but nothing was thrown` |
| context class loader not set | `anAdapterFindsAServiceOfItsOwnInOpen` | `NoSuchElementException: No value present` |
| jars not closed after a refusal | `aRefusalClosesTheJars` | `Expected java.lang.ClassNotFoundException to be thrown` |
| jars closed before the store | `theEndClosesTheStoreAndThenTheJars` | `but was: <java.lang.NoClassDefFoundError>` |
| no exit after a refusal | "an adapter that leaves a thread and does not open" | `did not end` |

**Rows of settings.md and cases of PD-9.** S is `StoreAdaptersTest`, J is `AdapterJarTest` (packaged server).

| Row or case | Test |
|---|---|
| Row 1, folder: not there, a file | S `aFolderThatCannotBeReadIsRefused` |
| Row 1, empty value | S `anEmptyValueIsNotTheWorkingFolder` |
| Row 1, unusable name | S `aFolderNameThatThisComputerCannotUseIsRefused` |
| Row 2, damaged jar | S `aDamagedJarIsRefused` |
| Row 3, missing class | S `aMissingClassIsRefused` |
| Row 3, cannot be made | S `anAdapterThatCannotBeMadeIsRefusedWithTheRealCause` |
| Row 3, bad name | S `anImproperNameIsRefused` |
| Row 4, two classes with one name | S `twoAdaptersWithOneNameAreRefused` |
| Row 4, one adapter in two jars | S `oneAdapterInTwoJarsIsRefused`, J |
| Row 4, an outside `sqlite` | S `anOutsideAdapterCannotBeSqlite` |
| Row 5, unknown name | S `anEmptyFolderAddsNothing`, `withoutAFolderTheRefusalSaysSo`, J |
| Row 5, empty or wrong-case store setting, blanks | S `namesAreComparedExactly` |
| Row 6, fails or gives `null` | S `aStoreThatDoesNotOpenIsRefused` |
| Row 6, missing library in `open` | S `aMissingLibraryIsRefused` |
| Row 6, SQLite's own refusals | S `theRefusalsOfSqliteStayAsTheyAre`, `SqliteAdapterTest`, `StoreConfigurationTest` |
| Order of the rows | S `theChecksHaveAFixedOrder` |
| The four rows of the issue, same checksum | J, cases 1 to 4 and the last |
| Folder setting off, jar in the usual place | J |
| Jar with settings files, auto-configuration, changed class | J; the changed class also S |
| Secret reaches the adapter, not the output; also when refused | J, cases 4 and 3 |
| Left thread, then a failed `open` | J |
| `backup` reads neither setting | J |
| Class named twice in one file | S `aServiceEntryIsReadLikeJavaDoes` |
| Empty folder | S `anEmptyFolderAddsNothing` |
| Library beside the adapter; own service in `open` | S `anAdapterUsesALibraryBesideIt`, `anAdapterFindsAServiceOfItsOwnInOpen` |
| Log line, once | J, every start that succeeds |

**Interpretations.**
- A setting whose value has a `${...}` that cannot be replaced: Spring's message holds the value, so the refusal names only the setting and does not keep the cause. Test: `aSettingWithABrokenPlaceholderIsNamedButNotShown`.
- The cause is shown with its kind, for example `java.lang.IllegalStateException: no connection`, because the message of some errors is only a class name.
- Without the folder setting the class loader of the folder is there but has no jar in it, so there is one path for both cases.
- A folder whose name ends in `.jar` is not a jar and is passed over.
- The server's own place in a message is "the server file".
