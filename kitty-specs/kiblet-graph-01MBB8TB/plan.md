# Implementation Plan: Kiblet graph: keep a copy of all connections in a graph

**Branch**: `feat/kiblet-graph` | **Date**: 2027-01-02 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-graph-01MBB8TB/spec.md`

**Basis**: `main` after pull request 41 (issue 32). No code starts before that. Work goes into `main` by one pull request.

## Summary

The core gets a small port for a graph, and the storage port one method that gives what was stored after a mark, in parts and without texts. A new module keeps that in ArcadeDB and answers the overview with Cypher. The server makes the graph new after each start, follows with the follower that the charters use, and does everything with the graph on one thread of its own. The owner's desk asks the graph first and the store after that; it uses the graph's answer only if it is from the store's newest position.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: `com.arcadedb:arcadedb-engine:26.12.1`, without the groups `org.graalvm.*`; what it brings is in [research.md](research.md)
**Storage**: SQLite as it is, no new layout; the storage port grows ([contracts/graph.md](contracts/graph.md))
**Testing**: JUnit, shared store and graph tests, random histories, a planted graph that fails, hangs or runs out of memory, the packaged server as a process
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build with one new module, `kiblet-graph-arcadedb`
**Performance Goals**: NFR-001 to NFR-004, NFR-009
**Constraints**: nothing of the graph under the store's lock; the server file grows by at most 30 MB; `verify` by at most 60 seconds
**Scale/Scope**: one owner, 2,500 current rules, 50,000 records

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts | agents, approvals and access never ask the graph (PD-5) | pass |
| Core free of Spring, storage, I/O | PD-1: plain interfaces and records; no Cypher | pass |
| Projects apart, nothing revealed | only the owner asks; agents get nothing new (C-003) | pass |
| Adapters chosen by configuration, one shared suite for a port | PD-1, PD-2, PD-11; jars from outside wait for OD-3 | pass |
| Test first, 90 percent, CI budget | PD-11, PD-12 | pass |
| Public repository | made-up data only | pass |

## Decisions

### What the graph is given and asked

- **PD-1 The port** is in `core.graph`: `Graph` takes a part and gives a `MapView`; `GraphAdapter` has a name and makes an empty `Graph` in a folder for one list of configured sources. No class of it names a database.
- **PD-2 The feed** is one method of `OwnerView`: `changes(configured, after, most)`. A `Mark` is a place in the history and one in the entries of records, and only the store makes it. A part has the projects that exist, the items whose last entry is in the part, then the rules whose last change is in it, each as it stands now: with its current versions, the items that count and the rules that it contradicts. To put a part twice, or to put a newer state early, does no harm, because each item and rule is replaced as a whole. So filling and following are the same code. `most` bounds both lists. A store may give less, but never nothing while there is more, so that a rule with many versions does not hold it for long. SQLite finds the changed rules by one pass over the table of effects: 2 to 3 ms while following, 30 to 55 ms for each part of 200 rules while filling (R-5). No index is added. The core's `Tally` decides which links count, here as in the overview.
- **PD-3 Hanging** is a new question of `MapView`: `hanging(item, after, most)` gives rules with their counts and steps, in the order of the overview. `Tally` walks the clashes breadth first, for every store and for the graph. Cypher paths of any length are not used: more than one database has them, but their time has no bound in a circle. Asking once for each step took up to 1.6 ms, so up to 4 seconds on a chain of 2,500 rules; reading all clashes takes at most 180 ms (R-2, R-3).
- **PD-4 Cypher.** A class of plain questions talks to an interface with two methods, `ask` and `change`. A second class has all that only ArcadeDB has: its settings, schema, log, files. Questions about one rule or item, and items without a rule, are one-step Cypher. Groups, connections, rules of a choice and what hangs on an item read the current versions and links by one-step Cypher and count with `Tally`. The questions gave the same answers on Neo4j 2026.11.0 (R-4).
- **PD-5 Who asks.** `OwnerDesk` splits each question of the overview into the part for the `MapView` and the part that adds texts. It gives the first part to a `Beside`, an interface of the core that the server fills, before it asks the store. Then it opens the store, and takes that answer only if its position equals the store's; else it asks `view.map`. The position in the answer is always the store's. Without a graph `Beside` gives nothing, at no cost. No other desk has a `Beside`.

### How it does no harm

- **PD-6 One thread, one turn.** `Turn` owns one thread, and everything with ArcadeDB happens on it: open, put, ask, size, close. Whoever wants something waits for a stated time: 2 seconds for a question, 60 seconds for a part or for opening. If it takes longer, the graph is broken until the next start and the thread is left alone. A question is not queued: if the thread is busy, the store answers at once. So an answer is never mixed from two positions, and at most one thread can hang. The thread is never interrupted while the graph is to live on, because an interrupt can close the files of ArcadeDB (R-6).
- **PD-7 The runner** has a `Follower` with one key. A turn of work reads a part from the store, leaves the store, puts the part, and waits as long as the reading took, so that others get the store. It ends when the mark is the newest. While the graph is broken, a stored change is only noted and wakes nothing. Times: 10 minutes after a success, 5 seconds after a first failure, doubled up to 1 hour.
- **PD-8 Memory.** The graph's thread and all threads that ArcadeDB makes are in one thread group. What nobody catches there, also `OutOfMemoryError`, makes the graph broken instead of ending the server. A server thread that dies of it ends the process, as today. ArcadeDB keeps at most 32 MB of pages. With the graph on, `Connections` counts 128 MB less. Below 320 MB of heap the graph does not start. **Conditional**: WP04 measures these three and the `-Xmx` for 512 and 768 MB; see "Conditional".
- **PD-9 The folder.** `kiblet.graph-folder` has `lock`, `starts` and the folder `graph`, which has Kiblet's mark and the database. Only `graph` is ever deleted: only with the mark or when it is empty, without following links, under the lock. The mark is written first and removed last. `starts` holds the number of starts without an orderly stop; it is written before the adapter is touched. At three the graph stays broken until an orderly stop sets it back. If the graph is off and the folder exists, a short thread after the start takes the lock, deletes `graph` and `starts`, and ends. Files are for the user of the server only.
- **PD-10 Limits.** Before each part the runner looks at the size of `graph` (`kiblet.graph-size`, 200 MB) and the free room of its disk (1 GB stays free). Beyond one of them the graph is closed, deleted and broken until the next start. ArcadeDB's write-ahead log is off: after a crash the graph is made new anyway, and the log took five times the room (R-3).
- **PD-11 Off** means: the server finds the adapter by `ServiceLoader` only when `kiblet.graph` is set, so no class of ArcadeDB is loaded; no `Follower`, no `Turn`, no `HeardStore` for it. The server's code does not name the module; it is there at run time only, and an architecture test says so.
- **PD-12 State and log.** `GET /owner/graph` gives `off`, `making`, `complete`, `behind` or `broken`, a reason from a fixed list, `since` and `upTo`. The log has one line for each change but those between complete and behind. ArcadeDB logs through Kiblet's log from warnings on. Of its lines at most ten pass in an hour; the rest are counted. `logging.level.com.arcadedb` changes the level.
- **PD-13 Stop.** The runner closes before the store and waits at most 1 second in all. What is then left is deleted at the next start.

### Tests and numbers

- **PD-14 Shared tests** in `kiblet-store-tests`: `GraphContract` runs `MapContract` and `MapHistories` of issue 32 against a store whose `map` is answered by a graph. One graph, for one list of sources, follows a whole history; other lists get a new one. `ChangesContract` holds the feed for stores: parts of 1, 2 and 100 give the same graph as one part; nothing is missed when a change comes between two parts; no text is in it. `PlainCount` gets `hanging`, without `Tally`. `BrokenGraphs` leaves out one link of each sort, one step, one replaced version, and must fail. `MadeUp` gets a chain and a circle.
- **PD-15 Harm tests** in the server, with a planted adapter: it throws, hangs or runs out of memory in each of make, put, ask, size and close; it answers from an older position; its thread dies. In each case an approval, `get_rules`, the overview and the start work, in time. With the real adapter: each folder of User Story 3.1, a link in place of `graph`, a full limit, a killed process while filling and while following, three kills in a row, a restore, off after on. One test with the packaged server and no setting lists classes, threads and files.
- **PD-16 Measurements** by hand with a program that is not committed, `main` against this branch, on the sets of R-1 and the chain and circle: NFR-001 to NFR-005, NFR-007 to NFR-010. `weekly` gets one test of the full size.
- **PD-17 Guides**: a new `docs/graph.md` for the operator (on and off, memory, disk, what is in the folder and for how long, states and reasons, libraries with licences and notices); `docs/adapters.md` for the feed, `hanging` and a graph adapter; `docs/approving-app.md` and `openapi/owner.yaml` for two addresses; a line in `docs/operating.md` and `README.md`.

## Existing tests that change

| Test | Change | Why its guarantee stays |
|---|---|---|
| `MapContract`, `MapHistories`, `PlainCount`, `BrokenStores`, `BrokenStoresTest`, `MadeUp` | the new question, two new forms | nothing is taken out |
| tests that implement `OwnerView` or `MapView`, `AdapterJar` | new methods | the same assertions |
| `AllowedTest` | methods of `OwnerDesk` that only read | the list stays complete |
| `OwnerDesk` tests of the overview | none but the constructor of `Kiblet` | the same answers |
| `ConnectionsTest` | cases with the graph | the old cases stay |
| `FollowArchitectureTest` | the new package may use `follow` | the other rules stay |
| tests of the owner's file against the server | two addresses more | the same comparison |
| tests of the stop of the server | the graph closes too | the same limits of time |

## Risks

| Risk | Answer |
|---|---|
| ArcadeDB hangs with a lock that the store's users need | it has none: nothing of it runs in `store.ask` or `store.change` (an architecture test and PD-15) |
| The memory of the graph ends the server again and again | PD-8, PD-9: three ends and it stays away |
| The feed misses a change, and the graph is wrong but "complete" | random histories that follow; a position is the mark that the store gave with the part; made new at each start |
| A rule contradicts one that comes later | the other rule is made without a place and is not current until its own part comes |
| The library is large and brings many others | a fixed version, no GraalVM, a check on both; the operator can leave it off |
| The file grows by 27.8 MB of 30 (R-6) | no other library is added; the size is checked when the pull request is made |

## Conditional

WP04 measures memory with the packaged server. If 768 MB is not enough with the largest data, or 320 MB of heap is not a safe least, the orchestrator changes PD-8, the guide and the constants, and tells the owner before the pull request, because OD-1 rests on it. If it cannot be met at all, WP04 stops and the owner decides.

## Implementation Concern Map

- **IC-01 The port and the feed**: `core.graph`, `Mark`, `changes`, `hanging`, `Tally`, `Beside` and the split in `OwnerDesk`; SQLite, the store in memory, the example, `AdapterJar`; `ChangesContract`, `PlainCount`, `MadeUp`; `docs/adapters.md` for these. Depends on pull request 41.
- **IC-02 ArcadeDB**: the module, Cypher, `GraphContract`, `BrokenGraphs`, the check of its libraries, licences, lock files, `sonar-project.properties`, the lists of modules; `docs/adapters.md` for a graph adapter. Depends on IC-01.
- **IC-03 The server**: settings, folder, `Turn`, runner, state, `Connections`, two addresses, `openapi/owner.yaml`, `docs/approving-app.md`, the planted adapter and its harm tests. Depends on IC-01; takes the real adapter from IC-02 at run time only.
- **IC-04 Proof**: harm tests with the real adapter and the packaged server, measurements, the weekly test, `docs/graph.md`, `docs/operating.md`, `README.md`. Depends on IC-02 and IC-03.
