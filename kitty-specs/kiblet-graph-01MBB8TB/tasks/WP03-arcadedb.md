---
work_package_id: WP03
title: "ArcadeDB"
dependencies:
- WP02
requirement_refs:
- FR-002
- FR-007
- FR-008
- FR-014
- FR-015
- FR-017
- NFR-001
- NFR-006
- NFR-007
- NFR-010
- C-005
planning_base_branch: feat/kiblet-graph
merge_target_branch: feat/kiblet-graph
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-graph. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-graph unless the human explicitly redirects the landing branch.
subtasks:
- T012
- T013
- T014
- T015
- T016
history:
- at: '2027-01-02T14:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-graph-arcadedb/
create_intent:
- kiblet-graph-arcadedb/build.gradle
- kiblet-graph-arcadedb/gradle.lockfile
- kiblet-graph-arcadedb/src/main/resources/META-INF/services/dev.ocelle.kiblet.core.graph.GraphAdapter
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeAdapter.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeDatabase.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeLog.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/Cypher.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/CypherGraph.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/CypherMap.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeGraphTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeGraphHistoriesTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeDatabaseTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeLogTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/CypherArchitectureTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/LibrariesTest.java
- docs/graph.md
execution_mode: code_change
model: opus
owned_files:
- kiblet-graph-arcadedb/build.gradle
- kiblet-graph-arcadedb/gradle.lockfile
- kiblet-graph-arcadedb/src/main/resources/META-INF/services/dev.ocelle.kiblet.core.graph.GraphAdapter
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeAdapter.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeDatabase.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeLog.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/Cypher.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/CypherGraph.java
- kiblet-graph-arcadedb/src/main/java/dev/ocelle/kiblet/graph/arcadedb/CypherMap.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeGraphTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeGraphHistoriesTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeDatabaseTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/ArcadeLogTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/CypherArchitectureTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/LibrariesTest.java
- docs/graph.md
- settings.gradle
- sonar-project.properties
- kiblet-server/build.gradle
- kiblet-server/gradle.lockfile
- README.md
role: implementer
tags: []
tracker_refs: []
---

# WP03: ArcadeDB

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

A new module keeps the graph in ArcadeDB, inside the process, and passes the shared tests. It is in the server file, and nothing uses it yet.

## Branch Strategy

Planning and merge branch: `feat/kiblet-graph`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. CI also fails on any new finding of the static analysis: no long methods, no deep nesting, no doubled code.
- Nothing of the graph runs inside `store.ask` or `store.change`.
- A test that proves a criterion of the issue says so in a comment, such as `issue 33, criterion 2`; the criteria are SC-001 to SC-011. Only made-up names in test data.
- An existing assertion changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Plain short English in every text. No path of this computer, no address of a person, no name of another product.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Specification: BD-2, BD-4, FR-007, FR-008, FR-014, FR-017, C-005. Plan: PD-1, PD-3, PD-4, PD-6 (no interrupt), PD-8, PD-12 (log), PD-9 (the folder that `make` gets), PD-13 (the hook), PD-17, *Conditional*. All of the data model and the research. Contract: *The storage port*, *The overview*, *The graph*.

## Subtasks

### T012: The first figure, and the module

First the module's build file: exact version, without `org.graalvm.*`; for its tests `kiblet-store-tests` and `kiblet-store-sqlite`, with native access; `test` without the tag `weekly`, and a task `weekly`, as in `kiblet-store-sqlite`; lock files, `settings.gradle`, the server's `runtimeOnly` line. Then, before any other code, the first figure, with a throw-away program in the scratch folder: it starts the server's main class on a database with the largest data (`MANY_CLASHES`) and, in the same Java process, opens a copy of it, reads that with `since` and fills ArcadeDB by the data model, while a client asks the overview of the server. `-Xmx384m`. The figure is the largest resident size of the process. **Beyond 768 MB is a hand-back; stop there.** Put it in the Activity Log and report it at once in any case: WP04 begins after it. Then `sonar-project.properties`, and the module and the command for lock files in `README.md`.

### T013: What only ArcadeDB has

`ArcadeDatabase` makes, opens and closes. Its settings: no write-ahead log, 32 MB of pages, few threads. It is taken out of ArcadeDB's register right after opening (R-11), by a subclass of `DatabaseFactory`. `ArcadeLog` is set before the first use, goes to Kiblet's log from warnings on, at most ten lines in an hour. Tests: no file outside the folder and no `log` folder; no port; a process that ends at once while a call is held inside the database, with the time; the register is empty; the database has 32 MB of pages.

### T014: Cypher

`CypherGraph` puts a part in one transaction by the rules of the data model. `CypherMap` answers all questions of `MapView` by one-step Cypher, and with `Tally` for groups, connections, rules of a choice and `hanging`. Both know only the interface `Cypher` with `ask` and `change`; an architecture test says that they and only they have Cypher, that they name nothing of ArcadeDB, and that no query has a path of variable length. By hand, full size, `-Xmx384m`, each question, also the first: more than 700 ms is a hand-back. Compare the final questions once more with another database that speaks Cypher, outside the repository, with a record that is used, and put only the result in the log.

### T015: The shared tests

`ArcadeGraphTest` and `ArcadeGraphHistoriesTest`. Together with the other tests of the module at most 20 seconds more for `verify`; note the time of `verify` before and after.

### T016: Libraries and licences

`docs/graph.md` begins with the table of libraries, licences and notices of R-10, checked against the lock file, with the texts that the licences ask for where the file has none. `LibrariesTest` reads the server file: each library that the module's lock file has at run time, and the server had not before, is in the table, none is of `org.graalvm` or ArcadeDB's server. Ask OSV for every new library, by name and version only, and put the result in the log. The size of the server file before and after. In `docs/adapters.md`, under *Libraries*: those of the table are the server's also when the graph is off.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log
