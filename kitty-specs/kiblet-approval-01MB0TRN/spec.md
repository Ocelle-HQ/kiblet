# Mission Specification: Kiblet approval: the owner answers proposed rules

**Mission Branch**: `feat/kiblet-approval`
**Created**: 2026-12-29
**Status**: Draft
**Input**: [Issue 7](https://github.com/Ocelle-HQ/kiblet/issues/7), part of [epic 1](https://github.com/Ocelle-HQ/kiblet/issues/1). Baseline: `main` at `6c88c53`, plus access ([issue 6](https://github.com/Ocelle-HQ/kiblet/issues/6)) and decision records ([issue 5](https://github.com/Ocelle-HQ/kiblet/issues/5)), which are not merged yet.

## Intent

Agents propose rules, and only a person decides. Kiblet has no screen. The owner uses an approving app, and this mission gives such an app everything it needs over the documented web interface.

- **Actors**: the owner; the maker of an approving app, who has only the OpenAPI file and the guide; agents, which propose and may be mistaken or hostile.
- **Trigger**: something waits for the owner, or the owner wants a rule of their own.
- **Outcome**: the owner sees exactly what a yes would do, and the yes or no is stored once.
- **Rule that always holds**: a yes to a rule counts for exactly what the person saw: this version, this text, these paths, this project. Nothing an agent does can move it to something else. A yes to a record is given to the text that was shown; if text that the question is not about changes later, the yes stays, as issue 5 says.

## Binding decisions

| ID | Decision | By |
|---|---|---|
| BD-1 | The owner signs in with a password. There is one owner. | maintainer, issue 6 |
| BD-2 | A yes asks for the password again. That fresh proof counts for 10 minutes and belongs to one sign-in. | maintainer, issue 6 |
| BD-3 | Approving happens in a separate app. Kiblet has no screen. | maintainer, issues 1 and 7 |
| BD-4 | A record that is active while its text says "Proposed" is watched, and nobody is asked. | maintainer, issue 5 |
| BD-5 | A rule made for one public project needs one yes, which also approves that version for public projects. It counts as public only when the owner was shown that the project is public. Every other rule needs the separate yes. | maintainer, issue 7 |

## Domain Language

| Term | Meaning | Avoid |
|---|---|---|
| **Proposal** | A version of a rule that waits for the owner. | draft, request |
| **Approve** | The owner's yes to one version. It is in force from then on. | accept, confirm, grant |
| **Reject** | The owner's no to one version, for good. | decline |
| **Approve for public projects** | The yes that lets public projects get this exact version. | publish, release |
| **Withdraw** | Take a rule that is in force out of force. | delete |
| **Overtake** | An agent proposes a newer version while the owner still looks at an older one. | |
| **Record in question** | A decision record that waits for a person (issue 5). It is *treated as accepted* or *left out*. Neither word is used for rules. | |

## User Scenarios & Testing

### User Story 1 - The owner answers a proposal (Priority: P1)

The app lists what waits, P0 first. The owner reads one proposal, sees what a yes would do, and says yes or no.

**Why this priority**: It is what the mission is for.

**Independent Test**: Propose rules through the core, answer them with a test client over the web interface, and ask the core what is in force.

**Acceptance Scenarios**:

1. **Given** two proposals, **When** the owner approves one and rejects the other, **Then** the first is in force and the second is not.
2. **Given** a proposal, **When** it is approved without a fresh proof, or with one that is 10 minutes old, **Then** it is refused and still waits. Two approvals within the 10 minutes both work.
3. **Given** version 1 on the screen and version 2 already proposed, **When** the owner approves version 1, **Then** it is refused, and the answer names version 2 as the newest.
4. **Given** a yes and a no at the same moment, **Then** one counts and the other is refused with the answer that counted.
5. **Given** an answer whose reply got lost, **When** the app sends it again, **Then** the app gets the same success and the history has one entry.
6. **Given** a new version that changes only the paths, **Then** it waits for its own yes, and the proposal shows that the paths differ from the version in force.
7. **Given** a proposal that would end another rule, **Then** the owner sees that rule and its text before answering.

---

### User Story 2 - The owner writes a rule or changes one (Priority: P1)

The owner corrects a proposal, changes a rule in force, or adds one by hand. Text and yes are saved in one step.

**Why this priority**: Without the single step, an agent that keeps proposing can keep the owner from ever finishing.

**Independent Test**: Let an agent propose new versions without a pause while the owner saves a change.

**Acceptance Scenarios**:

1. **Given** a proposal, **When** the owner changes its text and approves, **Then** a new version with that text is in force, and the agent's version is outdated.
2. **Given** an agent that proposed a newer version in between, also one with the same text, **When** the owner saves, **Then** it works, and that version is outdated.
3. **Given** a rule whose version in force changed since the owner looked, for example through a second app, **When** the owner saves, **Then** it is refused, and the answer names the version in force.
4. **Given** a rule by hand, a changed proposal or a new version whose reply got lost, **When** it is sent again, **Then** the same success and no new version.
5. **Given** a change that is refused or cut off, **Then** neither the text nor the yes is stored.

---

### User Story 3 - A rule becomes visible in public projects (Priority: P1)

The owner sees exactly what a public project would get, and says yes to that.

**Why this priority**: What was public once cannot be taken back.

**Independent Test**: Compare the preview with what an agent of the public project gets after the yes.

**Acceptance Scenarios**:

1. **Given** a rule in force that was not approved for public projects, **Then** no public project gets it, and nothing tells it that something was left out.
2. **Given** the preview of a version, **When** the owner approves it for public projects, **Then** each public project gets exactly what the preview showed. Kiblet leaves out the link to the private source and adds no name of another project.
3. **Given** a version approved for public projects, **When** a new version is approved, **Then** public projects get neither until the new one has its own yes.
4. **Given** a rule for one public project, **When** the owner approves it and the request says that the project was shown as public, **Then** it is in force and that project gets it. Without these words it is in force, no public project gets it, and the reply shows that.

---

### User Story 4 - The owner looks up and withdraws (Priority: P2)

**Why this priority**: A wrong rule has to be found and stopped.

**Independent Test**: Approve three versions of a rule, read its history, withdraw it, and ask the core.

**Acceptance Scenarios**:

1. **Given** a rule with several versions, **Then** the owner can read each, with who proposed it, who approved it and when.
2. **Given** a rule in force, **When** the owner withdraws the version they saw, **Then** no project gets it any more. If another version is in force, it is refused.
3. **Given** a withdrawn rule, **Then** it can still be found and read.

---

### User Story 5 - A leaked key is cleaned up (Priority: P2)

**Why this priority**: One leaked key can make hundreds of proposals.

**Independent Test**: Make 300 proposals with one key and 5 with another, and reject those of the first.

**Acceptance Scenarios**:

1. **Given** proposals of many keys, **When** the owner filters by one key, **Then** only its proposals are listed.
2. **Given** that list, **When** the owner rejects the listed ones at once, **Then** exactly those are rejected. One that was overtaken in between is reported as such, and the others are still rejected.
3. **Given** a request to approve several at once, **Then** it is refused, and the documentation has no such request.

---

### User Story 6 - A record waits for the owner (Priority: P2)

**Why this priority**: Kiblet does not guess (issue 5), so somebody has to be able to say.

**Independent Test**: Bring in records whose status and text disagree, answer over the web interface, and look at what agents are offered.

**Acceptance Scenarios**:

1. **Given** a record in question, **Then** the owner sees its text, its place, the decisions concerned and every reason.
2. **Given** the owner treats it as accepted, **Then** agents are offered it as a decision, and no rule was made. **Given** it is left out, **Then** they are not.
3. **Given** a record that changed since the owner read it, **When** the question is answered, **Then** it is refused.
4. **Given** a source that cannot be read, **Then** the owner sees that, since when and why.
5. **Given** a report that no agent has dealt with, **Then** the owner sees that it waits and since when. **When** the owner marks it as dealt with, **Then** it waits for no project any more, and no rule was made or changed.
6. **Given** a newer report of the same record, **When** the older one is marked, **Then** it is refused and the newer one still waits.

---

### User Story 7 - Someone builds an approving app (Priority: P1)

**Why this priority**: The app is built elsewhere, from two documents.

**Independent Test**: A test client written from the OpenAPI file and the guide alone.

**Acceptance Scenarios**:

1. **Given** only the file and the guide, **Then** a client signs in, lists proposals, approves one, rejects another and adds a rule by hand.
2. **Given** a proposal whose text holds markup, a script or a misleading link, **Then** the interface returns it as plain data, and the guide says how to show it.

### Edge Cases

- A proposal is overtaken between two pages: the next page goes on; the list never shows a version twice in one pass and never fails for that reason. A proposal that moved to an earlier place appears when the list is read again.
- A proposal with the largest allowed content: a page then holds fewer entries. No entry is shortened. The owner can also send it back changed.
- An approval whose version was replaced before the repeated request arrives: still the same success, with the state as it is now.
- The project becomes public between looking and answering: the yes alone lets no public project get the rule.
- The rule that a proposal would end is no longer in force: the approval is refused with the reason, and a rejection is still possible.
- The sign-in ends, or the fresh proof does, while a yes waits for its turn at the store: it is refused, and nothing is stored. A yes that already has its turn is not stopped any more, also if writing it down takes some seconds, for example during a backup.
- The fresh proof ends between two answers: the second is refused, and works after a new proof.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | List proposals | The owner can list what waits: P0 first, in pages, with filters for the project, for proposals for all projects, for the beginning of the source text, and for the key that proposed. | 1, 5 | High | Open |
| FR-002 | Show a proposal | Each proposal has the complete text and reason, priority, source, the project with its name or "all projects", kinds, paths, links, who proposed it and when, whether that is a person or an agent, and whether it applies to a public project. Nothing is shortened. | 1 | High | Open |
| FR-003 | Show what a yes does | For a new version: the version in force and which parts differ. For each rule that a yes would end: its version in force and its waiting proposal. Each version in force is shown as in FR-002, with its approval for public projects. For a link to only a part, or to a contradicted rule: that rule too. | 1 | High | Open |
| FR-004 | Approve | The owner approves one exact version by its identifier. It is refused if this version no longer waits, with what is newest or in force and the answer that counted, if there is one. | 1 | High | Open |
| FR-005 | Reject | The owner rejects one exact version, with the same refusals. | 1 | High | Open |
| FR-006 | Write and approve | A rule by hand, a changed proposal and a new version of a rule are each stored together with their yes, or not at all. The request holds the complete content that the owner saw. A newer version from an agent does not stop it and becomes outdated; the versions of the rule show it. | 2 | High | Open |
| FR-007 | Seen version in force | A new version of an existing rule names the version in force that the owner saw, or says that none was. If that is no longer so, it is refused with the version in force. | 2 | High | Open |
| FR-008 | Counts once | An approval, a rejection, a withdrawal, a write and approve, an approval for public projects or an answer about a record that is sent again gives the same success and no new entry, even if the version, the question, the record or the project has changed since. The opposite answer is refused. In a write and approve the app chooses the identifier of the new version. It is a repeat if the owner wrote the version with that identifier, for the same rule (or again as a new rule) and with the same content; every other use of an existing identifier is refused. A request with the words of FR-010 is a repeat only if the version is also approved for public projects. | 1, 2, 3, 4, 6 | High | Open |
| FR-009 | Preview for public projects | The owner can see, for a version that waits or is in force, exactly what each public project where it applies would get, and which links are left out (of the source only that it is). A left-out link that can appear later, when its target is approved for public projects, is shown complete and marked so. If there is no such project, it shows what a public project would get. It is made by the same code that gives rules to agents. | 3 | High | Open |
| FR-010 | Approve for public projects | A separate yes for one exact version in force. A newer version needs its own. For a rule whose versions are all for the same one project (BD-5), an approval or a write and approve can say that the owner was shown that the project is public; then both are stored in one step. If the project is not public at that moment, or a version of the rule is for anything else, that request is refused and nothing is stored. Without these words only the approval is stored. The reply to a yes for public projects holds the preview of FR-009. | 3 | High | Open |
| FR-011 | Rules | The owner can list the rules in force and the rules that ended, in pages and by project, and read one rule with every version, its state, its proposer, its answer with person and time, and its approval for public projects. | 4 | High | Open |
| FR-012 | Withdraw | The owner takes one exact version out of force. It is refused if this version is not in force, with the one that is. | 4 | High | Open |
| FR-013 | Reject many | One request rejects up to 100 named versions. Each is rejected or reported with its reason; one that cannot be rejected does not stop the others. There is no request that approves more than one, and a list sent to an approval is refused. | 5 | High | Open |
| FR-014 | Records in question | The owner can list them with source, number, title, file, revision, link, decisions and reasons, read the text of one, and treat it as accepted or leave it out. An answer names the state of the record that was shown, and is refused if the record has changed since or the question is an old one. Neither makes a rule. | 6 | High | Open |
| FR-015 | State of the sources | The owner can see for each source what was read last, since when and why reading fails, and the messages about files. | 6 | Medium | Open |
| FR-016 | Fresh proof | Everything that lets an agent get more needs a fresh proof (BD-2): approving, writing and approving, approving for public projects, and treating a record as accepted. Rejecting, withdrawing, leaving out and marking as dealt with need only the sign-in. | all | High | Open |
| FR-017 | Owner's door only | Every new address belongs to the owner's door. An agent key gets the one refusal of issue 6. | all | High | Open |
| FR-018 | OpenAPI file | The file of issue 6 describes every new address, with examples and every refusal, in the same way of answering errors. The change does not break existing users, and the server and the file agree. It is the first thing finished. | 7 | High | Open |
| FR-019 | One word | In the file, the answers and the guide a yes to a rule is only called "approved". | 7 | Medium | Open |
| FR-020 | Guide | A short guide for makers of an approving app: the order of requests; what must be on the screen before a yes (complete text and paths, project, who proposed, what ends, that the project is public, or before a yes for public projects the preview); show text as text, never as markup; show a source as text with its host, open only `https` links and only after a click; send the identifier that belongs to what is on the screen, say that the project was shown as public only if it was, and never answer again by itself with a newer one; what to do when overtaken; how to repeat a request. It says that Kiblet stores who answered and when, that the answer is not signed, and that a backup is made with the command, not over the web. | 7 | High | Open |
| FR-021 | Size of a rule | The whole content of a version has at most 40,000 characters (UTF-16 units), whoever writes it, so that the owner can send back changed what an agent proposed. Rules that exist already stay as they are. Issue 8 builds this, or this mission if it is merged first. | 2 | Medium | Open |
| FR-022 | Records that wait for an agent | The owner can list, in pages, each report that waits for an agent, with source, number, title, file, revision, link, decisions, complete text, whether it is new, changed or no longer counts, and since when. The owner can mark one exact report as dealt with; that ends the wait for all projects. Sent twice it changes nothing the second time. It is refused if a newer report has taken its place. | 6 | Medium | Open |
| FR-023 | Characters that a screen does not show | Wherever the owner sees a version, a preview or a question before a yes, Kiblet names the texts that hold characters a screen normally does not show (joiners, selectors, control characters, blank signs, rows of unusual spaces), except where they only belong to an emoji. The guide says that the app must show this before the yes. | 2 | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Speed | With 3,000 rules of 3 versions each, a page of proposals or rules is answered in under 1 second, and so is a rejection of 100. Measured once, outside `verify`. | Performance | Medium | Open |
| NFR-002 | Size of a page | A page has at most 100 entries, 20 by default, and ends after about 1 MB of text, but has at least one entry. | Reliability | Medium | Open |
| NFR-004 | Light CI | `verify` grows by at most 45 seconds. | Performance | High | Open |
| NFR-005 | Coverage | At least 90 percent line and branch coverage in every module. | Maintainability | High | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Pure core | The core stays free of Spring, storage and other I/O. | Technical | High | Open |
| C-002 | Storage stays | No change of the storage port and no change of the database layout. | Technical | High | Open |
| C-003 | One way | Doors, proof, errors, the check for breaking changes and the test of all addresses are those of issue 6, extended. | Technical | High | Open |
| C-004 | Start | No code before issues 5 and 6 are merged. The plan is then compared with what landed. | Business | High | Open |
| C-005 | Out of scope | A screen, a command that approves, more than one person, notifications, exceptions and drift (issue 9), what an agent sees (issue 8), a backup over the web. | Business | High | Open |
| C-006 | Public repository | Only made-up rules, names and keys. | Business | High | Open |
| C-007 | Delivery | One pull request, tests first, every commit signed off, and a review that tries to approve without being the owner. | Business | High | Open |

### Key Entities

- **Rule, version, answer, approval for public projects**: as in the core (issue 3). Nothing new is stored.
- **Record in question, report, state of a source**: as in issue 5.
- **Preview**: what a public project would get of one version. Computed, never stored.

## Success Criteria

- **SC-001**: In 100 percent of the tried races and repeats, what is in force after a yes is what the owner was shown.
- **SC-002**: While an agent proposes a new version every time the owner looks, the owner's own version is in force after one request.
- **SC-003**: For every public project and every version in the random tests, the preview equals what the project gets right after the yes.
- **SC-004**: On 100 percent of the new addresses an agent key is refused, and each address that can approve refuses without a fresh proof.
- **SC-005**: A client written from the file and the guide alone does the whole path of story 7.
- **SC-006**: Every kind of answer sent twice adds nothing the second time.

## Assumptions

1. **Which actions need the password.** The issue says "every yes". Issue 6 drew the line "what gives an agent more asks for it". So treating a record as accepted needs it, and withdrawing does not.
2. **Writing without approving** is not offered: the owner is the one who would approve it.
3. **A filter by key** uses the name that the history has for the key, which the list of keys shows.
4. **A source is a claim** of whoever proposed. Kiblet does not check it, and the guide says so.
5. **Rejecting many** takes named versions, not a filter, so that nothing is rejected that the owner was not shown.
