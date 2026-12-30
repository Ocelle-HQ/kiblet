---
work_package_id: WP06
title: Records in question, sources, reports
dependencies:
- WP05
requirement_refs:
- FR-008
- FR-014
- FR-015
- FR-016
- FR-017
- FR-022
- FR-023
planning_base_branch: feat/kiblet-approval
merge_target_branch: feat/kiblet-approval
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-approval. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-approval unless the human explicitly redirects the landing branch.
subtasks:
- T025
- T026
- T027
history:
- !!omap
  - at: '2026-12-30T01:00:00Z'
  - actor: system
  - action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/QuestionAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ReportAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/SourceBody.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/QuestionAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ReportAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/WithRecords.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/QuestionAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ReportAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/SourceBody.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/QuestionAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ReportAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/WithRecords.java
role: implementer
tags: []
tracker_refs: []
---

# WP06: Records in question, sources, reports

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file; [tasks.md](../tasks.md), from "Rules for every package" to its end; PD-7, PD-9 (questions, reports), PD-10, PD-12 in [plan.md](../plan.md); rows 12 to 18, *Question*, *Report* and "Sent again" in [contracts/addresses.md](../contracts/addresses.md); `SourceView`, `WaitingReport`, `OwnerDesk.sources`, `answer`, `dealtWith` and [docs/sources.md](../../../docs/sources.md).

## Objective

The owner sees which records wait for an answer or for an agent, reads them, and answers for exactly the text that was shown.

## Branch Strategy

Planning and merge branch: `feat/kiblet-approval`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP06 --agent claude`.

## Subtasks

### T025: Addresses 12, 13, 16

`WithRecords` gives the two sources of `@ServerWithProjects` their records with `kiblet.forSource(key).read(new FolderAt(revision, files))`. First it waits until each source shows a `failure` or a `revision`: then the first reading by the server itself is over, and the next comes after 1,000 days. What one test leaves stays for all: each test takes record numbers of its own from one counter in `WithRecords`, and looks only at questions, reports and messages of its numbers and files. No test counts or compares a whole list; a test of pages walks all pages. After `failed(...)` the next `read` ends the failure.

One call of `sources()` for each request. `seen` is the entry whose text is shown. `earlierText` only when `yesGives` has another text than `text`. `reasons` with the words and the sentence of the record. `failure` and `reason` are codes that the file names. Two sources with the same record number in pages of 1. 16: after `forSource(key).failed(...)` a source shows `failure`, `failingSince` and the last `revision`; a broken file shows in `messages`.

*Question* has `hiddenCharacters` for `title`, `text` and `earlierText`.

### T026: Addresses 14 and 15

`answer(question, seen, yes)`. Rows 14 and 15 of `Repeats`: a question that has this answer is a success, also when the record changed since; the other answer is 409. `seen` of an older text is 409 `record-changed`. 14 joins `FreshProofAtRealAddressesTest`; also a proof 10 minutes old is refused and the question stays, and two yeses with one proof both work. After the yes the project's `reports()` hold the text that 13 showed; a record that is left out is not offered.

The tests look at `yes`, `by` and `at` of `question-answered` themselves: `AgainstTheFile` does not notice data that is missing in a refusal.

### T027: Addresses 17 and 18

Once and twice; an older report is refused and the newer one waits on; one that a question holds back is not listed and is refused; one that one project has dealt with is still listed if its source is for all projects. After 18 no project gets it.

## Definition of Done

- [ ] Each code under "Own refusals" of these rows comes in a test.
- [ ] Rows 12 to 18 answer as the file says; their `x-planned` is gone.
- [ ] Red shown: `seen` ignored; `earlierText` left out; an older report accepted.
- [ ] The general part of "Done" in tasks.md.

## Reviewer guidance

Does the owner say yes to exactly the text on the screen, also for a record without a file? Compare what an agent gets after the yes with what 13 showed. Try 14 with the `seen` of another question.

## Activity Log

### 2026-12-30 implementer (java-jenny): T025 to T027

- Files (lane): new `QuestionAddresses`, `ReportAddresses`, `SourceBody`; tests `QuestionAddressesTest` (13), `ReportAddressesTest` (8), `WithRecords`. Changed, not owned: `Repeats` (`ofAnswer`, rows 14 and 15), `FreshProofAtRealAddressesTest` (address 14), `openapi/owner.yaml` (seven `x-planned` removed, nothing else). `WithRules`, `Doors`, `Problem` and the core: untouched.
- Red first: before the addresses were there, the new tests failed with 404 `not-found`.
- `verify` in the lane: green, 134 s. Server: 634 tests. New classes: all lines; branches all but one in `QuestionAddresses`.

| Planted in a copy, each alone | Red on |
|---|---|
| `seen` ignored | 204 where 409 `record-changed` belongs |
| `earlierText` left out | the earlier text expected |
| an older report accepted (core) | 204 where 404 `unknown-report` belongs, also for a held one |
| a repeat whatever the answer; 15 says yes | 204 where 409 `question-answered` belongs |
| `earlierText` or `title` not looked at for hidden characters | the list of names |
| place without the source name, in either list | one of the two records missing in pages of 1 |
| one list name for both lists | 200 where 400 belongs |
| code with `_` | `no-branch`, `no-longer-counts` |
| another code for an unknown question | 13 |
| 14 without its line in `Doors` | 204 where 403 belongs |
| 14 stores nothing | state unchanged after the yes |
| another `seen` given to the desk at 14 | 409 where 204 belongs |

- Changed assertions in `FreshProofAtRealAddressesTest`: the success after a wait for the store is 204 for 14 and 200 as before for the others. It protects that a new proof lets the same request through; red with another `seen` at the desk. `state` now also holds the question of 14; red when 14 stores nothing.
- `HeldTest` waits until every source of the shared server shows a failure. Tests that read a source set the failure again after each test.
- Interpretations: the content of 14 and 15 is read as the file says for all addresses but 6, 7 and 11: an unknown field is ignored, at most 16,384 bytes. A missing or null `seen` is 400, a wrong form 422 `bad-identifier` with `seen`. `decisions` is empty if the whole record is in question, also when each decision is too. A page of questions counts title, words and sentences; one of reports title and text.
- Not in a test: 18 for a source that is no longer configured. A server test has fixed sources; `RecordsTest` of the core has this case.

### 2026-12-30 implementer (java-jenny): tests asked for after the review

- Added to `QuestionAddressesTest` and `ReportAddressesTest`, helpers in `WithRecords`: red with each mistake planted in a copy (whole record with a list shows `[]`, `since`, `failingSince`, `link`, each part of the page counts, 13 by `seen`, a lenient reading of an identifier). Assertions on `link`, `since` and `failingSince` that only asked for some value now ask for the right one. The filter on `earlierText` is gone: the core gives `yesGives` only if the words differ, so never the same text. `verify` green, 104 s, 638 server tests.
