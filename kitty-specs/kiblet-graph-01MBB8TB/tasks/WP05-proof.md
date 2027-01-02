---
work_package_id: WP05
title: "Proof, numbers and the guide"
dependencies:
- WP03
- WP04
requirement_refs:
- FR-002
- FR-003
- FR-009
- FR-011
- FR-012
- FR-015
- NFR-001
- NFR-002
- NFR-003
- NFR-004
- NFR-005
- NFR-006
- NFR-007
- NFR-008
- NFR-009
- NFR-010
- C-006
planning_base_branch: feat/kiblet-graph
merge_target_branch: feat/kiblet-graph
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-graph. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-graph unless the human explicitly redirects the landing branch.
subtasks:
- T023
- T024
- T025
- T026
history:
- at: '2027-01-02T14:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/test/java/dev/ocelle/kiblet/server/
create_intent:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/RealGraphTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/PackagedGraphTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/WeeklyGraphTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/RealGraphTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/PackagedGraphTest.java
- kiblet-graph-arcadedb/src/test/java/dev/ocelle/kiblet/graph/arcadedb/WeeklyGraphTest.java
- build.gradle
- docs/operating.md
role: implementer
tags: []
tracker_refs: []
---

# WP05: Proof, numbers and the guide

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

With the real library and the packaged server, each criterion of the issue is shown, the numbers are measured, and an operator finds all they need in one guide.

## Branch Strategy

Planning and merge branch: `feat/kiblet-graph`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP05 --agent claude`.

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

Specification: all success criteria and NFRs, BD-4. Plan: PD-15 to PD-17, *Conditional*. Research, all. Quickstart.

## Subtasks

### T023: Harm with the real library

PD-15, *With the real adapter* and *Off*. `RealGraphTest` in the server's process, `PackagedGraphTest` with the server file as a process: killed while filling and while following (filling: enough data that `making` is read before the kill, and if it was over, more data, at most three times, then the test fails; following: changes go on until the process is dead, and the kill comes after some of them were followed), three kills in a row and then the owner's wish, a restore, off after on, a stop while the graph is made, classes, threads and files when it is off. A stop with a call held inside ArcadeDB is proved in the module (T013). At most 15 seconds more for `verify`.

### T024: Measure

PD-16, alone on the computer, `main` against this branch, with a program that is not committed. Begin with the memory: 512 MB without and 768 MB with the graph, and which `-Xmx` fits each. More than 512 MB without it or 768 MB with it, or any number past its limit, is a hand-back. The time of `verify` in all against `main`. All figures go into the log.

### T025: The weekly test

The full size in each form, the chain and the circle: every question from the graph equals SQLite and takes at most five seconds on a slow computer; `MadeUp` has the rules of 200 versions. Then 3,000 changes of one rule that the graph follows, compared at the end. The root task runs the module's `weekly` too.

### T026: The guide

`docs/graph.md` as PD-17 says, with the measured numbers, every default, wait, reserve and least that is named in the plan, each reason with what to do, what is in the folder and how long after the owner removed or refused something, also in copies of the folder, and when to delete it by hand. A line in `docs/operating.md` and `README.md`. Follow the quickstart and the guide once on a new server, as they are written.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log
