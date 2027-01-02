# Implementation Plan: Kiblet graph: keep a copy of all connections in a graph

**Branch**: `feat/kiblet-graph` | **Date**: 2027-01-02 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-graph-01MBB8TB/spec.md`

**Basis**: `main` after pull request 41 (issue 32). No code starts before that. Work goes into `main` by one pull request.

## Summary

The core gets a small port for a graph, and the storage port one method that gives what was stored after a mark, in parts and without texts. A new module keeps that in ArcadeDB and answers the overview with Cypher. The server makes the graph new after each start, follows with the follower that the charters use, and does everything with the graph on one thread of its own. The owner's desk asks the graph first and the store after that; it uses the graph's answer only if it is from the store's newest position.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: `com.arcadedb:arcadedb-engine:26.12.1`, without the groups `org.graalvm.*`; what it brings is in research R-10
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
| Adapters chosen by configuration, one shared suite for a port | PD-1, PD-2, PD-14; jars from outside come later (BD-6) | pass |
| Test first, 90 percent, CI budget | PD-14, PD-15 | pass |
| Public repository | made-up data only | pass |

## Decisions

### What the graph is given and asked

- **PD-1 The port** is in `core.graph`: `Graph` takes a part and gives a `MapView`; `GraphAdapter` has a name and makes an empty `Graph` in a folder, given as text, for one list of configured sources. No class of it names a database or a file type, so the rule of `CoreArchitectureTest` stays. A later kind of node or link is one more list of a part.
- **PD-2 The feed** is one method of `OwnerView`: `since(configured, after, most)`. A `FeedPosition` is a number in the history and one in the entries of records, and only the store makes it. A `Part` has the projects that exist, the items whose last entry is in it, and the rules whose last change is in it, each as it stands now. To put a part twice, or a newer state early, does no harm, so filling and following are the same code. `most` bounds each list, but a part never ends inside one act: then it has all rules of that act. A part looks at no more than 2,000 entries of records, so that many newer entries of the same records do not make it slow; it can be empty as long as its `upTo` moves forward. The runner asks for 200. SQLite finds the changed rules by one pass over the table of effects. A whole part of 200 rules with 2,000 versions takes at most 65 ms, one while following 2 to 3 ms (R-5). No index is added. The core's `Tally` decides which links count.
- **PD-3 Hanging** is a new question of `MapView`: `hanging(item, withClashes, after, most)`. `Tally` walks breadth first, for every store and for the graph, and remembers for each rule the newest of those one step nearer and the kind of connection. "Replaces a part of" goes one way: from the rule that is replaced in part to the one that does it. The version that a link names belongs to a rule; that rule counts if it is current, also with a newer version. Only a link that names a part connects. A whole replacement does not, neither while it waits nor when the old rule becomes current again. A link of a rule to itself connects nothing. Steps, `from` and `by` are worked out over the whole walk before the list is cut; "newest" is by the first version. Cypher paths of any length are not used: their time has no bound in a circle. Asking once for each step took up to 1.6 ms, so up to 4 seconds on a chain of 2,500 rules; reading all clashes takes at most 180 ms (R-2). Asked of SQLite it holds the store as long as the list of rules of the overview: some 260 to 300 ms when warm, 440 for the first (R-5), and IC-01 measures it itself.
- **PD-4 Cypher.** A class of plain questions talks to an interface with two methods, `ask` and `change`. A second class has all that only ArcadeDB has: its settings, schema, log, files. Questions about one rule or item, and items without a rule, are one-step Cypher. Groups, connections, rules of a choice and what hangs on an item read the current versions and links by one-step Cypher and count with `Tally`. The questions gave the same answers on another database (R-4); that comparison stays out of the repository.
- **PD-5 Who asks.** `OwnerDesk` splits each question of the overview into the part for the `MapView` and the part that adds texts. It gives the first part to a `Beside`, an interface of the core that the server fills, before it asks the store. Then it opens the store, and takes that answer only if its position equals the store's; else it asks `view.map`. The position in the answer is always the store's. `Beside` gives nothing unless the graph is complete; without a graph it gives nothing, at no cost. No other desk has a `Beside`.

### How it does no harm

- **PD-6 One thread.** `GraphThread` owns one thread, and everything of the graph happens on it: looking up the adapter, the folder, open, put, ask, size, close, delete. Nothing of it happens on a thread that starts or stops the server, or on a request, and it begins after the server answers. Settings are read as text and understood there. Whatever is thrown, also `ServiceConfigurationError` and `LinkageError`, makes the graph broken. If a thread of the graph cannot be made, at the start or later, the graph is broken and the start goes on, as in `Charters.start`. All of them are daemons.
  - *Questions* go to the thread only while the graph is complete, it is idle and no part waits; else the store answers at once. Who asks waits at most 2 seconds. After a question that took longer, none is asked for a minute.
  - *What does not come back* within 60 seconds, counted from when it begins, makes the graph broken with the reason `no-answer`. Nothing more is given to the thread. Whoever looks at the state, the runner or `GET /owner/graph`, compares the time at which the call began. If it does come back, the thread closes and deletes the graph. Until then it can use a processor, memory and disk, and the guide says to start the server again.
  - *No interrupt* while the graph is to live on: it can close the files of ArcadeDB (R-6).
  - All waits are one record, as `Follower.Times`, so that tests give short ones.
- **PD-7 The runner** has a `Follower` with one key. Its work reads a part from the store, leaves the store, puts the part, and waits as long as the reading took, so that others get the store. It ends when the position is the newest. It also looks at the limits, every 10 minutes even if nothing changed. After a failure the runner waits inside its turn for the time of the next try; it has the only key, so nobody else waits for it. Only the owner's wish and the stop wake it, so a change makes it neither sooner nor later. 5 seconds after a first failure, doubled up to 1 hour; the count falls back only after an hour without a failure, of whatever sort. An `IllegalArgumentException` of a `MapView` is no failure: the store then gives it.
- **PD-8 Memory.** The graph's thread and all threads that ArcadeDB makes are in one thread group. What nobody catches there makes the graph broken instead of ending the server; the handler only sets a flag. After an `OutOfMemoryError` the graph is closed, deleted and not made again before the next start or the owner's wish. One on the runner's thread counts the same. If the graph's thread died, the runner makes a new one for closing, deleting and the owner's wish. A server thread that dies of it ends the process, as today. ArcadeDB keeps at most 32 MB of pages. Below 300 MB of `Runtime.maxMemory` the graph does not start; with the serial collector that value is about 3 percent less than `-Xmx`, so the guide names an `-Xmx` that is enough for each. `Connections` takes 128 MB from the heap before it halves, only if the setting names a graph and the heap is at least that. **Conditional**: IC-03 and IC-05 measure these numbers; see "Conditional".
- **PD-9 The folder.** In `kiblet.graph-folder` Kiblet makes one folder of its own, `kiblet`, with its mark, `lock`, `starts` and `data`, which the adapter gets empty. Beside `kiblet` only the folder that holds it is made, if it is missing, and the default one is deleted, if it is then empty. Nothing else is made, written or deleted, and no link is followed, for none of these names and for nothing inside `data`. A folder `kiblet` with other content and no mark is not touched. After taking the lock Kiblet looks whether the file is still the one under that name. The lock is kept until the process ends, also when the graph is broken or deleted, and its file is opened only once. `starts` has the number of starts without an orderly stop. It is written beside and renamed, and forced to the disk, before the adapter is used; one that cannot be read counts as three. At three the graph stays broken. If the graph is off, a short thread after the start looks at `kiblet`, and is the only trace of the graph then. If it has the mark, is empty or has only the lock, the thread takes the lock, deletes `data`, `starts`, the mark, the lock and `kiblet`, and ends. Files are for the user of the server only. `kiblet-graph/` goes into `.gitignore`.
- **PD-10 Limits.** The runner looks at the size of `data` (`kiblet.graph-size`, 200 MB) and the free room of its disk (1 GB stays free) before each part and every 10 minutes. Beyond one of them the graph is closed, deleted and broken. ArcadeDB's write-ahead log is off: after a crash the graph is made new anyway, and the log took five times the room (R-3).
- **PD-11 Off** means: the server finds the adapter by `ServiceLoader` only when `kiblet.graph` is set, so no class of ArcadeDB is loaded; no `Follower`, no `GraphThread`, no `HeardStore` for it. The server's code does not name the module; it is there at run time only, and an architecture test says so.
- **PD-12 State and log.** `GET /owner/graph` gives `off`, `making`, `complete`, `behind` or `broken`, a reason from a fixed list, `since`, `upTo` and when it tries again by itself. `POST /owner/graph/attempts` has it made at once. It writes 1 into `starts`, on the graph's thread, after the lock is taken and before the adapter is used. 409 if only a new start of the server helps. The log has one line for each change of state but those between complete and behind. ArcadeDB logs through Kiblet's log from warnings on, at most ten lines in an hour. `logging.level.com.arcadedb` changes the level.
- **PD-13 Stop.** No making begins after the stop began. First a short thread of its own removes `starts`, also if the graph is broken or its thread does not answer, so that orderly stops never count as ends. `starts` is read, written and removed only while this Kiblet holds the lock of a folder with its mark; if it does not hold the lock, the short thread tries to take it, and if it cannot, or the folder has no mark, it leaves `starts`. Writing and removing share one lock in the process, and once the stop began nothing writes it. The graph is closed before the charters and the sources; whatever one of them throws, the others and the store are still closed. Then the graph's thread closes the graph and deletes `data`. Both share 1 second; then the stop goes on, and the next start deletes what is left. `closeStore` counts the runner like the charters, so the store is not waited for while the runner reads. ArcadeDB has a hook of its own that closes open databases when Java ends and waits up to 30 seconds for them (R-11). So the adapter takes each database out of ArcadeDB's register right after opening it.

### Tests and numbers

- **PD-14 Shared tests** in `kiblet-store-tests`: `GraphContract` and `GraphHistories` run `MapContract` and `MapHistories` of issue 32 against a store whose `map` is answered by a graph: a graph in memory on the store in memory and on SQLite, and ArcadeDB on the store in memory. One graph, for one list of sources, follows a whole history; other lists get a new one. `FeedContract` holds the feed for stores: parts of 1, 2 and 100 give the same graph as one part; nothing is missed when a change comes between two parts; a rule comes before its item; a contradicted rule ends and gets a new version; one yes replaces more rules than `most`; many entries of one record and then one of another; a change of a project only; no text is in it. `PlainCount` gets `hanging`, without `Tally`. `MapHistories` gets links that replace a part, whole replacements that wait, and a rule replaced in part that ends and gets a new version. `BrokenGraphs` leaves out one link of each kind, one step, one replaced version, and must fail on fixed data. `MadeUp` gets a chain and a circle.
- **PD-15 Harm tests** in the server.
  - *With a planted adapter*: it throws, sleeps, runs in a busy loop or runs out of memory in each of its constructor, its name, make, put, ask and close; it fills well and then fails on each question; it answers from an older position; its thread dies, or none can be made. Changes during the wait after a failure: the next making comes at its time. Three orderly stops, each during a call that hangs: the fourth start makes the graph. The same after three stops with `size-limit`, and after one stop with too small a heap that follows three ends. A change while the last part is put: the state is behind. A failure that repeats does not fill the log. A wrong name, a wrong size. The lookup throws; an operation on the folder hangs. Many questions in a row while it fills and follows, and it still becomes complete. The running server does ask it: a planted answer that differs, at the newest position, shows in the overview, and in every other state the graph is not asked. A change by a source and one by an agent make it behind and then complete, with the 10 minutes left as they are. A thread that the adapter made runs out of memory, and the default handler of Java, set by the test, is not called; the runner runs out of it while it reads the store. A call comes back after its limit: still `no-answer`, and `data` is gone. A question beside one that hangs, and one just after a slow one. A question that is refused: still complete. In each case: the state and its reason are as the contract says, an approval, `get_rules`, the overview, the start and the stop work in time, the number of makings is as said, nothing outside `kiblet` changed, and the log has nothing of what the failure says: of a throwable only its class is logged.
  - *Folder*: missing, damaged, read-only, used by another Kiblet, with files of the owner named `lock`, `starts` and `data`, links with these names, an empty `starts`, half a graph, a deletion that was cut off; the rights of the files. The limit and the reserve of disk, both given by the test, because the largest data stays below the least that the setting allows.
  - *With the real adapter*: after a fill no file in `data` has a title, text, address, file name or person; a killed process while filling and while following; three kills in a row, and then the owner's wish; a restore; off after on; no port and no file beside `kiblet`.
  - *The addresses*: an unknown record, one on which nothing hangs, parts, without clashes; who may ask; the wish in each state, twice, and beside a try of its own.
  - *In the module*: a call held inside ArcadeDB does not hold up the end of Java.
  - *Off*: the packaged server lists classes, threads and files; a store that fails the test if `since` is called.
- **PD-16 Measurements** by hand with a program that is not committed, `main` against this branch, on the sets of R-1 and the chain and circle: NFR-001 to NFR-010, for NFR-006 the time of `verify` before and after IC-03 and IC-04, the first question of each sort on a new graph, and NFR-004 also on one processor and with a call that never ends. The pull request has the memory with the graph on and off and the size of the server file before and after (SC-009). One weekly test of the full size is in `kiblet-graph-arcadedb`, and the root task `weekly` runs it too.
- **PD-17 Guides**: a new `docs/graph.md` for the operator (on and off, memory, disk, that it needs no backup, what is in the folder and for how long, states and reasons, libraries with licences and notices); `docs/adapters.md` for the feed, `hanging`, a graph adapter, and under "Libraries" that the new ones are the server's also when the graph is off; `docs/approving-app.md` and `openapi/owner.yaml` for three addresses; a line in `docs/operating.md` and `README.md`. A test compares the libraries in the server file with the table of the guide and refuses `org.graalvm` and ArcadeDB's server.

## Existing tests that change

| Test | Change | Why its guarantee stays |
|---|---|---|
| `MapContract`, `MapHistories`, `PlainCount`, `BrokenStores`, `BrokenStoresTest`, `MadeUp` | the new question, two new forms | nothing is taken out |
| tests that implement `OwnerView` or `MapView`, `AdapterJar` | new methods | the same assertions |
| `AllowedTest` | methods of `OwnerDesk` that only read | the list stays complete |
| `OwnerDesk` tests of the overview | none but the constructor of `Kiblet` | the same answers |
| `ConnectionsTest` | cases with the graph | the old cases stay |
| tests of the owner's file against the server | three addresses more | the same comparison |
| tests of the stop of the server | the graph closes too | the same limits of time |

## Risks

| Risk | Answer |
|---|---|
| ArcadeDB hangs with a lock that the store's users need | it has none: nothing of it runs in `store.ask` or `store.change` (an architecture test and PD-15) |
| The memory of the graph ends the server again and again | PD-8, PD-9: three ends and it stays away |
| The feed misses a change, and the graph is wrong but "complete" | random histories that follow; a position is the mark that the store gave with the part; made new at each start |
| A rule contradicts one that comes later | the other rule is made with its identifier alone and does not exist for any question until its own part comes |
| The library is large and brings many others | a fixed version, no GraalVM, a check on both; the operator can leave it off |
| The file grows by 27.8 MB of 30 (R-6) | no other library is added; the size is checked when the pull request is made |

## Conditional

IC-03 begins with a first figure for the whole server: the server, started inside a throw-away program that also fills a graph, with the largest data in both and `-Xmx384m`. Beyond 768 MB it stops there. IC-05 measures it again with what was built. Constants can be changed by the orchestrator; another number than 768 MB only by the owner (BD-4).

## Implementation Concern Map

- **IC-01 What hangs on a record**, without a graph: `hanging` in `Tally` and `MapView`, SQLite, the store in memory, the example, `AdapterJar`, `PlainCount`, `MapHistories`, `MadeUp`; `OwnerDesk`, its address, `openapi/owner.yaml`, `docs/approving-app.md`, `docs/adapters.md`. Depends on pull request 41.
- **IC-02 The port and the feed**: `core.graph`, `since`, `Beside` and the split in `OwnerDesk`, all stores and `AdapterJar`, `FeedContract`, `GraphContract` and `GraphHistories` with a graph in memory that proves them, `BrokenGraphs`, `docs/adapters.md`. Depends on IC-01.
- **IC-03 ArcadeDB**: the module, Cypher, its tests, `settings.gradle`, the server's line for run time and its lock file, the size of the server file, `sonar-project.properties`, the lists of modules in `README.md` and the checks, the licences in `docs/graph.md`. Depends on IC-02.
- **IC-04 The server**: settings, folder, `GraphThread`, runner, state, `Connections`, two addresses, their parts of `openapi/owner.yaml` and `docs/approving-app.md`, `.gitignore`, the planted adapter and its harm tests. Depends on IC-02 and never uses the real adapter. It can be made beside IC-03.
- **IC-05 Proof**: harm tests with the real adapter and the packaged server, measurements, the weekly test and its root task, the rest of `docs/graph.md`, `docs/operating.md`, `README.md`. Depends on IC-03 and IC-04.
