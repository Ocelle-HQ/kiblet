---
work_package_id: WP04
title: 'Reading: proposals, rules, versions, preview'
dependencies:
- WP03
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-009
- FR-011
- FR-017
- FR-023
- NFR-001
- NFR-002
planning_base_branch: feat/kiblet-approval
merge_target_branch: feat/kiblet-approval
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-approval. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-approval unless the human explicitly redirects the landing branch.
subtasks:
- T012
- T013
- T014
- T015
- T016
- T017
history:
- !!omap
  - at: '2026-12-30T01:00:00Z'
  - actor: system
  - action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ProposalAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/RuleAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/VersionAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/VersionBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/PreviewBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Page.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProposalAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/RuleAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/VersionAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/PageTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/WithRules.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ProposalAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/RuleAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/VersionAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/VersionBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/PreviewBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Page.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProposalAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/RuleAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/VersionAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/PageTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/WithRules.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/EveryAddressTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP04: Reading: proposals, rules, versions, preview

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file; [tasks.md](../tasks.md), from "Rules for every package" to its end; PD-4, PD-7, PD-9 (server, lists), PD-10 in [plan.md](../plan.md); rows 1, 3, 4, 5, 10 and Shapes in [contracts/addresses.md](../contracts/addresses.md); `ProjectAddresses` and its test for the form.

## Objective

The owner sees everything that is needed before an answer: complete, unshortened, in pages, and exactly as the file says.

## Branch Strategy

Planning and merge branch: `feat/kiblet-approval`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Subtasks

### T012: `VersionBody` and `PreviewBody`

The one place that turns a `Version` into JSON; later packages use it. Every field is there, `null` or an empty list where nothing is. `appliesToPublicProject` comes from the projects read in the same request. Text of an agent stays JSON text.

*Version* and the rule of a *Preview* have `hiddenCharacters` from `HiddenCharacters.in`. A test sends a proposal with U+200C in the text and in a path, and one with an ordinary emoji.

### T013: `Page`

`limit`, `after`, at most 1,000,000 characters of text but at least one entry, `next`. The mark for the next page names the last entry's place in the order, not a number of entries, so a proposal that is answered between two pages makes no other one disappear. A broken mark is 400. Tests of the size of a page in `PageTest`, on `Page` itself: texts past 1,000,000 characters end the page with `next`, nothing shortened; one entry larger than that still comes. Tests over the server filter by a project of their own: 20 entries without `limit`; 0 and 101 are 400; P0 before P1 across two pages; a proposal overtaken between two pages: the next page is 200 and no version comes twice.

### T014: Addresses 1, 3, 4

With the filters. Two filters together: both must hold. `project` with `allProjects=true` is 400. An unknown project gives an empty page. For each filter one entry that must be missing.

### T015: Addresses 5 and 10

`look` and `preview` of the core, nothing computed again here except `differs`. Tests: `differs` when only the paths changed; `ends` with the other rule's complete text, its waiting version in `others`; a preview for two groups of projects; `sourceLeftOut`.

### T016: `EveryAddressTest`

`@RequestParam` is known on `GET` only, with the reason in the comment: Tomcat reads a form only for `POST`. A made-up address with `@RequestParam` on `POST` is still a mistake: `POST /owner/test/form` shows it. Only if the mapping names `GET` and nothing else, and the type is no `MultipartFile` or `Part`; the comment says that it relies on `spring.servlet.multipart.enabled=false`. A test holds back the content of a `GET`, as a form and as multipart, and gets its answer at once, with no parameter filled from it.

### T017: Speed, once by hand

3,000 rules of 3 versions in SQLite: a page of proposals, of rules, a look. Each under 1 second. Numbers in the log. Not in `verify`.

## Definition of Done

- [ ] Each code under "Own refusals" of these rows comes in a test.
- [ ] Rows 1, 3, 4, 5, 10 answer as the file says; their `x-planned` is gone.
- [ ] Every answer in the tests goes through `AgainstTheFile`.
- [ ] Red shown: a text cut at 10,000 characters; a filter that does nothing; a mark that counts entries.
- [ ] The general part of "Done" in tasks.md.

## Reviewer guidance

Look for anything that the owner would not see: a shortened text, a missing link, a sorted-away path, a page that ends too early without `next`. Compare the JSON of a version with every part of `Content`.

## Activity Log

### 2026-12-30 implementer (java-jenny): T012 to T017

- Files (lane): new `Page`, `VersionBody`, `PreviewBody`, `ProposalAddresses`, `RuleAddresses`, `VersionAddresses`; tests `WithRules`, `PageTest`, `ProposalAddressesTest`, `RuleAddressesTest`, `VersionAddressesTest`, `EveryAddressTest`; `openapi/owner.yaml` (five `x-planned` removed, nothing else).
- Red first: the 22 address tests failed with 404 before the classes were there.
- Tests: 28 new (Page 4, proposals 9, rules 5, versions 8, `EveryAddressTest` 2 more). Server: 545, of which 1 fails in the lane, see below. New classes: 100 percent of lines and branches.
- **Open:** `FreshProofTest.theAddressesOfVersionsAndRecordsAskForAProof` (not owned, not named in the plan) fails: it expects 404 for `PUT /owner/versions/{nothing}`, and with address 5 at the same path the answer is 405 until address 6 exists. Not changed. Proposed, tried in a scratch copy: expect 405 for that one request (WP05 sets it back). With line 6 removed from `Doors.NEED_PROOF` it is red on the 403 assertion.
- `verify` in the scratch copy with that one proposed change: green, 119 s. In the lane it was not run without the change, because of this failure. After it, one line was added to `EveryAddressTest` (that test run again, green).
- Planted mistakes (in a scratch copy), each red: text cut at 10,000; reach, source and proposedBy filter doing nothing; mark that counts entries; no size limit; page may be empty; limit one character early; `differs` without paths; no `hiddenCharacters`; outdated versions not in `others`; ended shows the first version; query known on any method; file types known as query; multipart switched on (the GET with content gets no answer).
- Speed, once, SQLite, 3,000 rules of 3 versions, 4 cores, 6 rounds: page of proposals (20 and 100), of rules, a look: 119 to 258 ms; the very first request 492 ms.
- Interpretations: "characters of text" are the UTF-16 units of text, reason, source, parts and paths; the entry that would pass 1,000,000 goes to the next page. The mark holds place in the order (priority and rule, or version number) and is not tied to its list. Query booleans are only `true` or `false`. `kinds`, `paths` and preview `projects` are sorted.
- Noticed: `RealPort` decodes each chunk of an answer on its own and breaks a character that two chunks share; the long-text test reads with `HttpClient` instead.
- By the orchestrator: `FreshProofTest` expects 405 in place of 404 for `PUT /owner/versions/{id}` with a proof, because only the reading exists until WP05. The 403 without a proof is asserted as before. Server tests in the lane green after it.

### 2026-12-30 implementer (java-jenny): round 2 after review

- A page mark now holds a digest of its list and filters (64 bits of SHA-256) and counts only in the exact form that is written. One method `VersionAddresses.identifier` takes only the usual form of an identifier, for rules and versions; WP05 uses it. `limit` takes ASCII digits only. `allPages` stops after 100 pages.
- Red first: the four tests for mark form, mark list, `limit` and identifiers. The tests for the unguarded facts were green on the right code and are shown red by planting each mistake alone: all-projects rule never public; `part` empty; preview without kinds; `canAppear` always true; entry without a project dropped; size 0; only text counted; source or paths not counted; one list for the versions of every rule; mark without the source filter; a mark that repeats an entry (the bound stops it).
- `whatAProjectMadeLaterGetsIsThereIfNoOtherGetsIt` makes the other public projects of the shared test server private first: otherwise one of them gets the same as a later one and the entry is named.
- Changed test: `PageTest.aMarkThatNoPageGaveIs400` (broken marks are 400) is now `onlyTheExactMarkOfAPageCounts`, with its cases or their like; with the exact-form check planted away it is red on the refusal.
- `verify` in the lane: green, 109 s. Server: 552 tests. Not covered in the new classes: the two lines for a Java without SHA-256.
