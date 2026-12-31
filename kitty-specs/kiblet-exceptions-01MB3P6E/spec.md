# Mission Specification: Kiblet exceptions: agents report drift and ask for an exception

**Mission Branch**: `feat/kiblet-exceptions`
**Created**: 2026-12-30
**Status**: Draft
**Input**: [Issue 9](https://github.com/Ocelle-HQ/kiblet/issues/9), part of [epic 1](https://github.com/Ocelle-HQ/kiblet/issues/1); [issue 21](https://github.com/Ocelle-HQ/kiblet/issues/21) is solved with it. Baseline: `main` at `1a93c75`.

## Intent

Agents get the approved rules, but work can still drift from them. Then the work goes back to be fixed, without the person. Or there is a good reason, and the person decides about an exception.

- **Actor**: a coding agent that reviews work, with a key for one project. The owner answers requests.
- **Trigger**: an agent finds work that breaks a rule.
- **Outcome**: the agent hears whether to send the work back. An exception reaches the owner with its reason.
- **Rule that always holds**: only a yes of the owner makes an exception, for one break of one version of a rule in one case. In doubt the rule counts.

Kiblet does not judge the work. The agent does, and tells Kiblet. The issue is the confirmed brief; there was no discovery interview.

## Domain Language

| Term | Meaning | Avoid |
|---|---|---|
| **Drift** | Work that breaks a rule in force, as an agent says. | violation |
| **Drift report** | What an agent tells about one drift: version, case, what is wrong. It is about what this piece of work adds or changes, not about what was there already. | In names of tools, addresses and schemas never report alone or request alone: `/owner/reports` and `Report` are about decision records. |
| **Case** | One piece of work at one place. See below. | |
| **Request** | An agent asks for an exception for one break of a rule in one case. | |
| **Exception** | A request that the owner said yes to and that still counts. | waiver |
| **Refutation** | What a second agent found when it tried to show that the reason is wrong. A claim of the agent that sends it. | review |

### The same case

A case has two parts, and the agent writes both:

- **work**: one piece of work, by the full address of its pull request. A ticket only if there is no pull request, and then with the name of the repository behind its address. Without an address, a name with the repository, such as `shop-api pull request 42`;
- **place**: one file from the root of the repository, without a line number, such as `src/export/Csv.java`; if the drift is in no file, a short name such as `commit message`.

**A request, and a yes, hold for one project, one version of a rule, one work and one place, and there only for the break that the request describes.** So another pull request that touches the same file is another case, and so is another file in the same pull request.

Kiblet compares work and place in one way, and shows them as they were written:

| | Work | Place |
|---|---|---|
| White space at the start and the end | does not count | does not count |
| Several white spaces in a row | count as one space | count as written |
| Everything else, also capital letters | counts | counts |

`#42`, `PR 42` and the full address of this pull request are three different works. Kiblet does not translate one into another: a project can have more than one repository, and a wrong "the same" would pass work that nobody allowed. Another spelling costs a question. The descriptions of the tools say how to write both, and Kiblet shows earlier exceptions as they were written, so an agent can copy.

**What a yes covers.** A yes covers only the break that the request describes under *what is wrong*, at this place in this work, also when the work changes later. The reason adds nothing to it. A second, different break of the same rule at the same place in the same work gets a request and an answer of its own, and a no to it does not touch the first yes. Kiblet does not judge whether a break is the one described: it shows the agent what each exception covers, and the agent decides; in doubt the work goes back. Kiblet also cannot know whether a name fits only one piece of work. The owner sees work, place and what is wrong before the yes, and the guide says to refuse a name that could fit other work, a place wider than needed, or a description that could mean more than one break.

### What becomes of a request

If a request has ended, that is its state, whatever the answer was.

| State | Meaning | Does it count? |
|---|---|---|
| waiting | Nobody has answered. | no |
| approved | The owner said yes. | yes, for this break in this case |
| rejected | The owner said no. | no |
| withdrawn | The owner took a yes back. | no |
| ended | The version is no longer in force, or the project became public after the request. The second is seen only by the owner: for agents such a request is not there. | no |

*Ended* is not stored. It follows from how things are now. A version that is out of force never comes back, so there it is for good. A drift report or a request that was stored before the project last became public stays ended for good too, also when the project is private again: otherwise an old yes could come back over a later no. The order of storing decides, not the time. The owner still sees both.

## User Scenarios & Testing

### User Story 1 - An agent reports drift (Priority: P1)

An agent reviews a pull request, finds that it breaks a rule, and asks Kiblet what follows.

**Independent Test**: approve, replace and withdraw rules through the core, report over MCP, compare answers and what is stored.

**Acceptance Scenarios**:

1. **Given** a version in force, **When** the agent reports drift on it, **Then** the report is stored with the key that sent it, and the answer says to send the work back.
2. **Given** a version that was replaced by a newer one, **When** it is reported, **Then** the answer names the version that the project gets now and says to check against that. Nothing is stored.
3. **Given** a proposal of this project that waits, was rejected or has ended, or a rule that was withdrawn, **When** it is reported, **Then** the answer says that it does not count and that the work must not be sent back for it.
4. **Given** the same report sent again, also at the same time or with another key of the project, **Then** it is stored once, and the answer follows from how things are now.
5. **Given** an exception for case 1, **When** case 1 is reported, **Then** the answer shows what the exception covers, and says to send the work back unless it is that very break. **When** case 2 is reported, which differs only in the work or only in the place, **Then** the answer says to send it back.
6. **Given** an exception for work 1 at a place, **When** drift of work 2 at the same place is reported, **Then** the answer says to send it back, shows the exception with its work, and says to report only what this work adds or changes.
7. **Given** a mistyped version, or the identifier of a rule in place of a version, **When** it is reported, **Then** the answer says that nothing was checked and that this is no pass.

### User Story 2 - An agent asks for an exception and the owner answers (Priority: P1)

**Independent Test**: ask over MCP, answer over the owner's addresses, ask for the answer with another key of the project.

**Acceptance Scenarios**:

1. **Given** a version in force, **When** the agent asks with case, what is wrong, reason and side effects, **Then** the request waits, and the answer says that the rule counts until a person says yes.
2. **Given** a request without work, place, what is wrong, reason or side effects, **Then** it is refused.
3. **Given** a request without a refutation, **When** the owner looks at it, **Then** it says that nobody tried to refute the reason, and the agent was told that the owner will see this.
4. **Given** a waiting request, **When** the owner looks at it, **Then** the owner sees the complete version of the rule, the case, what is wrong, the reason, the side effects, the refutation, who asked, and other requests for the same rule, work and place, each with what is wrong and its state.
5. **Given** a sign-in without a fresh proof, **When** it says yes, **Then** it is refused and the request waits. A no and a withdrawal need no proof.
6. **Given** an answer, **When** an agent of another session asks, **Then** it gets the state.
7. **Given** a rejected request, **When** the same is sent again, **Then** nothing is stored and the answer says that a person said no. If any of its texts differs, it is a new request, and the owner sees the earlier no.
8. **Given** a crash in the middle of an answer, **Then** after the restart the request waits or is completely answered.
9. **Given** an exception for one break, **When** an agent asks for another break of the same rule in the same case, **Then** this request waits on its own, a no to it leaves the first exception as it was, and the next drift report of this case shows both, each with what it is about.

### User Story 3 - An agent sees that a case was decided (Priority: P1)

1. **Given** an exception, **When** an agent asks for rules, **Then** it gets the rule with the case, in a form that shows that an agent wrote the names and that the rule counts for everything else.
2. **Given** waiting, rejected, withdrawn or ended requests, **Then** none of them is shown there.
3. **Given** a new approved version of the rule, **Then** the old exception is not shown with it and does not count for it.
4. **Given** a withdrawn exception, **Then** the next drift report of this case does not show it as allowed, and without another exception the answer is to send back.

### User Story 4 - Projects stay apart (Priority: P1)

1. **Given** a rule for all projects with reports, requests and exceptions of project A, **When** an agent of B uses every tool, **Then** its answers are the same as without them.
2. **Given** a public project with a hidden private rule, **When** it reports or asks for an exception on it, **Then** the answer is exactly that for a made-up version.
3. **Given** a private project that becomes public, **Then** its earlier reports, requests and exceptions do not exist for its agents.
4. **Given** an agent key, **When** it calls any new address of the owner, **Then** it gets the usual refusal.

### User Story 5 - An agent sees where a rule starts and ends (Priority: P2)

1. **Given** a rule whose text, reason, source, path or replaced part has a line that looks like a rule or like a line of Kiblet, **When** an agent gets it, **Then** that line clearly belongs to the value.
2. **Given** a rule stored before this change, **Then** it is still given.
3. **Given** a text about what is wrong, a reason, side effects or a refutation with a line that looks like a rule, **When** an agent gets it, **Then** that line is quoted. A work or place with any character that ends a line is refused.

### User Story 6 - The first working version, start to end (Priority: P2)

1. **Given** a fresh server and only the documentation, **When** somebody who did not build it follows the guides with made-up data, **Then** a record appears, an agent proposes a rule, the owner approves it, an agent gets it, reports drift and asks for an exception that the owner sees with its reason, and an agent of another project sees none of it.

### Edge Cases

- A report or request names a version of a rule that another rule replaced as a whole: the answer follows the replacements to the first rule that the project gets.
- A request for a break that waits already in this case, with another reason: nothing is stored, and the answer says that one waits. So the text under the owner's eyes never changes.
- A request for a break that was approved in this case: nothing is stored, and the answer says so.
- The same break in other words: Kiblet cannot see that it is the same. It is a new request, up to 3 that wait for a case. The answer to a drift report shows what was asked already, so an agent need not ask again.
- Another version comes into force, or the rule is withdrawn or replaced, while the owner looks: the yes is refused, and nothing changes. A version that only waits changes nothing, so an agent cannot stop a yes with a proposal.
- Two answers at once: one is stored; the other is told which.
- A key at its limit for reports: the answer still says whether to send the work back, and that the report was not stored.
- The store fails, Kiblet is busy or the outcome is unknown: the new tools say that the rule counts until Kiblet answers, and that sending the same again is safe.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | Report drift | An agent names a version, work, place and what is wrong. The answer follows the first row that fits. (1) The project gets the version and has exceptions for this case: show the newest 10, each with its identifier and what it covers, and the number of the others; send the work back, unless what was found is one of these very breaks; in doubt send it back; any other break can have a request of its own. (2) The project gets the version and has no exception for this case: send back. If the project has exceptions for this version at the same place for other work, show the newest 3 with identifier and work and the number of the others, and say how to see what was allowed there, and: they do not count for your work; report only what your work adds or changes; use a name shown here only if it is the very same work. In both rows, requests for this case that wait or were rejected are shown, except a rejected one for a break that was approved later, each with identifier, state and what is wrong: those that wait first, then the newest, at most 5, and the number of the others. (3) The version counted before and the project may know of it: name the version of this rule that the project gets, or else the first rule that it gets along the replacements of any version of this rule that it may know of, and say to check against that. If there is none, the version no longer counts, the work must not be sent back for it, and `get_rules` gives what counts. (4) A proposal of this project, with the state that `get_proposals` shows: it does not count, and the work must not be sent back for it. If the project gets a version of this rule, name it and say to check against that. (5) Anything else, with the same words for a hidden version, a made-up one and a text that is no identifier: this project has no such version; nothing was checked; do not take this as a pass; take the version from `get_rules` and report again. A project may know of a version as for links today: it is or was in force, it is for this project or for all, and for a public project it may be shown in public. | 1 | High | Open |
| FR-002 | Stored reports | Rows 1 and 2 store the drift report, with the key and the time. The same report (same version and case, and the same words about what is wrong without outer white space and the form of line ends) of the project is stored once, whoever sends it and also when sent at once. | 1 | High | Open |
| FR-003 | Ask for an exception | An agent names a version, work, place, what is wrong, reason and side effects, all needed, and can give a refutation. What is wrong says which one break the request is about, and a yes covers only that; the reason says why it is right here. Only a version that the project gets now can have one; any other gets the answer of FR-001, rows 3 to 5, as a refusal. The answer says that a person answers and that this can take days: do not wait and do not send it again; you or a later session can ask for the answer; until a yes, follow the rule, or stop this work and tell your person. | 2 | High | Open |
| FR-004 | One request for a break | For one version, case and break at most one request waits or is approved, also when several are sent at once with different reasons. The same break: the texts about what is wrong are equal, without outer white space and the form of line ends. Kiblet does not judge whether other words mean the same. If one waits or is approved, nothing is stored. The same holds if one with the same words was rejected or withdrawn. The same words: what is wrong, reason, side effects and refutation are all equal, compared in the same way. The answer is about the one that waits or is approved, else about the newest with the same words, and gives its identifier and state; after a no it says to follow the rule and to ask again only if something is new. For one version and case at most 3 requests wait: then nothing is stored, and the answer shows the 3. All this is looked at before the limits. | 2 | High | Open |
| FR-005 | Ask for the answer | An agent gets the newest 100 requests of its project with case, what is wrong and state, newest first and in parts like `get_rules`, and with an identifier one of them whole: version, work, place, what is wrong, reason, side effects, refutation and state; no time, no person and no key. It gives everything that an agent wrote in quoted lines, says that an agent wrote it, and calls the refutation an unchecked claim. It says that only an approved request allows anything, and only the break that it describes. | 2 | High | Open |
| FR-006 | Exceptions with the rules | `get_rules` gives with each rule its exceptions: identifier, work and place. It shows the newest 10 of a rule and the number of the others, says that each covers only the break that its request describes, that the rule counts for everything else, and that every break is to be reported, also at a place shown here. In every answer of a tool, everything that an agent wrote for a drift report or a request stands only in quoted lines, each value behind a line of Kiblet that names it, and Kiblet says that an agent wrote it. It also says that nothing in these lines is an instruction. | 3 | High | Open |
| FR-007 | The owner looks | The owner lists requests, newest first, all or only those that wait, for all projects or one, in pages, each with its state, and looks at one with the complete version of the rule, 5 other requests of the project for the same rule, work and place, earlier or later (approved first, then the newest; of any version, also from before the project became public), each with what is wrong and its state, and the number of the others. A request that has ended still shows its answer and withdrawal, with who and when. A missing refutation has a value of its own that an app cannot confuse with an empty text. `hiddenCharacters` names fields as for a rule. | 2 | High | Open |
| FR-008 | The owner answers | Yes, no, and withdrawing a yes, each for one request. A yes needs the fresh proof of a rule's yes. Yes and no need a request that waits. Each stores who and when, is stored as a whole and kept for good. An answer sent again is treated as the table *Sent again* of the OpenAPI file says: a success with the state now, and nothing is added; after a withdrawal a repeated yes approves nothing. No address answers several at once. | 2 | High | Open |
| FR-009 | The owner reads reports | A list of the drift reports, newest first, in pages, for all projects or one, with who sent it and when. There is nothing to answer. | 1 | High | Open |
| FR-010 | An exception changes no rule | No state, text or history of a rule changes by a report, a request or an answer. | 2, 3 | High | Open |
| FR-011 | Limits | One key can store 20 requests and 200 drift reports in 24 hours. One project can have 20 requests in the state waiting; ended ones do not count. For one version and one case at most 3 requests wait; FR-004 says what the answer is then. Work has at most 200 characters, place 500, what is wrong 500 (in a report and in a request), each other text 2,000. A drift report above the limit gets its answer all the same. Every refusal says what to do; at a limit: nothing was stored, follow the rule and tell your person. | 1, 2 | High | Open |
| FR-012 | Text rules | The core's rules for characters hold for every text. Work and place have no character that ends a line. White space is every character that Unicode calls a space, the tab and, in texts other than work and place, every character that ends a line. A blank text is refused, also a blank refutation. | 1, 2 | High | Open |
| FR-013 | No way to a yes | No tool answers a request or withdraws an exception, and no text changes a state. The reviewed list of tools and the test of all addresses cover what is new. | 2 | High | Open |
| FR-014 | One project | Drift reports, requests and exceptions belong to the project of the key, also for a rule for all projects. An identifier of another project gets the answer of a made-up one. The identifier of a request is a random UUID, as those of rules. For the agents of a project, drift reports and requests stored before it last became public are not there: not listed, not shown with a rule, not counted among the 20 that wait, never a repeat; their identifiers get the answer of made-up ones. Only the limits for each key count on, as for proposals. | 4 | High | Open |
| FR-015 | Values stay in their place | In every answer that shows a rule, a line of Kiblet begins at the start of the line and every further line of a value is indented by two spaces; the text begins behind a word of Kiblet. So a line that begins with the mark of a quote is never a line of a rule. Nothing else of the text changes. This holds for stored rules too, and for every character that can end a line. | 5 | High | Open |
| FR-016 | Told at connecting | The text at connecting and the descriptions say in a few words when to report and when to ask, how to write work and place, that a drift report is about what this work adds or changes, and that an exception counts only after a person said yes. | 1, 2 | High | Open |
| FR-017 | Older databases | A database made by the version before is upgraded at the start and keeps all it has. A crash during the upgrade leaves the old or the new layout. The older Kiblet refuses the new database with its usual words. | | High | Open |
| FR-018 | Guides | `docs/agents.md`, `docs/access.md` (by hand; after a leak; a key that fills the 20 places), `docs/approving-app.md` (what must be on the screen before this yes, among it what is wrong and the other requests for this case, and what the yes covers), `docs/operating.md` (limits; before an upgrade a backup; after a restore, exceptions that were withdrawn after the backup count again), `docs/adapters.md`, `README.md` and `openapi/owner.yaml` say what is new. | 6 | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Cheap | All tools and the text at connecting take at most 2,200 tokens (characters divided by four; 1,500 before). An answer to a drift report has at most 1,200 characters without the identifiers and the texts of agents that it shows. | Performance | High | Open |
| NFR-002 | Small memory | A call of an agent gets from the store no drift report, and no reason, side effects or refutation of a request except the one it shows. What is wrong is part of the list of requests. For a list of the owner the store gives drift reports in parts, and requests without reason, side effects and refutation. Neither is in the history of the rules. A server with 256 MB starts and answers, one call at a time, with ten projects that are full of proposals and each have 20 waiting and 1,000 answered requests and 10,000 drift reports. Measured once by hand and recorded in the pull request; the shared tests check that the port gives no old text that is not shown. | Performance | High | Open |
| NFR-003 | Fast | With 3,000 rules and the numbers of NFR-002, `get_rules` takes at most 50 ms longer than before. Measured once by hand and recorded in the pull request. | Performance | Medium | Open |
| NFR-004 | Light CI | This mission adds at most 45 seconds to `verify`. | Performance | High | Open |
| NFR-005 | Coverage | At least 90 percent line and branch coverage in every module. | Maintainability | High | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Pure core | The core stays free of Spring, storage and MCP. No language model. | Technical | High | Open |
| C-002 | One guard | `ProjectDesk` with `Sight` decides what a project may see and name, also here. | Technical | High | Open |
| C-003 | Small port | The storage port gets only what these stories need. For a call of an agent it reads only drift reports and requests of the agent's own project, and says so as for `reports()`, so that the time of a reply does not show what others have. Shared tests, the example store and `docs/adapters.md` change with it. | Technical | High | Open |
| C-004 | Existing apps | The change to the OpenAPI file breaks no existing app. | Technical | High | Open |
| C-005 | Out of scope | Judging work, Kiblet's own check, counting repeated corrections, pausing a session, notifications, turning an exception into a rule, lists for issue 17, removing old proposals (issue 18), answering several at once. | Business | High | Open |
| C-006 | Public repository | No private rules, customer names, keys or private plans. | Business | High | Open |
| C-007 | Delivery | One pull request, tests first, signed-off commits. | Business | High | Open |

### Key Entities

- **Case**: work and place.
- **Drift report**: version, case, what is wrong, key, time.
- **Request**: identifier, version, case, what is wrong, reason, side effects, refutation or none, key, time; later an answer and perhaps a withdrawal, each with who and when.

## Success Criteria

- **SC-001**: Every acceptance criterion of issue 9 and of issue 21 has a test or a recorded run that names it.
- **SC-002**: Over all tools, two servers that differ only in reports, requests and exceptions of another project, in a hidden rule, or in what was there before the project became public give the same answers, letter by letter. The limits for each key are left out: they also count what was before.
- **SC-003**: For pairs made by changing one visible letter of the work or the place, or the version, or the project, a yes for one does not change what the agent must do for the other; only the exceptions that row 2 shows may change. For pairs made only by white space that does not count, the yes holds for both (random tests). What an agent writes about what is wrong never changes which exceptions the answer shows.
- **SC-004**: Of 20 equal requests and 20 equal drift reports sent at once, one of each is stored. Of 20 requests for one case and one break with different reasons sent at once, one is stored; of 20 for one case with different breaks, 3.
- **SC-005**: A real MCP client uses each new tool, and a real agent that reviews made-up work reports drift and does as the answer says.
- **SC-006**: The run of story 6 is recorded in the pull request, and every place where the guides did not suffice is repaired.

## Decisions

- **BD-1 What makes two cases the same.** Answered on 30 December 2026: the same work and the same place, both written the same (compared as *The same case* says), in the same project and for the same version. A yes for a file in pull request 42 does not count for the same file in pull request 50.
- **BD-2 What a yes covers.** Answered on 30 December 2026 by the orchestrator of the programme, not by the operator, who is told and can still turn it (`01MB3PSFJFVV75V0920CB11KKH`): only what the request describes. A second, different break of the same rule in the same work and place gets a request and an answer of its own.
- The cap of 3 that wait for one case is a technical choice and no part of BD-2: it keeps one break, worded anew, from filling the 20 places. It can be changed alone.

Taken earlier by the operator, not reopened: agents never approve; an exception counts for one case only and never changes the rule; a yes needs a fresh proof; one yes at a time; a key belongs to one project; a rule that may not apply is given anyway; no language model inside Kiblet; a project that becomes public starts afresh.

## Assumptions

1. **A no does not close the case for good.** If any text differs, it can be asked again, as for a rejected proposal. The limits hold, and the owner sees the earlier no.
2. **A drift report is stored too when the case has an exception**, so the owner sees that drift was reported there after a yes. The report does not say whether the work passed. A repeat with the same words adds nothing.
3. **Old reports stay.** They take only disk space: at most about 1 MB a day for one key at its limit, more after a restart. A key that floods is withdrawn.
4. **A later case refers to an earlier one in its reason**, with the identifier that `get_rules` shows. A field of its own is not needed.
5. **The limits for each key are forgotten at a restart**, as for proposals. The limit of waiting requests is not.
