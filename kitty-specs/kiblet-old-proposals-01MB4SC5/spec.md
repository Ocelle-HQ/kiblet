# Mission Specification: Kiblet old proposals: what nobody needs any more costs nothing

**Mission Branch**: `feat/kiblet-old-proposals`
**Created**: 2026-12-31
**Status**: Draft
**Input**: [Issue 18](https://github.com/Ocelle-HQ/kiblet/issues/18), part of [epic 26](https://github.com/Ocelle-HQ/kiblet/issues/26). Issues 28, 30 and 32 wait for it. Baseline: `main` at `5c1dee4`.

## Intent

Kiblet reads every proposal that is for all projects at each call of each project, also one that was rejected or has ended. So a server gets slower and needs more memory with proposals that nobody needs. And a project that reached its limit of 5,000,000 characters gets room only by an approval, not by a no.

- **Actor**: an agent that asks or proposes; the owner who answers.
- **Trigger**: many proposals were rejected, have ended or wait.
- **Outcome**: a call costs what its own answer needs. A no makes room.
- **Rule that always holds**: nothing is deleted, and a repeated proposal gets the same answer as before.

The issue is the confirmed brief; there was no discovery interview.

## Domain Language

| Term | Meaning |
|---|---|
| **Approved once** | A version that ever had a yes: in force, replaced or withdrawn. |
| **Waiting** | A version that nobody has answered and that still can be. |
| **Closed** | A version that never had a yes and no longer waits: *rejected* (a person said no) or *ended* (a newer version took its place, or its rule was replaced or withdrawn). |
| **Full** | A project whose proposals reach the limit. |

These are states in the store. "As the project sees it" means the states in `docs/agents.md`.

## Decisions

- **BD-1** (operator, before this mission): what was rejected stays readable for the owner. It is kept in the history, and no longer loaded or counted. Its text is not removed. Issue 17 shows it later.
- **BD-2** (operator, before this mission): agents never approve; projects stay apart; Kiblet calls no language model.
- **BD-3** (orchestrator of the programme; the operator is told and may turn it): `get_proposals` shows all waiting and approved lines, and of the rejected and ended ones the 100 that were proposed last; it says so when it left some out. Without a cut the list would grow for years, now that closed proposals no longer count.
- **BD-4** (the same): an agent cannot add a version to a rule that has 200. The owner can, and must be able to notice it.
- Condition of both: they show nothing that the agent may not see. The twins test it.

## User Scenarios & Testing

### User Story 1 - Other projects pay nothing (Priority: P1)

**Independent Test**: fill ten projects with rejected proposals for all projects, and compare the calls of an eleventh with those on a server without them.

1. **Given** ten projects that each have 125 of the longest rejected proposals, **When** another project calls any tool, **Then** the call is as fast as without them, and the answer is the same.
2. **Given** ten projects filled with proposals that wait, **When** another project calls, **Then** the same holds.
3. **Given** more full projects than ten and 256 MB of memory, **When** the server starts, **Then** it starts, says that it is well, and the owner can list and reject the waiting proposals.

### User Story 2 - A no makes room (Priority: P1)

1. **Given** a full project, **When** the owner rejects its proposals, **Then** it can propose again.
2. **Given** a project near the limit, **When** it proposes a newer version of a rule and there is room for both, **Then** the older one ends and no longer counts. If there is no room for both, the newer one is refused.
3. **Given** a full project whose proposals all wait, **When** it proposes, **Then** it is refused as before, and the words say that an answer makes room, a yes or a no.

### User Story 3 - A repeat is still a repeat (Priority: P1)

1. **Given** a rejected proposal, **When** the project sends it again, with other white space around it or other line ends, **Then** the answer says that a person said no, names the first one, and nothing is stored.
2. **Given** a proposal that ended, **When** it is sent again, **Then** the answer says that it has ended, as before. It can be told apart from a no.
3. **Given** a rejected version of a rule, **When** the same version is sent again, **Then** the answer is as before. A new version of a rule for this project alone that was only ever rejected is still possible, with the next number.
4. **Given** a link or a drift report that names a closed proposal of the project, **Then** the answer is as before.
5. **Given** another project that proposed the same text, **Then** no answer shows it.
6. **Given** a project that became public, **Then** its proposals from before stay unknown to it, also closed ones.

### User Story 4 - The owner loses nothing (Priority: P1)

1. **Given** a rejected proposal, **When** the owner looks at it by its identifier or at the versions of its rule, **Then** all of it is there.
2. **Given** a database of the version before, **When** the new Kiblet starts, **Then** every rule, version, answer and entry of the history is there, and repeats are found.
3. **Given** a crash during the upgrade, **When** Kiblet starts again, **Then** the upgrade is complete or starts anew.
4. **Given** an upgraded database, **When** the older Kiblet opens it, **Then** it refuses and changes nothing.

### Edge Cases

- A project proposes, gets a no and proposes again for years: the calls of the project itself stay bounded too, and only the disk grows.
- One rule gets a new version again and again.
- Several closed proposals fit a repeat: the answer is chosen as before.
- A version that waits is outdated in the same change that adds the next one.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Priority | Status |
|----|-------|-------------|----------|--------|
| FR-001 | Reads of a project | A call of a project loads the versions approved once that are for it or for all projects and, only where its answer needs them, its own waiting proposals and those of its closed ones that the call names, repeats or lists. It loads no text of a waiting or closed proposal of another project. Of a rule that the call names, it also uses facts without text about every version, as `main` does: the next number, whether one is for another project or for all, whether one had a yes, who proposed the first, and which version waits. A new version ends that one, whoever proposed it. | High | Open |
| FR-002 | Room | Only the project's proposals that it sees as waiting count for the 5,000,000 characters; rejected and ended ones do not, also if they were approved once. The check is made before the change, as on `main`: a waiting version of the project that the new one would end still counts in it. The refusal says that an answer makes room, a yes or a no. It is the same for every project. `docs/agents.md` names the exception: in a public project, a yes that is not allowed in public makes no room while the proposal looks waiting. | High | Open |
| FR-003 | Repeats | Every answer and refusal to an agent is what `main` answers, also where it depends on closed proposals, except for FR-002, FR-004 and FR-005. | High | Open |
| FR-004 | The agent's list | `get_proposals` has one line for each rule, the project's newest proposal, in the same order as today. It lists every line whose state, as the project sees it, is waiting or approved, and of the rejected and ended ones together the 100 whose proposal was stored last. When it was answered or ended plays no part. Only if it leaves some out, it says that older rejected and ended ones are not listed, and its first line does not give the number of lines as the number of all. | Medium | Open |
| FR-005 | Versions of one rule | An agent cannot propose a further version of a rule that has 200 versions or more. All count, whoever proposed them and whatever became of them. The check comes directly after `UnknownRule` and `NewVersionsFromOwner`, so a repeat and a rule that the project may not name are answered as before. The refusal says that only the owner can add a version, and nothing about the other versions. The owner has no such limit. | Medium | Open |
| FR-006 | The owner's addresses | Every address of the owner answers as before, reads and changes, for closed versions too. | High | Open |
| FR-007 | Many full projects | The start, the health check and every address of the owner never hold the text of all waiting proposals at once, nor the text of closed versions that the answer does not show, other than those of the one rule that is asked for. | High | Open |
| FR-008 | Upgrade | A database of `main` is upgraded in one step that a crash cannot leave half done. The older Kiblet refuses it afterwards. | High | Open |
| FR-009 | Told apart | How a closed proposal ended can be read without its text, and rejected and ended differ. Issue 30 can add another way to end, whose text may be proposed again. That is not built here. | High | Open |
| FR-010 | Guides | `docs/agents.md`, `docs/operating.md` and `docs/adapters.md` say what is true after the change, with new numbers. The first says that a rule with 200 versions takes no further version from an agent, and that the owner sees this at the number of the newest version in the list of the versions of the rule. | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Calls of others | Ten projects each have 125 of the longest proposals for all projects, once all rejected and once all waiting. The median of `get_rules`, `propose_rule`, `get_proposals` and `report_drift` of another project is at most 5 ms above that without them. A project's own 1,000 longest rejected proposals add at most 5 ms to the median of its `get_rules`, `propose_rule` and `report_drift`. | Performance | High | Open |
| NFR-002 | Memory | With `-Xmx256m`, a server with 30 projects full of the longest waiting proposals, not in Latin letters, starts, is well, answers eight calls at once from eight of these projects, and lets the owner list and reject all of them and then list the rules in force. | Capacity | High | Open |
| NFR-003 | Upgrade | The upgrade of the database of NFR-002, made by `main`, takes at most 60 seconds, also with `-Xmx256m`. | Performance | Medium | Open |
| NFR-004 | CI | `verify` in CI grows by at most 30 seconds. | Cost | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Nothing is lost | No row of the history, of a version or of an answer is changed or deleted. | Data | High | Open |
| C-002 | Projects apart | No answer, count, order, limit or reply time of a project shows that another project has proposals, or that a hidden rule exists, beyond what the comment of `ProjectDesk` admits today. `ProjectDesk` and `Sight` stay the only guard. The comment then says what a reply reads. | Privacy | High | Open |
| C-003 | Storage port | A change of the port comes with shared tests, the example adapter and `docs/adapters.md`. | Technical | High | Open |
| C-004 | Small | No setting, no address, no change of `openapi/owner.yaml`, no change of the start beyond the health question. | Scope | High | Open |

## Success Criteria

- **SC-001**: each acceptance criterion of issue 18 has a test or a measured number, named in the pull request.
- **SC-002**: random histories, with private and public projects, find no difference between the answers to the agents of a project on a server with and one without the rules that others proposed and that never had a yes; and none between the answers to agents and owner and those of a reference that reads every version as `main` does, except for FR-002, FR-004 and FR-005.
- **SC-003**: the numbers before and after are from the same computer and the same data.
- **SC-004**: twin tests find that neither the note of FR-004 nor the refusal of FR-005 shows what the project may not see, beyond what the number of a version shows; one twin has a hidden yes, shown as ended, behind 100 newer closed proposals.

## Out of Scope

Removing approved rules or their old versions, removing records of a source, a list of rejected proposals for the owner (issue 17), a third answer (issue 30), search (issue 28).

## Assumptions

- Versions approved once stay loaded for the projects they are for: each took a yes of the owner.
- The disk grows with closed proposals. One key can store 200 proposals in 24 hours; the guide gives the size.
