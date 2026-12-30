# Mission Specification: Kiblet core: rules, versions and approvals, kept safe in SQLite

**Mission Branch**: `feat/kiblet-core`
**Created**: 2026-12-28
**Status**: Draft
**Input**: [Issue 3](https://github.com/Ocelle-HQ/kiblet/issues/3), part of [epic 1](https://github.com/Ocelle-HQ/kiblet/issues/1). Baseline: `main` at `d9e029a`, plus the base mission ([issue 2](https://github.com/Ocelle-HQ/kiblet/issues/2)).

## Intent

Kiblet's promise is that only a rule a person approved counts, in the version that person saw. This mission builds that promise, and the place where the truth is kept.

- **Actor**: a program that calls the core. Later missions put a door for the owner and one for agents in front of it. The operator also acts: they start the server, make a backup and restore it.
- **Trigger**: someone proposes a rule, answers a proposal, replaces or withdraws a rule, or asks which rules are in force.
- **Outcome**: the caller gets exactly the rules in force that it may see. Everything that ever happened can still be read by the owner.
- **Rule that always holds**: a rule is in force only if a person approved exactly this version, and it was not replaced or withdrawn.

The issue is the confirmed brief. It has no open product decisions, so there was no discovery interview.

## Domain Language

| Term | Meaning | Avoid |
|---|---|---|
| **Rule** | Something agents must follow. It has an identifier that stays the same, and one or more versions. | memory, policy |
| **Version** | One fixed content of a rule: text, reason, priority, where it applies, and links. It never changes. Numbered 1, 2, 3 within its rule. It also has an identifier of its own that is never used again, not even after a restore. Every change that names a version uses this identifier; the number is for reading. | revision, edit |
| **Proposal** | A version that waits for an answer. | draft |
| **Answer** | A yes or a no to one version, by one person, at one time. | vote |
| **In force** | Approved, and not replaced or withdrawn. | active, valid |
| **Where it applies** | One project or all projects, and optionally kinds of work and file paths. | scope |
| **Public permission** | A separate yes that lets public projects see exactly this version. | publish |
| **Person, agent** | The two kinds of identity. Only a person can answer. | user |
| **Source** | Where a rule comes from. It is the link `comes from`, not a field of its own. | origin |
| **Asker** | Who a question or change is made for: one project, or the owner. | tenant |
| **History** | Every change, in order. Entries are only added. | log |

## The life of a version

```mermaid
stateDiagram-v2
    [*] --> Waiting: proposed
    Waiting --> Outdated: a newer version is proposed, or the rule is withdrawn or replaced as a whole
    Waiting --> Rejected: a person says no
    Waiting --> InForce: a person says yes
    InForce --> Replaced: a newer version, or a rule that replaces it as a whole, gets a yes
    InForce --> Withdrawn: a person withdraws it
```

Outdated, rejected, replaced and withdrawn are final. The rule can come back only as a new version with its own yes.

## User Scenarios & Testing

### User Story 1 - Only an approved version counts (Priority: P1)

An agent proposes a rule. The owner reads it and says yes or no. Only after a yes, and only in that version, does the rule count.

**Why this priority**: This is the product.

**Independent Test**: Propose, answer, replace and withdraw rules through the core, and ask after each step which rules are in force.

**Acceptance Scenarios**:

1. **Given** a proposed rule, **When** anyone asks for rules in force, **Then** it is not returned.
2. **Given** a waiting version 1, **When** a person says yes to version 1, **Then** exactly that version is in force. The history says who answered, and when.
3. **Given** a waiting version 1, **When** a person says no, **Then** it is never in force.
4. **Given** version 1 in force, **When** version 2 is proposed that differs only in text, reason, priority, kinds, paths, project or links, **Then** version 1 stays in force until a person says yes to version 2. After a no it also stays.
5. **Given** version 2 is proposed while version 1 still waits, **When** a person answers version 1, **Then** the answer is refused and names version 2 as the newest.
6. **Given** a waiting version, **When** an agent answers it, **Then** the answer is refused and nothing changes. The same holds for a withdrawal, a public permission and a change to a project.
7. **Given** a waiting version, **When** two answers arrive at the same time, **Then** one counts. The other is refused, and the refusal says which answer counted.
8. **Given** any random sequence of changes, **When** rules in force are read after each step, **Then** no proposed, outdated, rejected, replaced or withdrawn version is among them, and every version that should be in force is. A failing run prints its seed.
9. **Given** version 1 in force and version 2 waiting, **When** a person withdraws version 1, or another rule replaces it as a whole, **Then** nothing of the rule is in force, and a yes to version 2 is refused with the reason.
10. **Given** version 2 in force, **When** a person withdraws version 1, **Then** it is refused and names version 2.

---

### User Story 2 - Projects stay apart, private stays private (Priority: P1)

A program asks for one project. It learns nothing about another project, and a public project gets nothing that a person did not release.

**Why this priority**: One leak destroys trust in the product.

**Independent Test**: Fill the store with rules of two projects and of all projects, some with public permission. Ask as each project.

**Acceptance Scenarios**:

1. **Given** rules of projects A and B, **When** a question is asked for A, **Then** the answer is the same as if the rules of B did not exist. This includes counts, links, numbers and refusals. A rule that was moved from B to A counts as a rule of A (assumption 9).
2. **Given** a public project, **When** it asks for its rules, **Then** it gets only versions in force with a public permission, without their source and without any hint that other rules exist.
3. **Given** a private project with rules in force, **When** a person makes it public, **Then** only the rules with a public permission are still returned.
4. **Given** a version with public permission, **When** a newer version gets a yes, **Then** public projects get neither version until a person also releases the newer one.
5. **Given** an identifier of a rule of B, **When** a change for A names it, **Then** the refusal is the same as for an identifier that does not exist.
6. **Given** a rule that a public project proposed and that is in force without a public permission, **When** a change for that project names it, **Then** the refusal is the same as for an identifier that does not exist.
7. **Given** a program that replaces a rule, or makes a project public, **When** another asks at the same time, **Then** its answer shows one moment: all from before or all from after.

---

### User Story 3 - A crash never leaves half a change (Priority: P1)

The server is killed, or two programs act at once. The truth is still complete.

**Why this priority**: An approval that is confirmed and then lost, or half stored, breaks the promise.

**Independent Test**: Kill a process at different points of an approval and a replacement, start again, and compare with the old and the new state.

**Acceptance Scenarios**:

1. **Given** an approval or a replacement in progress, **When** the process is killed at any point, **Then** after a restart either the old or the new state is complete, and the database's own integrity check passes.
2. **Given** a change that was confirmed to the caller, **When** the process is killed right after, **Then** the change is still there.
3. **Given** a running server, **When** a second one starts with the same database, **Then** the second stops with a message that names the file and the reason. The first is not disturbed.
4. **Given** a database from a newer Kiblet, **When** this Kiblet opens it, **Then** it refuses with a clear message and the file stays exactly as it was.

---

### User Story 4 - Everything that happened can be read (Priority: P2)

The owner reads every version of a rule, with who approved it and when.

**Why this priority**: It lets a person check what counted at any time.

**Independent Test**: Make several versions with different answers and read them back. Try to change the history behind Kiblet's back.

**Acceptance Scenarios**:

1. **Given** a rule with several versions, **When** the owner reads it, **Then** each version is there with its content, state, answer, person and time.
2. **Given** a stored history, **When** someone updates, deletes or replaces an entry directly in the database, over a connection with default settings, **Then** the database refuses each of the three.

---

### User Story 5 - The operator can go back (Priority: P2)

The operator makes a backup while the server runs, and restores it into an empty server.

**Why this priority**: The database is the only truth. Without a backup a broken disk loses every approval.

**Independent Test**: Make a backup while changes are written, restore it elsewhere, and compare.

**Acceptance Scenarios**:

1. **Given** a running server with changes being written, **When** the operator makes a backup, **Then** the backup holds one complete moment, and the server goes on.
2. **Given** that backup and no database, **When** the operator restores it and starts the server, **Then** rules and history are the same as at that moment.
3. **Given** an existing database or a running server, **When** the operator restores onto it, **Then** it is refused and nothing is overwritten.
4. **Given** no database but a file that SQLite left beside it, **When** the operator restores, **Then** it is refused and names that file.
5. **Given** a backup or a restore that is cut off at any point, **When** the operator tries again, **Then** no half file is in the way, and none was taken for a whole one.
6. **Given** a restore that is not finished, **When** a server or a second restore starts with the same database, **Then** it is refused and nothing is overwritten.

---

### User Story 6 - Another store can prove itself (Priority: P2)

Someone who writes another storage adapter runs the same tests as SQLite.

**Why this priority**: Issue 4 builds on it, and it keeps SQLite's behaviour from becoming an unwritten rule.

**Independent Test**: Run the shared tests against SQLite and against stores that are broken on purpose.

**Acceptance Scenarios**:

1. **Given** the shared tests as a library, **When** a store from another build uses them, **Then** it needs nothing from the server or from SQLite.
2. **Given** a store broken on purpose, for example one that forgets the history, **When** the shared tests run, **Then** they fail and name what is wrong.

### Edge Cases

- A version is proposed that equals the waiting one or the one in force: refused, because nothing changed. For a project this means what it was given or proposed itself, so the refusal confirms nothing hidden. After a no or a withdrawal the same content may be proposed again.
- A rule is withdrawn or replaced as a whole while a newer version waits: the newer version becomes outdated, because the person would say yes to a change of something that no longer counts. The same content can be proposed again.
- A rule replaces another as a whole, but that one has a newer version in force by the time of the yes: the yes is refused, because the person saw something else. A no is still possible.
- A rule replaces only a part of another: both stay in force, and the link says which part. Kiblet does not judge text.
- A project is unknown, or is made twice: refused.
- A rule of one project names a kind of work that the project does not have: refused, with the list. A rule for all projects may name any kind. Taking a kind off the list later changes no rule.
- The clock goes back: the order of the history does not depend on time.
- The text holds characters that a person cannot see: refused, so that what was approved is what was seen (FR-006).
- The disk is full or the file cannot be written: the change is never confirmed. If Kiblet cannot tell whether it was stored, it says so.
- A backup is damaged, is not from Kiblet, or is from a newer Kiblet: restoring it is refused.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | Projects | A person can make a project with an identifier, a name and a list of kinds of work, make it public or private again, and change the list. A new project is private. | 2 | High | Open |
| FR-002 | Rule content | A version holds text, reason, priority, where it applies, and links. Its source is the link `comes from`: at most one, and optional. It applies to one project or to all, and can name kinds of work and file paths. | 1 | High | Open |
| FR-003 | Priority | Priority is P0 or P2. If it is not given, it is P0. | 1 | High | Open |
| FR-004 | Propose | A person or an agent can propose a new rule, or a new version of a rule. Every difference in content, links included, is a new version with the next number. Order and repetition in the lists of kinds and paths are not a difference. | 1 | High | Open |
| FR-005 | One waiting version | A rule has at most one waiting version: the newest. An older waiting version becomes outdated. When a rule is withdrawn or replaced as a whole, its waiting version becomes outdated too. | 1 | High | Open |
| FR-006 | What you see is what counts | Text is kept and returned exactly as proposed. Refused, with the position of the first one: control characters except tab, line feed, and a carriage return directly before a line feed; U+2028, U+2029, U+FFF9 to U+FFFB, the 66 noncharacters of Unicode (U+FDD0 to U+FDEF, and every code point that ends in FFFE or FFFF), the format controls of Egyptian hieroglyphs (U+13430 to U+1343F), unpaired surrogates, and every character that Unicode marks as `Default_Ignorable_Code_Point` except U+200C, U+200D, U+FE0E and U+FE0F. A text of nothing but these four and white space is refused as blank. This holds for every text a person reads before a yes. Each text has at most 10,000 characters and each list at most 50 entries. The refusal names the limit. | 1 | High | Open |
| FR-007 | Answer | A person can say yes or no to one version, named by its own identifier. An answer is refused when the version is not the newest or no longer waits. The refusal names the newest version, or the answer that already counted, or says that the rule was withdrawn or replaced. If the version already has an answer, the refusal always names that answer, and the newest version too if there is one. | 1 | High | Open |
| FR-008 | Persons only | Answering, withdrawing, giving a public permission, and every change to a project are refused for an identity that is not a person. The core checks this itself. A refused change leaves no trace in rules or history. | 1 | High | Open |
| FR-009 | In force | A version is in force from its yes until a newer version of the rule gets a yes, another rule that replaces it as a whole gets a yes, or a person withdraws it. | 1 | High | Open |
| FR-010 | Links | A version can say where it comes from, which version of a rule it replaces (as a whole, or which part), and which rules it contradicts. A link to a rule or version names one that exists, never one of its own rule. The source is kept as given; Kiblet does not check that it exists. Only replacing as a whole changes what is in force, and only at the yes. | 1 | High | Open |
| FR-011 | Limits of replacing | A rule can replace as a whole only a version that is in force, and only if it applies in every project where that one applies. This is checked at the proposal and again at the yes. Kinds and paths are not compared. A new version may keep the link to a version that this rule already replaced: it has no new effect and is not checked again. For a project this holds only for a link that it may see (FR-015). | 1, 2 | High | Open |
| FR-012 | Withdraw | A person can withdraw one named version that is in force. Any other version is refused, and the refusal names the version in force, if there is one. | 1 | High | Open |
| FR-013 | Public permission | A person can allow one version that is in force for public projects, naming that version. The permission does not pass to a newer version. | 2 | High | Open |
| FR-014 | Asker | Every question and every change names its asker: one project, or the owner as a person. There is no call without one, neither in the core nor in the storage port. An identity that is not a person and names the owner as asker is refused, for questions and for changes. | 2 | High | Open |
| FR-015 | Answer to a project | A project gets the versions in force that apply to it or to all projects, and of the links to rules only those to rules that it also gets, and to versions that are or were in force for it. A private project also gets the source. It does not get waiting versions, history or names of people. A public project gets only versions with a public permission, no `comes from` link, and no link to a version without a public permission. | 2 | High | Open |
| FR-016 | Changes for a project | A change made for a project can only be a proposal. It is for that project or, for a new rule, for all projects. Naming another project is refused in the same way whether it exists or not. The change can name a rule, also in a link, only if the project gets that rule now, or if the rule was first proposed with this project as asker and none of its versions was ever in force. A link to a version names only one that the project gets, one that a link it gets already names, or one that it proposed itself. A source is not checked against this. Any other rule or version is refused as unknown. For a rule that the change may name, a new version is possible only if every version so far applies to this project alone; otherwise the refusal says only that new versions of this rule come from the owner. These refusals come before any other check of that rule. No reply to a project holds the order of the history or a count of other changes, apart from version numbers. | 2 | High | Open |
| FR-017 | Answer to the owner | The owner can read all projects, all rules in force, all waiting proposals, and each rule with every version, its state, answer, person, time and links. | 4 | High | Open |
| FR-018 | History | Every change adds an entry with its order, time and identity. Nothing is overwritten or removed. | 4 | High | Open |
| FR-019 | Storage port | The core reaches storage only through a port. A change is one transaction: rule, links and history together, or nothing. The checks of a change run inside its transaction, and changes run one after the other. Everything that one question returns is read from one moment. | 3, 6 | High | Open |
| FR-020 | Shared tests | One set of tests describes the port. It is a library of its own that an adapter in another build can run. It fails against stores that are broken on purpose. | 6 | High | Open |
| FR-021 | SQLite | SQLite is the store of the server. The database itself refuses to update, delete or replace history entries, over any connection. Kiblet's own connections enforce foreign keys, and a test reads this back. | 3, 4 | High | Open |
| FR-022 | One server | One server process uses a database at a time, also when the second one reaches it by another path. A second one is refused with a message that names the file. | 3 | High | Open |
| FR-023 | Layout changes | Changes to the database layout are numbered and only go forward, each in a file of its own that no shared list names. A layout change and its number are stored together or not at all. Two changes with one number, or a gap, fail the build. A database from a newer Kiblet, or one that is not from Kiblet, is refused and left untouched. | 3 | High | Open |
| FR-024 | Backup | The operator can make a complete backup with one command while the server runs. It never changes the database or its layout, and never overwrites a file. It carries a checksum of its whole content. It gets its name only when it is complete and on disk; a backup that fails leaves nothing under that name and ends with an error. | 5 | High | Open |
| FR-025 | Restore | The operator can restore a backup with one command, only where neither a database nor one of SQLite's files beside it (`-wal`, `-shm`, `-journal`) exists and no server runs. The refusal names each file found. These conditions hold until the restore ends: a server or another restore that starts meanwhile is refused, and nothing is overwritten. A backup is refused when its checksum is missing or wrong, when it fails SQLite's integrity check, or when it is not from this or an older Kiblet. A restore that is cut off leaves either no database, and then the next try works, or the complete one, which the server can use as it is. | 5 | High | Open |
| FR-026 | Instructions | The documentation explains where the database is, backup and restore. It says that a backup is not encrypted and that a plain copy of the file is not a backup, that the checksum finds damage but not a deliberate change, that the database must be on a local disk, and that a restore also brings back rules, public permissions and public projects that were taken back since the backup. | 5 | Medium | Open |
| FR-027 | Weekly run | Longer crash and random tests run weekly in CI, and can be started by hand. | 1, 3 | Medium | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Survives a power cut | A confirmed change survives a power cut. Every connection that writes uses the settings that SQLite documents as durable for the chosen journal mode, and a test reads them back from the connections the adapter opens. 100 percent of confirmed changes survive a killed process. | Reliability | High | Open |
| NFR-002 | Crash proof | A pull request run kills the process at each step of an approval and of a replacement: before the first write, after each write, before the commit, and after it before the reply. It uses the SQLite adapter with its real settings. The weekly run kills it at least 200 times at random moments. In 100 percent of cases the old or the new state is complete. | Reliability | High | Open |
| NFR-003 | Random proof | A pull request run checks at least 200 random sequences of at least 20 changes each, the weekly run at least 20,000. A failure prints its seed, and that seed repeats it. | Reliability | High | Open |
| NFR-004 | Light CI | A draft run stays under 5 minutes and a ready run under 12. The pull request says how much time this mission adds. | Performance | High | Open |
| NFR-005 | Coverage | At least 90 percent line and branch coverage in every module. | Maintainability | High | Open |
| NFR-006 | Private files | On a system with POSIX permissions, only the account that runs Kiblet can read or write the database, the files beside it, and backups, from the moment they are made. | Security | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Pure core | The core knows no Spring, no storage and no other I/O. It gets time and new identifiers from outside. | Technical | High | Open |
| C-002 | Room for later | Where a rule can apply, the kinds of memory, the kinds of links, and the number of answers a rule needs can grow without changing stored history. None of it is built now: one project and all projects, rules only, one answer. | Technical | High | Open |
| C-003 | Driver version | The version of the SQLite driver is written down in the build, because Spring Boot brings an older one. It is checked again in the plan. | Technical | High | Open |
| C-004 | Findings become tests | The findings about SQLite in the issue are proven again as tests: foreign keys off by default, a read-then-write transaction that fails, `INSERT OR REPLACE` past the triggers, and an incomplete plain copy. | Technical | High | Open |
| C-005 | No jqwik | Property tests use JUnit and a random generator that prints its seed. | Technical | High | Open |
| C-006 | Out of scope | Web interface, sign-in, MCP, reading sources, choosing rules for an agent, drift and exceptions, agents' notes, Postgres, a graph, word search, choosing an adapter by configuration, and moving old data. | Business | High | Open |
| C-007 | Public repository | No private rules, customer names, keys or private plans, also not in test data. | Business | High | Open |
| C-008 | Delivery | One pull request, tests first, every commit signed off, independent review before the merge with attention on the approval path and the transactions. | Business | High | Open |

### Key Entities

- **Project**: identifier, name, public or private, kinds of work.
- **Rule**: an identifier that cannot be guessed or counted, and its versions.
- **Version**: identifier, number, text, reason, priority, where it applies, links, who proposed it, when, and for which asker.
- **Answer**: yes or no, version, person, time.
- **Public permission**: version, person, time.
- **Link**: kind and target. Kinds now: comes from (a source), replaces (whole or part), contradicts.
- **Identity**: a name, and whether it is a person or an agent.
- **History entry**: order, time, identity, asker, and what changed.

## Success Criteria

- **SC-001**: In all random sequences of the pull request run and the first weekly run, 0 versions are returned as in force without a yes from a person to exactly that version.
- **SC-002**: In all recorded kills, 0 confirmed changes are lost and 0 half changes are found.
- **SC-003**: With another project's data present or absent, every answer to a project is the same, in 100 percent of the random comparisons.
- **SC-004**: An operator who follows the documentation once, from an empty folder, makes a backup during writes and restores it, and gets the same rules and history.
- **SC-005**: At least five stores that are broken on purpose each make the shared tests fail for the expected reason.

## Assumptions

These follow from the issue or are the careful reading of it. None opens a product decision; each can be widened later.

1. **Source** counts as content: changing it makes a new version too. Every private project that gets a rule also gets its source. It is optional, because the owner can add a rule by hand. Text and reason are required.
2. **Partial replacement** leaves the older rule in force, because the rest of it still counts. Its text changes only by a new version.
3. **All projects**: a rule of one project cannot take a rule for all projects out of force. The owner can withdraw that rule instead.
4. **New versions of a rule for all projects** are proposed only for the owner. A project would otherwise learn from the number how many proposals others made, and could outdate the owner's. An agent proposes a new rule for all projects instead, which can replace the one in force as a whole.
5. **Public permission** can only be taken back by withdrawing the rule, or by a yes to a new version. Issue 7 decides whether one yes may be enough for a rule of a public project; until then the separate yes is always needed.
6. **Invisible characters**: line breaks, tabs, and the joiners that some scripts and emoji need are allowed.
7. **The same answer sent twice** is refused, and the refusal holds the answer that counted. Issue 7 can turn that into a friendly reply.
8. **Kinds of work** have the same form as a project identifier. Which rule fits which kind or path is chosen in issue 8; here they are only kept.
9. **A version number** counts all versions of its rule. A project can see from it that others existed, never what was in them. A refused new version can show that an earlier one applied elsewhere, never where.
10. **A real power cut** is not tried. The proof is a killed process, the settings of the database, and its own documentation. The pull request says so.
