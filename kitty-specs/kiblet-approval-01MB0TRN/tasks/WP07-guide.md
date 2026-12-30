---
work_package_id: WP07
title: Guide and the whole way
dependencies:
- WP06
requirement_refs:
- C-005
- C-007
- FR-017
- FR-019
- FR-020
- FR-021
- FR-023
- NFR-004
- NFR-005
planning_base_branch: feat/kiblet-approval
merge_target_branch: feat/kiblet-approval
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-approval. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-approval unless the human explicitly redirects the landing branch.
subtasks:
- T029
- T030
- T031
- T032
- T035
history:
- !!omap
  - at: '2026-12-30T01:00:00Z'
  - actor: system
  - action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: docs/
create_intent:
- docs/approving-app.md
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ApprovingAppTest.java
execution_mode: code_change
model: sonnet
owned_files:
- docs/approving-app.md
- docs/sources.md
- README.md
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ApprovingAppTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessPackagedJarTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP07: Guide and the whole way

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file; [tasks.md](../tasks.md), from "Rules for every package" to its end; FR-020 and story 7 in [spec.md](../spec.md); PD-9 (last sentences), PD-10, PD-13 in [plan.md](../plan.md); `openapi/owner.yaml`; `docs/access.md` for the form and for what is said there already.

## Objective

A maker of an approving app needs the file and one short guide, nothing else. A client written from these two alone does the whole way.

## Branch Strategy

Planning and merge branch: `feat/kiblet-approval`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP07 --agent claude`.

## Subtasks

### T029: `docs/approving-app.md`

In this order: the way of requests for one proposal, with real requests and answers; what must be on the screen before a yes, first what ends and the complete text; showing text safely, and `hiddenCharacters`, which must be on the screen before a yes: an agent can hide data in such characters; that a yes can make another waiting replacement impossible, and that agents can outdate a waiting version again and again, with write and approve as the way out; overtaken; sending again and after 503 (as the introduction of the file says it, also for questions); public projects and the preview; records in question; what Kiblet stores about an answer, that it is not signed, and that a backup is made with the command. Every point of FR-020 and PD-10. At most about 200 lines.

From the reviews of WP04 to WP06, each in a sentence:

- The address is the answer: a yes to a record cannot be narrowed by a field, and an unknown field there is ignored.
- A record in question as a whole can have a decision that another record has replaced. The question does not say so; agents get that decision as one that no longer counts.
- `link` is not always a URL: without `links` in the configuration it can be address, revision and file. Show it as text.
- Kinds that a project has dropped since the proposal are not checked at the yes.
- `unclear` of a report's decision: show it, its sentence as quoted text.

`docs/sources.md` still says that nobody can see or answer questions; correct that.

### T030: `ApprovingAppTest`

Before you write it, put the other sources away: work from the file and the guide only, and note each point where you had to look elsewhere; that is a gap in one of the two. The way: sign in, list, look, proof, approve; change a proposal and save it while an agent proposes again; write a rule; public preview and approval; withdraw; reject many; a question; a report. It reads the paths and fields from the file as `OwnerClientTest` does. One proposal has `<script>` and `[https://example.org](https://example.com)` in text, reason and source; 1 and 5 give them back character for character, as `application/json`.

### T031: End of `x-planned`

No mark is left. Both exceptions of WP01 leave the tests, and the sentence "Not there yet" leaves the file. One sentence is new in the file: outside of the three strict addresses, a number or `true` where a text belongs is read as its text (so `seen: 7` is 422, not 400). Check it against the server first.

### T032: Links and the packaged jar

One line each in `README.md` and `docs/access.md`. In `AccessPackagedJarTest`: write and approve before the backup; on the restored server sign in with the second password and find the rule. No additional start.

### T035: What needs issue 8

T029 to T032 are done before `main` with issue 8 is merged into the branch, this one after it. Until then the lane has no `unclear` and no limit of 40,000 characters; the guide describes both, and T035 tries them. A rule of exactly 40,000 characters goes in through 6, one more is 422 `proposal-too-long` with `limit`. The guide's sentence that agents get the reasons after a yes is compared with what a project really gets. 2,000 random histories once more on the merged code, by hand.

## Definition of Done

- [ ] No "confirm", "accept", "grant", "release" or "publish" for a yes to a rule in the file or the guide (search, result in the log).
- [ ] No `x-planned` in the repository outside `kitty-specs`.
- [ ] Each point of FR-020 has its place in the guide; a table in the log says where.
- [ ] `verify` compared with the branch before WP01: seconds in the log, at most 45 more.
- [ ] The general part of "Done" in tasks.md.

## Reviewer guidance

Write a client yourself from the two texts and list each guess. Read the guide as somebody who builds an app and has never seen Kiblet. Is each command and answer in it real? Try them.

## Activity Log

- 2026-12-30 java-jenny: T029 to T032 done. T035 waits for the merge of issue 8.
  - Files: new `docs/approving-app.md` (171 lines) and `ApprovingAppTest` (2 tests). Changed: `openapi/owner.yaml` (the sentence "Not there yet" gone, one sentence on numbers), `AgainstTheFile`, `OpenApiMatchesServerTest`, `FreshProofAtRealAddressesTest` (exceptions gone), `AccessPackagedJarTest`, `README.md`, `docs/access.md`, `docs/sources.md`.
  - `./gradlew verify`: green, 149 s (before WP01: 149 s). Server tests: 640, no failure, none skipped.
  - Guide: requests and answers from a run against the built server with made-up names; agents proposed through the core in the same process.
  - Shown red (each taken back at once):

    | Planted | Red |
    |---|---|
    | `public-approval` mapping removed, its operation marked `x-planned` | `theFileAndTheServerHaveTheSameAddresses`, `theyWorkOnlyWithAProofThatWasGiven` (404), `aYesThatWaitsForTheStore...` |
    | `VersionBody` escapes `<` in texts | `itReadsAnswersAndWritesRules`: text differs |
    | a report mark does nothing | `itShowsWhatPublicProjectsGet...`: report still listed |
    | a yes ignores `shownPublic` | the same test: `public` is not the preview |
    | packaged jar: rule written after the backup | restored server lists no rule |
    | packaged jar: sign-in before the comparison | access file bytes differ |

  - Changed assertions: `OpenApiMatchesServerTest` and `FreshProofAtRealAddressesTest` compare with all operations of the file (protect: no address missing; first row above). `AccessPackagedJarTest`: `assertArrayEquals` of the access file (protects: restore and restored server leave it as it is) moved from after the server stops to just before the new sign-in, which writes into it (last row above).
  - The file sentence, checked against the server: a number, `true` and `false` are read as text; a password and a sign-in are 400, and so is a number for the `end` of a key.
  - Word search (confirm, accept, grant, release, publish) in file and guide: no hit for a yes to a rule. The hits are "accept unknown codes", the header `Accept`, and a record "treated as accepted" (path `/accepted`).
  - Not tried, waits for issue 8: the 40,000 limit (`proposal-too-long`) and `unclear` of a report (not in the file yet). Also only from the file: what an agent gets after a yes to a record (only the owner's report list was seen), `earlierText`, 503.
  - FR-020 and the guide:

    | Point | Section of the guide |
    |---|---|
    | order of requests | The way for one proposal |
    | complete text and paths, project, who proposed, what ends, public or preview, before a yes | What must be on the screen before a yes; Public projects |
    | text as text, never markup; source as text with host; only `https`, only after a click | Show text as text |
    | send the identifier of what is on the screen | The way, step 4 |
    | "shown as public" only if it was | Public projects |
    | never answer again by itself; what to do when overtaken | Overtaken, and other refusals |
    | how to repeat a request | Sending again |
    | who and when is stored, not signed, backup by command | What Kiblet keeps |
- 2026-12-30 java-jenny: round of text fixes after the second client and review (guide 181 lines, `docs/access.md`, `openapi/owner.yaml` descriptions, one more step in `ApprovingAppTest`, red when a look names an ended version in `ends`). `validateOpenApi`, `checkOpenApiChanges` (no breaking change) and `verify` green, 95 s. Untried, for T035: the sentence on when agents get a rule by `kinds` and `paths`, in the guide and both field descriptions (taken from the contract of issue 8).
- 2026-12-30 java-jenny: T035 done, on the code with issue 8.
  - Files: `HiddenCharacters`, `TextRules` (two private checks are now package-private, so that both classes share them), `ReportAddresses`, `openapi/owner.yaml`, `docs/approving-app.md` (181 lines), `docs/agents.md`, `contracts/core.md`, `contracts/addresses.md`. Tests: `HiddenCharactersTest`, `ReportAddressesTest`, `WriteAddressTest`, `AnswerAddressesTest`, `ApprovingAppTest`. No change of the storage port. `AccessPackagedJarTest`, `SourceBody`, `README.md`, `docs/access.md`, `docs/operating.md` and `docs/sources.md` needed none.
  - `./gradlew verify`: green, 242 s, while another measurement ran on the same machine; not compared with a quiet one. `checkOpenApiChanges`: no breaking change. Tests: 3,002 in all, 824 of the server and 1,468 of the core, no failure, one skipped in the core (`RealRecordsTest`, which needs records of its own, as before). After it only the wrapping of one description in the file and one sentence of the guide changed; `validateOpenApi` and `checkOpenApiChanges` again green.
  - Random histories by hand on SQLite: 2,000 with fresh seeds, at least 20 changes each, all agree with the model, 144 s.
  - Red first: the new rows of `HiddenCharactersTest` (7 failures), `unclear` missing in the two exact comparisons and the new tests of `ReportAddressesTest` (4 failures). Planted, each taken back at once:

    | Planted | Red |
    |---|---|
    | spaces count inside a line; two are enough; no line end before CR LF | `textAndOrdinarySpacesDoNotCount`, `moreThanTwoOrdinarySpacesCountOnlyAtTheEndOfALine` |
    | noncharacters of the first plane only | `whatNoFontShowsCounts` |
    | `unclear` always empty; filled where nothing was unclear | `whatCountsOnlyByAYesSaysWhyItWasUnclear`; also `aReportIsShownWithTheTextOfItsRecord` for the second |
    | other words than the question | `theReasonsAreThoseOfTheQuestion` |
    | reasons do not count for the end of a page | `theReasonsCountForTheEndOfAPage` |
    | limit 39,999 | `theLargestRuleGetsIn` (there before: exactly 40,000 go in) |
    | limit 40,001; a `part` does not count; ten times the limit | `oneCharacterMoreInAllStoresNothing` |
    | a rejection makes room; an approval makes none | `anApprovalMakesRoomForTheNextProposalAndARejectionNone` |
    | `get_rules` without "Why:" | `itReadsAnswersAndWritesRules` |

  - Changed assertions: one row of `textAndOrdinarySpacesDoNotCount` ended in four spaces and tabs, which count now; it ends in two, and still protects long rows at the start and inside a line (first row above). The two exact comparisons of `decisions` in `ReportAddressesTest` have `unclear` too, and protect the same as before.
  - The full project: 125 of the longest proposals go into the store in one change (0.4 s for the whole test; one after the other through the core took about 10 s). The test takes the store out of `Kiblet` by reflection, because the server gives it to nobody.
  - `ApprovingAppTest`: the first proposal now comes from an agent over MCP, and the agent gets the rule from `get_rules` only after the yes.
  - Compared with what a project really gets, by throwaway tests on `ProjectDesk` and the tools. Right as they were: reasons after a yes, `earlierText`, a missing file, a replaced decision in a whole record, later changes of other text, the states after yes, no and withdrawal, also in public. Corrected or added: a path that is not clear fits every file; in a public project a yes without the approval for public projects still looks like waiting; a project that has dealt with a report is not told again after a yes to a missing file; an approval makes room only as long as the rule is in force. No page says any more that approving is not possible.
  - Interpretations: CR LF is a line end like LF, so spaces before it count; a lone CR counts itself. Two spaces at the end do not count, because they are a line break in Markdown. `unclear` has a third field `record`, the number of the record that the sentence is from, or null. The words are those of the question, written a second time in `ReportAddresses` because the core keeps its own private; a test compares five of the seven kinds, all but `REPLACED` and `ASKED` (the exact words of `ASKED` are in another test).
  - Left open: `TextRules` does not take U+13441 and U+13442 for invisible, so they end a row of invisible characters, and a text of only them is not `blank`. `hiddenCharacters` names them.
- 2026-12-30 orchestrator: measured with ten projects filled to the limit (not in Latin letters), `-Xmx256m`.
  - Before: with four or more calls at once the first page of `GET /owner/proposals` got 503, and with eight at once the server ended in 4 of 10 rounds. Cause: `Page` kept the whole list while it waited for the store.
  - Now `Page` copies its entries. `aPageDoesNotKeepTheEntriesThatAreNotOnIt` was red before. The same rounds again with only this change: 300 list calls, all 200, at most 5.6 s, no server ended.
  - The lists need no new limit. Questions and reports were measured only empty; `/owner/rules` only with little text in force.
  - Left for the issue about old proposals: each call reads all rules, a new rule holds them twice (503 with 14 full projects). `docs/operating.md` says it.
  - The guide says that rejected proposals, answered questions and dealt-with reports have no list yet.
- 2026-12-30 java-jenny, checked by the orchestrator: `verify` was 65 s longer than on main (236 to 171). Now 18 and 25 s (156 to 138, 152 to 127, one after the other on the same machine); NFR-004 allows 45. 3,003 tests before and after, 0 failed, 1 skipped.
  - Cause: tests with millions of characters stored them on the server that most tests share, and every later request read them. They are in `LongProposalsTest` now; long records are made short after their test; the bad requests of `WriteAddressTest` share a project. No production code changed.
  - `NoReadableSecretTest` no longer looks for a secret with its prefix, because what has it with the prefix has it without, too. 24 planted mistakes, all red.
- 2026-12-30 reviewer-renata: approved at a42c4cc, together with the late fixes of WP05 (UTF-8 answers, closed connections) and WP06 (tests of what the owner sees). Nothing blocking. `verify` 143 s, 3,003 tests, 0 failed, 1 skipped. 33 planted mistakes, 31 red; the two green ones have no effect that a client could see.
  - The guide was wrong or silent in five places, corrected after the review by the orchestrator: a change of only comments, spaces or other head fields of an approved record gets no mark; a comma inside `{ }` is no second pattern; nothing in a report has `hiddenCharacters`; what a save with a `replaces` link ends; a lone CR counts as hidden.
  - Not checked by the reviewer: the measured times and memory, a complete client, the commands of `docs/access.md`.
