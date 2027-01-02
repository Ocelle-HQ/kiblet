# Mission Specification: Kiblet origin: let the owner read what each rule was made from

**Mission Branch**: `feat/kiblet-origin`
**Created**: 2027-01-01
**Status**: Draft
**Input**: [Issue 32](https://github.com/Ocelle-HQ/kiblet/issues/32), part of [epic 26](https://github.com/Ocelle-HQ/kiblet/issues/26). Baseline: `main` at `e2b9617`, and the branch of pull request 39, which is merged first.

## Intent

An owner with hundreds of rules cannot see where they came from, which of them clash, and which decision records led to no rule. The origin of a rule is only a text today. An app could draw it, but would have to read everything first.

- **Actor**: the owner, through an app; an agent that proposes a rule from a decision record.
- **Trigger**: the owner opens the overview and goes deeper, one level at a time; an agent sends a proposal.
- **Outcome**: a few small answers lead from "everything" to one rule and its records, also with 50,000 records.
- **Rule that always holds**: naming a record tells an agent nothing that it did not know, and what agents get does not change.

The issue is the confirmed brief; there was no discovery interview.

## Domain Language

| Term | Meaning |
|---|---|
| **Item** | Something a rule can be made from. Today that is a decision record; later also a report of agents. It has a kind (`record`) and an identifier. The issue also counts rules in its "50,000 items"; here a rule is never an item. |
| **Record** | One number in one place. A **place** is the address, branch and folder that a source reads, with its `project` setting. The name of the source is no part of it. |
| **Report** | What an agent gets about a record today, with an identifier of its own. A record gets a new report when it changes. |
| **Current version** | A version that is in force or waits. A rule has at most one of each. A rule with at least one is a **current rule**. |
| **Counting link** | The link of a version to an item counts if the version waits or ever had a yes. If it was rejected, it does not count. If it became outdated without an answer, it goes as the next newer version of its rule that is not outdated: it counts if that one counts, and does not if there is none. So the record stays linked if the owner writes a better text over the proposal, and is free again if the answer is no. |
| **Comes from** | A current rule comes from an item if at least one of its versions has a counting link to it. |
| **Choice** | What is asked about: everything; or one project or "all projects"; or one kind of work or "no kind"; or one of the former together with one of the latter. |
| **Group** | The current versions of a choice. A rule is in a group if at least one of its current versions is. |
| **Clash** | Two different current rules of which a current version of one says that it contradicts the other. It is one clash, whichever of them says it, also if both do. |
| **Held** | An item is held by the project that its source is for, or by "all projects" if the source is for all. The project may not exist yet, as a source may name it before. |

## Decisions

- **BD-1** (ground rule of the project): agents never approve; projects stay apart; Kiblet calls no language model; SQLite is the store and the truth.
- **BD-2** (issue 32, issue 33): a graph database may answer the same questions later. So no question and no answer shows where it was computed. Nothing else is built for it.
- **BD-3** (issue 32): these answers never decide which rules an agent gets. There is no address for agents.
- **BD-4** (ground rule of the project): the text of a record that the owner refused never reaches an agent.
- **BD-5** (issue 32): older rules keep their text as origin. Kiblet guesses no link from it.

## User Scenarios & Testing

### User Story 1 - A rule is linked to its record (Priority: P1)

**Independent Test**: read a report as an agent, propose a rule with its identifier, and read the rule and the record as the owner.

1. **Given** a report that the project can list, **When** its agent proposes a rule and names it, **Then** the owner gets the identifier of the record with that version, and the record has the rule among its rules.
2. **Given** the same, **When** any agent reads rules or proposals, **Then** nothing of the link is there.
3. **Given** a rule from before, or one proposed without a report, **Then** the owner gets its text as origin and no link.
4. **Given** a linked rule, **When** the file changes, the record is approved again, or the source gets another name, **Then** the identifier is the same and leads to the same record.
5. **Given** a linked rule, **When** the source is removed from the settings, **Then** the link still leads to the record with its last text, and the answer says that the source is not in the settings.

### User Story 2 - Naming a record tells nothing (Priority: P1)

**Independent Test**: twins: the same proposals on two servers, one of which also has what the project may not see.

1. **Given** the identifier of a report of another project, of a source that is closed to a public project, of a source that is no longer in the settings, of an older report, of a report that is held back because the owner is asked again, of an entry that was never reported, or a made-up one, **When** an agent names it, **Then** all get the same words, nothing is stored, and nothing counts against a limit.
2. **Given** these, **Then** a report that the project may not see, or may not see now, takes as long as a made-up one.
3. **Given** a proposal that is there already, **When** it is sent again with any text as the report, also one that is no identifier, **Then** the answer is the same as without one.

### User Story 3 - From everything to one rule (Priority: P1)

**Independent Test**: on made-up data, follow the guide from the first address to a rule and its record.

1. **Given** rules of several projects and for all, **When** the owner asks for everything, **Then** each project and "all projects" has its number of rules, waiting proposals, clashes, items that its rules come from, items held, and held items without a rule. The same is there by kind of work, without the two numbers of held items.
2. **Given** one project, **Then** the same comes for each kind of work and for "no kind", and the numbers of held items for the project as a whole.
3. **Given** one kind of work, of everything or of one project, **Then** its rules come in parts.
4. **Given** one rule, **Then** the owner gets where it counts, its items with the newest first, and its clashes in both directions.
5. **Given** two rules from the same record in two groups, **Then** the two groups are connected by one item. Without a shared item and without a clash they are not connected.
6. **Given** a record without a rule, **Then** it is in the list of items without a rule. It leaves the list when a rule is proposed from it, and comes back when that proposal is rejected, or when that rule is withdrawn or replaced as a whole, unless a current rule still comes from it.

### User Story 4 - An older database (Priority: P1)

1. **Given** a database of `main` with records and rules, **When** the new Kiblet starts, **Then** each record is an item, and everything from before reads as before.
2. **Given** a crash or a full disk in the upgrade, **Then** the next start upgrades from the start and nothing is lost. The older Kiblet refuses the upgraded database and changes nothing.

### Edge Cases

- A rule with 50 kinds; one without a kind; one whose version in force is for another project than the one that waits.
- Two rules that contradict each other; one that contradicts a withdrawn rule.
- One record that led to 2,500 rules; 50,000 records in one project; a kind that only one rule names.
- Two sources in the settings that read the same place; a source whose `project` setting, address, branch or folder changes; a record that gets another number.
- A record whose file is gone, that waits for the owner, or that was left out.
- An entry that comes or goes between two pages: the others still come exactly once, in the same order.
- A source for a project that does not exist yet.
- A rule whose version in force has one kind and whose waiting version has another, or none.
- A repeat stores no link, and a version that differs only in the report is a repeat. So a record whose rule was there before stays in the list of items without a rule. The guides say so.

## How things are counted

This section goes into the interface file, in the same words where they fit.

| Number | What it is |
|---|---|
| `inForce` | Versions of the group that are in force |
| `waiting` | Versions of the group that wait. A rule in force with a newer version that waits counts in both numbers. |
| `clashes` | Clashes with at least one rule in the group |
| `itemsUsed` | Items that current rules of the group come from |
| `itemsHeld` | Items that the project holds: all in the places that its sources in the settings read, whatever the name of the source was when they came, and each other one that a current rule comes from |
| `itemsWithoutRule` | Of `itemsHeld`, those that no current rule comes from, of whatever project |

- **Each version counts for itself**, where it is for and for its own kinds. So a rule whose version in force and whose waiting version differ can be in two projects, in a project and "all projects", or in a kind and "no kind".
- **Several kinds of work**: the version counts once in each. **None**: it counts under "no kind" only, although it holds for all work. So the numbers of the kinds together can be more than the total, which counts each version, item and clash once.
- **For all projects**: the version counts under "all projects" only, although it is for each project. So `inForce` and `waiting` of the projects and of "all projects" add up to the total. So do `itemsHeld` and `itemsWithoutRule`, as a project that is only named by a source comes too, and is marked as one that does not exist yet.
- `itemsUsed` and `clashes` do not add up: an item can lead to rules in several groups, and a clash can be between two.
- `itemsHeld` minus `itemsWithoutRule` is the number of held items that have a rule anywhere. It is not `itemsUsed`: a rule can come from an item that another group holds.
- `itemsHeld` and `itemsWithoutRule` are only for everything, one project and "all projects": an item has no kind of work of its own.
- **Withdrawn, rejected, replaced and outdated** versions add nothing to `inForce`, `waiting` and `clashes`. Their links can still count for a current rule, as "Counting link" says, and they still name their items when the owner reads the version.
- A rule that is withdrawn or replaced as a whole gives its items back. If it gets a new version later, its links count again as "Counting link" says, until that version is rejected. If one new rule takes the place of several, it comes only from what it was itself proposed from.
- **Between two groups**: shared items are those that current rules of both groups come from, and `clashes` those of which one rule is in the one group and the other rule in the other. A rule in both groups does not connect them by a clash with a third rule outside them. One rule in both groups, for example with two kinds, connects them by its items.
- **Newest first** means the order in which things came to Kiblet: for an item its first entry, for a rule its first version. A change of a file does not move it.

## What the link survives

| What happens | The link |
|---|---|
| The file changes, or the record is approved again | Same identifier; the record shows its newest text |
| The owner refuses the record | Same identifier. The rule or proposal stays as it is. No agent sees text of the record |
| The source gets another name | Same identifier, as the place is the same |
| The source is removed from the settings | Same identifier; the record is there with its last text and is marked as not in the settings. It is held only while a current rule comes from it |
| The address, branch, folder or `project` setting changes | The files are in another place, so they are new records, without a rule. The link keeps leading to the old one |
| The record gets another number | Another record. The link keeps leading to the old number |
| Two sources read the same place for the same project | One record. It shows what the first source in the order of the settings knows that reads the place and has an entry of the record. If there is none, it shows the entry that was added last, of whatever source. It is marked as not in the settings only if no source in the settings reads the place |
| The database is restored | Same identifier |

## Requirements

### Functional Requirements

| ID | Title | Requirement | Priority | Status |
|----|-------|-------------|----------|--------|
| FR-001 | Name a record | `propose_rule` takes one optional argument: the identifier of a report. It works for a new rule and for a new version. It is accepted exactly if `record_done` would accept it: the last report of a record that the project can list, or could before it was dealt with. Kiblet stores the record, not the report. The store looks for the report only among the last reports of the sources that the core names, never by the identifier alone, and reads no text of another record. Without the argument the call works as before. | High | Open |
| FR-002 | One refusal | Every other identifier, whatever the cause, and a text that is no identifier, get the same words. Nothing is stored and nothing counts against a limit. It is checked after every other refusal and just before the limit. | High | Open |
| FR-003 | No part of the rule | The link plays no part in whether a proposal is a repeat. A repeat is answered before the report is looked at; its link is not stored, and the answer already says that nothing was. No tool gives a link to an agent. | High | Open |
| FR-004 | Identifier of a record | It follows from the place and the number alone, and behaves as the table above says. | High | Open |
| FR-005 | Link for the owner | Every answer of the owner's web interface that shows a whole version (`Version`) names the items that it was proposed from, each with kind and identifier. There can be several, although a proposal can name only one today. The previews of what an agent gets, and the short versions in the overview, do not. The text stays in `source`. | High | Open |
| FR-006 | Groups | One address gives the groups of everything by project or by kind, or of one project or "all projects" by kind, in parts, with the total of that choice. Only groups that are not empty come, but by project every project and "all projects" always come, also a project that only a source in the settings names. | High | Open |
| FR-007 | Connections | One address gives, for the same choices, the pairs of groups with at least one shared item or clash, in parts. | High | Open |
| FR-008 | Rules of a group | One address gives the rules of any choice, in parts, the newest first: for each its current versions with state, priority, reach, kinds and the first 200 characters of the text and of `source`, and its numbers of items and clashes. | High | Open |
| FR-009 | One rule | One address gives the same for one rule, and two more its items and its clashes, in parts. If the rule has ended, it comes with its newest version. An item comes with all that FR-011 says but the whole text, a clash with the other rule as in FR-008 and with which of the two says it, or that both do. A rule that is not current has no items and no clashes there. | High | Open |
| FR-010 | Items without a rule | One address gives them for everything, one project or "all projects", by kind of item, in parts, the newest first, each with all that FR-011 says but the whole text. | High | Open |
| FR-011 | One item | One address gives one item with its number, source, title, file, last text, link to the text in its repository, how it stands, whether its source is in the settings, and how many rules come from it; another gives these rules as in FR-008, in parts. What only a record has stands in a part of its own, as other kinds of items can come. | High | Open |
| FR-012 | Complete up to | Each of these answers has one number for the whole store that grows with each stored change that an answer can show, and says whether it has the newest one. From SQLite it always has. After a restore it is that of the restored file. A change of the settings does not move it; the interface file says so. Every list has a full order that stands in the interface file, and the value for the next part is made from that order alone, so that it holds for every store. | High | Open |
| FR-013 | Storage port | The questions stand in the port as questions about groups, rules and items, so that another store can answer them in its own way. The shared tests check every number against a plain count over the same history. The example adapter answers them. `docs/adapters.md` says what an older adapter has to add. | High | Open |
| FR-014 | Made-up data | The shared tests bring a generator of made-up rules, records and links in any size, which the measurements use too. | Medium | Open |
| FR-015 | Upgrade | The database gets layout 6 in one step, as User Story 4 says. | High | Open |
| FR-016 | Guides | The guide for an approving app leads from everything to one rule and its record. `docs/agents.md`, `docs/operating.md`, `docs/sources.md` and `openapi/owner.yaml` say what is true after the change, also how much a file grows. | High | Open |
| FR-017 | Order of states | A test fails if the number of a version is compared as text, so that version 9 would come after version 10, in the order of rules that may look alike. This closes a gap of issue 28. | Medium | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Speed of the owner | With 2,500 current rules and 50,000 records and `-Xmx256m`, the slowest of 20 calls after one warm-up call to each of these addresses takes at most one second, at its largest page, on each of the data sets below. The first call after a start is measured and named too. | Performance | High | Open |
| NFR-002 | Speed of agents | The median of `get_rules` is at most 1 ms or 5 percent above that of `main`, whichever is more, and that of `propose_rule` without a report at most 5 ms or 5 percent. With a report it is at most 5 ms more than without, also with 2,000 reports of 15 KB. | Performance | High | Open |
| NFR-003 | Memory | No answer holds the texts of rules or records beyond its own page, nor all items. What it holds grows at most with the current rules, their kinds, links and clashes, without texts; not with the number of pairs of groups. | Performance | High | Open |
| NFR-004 | Upgrade | A database with 50,000 records of several entries each is upgraded within 60 seconds, with the long texts of data set E. | Performance | Medium | Open |
| NFR-005 | Short tools | The tools stay within the present limit of `ToolListTest` and grow by at most 150 characters. | Cost | High | Open |
| NFR-006 | CI | `verify` in CI grows by at most 30 seconds. | Cost | Medium | Open |

Data sets, all with 2,500 current rules of ten versions, if nothing else is said, and 50,000 records of several entries: **A** mild: 30 projects, ten kinds. **B** one group: one project, one kind, all 50,000 records in one source. **C** many kinds: each version has 50 kinds and a link. **D** many clashes: each version contradicts 20 rules. **E** long: rules of 9,000 and records of 15,000 characters. **F** short: texts of 40 characters, and 25,000 more versions that were rejected. **G** one record led to all rules. **H** different kinds: each rule is for all projects and has 50 kinds that no other has. Where nothing else is said, half of the versions have a link, to 10,000 different records, and five more rules have 200 versions, each with a yes and a record of its own.

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Projects apart | Beyond what the comment of `ProjectDesk` admits today, no answer, count, limit, order or time of a project shows anything about a record that it may not see. | Privacy | High | Open |
| C-002 | Nothing else changes | The link and the overview change no rule, no answer to an agent and no charter. | Trust | High | Open |
| C-003 | The history stays | The new tables are only added to, as the others. | Data | High | Open |
| C-004 | Existing users | The change to `openapi/owner.yaml` only adds. Agents, apps and files of an earlier version keep working. | Compatibility | High | Open |
| C-005 | Small | No setting, no change of the start, no new library. | Scope | High | Open |
| C-006 | Owner only | An agent's key gets the usual refusal at every new address. | Trust | High | Open |

## Success Criteria

- **SC-001**: each acceptance criterion of issue 32 has a test or a measured number, named in the pull request.
- **SC-002**: twin tests find no difference between a server with and one without a record that the project may not see, for each case of User Story 2, and a planted leak for each is found. An older report cannot be a pair; it is compared with a made-up one on one server.
- **SC-003**: on random histories, every number equals a plain count by the rules above, for both stores and the example.
- **SC-004**: the sums that "How things are counted" promises hold on the made-up data.
- **SC-005**: the numbers before and after are from the same computer and the same data.

## Out of Scope

A graph database, positions, colours and drawing, agents' notes, an address for agents, searching, a link that the owner sets or changes, a link for rules from before, several records for one proposal, a list of all items, and reports of agents, which issues 29 and 30 connect.

## Assumptions

- An agent knows a record only by its report, so the identifier that it sends is that of the report. Agents get no new identifier.
- Every record that Kiblet read counts as an item, also a draft, one that waits for the owner or one that was left out. The item says how it stands.
- The clashes include those with a proposal that waits, so that the owner sees them before a yes.
