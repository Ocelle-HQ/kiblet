---
work_package_id: WP04
title: "The graph in the server"
dependencies:
- WP02
requirement_refs:
- FR-003
- FR-004
- FR-005
- FR-009
- FR-010
- FR-011
- FR-012
- FR-013
- FR-014
- FR-017
- NFR-002
- NFR-008
- NFR-009
- C-002
- C-003
- C-004
planning_base_branch: feat/kiblet-graph
merge_target_branch: feat/kiblet-graph
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-graph. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-graph unless the human explicitly redirects the landing branch.
subtasks:
- T017
- T018
- T019
- T020
- T021
- T022
history:
- at: '2027-01-02T14:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphSettings.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphFolder.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphThread.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphRunner.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphState.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/GraphAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphSettingsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphFolderTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphThreadTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphRunnerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphArchitectureTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphHarmTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/PlantedAdapter.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/GraphAddressesTest.java
- kiblet-server/src/test/resources/META-INF/services/dev.ocelle.kiblet.core.graph.GraphAdapter
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphSettings.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphFolder.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphThread.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphRunner.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/graph/GraphState.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/GraphAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphSettingsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphFolderTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphThreadTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphRunnerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphArchitectureTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/GraphHarmTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/graph/PlantedAdapter.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/GraphAddressesTest.java
- kiblet-server/src/test/resources/META-INF/services/dev.ocelle.kiblet.core.graph.GraphAdapter
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/StoreConfiguration.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/Connections.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/follow/Follower.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/problem/Problem.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/StoreConfigurationTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/ConnectionsTest.java
- .gitignore
- kiblet-server/src/main/resources/application.properties
role: implementer
tags: []
tracker_refs: []
---

# WP04: The graph in the server

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The server makes the graph, follows, asks it, shows how it is and stops it, and nothing that the graph does can harm it. This is shown with a planted adapter that fails in every way.

## Branch Strategy

Planning and merge branch: `feat/kiblet-graph`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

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

Specification: User Stories 3 and 4, *Edge Cases*, FR-003 to FR-017, C-002 to C-004. Plan: PD-1, PD-2, PD-5 to PD-15. Contract: *The storage port*, *The graph*, *Settings*, *Addresses of the owner*. Data model: *State*. Research R-6, R-11.

## Subtasks

### T017: Settings and state

Read as text, without an exception that leaves the class. `GraphState` has the states and reasons of the contract, and one line in the log for each change but those between complete and behind.

### T018: The folder

PD-9, each sentence with a test: what is made, written and deleted, and in which order; links, also inside `data`; files of the owner with each of our names; a deletion that was cut off at each step; the lock under its name; `starts`, also with a stop held just before the lock is taken and just before it is written; the other Kiblet is a process of its own; a stop and a wish while the folder is another Kiblet's or not ours: every file in it stays; the rights. Sizes and free room come from outside, so that a test can give them.

### T019: The one thread

PD-6: one thread in one group, questions only when idle and no part waits, the waits as one record, what does not come back, no interrupt, a lack of memory, a thread that cannot be made.

### T020: The runner and its place in the server

PD-7, PD-8, PD-10, PD-11, PD-13. `Follower` gets only what it needs to run in the group of the graph. `StoreConfiguration` starts it after the charters and closes it first of all, as PD-13 says. `HeardStore` is there if the charters or the graph are on: every writer, also a project and a source, makes a complete graph behind and wakes the runner; the charters still hear only the owner. `StoreConfiguration` gives `Kiblet` the runner as its `Beside`. It lets nothing out, also no `Error`: then the store answers. A making starts with parts of 1, 10, 50 and 100, then 200 (ruling 3); by hand, in the running server at full size, each form, the time of the first parts: more than 150 ms is a hand-back (ruling 6). The runner's work catches a lack of memory itself, since `Follower` swallows what it does not. `GraphArchitectureTest`: the server names nothing of `dev.ocelle.kiblet.graph` or `com.arcadedb`. `GraphRunnerTest`, with a store that notes when it is held: nothing of the graph is called while the runner holds it, and another change gets its turn between two parts. `Connections` as PD-8 says, with cases below, at and above the least.

### T021: The addresses

`GET /owner/graph` and `POST /owner/graph/attempts`, their part of `openapi/owner.yaml` and `docs/approving-app.md`. Who may ask; an agent's key is refused; the wish in each state, twice, and beside a try of its own.

### T022: Harm

Everything that PD-15 lists under *With a planted adapter* and *Folder*. `PlantedAdapter` wraps `MemoryGraph`. In each case an approval, `get_rules`, the overview, the start and the stop work in time; the number of makings is as said; nothing outside `kiblet` changed; the log has nothing of the message of a planted failure, which has a mark and the address of a source in it. Short waits; the whole package at most 20 seconds more for `verify`; note its time before and after.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log
