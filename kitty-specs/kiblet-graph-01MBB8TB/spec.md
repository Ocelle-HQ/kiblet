# Mission Specification: Kiblet graph: keep a copy of all connections in a graph

**Mission Branch**: `feat/kiblet-graph`
**Created**: 2027-01-02
**Status**: Draft
**Input**: [Issue 33](https://github.com/Ocelle-HQ/kiblet/issues/33), part of [epic 26](https://github.com/Ocelle-HQ/kiblet/issues/26). Baseline: `main` at `a318aa8`, and the branch of pull request 41 (issue 32), which is merged first.

## Intent

SQLite holds the rules and what they were made from. Kiblet also gets a graph: a copy for questions about connections. No question of today needs it. This mission proves that the graph gives the same answers, and that it can do no harm.

- **Actor**: the owner, who turns it on and asks through an app; the operator, who gives it memory and disk.
- **Trigger**: the setting; then each stored change.
- **Outcome**: the same answers as before, and one new question: everything that hangs on one record.
- **Rule that always holds**: whatever happens to the graph, Kiblet starts, approves, gives rules to agents and answers the owner as if there were none. The one exception is memory, which they share (User Story 3.4, FR-017).

The issue is the confirmed brief; there was no discovery interview.

## Domain Language

The terms of issue 32 hold: item, record, current rule, comes from, clash, group. New are:

| Term | Meaning |
|---|---|
| **Graph** | The copy of the connections, in a graph database inside Kiblet's process. It is made from the store and can be thrown away. |
| **Complete** | The graph has everything up to the newest stored change of any kind: rules, projects and entries of records. |
| **Behind** | There is a stored change that the graph does not have yet. |
| **Hangs on** | A current rule hangs on a record if it comes from it, if a current version of it replaces a part of a rule that hangs on it, or if it clashes with such a rule. The **steps** are the fewest connections from the record to the rule: 1 if it comes from it. |

## Decisions

- **BD-1** (issue 33): SQLite is the store and the truth. The graph never decides which rules count. Rules for agents, approvals, exceptions and access read only the store.
- **BD-2** (issue 33): the graph is an adapter behind a port of the core. ArcadeDB, inside Kiblet's process, is the first one. Another graph database must be able to take its place, so its questions use only Cypher that more than one understands.
- **BD-3** (ground rule of the project): agents never approve; projects stay apart; Kiblet calls no language model.
- **BD-4** (the owner, 2027-01-02): the graph is off until someone turns it on. The guide advises 512 MB of memory for the whole process without it and 768 MB with it. Another number only after asking. The plan measures which `-Xmx` fits each, and the guide gives both figures.
- **BD-5** (the coordinating agent, reported to the owner): "hangs on" follows three kinds of connection: comes from, replaces a part of, clashes. Each entry says its steps, the rule it hangs on and the kind of connection, so that an app can explain it and can leave clashes out. The third kind is not in the addresses of issue 32, and no table is added.
- **BD-6** (the coordinating agent, reported to the owner): a graph adapter from a jar outside the repository comes later; the owner wants it. So the port and its shared tests are in the adapter kit, the setting takes any name, and nothing in the core or the settings assumes ArcadeDB. The loading is a follow-up.

## User Scenarios & Testing

### User Story 1 - The same answers (Priority: P1)

**Independent Test**: ask each question of issue 32 with the graph on and off, on the same data, and compare.

1. **Given** the graph is complete, **When** the owner asks any question of the overview, **Then** the answer is equal to that of the store.
2. **Given** it is off, being made, behind or broken, **When** the owner asks, **Then** the store answers, and nothing in the answer shows it.
3. **Given** a graph in which one connection was left out on purpose, **Then** the shared tests fail.

### User Story 2 - Everything that hangs on a record (Priority: P1)

1. **Given** a record, **When** the owner asks what hangs on it, **Then** each such rule comes once, the newest first, in parts, with its steps, the rule that it hangs on and the kind of connection.
2. **Given** a circle of clashes, a chain over hundreds of rules, or a record of 2,500 rules, **Then** the answer comes in time and is right.
3. **Given** the graph is off, **Then** the same question gives the same answer.
4. **Given** a rule that is reached over a clash, and also without one over more steps, **When** the owner asks without clashes, **Then** it comes with the longer way.

### User Story 3 - It does no harm (Priority: P1)

1. **Given** the folder of the graph is missing, damaged, read-only, used by another Kiblet or not one of Kiblet's, **When** the server starts, **Then** it starts, approves a rule and gives it to an agent.
2. **Given** the graph reached its limit, or the disk has little room left, **When** the owner approves, **Then** it succeeds, and the owner sees that the graph has stopped and why.
3. **Given** the graph hangs or fails while it is made, follows or answers, **Then** the owner still gets an answer, and approvals and `get_rules` do not wait for it.
4. **Given** the memory runs out, **Then** either the graph ends and the owner still gets an answer, or the server ends, nothing stored is lost, and after three such ends in a row it starts without the graph and stays without it.
5. **Given** a forced stop at any moment, and not the third in a row, **When** the server starts again, **Then** the graph becomes complete without anyone doing something.
6. **Given** a restore of an older database, **Then** the graph has nothing newer.

### User Story 4 - On and off (Priority: P1)

1. **Given** no setting, **Then** no class of ArcadeDB is loaded, no thread of the graph runs, and there is no folder.
2. **Given** it was on and is turned off, **When** the server starts, **Then** Kiblet's own folder in the one that is set, or else in the default one, is gone with all that is in it.
3. **Given** it is on, **When** the owner asks how it is, **Then** they see whether it is being made, complete, behind or broken, since when, and why.
4. **Given** it waits or has stopped, **When** the owner asks for it, **Then** it is made at once, or the answer says that only a new start of the server helps.

### Edge Cases

- A rule with 200 versions; a rule with 50 kinds; a change of 200 rules at once; thousands of changes in a row.
- A rule that contradicts one that is ended, itself, or one that came later.
- A rule that is withdrawn and gets a new version; a proposal that gets a no: its record is free again.
- A source for a project that does not exist; two sources that read one place.
- A change that comes while the graph is made, and one between the question to the graph and the look at the store.
- The setting names a folder with other files of the owner: nothing in it is changed or deleted.
- The server stops while the graph is made, or while a question hangs.

## Requirements

### Functional Requirements

| ID | Requirement | Status |
|---|---|---|
| FR-001 | A port of the core describes the graph: what is put in, and what is asked. The core knows no graph database and no Cypher. | Proposed |
| FR-002 | The graph holds rules, records and the links between them: identifiers, numbers, states, the identifiers of projects, also of those without a rule, and the names of kinds of work. A source is only a number in it. It holds no text, title, address, file name or name of a person. | Proposed |
| FR-003 | The graph is made new from the store at each start, after the server answers. It is made for the sources of the settings, which stay the same while the server runs. It reads the store in parts, so that no part holds the store for long and others get their turn between two parts. | Proposed |
| FR-004 | It follows every stored change, and knows up to which change it is complete. | Proposed |
| FR-005 | It answers every question of the overview. Its answer is used only if all of it is from one position and that is the newest one when the store is looked at for the texts. Otherwise, or if it fails, takes too long or is busy with another question, the store answers. | Proposed |
| FR-006 | The owner can ask at a new address which current rules hang on a record, each with its steps, the rule that it hangs on and the kind of connection, with clashes or without them. If several rules are one step nearer, the newest is named; if both kinds of connection join the two, "replaces a part of" is. Order and parts are those of the overview: the newest first version first, whatever the steps. The answer has the position, as the overview. An unknown record is not found; one on which nothing hangs gives an empty list. The graph and the store give the same answer. | Proposed |
| FR-007 | The questions use only Cypher that more than one graph database understands, and ask for one step at a time. What only ArcadeDB has is apart from them. | Proposed |
| FR-008 | One set of shared tests compares a graph with the store: on the stories, the made-up data and the random histories of issue 32. In the random histories one graph, for one list of sources, follows from the first change to the last and is compared on the way; other lists get a graph made new. The shared storage tests check what hangs on a record against a plain count, also on random histories. An adapter from elsewhere can run all of them. | Proposed |
| FR-009 | A setting turns the graph on by the name of its adapter. Without it the graph is off. Others name its folder and the most room it may take. A wrong value leaves the graph broken and the server running. The plan fixes every default, wait, reserve and least heap that is named here, and the guide states them. | Proposed |
| FR-010 | The graph stops when its files have reached its limit, and when less than a stated reserve would stay free on its disk. Both are looked at before each part that it writes. It then deletes its files. A graph that reached its limit is not made again by itself before the next start. | Proposed |
| FR-011 | The graph lies in a folder of its own inside the one that is set. Kiblet deletes only that one, only if it carries Kiblet's mark, and follows no link. It makes, opens and deletes only while it holds a lock, so another Kiblet with the same folder gets no graph and touches nothing. The mark is written first and removed last but for the lock, and a folder that is empty or has only the lock counts as Kiblet's, so a deletion that was cut off is finished by the next start. If the graph was never on, nothing is made, not even the lock. It deletes the graph at a start, after the server answers, and at an orderly stop, also when the graph was turned off; then the server does it without the adapter. Only the user of the server can read the files. | Proposed |
| FR-012 | After a failure the graph is made new, later and later if it fails again within an hour. After a lack of memory it is not made again by itself. A change does not make that sooner. If a question or a part has not come back after a fixed time, it stays broken until the next start, so that nothing piles up. Before it starts the graph, Kiblet writes a note that survives the deletion, and removes it at an orderly stop; if it cannot write it, it does not start the graph. After three starts in a row without an orderly stop the graph stays broken, with this reason, until the server was stopped in an orderly way and started again. The owner can have it made at once at any time, which also ends the count; only after a question or a part that did not come back, a wrong setting or a heap that is too small does that need a new start of the server, and the answer says so. | Proposed |
| FR-013 | The owner can read how the graph is: off, being made, complete, behind or broken, with the reason, since when, and up to which change it is complete. Each change of this state is one line in the log, except those between complete and behind. Health does not depend on it. | Proposed |
| FR-014 | What ArcadeDB logs goes through the log of Kiblet and follows its settings. It writes no file outside its folder, opens no port and sends nothing. A failure that repeats does not fill the log. No line and no reason has a text of a rule or record. | Proposed |
| FR-015 | The guides say how to turn it on and off, what it needs, what is in the folder and how long it stays there after the owner removed or refused something, also in copies of the folder, that it needs no backup, when a folder must be deleted by hand, and how to write another adapter. The file of the owner's interface and the guide for apps have all new addresses. They list the licences and notices of the new libraries. | Proposed |
| FR-016 | The storage port gets two things. For the graph: what was stored after a point that the store itself gave, or all of it, in parts and without texts, with the source that a record is shown from and whether its place is read already worked out. With the graph off nothing calls this. For the owner: what hangs on a record. The shared storage tests, the store in memory, the example and the guide have both, and the guide says what an older adapter must add. | Proposed |
| FR-017 | The graph has a fixed most of memory for its caches, whatever the computer has. Below a stated heap it does not start, and says so. With the graph on, Kiblet lets fewer connections in, by what the graph needs, unless the operator set their number. | Proposed |

### Non-Functional Requirements

| ID | Requirement | Threshold | Status |
|---|---|---|---|
| NFR-001 | Time of an answer with the largest data in each form, and on a chain and a circle of 2,500 rules, from the store with `-Xmx256m` and from the graph with the advised heap. The slowest of 20 calls after one call to warm up, as in issue 32; the first call, also with a file that the system has not read yet, is measured and named in the pull request | at most 1 second | Proposed |
| NFR-002 | Time of an answer when the graph hangs | at most 2 seconds more for the one question that the graph has; others none | Proposed |
| NFR-003 | How long one read for the graph holds the store, largest data. What hangs on a record, asked of the store, holds it as the questions of the overview do; the plan states the measured figure | at most 100 ms; one of the first parts after a start, when the code runs for the first time, at most 150 ms | Proposed |
| NFR-004 | Time of an approval and of `get_rules` while the graph is made and follows, against off | median at most 10 percent or 5 ms more, the longest at most 250 ms more | Proposed |
| NFR-005 | Memory of the whole server with the largest data | measured, on and off; off: as before | Proposed |
| NFR-006 | The check of a pull request | under 12 minutes, at most 60 seconds more than before | Proposed |
| NFR-007 | The server file | grows by at most 30 MB | Proposed |
| NFR-008 | With the graph off: classes, threads, files and time of the start | none, none, none, no change beyond the noise of `main` | Proposed |
| NFR-009 | What the graph adds to a stop | at most 1 second; the store never waits for it | Proposed |
| NFR-010 | Memory with the graph on and all connections busy, with the advised heap and the number that Kiblet chooses | the server does not run out of it | Proposed |

Largest data: 2,500 current rules with ten versions each, 50,000 records, in each form of the made-up data of issue 32.

### Constraints

| ID | Constraint | Status |
|---|---|---|
| C-001 | No table and no layout of the database changes. | Proposed |
| C-002 | Nothing waits for the graph while the store is held, and nothing of the graph runs inside a change. | Proposed |
| C-003 | Agents get no address, tool or answer of the graph, and what they get does not change. | Proposed |
| C-004 | Out of scope: vectors, search, a graph on another server, an address for free Cypher, agents' notes, a graph for agents. | Proposed |
| C-005 | Each new library has an exact version, a licence that fits, and no known open advisory. ArcadeDB's JavaScript parts and its server stay out, and a check says so. | Proposed |
| C-006 | The repository is public: made-up data only. | Proposed |

## Success Criteria

Each is a criterion of the issue.

- **SC-001** For every question of issue 32 the store and the graph give equal answers, on the made-up data and on random histories.
- **SC-002** A graph with one link of any kind left out on purpose fails those tests, with fixed data.
- **SC-003** With the folder of the graph deleted, damaged or read-only, Kiblet starts, approves a rule and gives it to an agent.
- **SC-004** With the graph at its size limit an approval still succeeds, and the owner sees that the graph has stopped.
- **SC-005** After a forced stop halfway, the graph is complete again without anyone doing something.
- **SC-006** No answer comes from a graph that is behind: every answer has the content and the position that the store gives at that moment.
- **SC-007** After a restore of an older database, the graph has nothing newer.
- **SC-008** With the graph off, there is no ArcadeDB in memory and no folder.
- **SC-009** The pull request has the memory of the whole server with the largest data, with the graph on and off, and the size of the download before and after.
- **SC-010** The licences of all new libraries are listed, with their notices.
- **SC-011** The pull request run stays under 12 minutes.

## Key Entities

- **Rule** in the graph: its identifier, its place in the order, whether it is current, and its current versions with state, project and kinds.
- **Record** in the graph: its identifier, its place in the order, its number, who holds it, whether a source in the settings reads its place, and the number of the source that it is shown from.
- **Project** in the graph: its identifier.
- **Links**: rule comes from record; rule says that it contradicts rule; rule replaces a part of rule. Later kinds of nodes and links can be added without changing these.

## Assumptions

- Reports do not exist as items yet. When they do, they come as another kind of item, and the graph gets them without a new kind of link.
- The graph shares the memory of the server. If that runs out, the server ends and is started again, as today. FR-012 and FR-017 keep that from happening again and again.
- The graph is on the computer that runs Kiblet.
- If the questions of issue 29, 30 or 17 are merged first, the graph gets what they added to the overview.
