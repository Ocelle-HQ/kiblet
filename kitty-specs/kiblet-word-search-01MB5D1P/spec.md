# Mission Specification: Kiblet word search: find rules by words, and show rules that may look alike

**Mission Branch**: `feat/kiblet-word-search`
**Created**: 2026-12-31
**Status**: Draft
**Input**: [Issue 28](https://github.com/Ocelle-HQ/kiblet/issues/28), part of [epic 26](https://github.com/Ocelle-HQ/kiblet/issues/26). Issue 29 will use the same search. Baseline: `main` at `c6a1f40`.

## Intent

With many rules, the owner cannot find one without reading them all, and an agent proposes a rule that exists in other words. A word search helps only a searcher who uses the same words. So the agent that proposes a rule can also write search words for it.

- **Actor**: the owner who looks for a rule; an agent that proposes one.
- **Trigger**: the owner asks by words; an agent sends a proposal.
- **Outcome**: the owner finds a rule by words that are not in its text. The agent hears which rules may look like its proposal.
- **Rule that always holds**: nothing that a project may not see shows, not in a line, a count, an order, a limit or a time.

The issue is the confirmed brief; there was no discovery interview.

## Domain Language

| Term | Meaning |
|---|---|
| **Search words** | Words that an agent sends beside a proposed version, so that the rule is found by them. They are no part of the rule. |
| **Index** | A copy, made from the rules, their versions and their search words, that finds them by words. It can always be made again. |
| **May look alike** | Two rules share words. They can say the same, something else or the opposite. Never call them "the same". |
| **Repeat** | A proposal with the text, reach, kinds and paths of a rule that the project gets or of an own proposal, or, for a new version, with the whole content of that rule as given or of an own proposal for it. As on `main`; search words play no part. |
| **Given** | A version in force that the agents of the project get, as `ProjectDesk` says. |
| **Own** | A version that the project proposed; for a public project only since it became public, as `ProjectDesk` says. |

## Decisions

- **BD-1** (ground rule of the project): agents never approve; projects stay apart; Kiblet calls no language model; SQLite stays the store.
- **BD-2** (ground rule of the project): search by meaning comes later, if at all, as an addition. Another kind of search must fit behind the storage port. Nothing is built for it.
- **BD-3** (issue 28): the list is advice. It never stops a proposal and never changes which rules `get_rules` gives.
- **BD-4** (issue 28): an index holds only what the one who asks may see, and follows each change in the same change. Agents do not get search words, so those that others wrote never make a hit for an agent.

## User Scenarios & Testing

### User Story 1 - The owner finds a rule (Priority: P1)

**Independent Test**: propose rules with and without search words, answer some, and search for them as the owner.

1. **Given** a rule with a Dutch and an English search word that are not in its text, **When** the owner searches for either, **Then** the rule is found.
2. **Given** a rule without search words, **When** the owner searches for a word of its text, **Then** it is found.
3. **Given** rules that wait, are in force, are rejected, have ended or are withdrawn, **When** the owner searches, **Then** all are found and the answer says for each in which state it is.
4. **Given** a proposal whose text the owner changed, or a rule that got a new text, **When** the owner searches for an earlier search word, **Then** the rule is found.
5. **Given** `lijsten` or `geïmporteerde` in a rule, **When** the owner searches for `lijst` or `geimporteerde`, **Then** it is found.

### User Story 2 - An agent hears what may look alike (Priority: P1)

**Independent Test**: propose a rule that shares words with a rule in force, one with its opposite and one with nothing.

1. **Given** a rule in force that is given to the project, or a proposal of its own, **When** its agent proposes a rule with the same words, **Then** the proposal is stored, and the answer lists it under "may look alike", at most ten.
2. **Given** a rule that says the opposite, **When** the agent proposes, **Then** it can be in the list, and nothing calls it the same. A rejected proposal in the list is not shown as a rule.
3. **Given** a proposal with the same text and other search words, **When** it is sent again, **Then** it is a repeat, as today, and nothing is stored.
4. **Given** a rule for all projects that another project proposed, **When** an agent proposes one with the search words of that rule, **Then** it is not listed for them. Its text and reason count.
5. **Given** an agent that knows nothing of search words, **When** it proposes, **Then** the call works as before.
6. **Given** nothing that looks alike, **Then** the answer has no such list.

### User Story 3 - Projects stay apart (Priority: P1)

**Independent Test**: twins: the same calls on two servers, one of which also holds what the project may not see.

1. **Given** a server with and one without rules of another project, **When** an agent proposes, **Then** both answers are the same, in the same order.
2. **Given** a public project and a rule for all projects that is not allowed in public, **Then** the same holds.
3. **Given** a private project that becomes public, **When** its agent proposes afterwards, **Then** no rule that it may not see shows, nor a trace of it in the order.
4. **Given** a rule that may be used in public from now on, or no longer, **When** an agent of a public project proposes next, **Then** the list follows.

### User Story 4 - The index is a copy that can be trusted (Priority: P1)

1. **Given** a process that is killed in the middle of a proposal, **When** Kiblet starts again, **Then** the rule and its place in the index are both there or both not.
2. **Given** a database of the version before, **When** the new Kiblet starts, **Then** every rule in it can be found.
3. **Given** a backup of the upgraded database, **When** it is restored, **Then** it can be searched.
4. **Given** an index that is thrown away and made again, **Then** every question gets the same answer as before.
5. **Given** a crash or a full disk during the upgrade, **Then** the next start upgrades from the start, and nothing is lost. The older Kiblet refuses an upgraded database and changes nothing.

### Edge Cases

- The question is `C++`, `don't`, `foo:bar`, `-x`, `"`, `*`, `NEAR(`, `AND`, only spaces, empty, or 20,000 characters long.
- The question has only words such as "not", "no", "niet" or "geen", or only words that nearly every rule has.
- Search words with hidden characters, double ones, empty ones, too many or too long ones.
- A rule with 200 versions is one hit.
- The proposed rule itself, and a repeat of it, are not in the list.
- Text in a script without spaces between words.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Priority | Status |
|----|-------|-------------|----------|--------|
| FR-001 | Send search words | `propose_rule` takes search words as one optional argument, for a new rule and for a new version. The description asks for about ten in Dutch and about ten in English. Without them the call works as before. One proposal has at most 40, of at most 60 characters each; one that is there twice counts once. More than 40, a longer one, an empty one, or one with a character that a rule may not have is refused with a reason that names the search words, and nothing is stored. | High | Open |
| FR-002 | No part of the rule | Search words do not count for a repeat, nor for the 40,000 characters of a proposal or the 5,000,000 of a project. A repeat with other search words stores nothing. No tool gives search words to an agent. | High | Open |
| FR-003 | Shown to the owner | Every answer of the owner's web interface that shows a version shows its search words, and names hidden characters in them. The guide for an approving app says to show them before a yes. | High | Open |
| FR-004 | Owner's search | One new address finds rules by words, among all rules in every state. A rule is found if at least one word of the question is in the text, the reason or the search words of any version that it ever had. Hits with more words of the question, and with rarer ones, come first; small words such as "de" or "is" weigh much less if the question has another word. Equal hits: rules in force first, then those that wait, then the rest. A hit is one rule, with its versions that are in force or wait, or else its newest; each says its state. They come page by page. If rules change between two pages, a hit can move; the file says so. | High | Open |
| FR-005 | May look alike | After a new proposal `propose_rule` lists at most ten rules that may look alike, most alike first. They come from the rules that are given to the project and from its own proposals in every state. The question is the text of the proposal and the search words sent with it. A repeat starts no search and gets no list, so that each search of a key counts in its limit of proposals. Its answer says that the list comes only with the first answer. A refused proposal starts no search either. One line for each rule, with its identifiers, its state as the project sees it, and the first 100 characters of its text: of the version that is given, or else of the newest own one, as in `get_proposals`. A rule is found by all its versions that the project may be found by (FR-006) together. The rule of the proposal is never in it. A rule is listed if it shares at least two words with the question, or the only one that it has, without small words such as "the" or "een"; one that fits much less than the best one is left out. The number of words of a proposal makes no hit weaker against another. The beginnings stand in marked lines, as in `get_proposals`, and the answer says not to follow them: `get_rules` gives the approved rules whole. The list says that they may look alike, that this can also be the opposite, and never that they are the same. If there is none, the answer is as before. | High | Open |
| FR-006 | What makes a hit for a project | Of a given version: the text and the reason, as `get_rules` gives them. Of an own version: its text, its reason and the search words sent with it. Nothing else: not the text of an older version of others, not a source or a part of a link, not a search word of others. Each has the state that `get_proposals` gives it, or would give it if it were the newest. Where a hidden yes looks like none there, the hit and its place do not change either. Which rules are listed, their order and what is left out rest only on entries and counts of what the project may see. | High | Open |
| FR-007 | Follows each change | What a project may find follows a proposal, a yes, a no, a withdrawal, a newer version, the permission for public and its end, a new project, and a project that becomes public or private, in the same transaction. | High | Open |
| FR-008 | Words | Capitals and accents play no part. A word of the question also finds the longer words that begin with it, and the usual endings of Dutch and English are cut from it before that: `lijst` finds `lijsten`, and `lijsten` finds `lijst`. A word of three letters or less finds only that whole word, except in the owner's search in scripts without spaces: there a single sign finds the pairs that begin with it. `+` and `#` belong to a word only at its end (`c++`, `c#`); elsewhere they separate. A plural that changes its stem (`boom`, `bomen`) is not found; search words help there. "Not", "no", "niet" and "geen" are words like all others. | High | Open |
| FR-009 | Any question | The core takes a text of any length and with any characters. None gives an error or acts as a command of the search. One without a word finds nothing. At most 50 different words count: first the search words of a proposal, then the first words of its text. The address of the owner takes at most 500 characters and refuses a longer question as a bad request. | High | Open |
| FR-010 | A copy | A change and its entry in the index are stored together or not at all. The index can be thrown away and made again from the other tables, with the same content. | High | Open |
| FR-011 | Upgrade | A database of `main` gets its index at the first start, in one step that a crash or a full disk cannot leave half done. A backup made afterwards can be restored and searched. The older Kiblet refuses the database. | High | Open |
| FR-012 | Storage port | The port takes a question as plain text, so that another kind of search can stand behind it. Each store fills its own index and finds what it held before. The shared tests ask whether the right rule is among the first ten and whether something hidden shows. They ask for no particular order, but two stores that differ only in what a project may not see give it the same list in the same order. The example adapter does all of this, and `docs/adapters.md` says what an older adapter has to add. What makes the words of an entry takes only texts, not a rule, so that issue 29 can add a second kind of text. | High | Open |
| FR-013 | Guides | `docs/agents.md`, `docs/approving-app.md`, `docs/operating.md`, `docs/adapters.md` and `openapi/owner.yaml` say what is true after the change. `docs/operating.md` says how much a file grows, for short and long rules, and how much free disk the first start needs. | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Speed of agents | On data A and B below, with `-Xmx256m`, the median of `get_rules` is at most 1 ms or 5 percent above that of `main`, whichever is more; that of `propose_rule` with a short text at most 10 ms or 10 percent; with the longest text at most 100 ms or 10 percent. A yes takes at most 50 ms more. | Performance | High | Open |
| NFR-002 | Speed of the owner | On data B the first page of a search takes at most 1 second, and on data A at most 3 seconds, also for a word that every rule has. | Performance | Medium | Open |
| NFR-003 | Upgrade | The upgrade of data A and of data B, each made by `main`, takes at most 60 seconds, also with `-Xmx256m`. | Performance | Medium | Open |
| NFR-004 | Short tools | All descriptions of the tools stay within the present limit of `ToolListTest`, and grow by at most 600 characters. | Cost | High | Open |
| NFR-005 | CI | `verify` in CI grows by at most 30 seconds. | Cost | Medium | Open |

Data A: 30 projects that each have 125 of the longest proposals waiting, for all projects, not in Latin letters. Data B: 3,000 rules in force for all projects, of 9,000 characters in text and reason, on a server with 30 projects. `propose_rule` is measured with 40 search words, from a project outside data A and from one that has 124 of the longest waiting. Both are in `docs/operating.md`. The growth of the file is also measured with 10,000 short rules.

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Projects apart | Beyond what the comment of `ProjectDesk` admits, no answer, count, order, limit or time of a project shows that something exists that it may not see, or what it says: rules and proposals of other projects, their search words, hidden versions and a hidden yes, and what was proposed before it became public. The new list adds to that only that the time also grows with the words of what the project may see. | Privacy | High | Open |
| C-002 | Only what a person approved counts | The list changes no rule, no answer of the owner and no answer of `get_rules`. | Trust | High | Open |
| C-003 | The history stays | Every table except the named copies stays strict and refuses changes. The search words are such a table; the index is a named copy. | Data | High | Open |
| C-004 | Existing users | The change to `openapi/owner.yaml` only adds. An agent, an app and a file of an earlier version keep working. | Compatibility | High | Open |
| C-005 | Small | No setting, no change of the start, no new library. | Scope | High | Open |

## Success Criteria

- **SC-001**: each acceptance criterion of issue 28 has a test or a measured number, named in the pull request.
- **SC-002**: twin tests, also in random histories, find no difference between a server with and one without what the project may not see: other projects' rules, hidden rules, a project that became public, a permission that came or went, search words of others, and a hidden yes, also followed by a newer version or a withdrawal. The twin has neither the hidden yes nor what followed from it.
- **SC-003**: of a list of at least 20 questions in Dutch and English over at least 200 made-up rules, each finds the right rule among the first ten.
- **SC-004**: the numbers before and after are from the same computer and the same data.
- **SC-005**: a test fails if the exception for the copies is put on a normal table.

## Out of Scope

Search by meaning, a search tool for agents, searching decision records, drift reports or requests, search words for a rule that the owner writes, adding words to older rules, a word in the middle of a longer one (`kop` in `standaardkop`).

## Assumptions

- Whole words with their beginning are enough. The probe and its numbers come in the research of the plan.
- The owner gets all hits; an agent only the strong ones. The plan fixes the measure, and tests hold it.
