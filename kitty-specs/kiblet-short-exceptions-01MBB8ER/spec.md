# Mission Specification: Kiblet short exceptions: get_rules stays short with many exceptions

**Mission Branch**: `feat/kiblet-short-exceptions`
**Created**: 2027-01-02
**Status**: Ready, after the squad
**Input**: [Issue 25](https://github.com/Ocelle-HQ/kiblet/issues/25). Baseline: `main` at `a318aa8`. Code starts after pull request 41 is merged.

## Intent

`get_rules` shows up to ten exceptions behind each rule, until the rule gets a new version or the owner takes them back. So in a project that has used exceptions for a long time the answer is long, and every agent reads it each time. With long texts that are not Latin it is also slow.

- **Actor**: a coding agent with a key for one project.
- **Trigger**: it asks for the rules.
- **Outcome**: a short answer that still says which rules have exceptions, and how to find out whether its own case is one.
- **Rule that always holds**: an agent whose case was allowed can learn it before it sends work back or undoes it, also if it names nothing and never calls `get_exceptions`.

The issue is the confirmed brief; there was no discovery interview. The words *case*, *request* and *exception* mean what the [exceptions mission](../kiblet-exceptions-01MB3P6E/spec.md) says.

## Decisions

- **BD-1** (operator, fixed before): only the owner allows an exception. Exceptions do not end by themselves. Projects stay apart. Kiblet calls no language model.
- **BD-2** (operator, 2 January 2027, DM-01MBB8Z3AQFSRKN6WBPH1AB0YE): behind a rule, `get_rules` shows only how many exceptions it has, and what to call before work is sent back. The operator knows that an agent may not follow the sentence. The other options and their sizes are in [research.md](research.md).
- **BD-3** (operator, with BD-2): the words name the exact call, and say what an agent does that may not use `report_drift`.
- **BD-4** (operator, with BD-2): if `report_drift` does not show all exceptions, it says that there are more and how to see them. An agent never concludes from a cut list that nothing was allowed.

## User Scenarios & Testing

### User Story 1 - A short answer (Priority: P1)

1. **Given** 100 rules and 5,000 approved requests, in every shape of [research.md](research.md), **When** an agent asks for the rules, **Then** the size of the whole answer stays within NFR-001.
2. **Given** a project without exceptions, **Then** the answer is the same as on `main`, character for character.

### User Story 2 - An agent whose case was allowed learns it (Priority: P1)

1. **Given** an exception for a case, **When** an agent asks for the rules and names no kinds, files or work, **Then** the entry of that rule says that there are exceptions, and to call `report_drift` before it sends work back or undoes it.
2. **Given** the same, **When** it then calls `report_drift` with that version, work and place, **Then** the answer shows what was allowed. This also holds if the exception is older than the newest 10 of the rule and than the newest 100 requests of the project.
3. **Given** an agent that writes the work or the place in another way than the request, **When** it calls `report_drift`, **Then** the answer gives the number of the exceptions that it does not show and the call that shows them, in the first line if they share the work or the place. That call shows its own, however old it is.
4. **Given** an agent that may only read, or one that finds a break that was there before its work, **When** it follows the words of `get_rules`, **Then** it finds the case with `get_exceptions`, however old it is.
5. **Given** an answer in several parts, **Then** what is said about the exceptions of a rule is in the same part as the rule.
6. **Given** requests that wait, were rejected, withdrawn or have ended, **Then** the answer is as without them.

### User Story 3 - Projects stay apart (Priority: P1)

1. **Given** a rule for all projects with exceptions in project A, **When** an agent of B asks for the rules, **Then** its answer is the same as without them: no number, no order, no text. The same holds for `report_drift` and every way to call `get_exceptions`.
2. **Given** a project that became public, **Then** its earlier exceptions are not counted for its agents.

### Edge Cases

- A rule with one exception: the sentence is in the singular.
- All exceptions on one rule, and one exception on each rule.
- An exception is allowed or taken back between two parts of an answer: the agent is told that the answer changed and gets the beginning again, as today.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Priority | Status |
|----|-------|-------------|----------|--------|
| FR-001 | Say that there are exceptions | The entry of each rule with exceptions that count says how many, and to call `report_drift` before work is sent back or undone for this rule. It does not depend on what the agent names. Nothing that an agent wrote for a request stands in the answer of `get_rules`. | High | Open |
| FR-002 | Say what to do | If a rule in the answer has exceptions, the beginning of every part says: each allows one break in one work at one place; the number allows nothing, and for everything else the rule counts; `report_drift` every break that the work which is checked or changed adds, and the answer shows what a person allowed, or how to see more; without `report_drift`, use `get_exceptions` with the version, and with work or place for fewer; for a break that was there before this work, the same, and a person decides before it is undone; whoever needs `get_exceptions` and may not call it asks a person before sending the work back or undoing it. | High | Open |
| FR-003 | See all exceptions | `get_exceptions` takes three new optional arguments: `version`, `work` and `place`. With one or more of them it gives every exception of this project that counts now and fits all of them, the newest first and in parts, without the limit of 100. Work and place are compared as `report_drift` compares them. If nothing fits, the words are the same for every cause (made up, hidden, ended, no identifier, another spelling): nothing shows that anything is allowed, and to try with the version alone, from a new answer of `get_rules`. An answer for a work or a place also says that the version alone shows all exceptions of that version. `request` goes before the three. Without any argument the answer is as on `main`; if it has 100 requests it says that these are the newest, and that the three arguments give every one that is allowed. | High | Open |
| FR-007 | No cut list without a way on | What `report_drift` says about exceptions of this version that count and that it does not show: (1) The case has more than 10: their number as on `main`, and the sentence that introduces the list does not say that only these are allowed. (2) Nothing is allowed for this case, and some that are not shown are for this place, or for this work at another place: the first line says that the rule counts, and that the agent looks at those exceptions before it sends the work back. (3) In every other case with exceptions of this version that are not shown, also if something is allowed for this case: the first line says to read the answer to the end, and one line at the end gives their number, says to look first if the case may be written in another way, and no sentence says that only the shown ones are allowed. In all three the answer names the call of FR-003. In (2) it also says that whoever cannot make that call asks a person. No sentence says that another spelling may be taken for the same case; the agent uses the request's own work and place only if it is the very same work. If nothing is hidden, but exceptions for other work at this place are shown, the first line also says to read the answer to the end: `get_rules` no longer shows them. In every other case `report_drift` answers as on `main`. The words of Kiblet in an answer stay within 1,200 characters, as today. | High | Open |
| FR-004 | Old calls | Every call that works on `main` works, with the same arguments. | High | Open |
| FR-005 | Characters are checked cheaply | `Words.visible` decides about a character without building and checking a text for it. What it gives is the same as on `main` for every character. The issue asks that the same character is not checked again for each value: it is still looked at, but the costly check is gone, and nothing is remembered from one call to the next (C-002). Proved by comparing both for every character; the time is in the pull request. | High | Open |
| FR-006 | Guide | `docs/agents.md` says what an agent sees, how it finds its case and what it may miss. | High | Open |
| FR-008 | Projects apart | No answer of `get_rules`, `report_drift` or `get_exceptions` differs because of a request or an exception of another project, or of one from before the project last became public. | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Size | What exceptions add to `get_rules` is at most 150 characters for each rule that has some, and 700 at the beginning of each part, whatever their number and the length of their texts. A test compares the answers for short and for the longest texts. Measured before and after with 100 rules and 5,000 requests, in all shapes of research.md. | Performance | High | Open |
| NFR-002 | Time | Texts of requests that `get_rules` does not show cost it only what the store needs to read them: the rest of the call takes no longer with the longest texts of different Chinese characters than with short Latin ones, within 10 ms. The whole call is measured too, before and after. Not in CI. (Until WP01: the whole call at most twice as long. Measured: 2.2 to 2.8 times, see ruling 1 in tasks.md.) | Performance | High | Open |
| NFR-003 | Tools | The texts of the tools and at connecting stay within the limit of `ToolListTest`, which does not change. | Performance | High | Open |
| NFR-004 | Memory | With 256 MB for Java and 5,000 requests with the longest texts, four calls of `get_exceptions` at once with only the version end well. More calls of one project never run at once. Measured for the pull request. | Performance | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | No storage change | No table, index or method of the storage port changes. | Technical | High | Open |
| C-002 | Projects apart | No memory that several projects share may depend on what one of them wrote. | Privacy | High | Open |
| C-003 | CI | No test that measures time. | Technical | High | Open |

## Success Criteria

- **SC-001**: each criterion of issue 25 has a test, named in the pull request.
- **SC-002**: the table of research.md is measured again with the finished code, before and after.
- **SC-003**: `./gradlew verify` is green.

## Out of Scope

Ending exceptions after some time; reading fewer requests from the store; the owner's addresses; more cases in one answer of `report_drift`; guessing that two spellings mean the same.

## Assumptions

- Kiblet can prove what it says, not what an agent does with it. An agent that ignores the sentence can send allowed work back, as it can today.
- An exception for thousands of cases at one file, with the work written in another way, is in practice hard to find: the list has very many parts. The guide says so, and that an agent then asks its person.

## What this replaces

Of the [exceptions mission](../kiblet-exceptions-01MB3P6E/spec.md): FR-006 and story 3.1 (identifier, work and place behind a rule); FR-005 gets the three arguments. In its contract for the tools: the section `get_rules`, and what [contracts/tools.md](contracts/tools.md) says for `get_exceptions` and for a `report_drift` that leaves something out. Everything else stays.
