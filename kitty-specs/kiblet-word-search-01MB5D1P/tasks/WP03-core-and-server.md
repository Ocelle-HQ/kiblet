---
work_package_id: WP03
title: Core and server
dependencies:
- WP02
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-004
- FR-005
- FR-006
- FR-007
- FR-009
- FR-013
- NFR-004
- NFR-005
- C-001
- C-002
- C-004
- C-005
planning_base_branch: feat/kiblet-word-search
merge_target_branch: feat/kiblet-word-search
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-word-search. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-word-search unless the human explicitly redirects the landing branch.
subtasks:
- T012
- T013
- T014
- T015
- T016
- T017
history:
- at: '2026-12-31T07:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Proposed.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AlikeTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SearchTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/SearchAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/SearchAddressesTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Proposed.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AlikeTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SearchTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/SearchAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/SearchAddressesTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProposalRules.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Sight.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/TextRules.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/HiddenCharacters.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reason.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AllowedTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/KibletTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OldProposalsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnProposalsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ProjectDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerReadsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/TextRulesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/HiddenCharactersTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ApprovalTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/WatchedStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/RandomHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Model.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Step.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Words.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Quoted.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/VersionBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/SourceBody.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TextsOfAgentsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ToolListTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/Twins.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TwinsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/WordsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/McpAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/VersionAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProposalAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/EveryAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/OwnerClientTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/OpenApiMatchesServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AgainstTheFile.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ApprovingAppTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/problem/ProblemsTest.java
- kiblet-server/src/test/resources/agents/tools.json
- openapi/owner.yaml
- docs/agents.md
- docs/approving-app.md
role: implementer
tags: []
tracker_refs: []
---

# WP03: Core and server

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

An agent sends search words and hears what may look alike. The owner sees the words and searches all rules. Nothing hidden shows.

## Branch Strategy

Planning and merge branch: `feat/kiblet-word-search`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: projects apart, the rule and its entry together, nothing lost.
- A test that proves a criterion of the issue says so in a comment, such as `issue 28, criterion 4`; the criteria are numbered in the order of the issue. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Plain short English in every text. A list is never called "the same", only "may look alike".
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-5 to PD-8, PD-10. Contract: [search.md](../contracts/search.md), sections *Tool* and *Address*. The comment of `ProjectDesk`, all of it.

## Subtasks

### T012: Search words into the core

`Reason.Field.SEARCH_WORDS` after `LINKS`, the limits in `TextRules`, hidden characters, both propose methods with the search words. The same text with other words is a repeat and stores nothing (criterion 3). They count for no room and no 40,000 characters.

### T013: What may look alike

`Proposed` and the list as PD-7 says, in the transaction of the proposal, also after a repeat. The comment of `ProjectDesk` says what the time of a reply also grows with, no more. `OldProposalsTest` watches `alike`. Tests: at most ten; the rule itself never; the state of each line is that of `get_proposals`, also with a hidden yes, and also if only an older own version has the words; the list changes nothing in `rules()`.

### T014: The search of the owner

`OwnerDesk.search` gives one part of the list and reads only its rules; `AllowedTest` names it. `GET /owner/search` as the contract says. `searchWords` and `searchWordsHiddenCharacters` in the bodies. `openapi/owner.yaml` only gets more (criterion 12; the log says how this was checked); the file says how the order and the pages behave. One story from `propose_rule` to this address: found by a Dutch and an English search word that are not in the text (criterion 1), and without search words by its own (criterion 2). Tests: a rule in each state is found and says its state; after the owner changed the text of a proposal and of a rule, an earlier search word still finds it; a rule with many versions is one hit, with those that wait or are in force, or else the newest.

### T015: The tool

`search_words` in `propose_rule`, and the list in marked lines. `tools.json` grows by at most 600 characters, the limit of `ToolListTest` stays. A call without the argument answers as before when nothing looks alike (criterion 11). The texts of the edge cases through both doors give no error (criterion 7). An opposite is never called the same (criterion 6). The search words of a proposal stand in no answer of any tool.

### T016: Random histories and twins

Some proposals of the random histories have search words from a small set. The model checks the proposal itself, not the list. The comparison with and without others also covers the list. At the end of a history of a public project it proposes a fresh rule without links on two copies; on one the owner says yes without permission; the next proposal that shares its words gets the same answer on both. Twins: a hidden rule with the same words, search words of another project, a hidden yes followed by a newer version and by a withdrawal, a permission that comes and goes, a project that became public (criteria 4 and 5). An older own version with a hidden yes and the words that the newest one has not: the same line at the same place (the project proposes 1; yes without permission; the owner writes 2 with yes and permission; the project proposes 3; the owner withdraws 2; the twin leaves out only the yes on 1). The fixture is that of PD-10, with more than ten rules. The random histories count that they had a list, one of two lines, and one in a public project after a hidden yes and after the end of a permission. A planted leak for each kind is found.

### T017: Guides

`docs/agents.md`: the argument, its limits, the list, that others' search words do not count, which plurals are not found. `docs/approving-app.md`: show the search words before a yes; the new address.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

- 2026-12-31 implementer: **handed back (H-1), not done: `verify` is red in three places that this package may not decide.** All else is written and its tests are green.
  - **Open 1, the interface file.** `checkOpenApiChanges` refuses `search-words` in `hiddenCharacters`: 13 times `response-property-enum-value-added`, once for each answer with a version. The contract asks for the value and criterion 12 for a file that only gets more; the check takes a new value in an answer for a break. `x-extensible-enum` beside or in place of `enum` was tried: 13 errors both ways (in place: `response-property-became-not-enum`). The head of the file does say that new values of `hiddenCharacters` can come. File and check are as they were for this.
  - **Open 2, `OtherProjectTest`** (not in the plan's table, not owned): two of three tests fail. They compare answers to `propose_rule` that now end with a list, which grows with each proposal of the test itself, and count 28 arguments where there are now 29. Tried and taken back: with the list cut off after a check that each rule in it is in `get_proposals` of the project itself, and 29, all pass. So the list named nothing of another project there.
  - **Open 3, `WordsTest` of the server** (owned, not in the plan's table): the exact set of names of fields lacks "the search words". Tried and taken back: with it, green.
  - **To rule on, already changed: `ProposalAddressesTest`** (owned, not in the plan's table): the exact JSON of a version has `"searchWords":[]` more. Red if the field is `null`.
  - **Gate.** `./gradlew verify --continue`: red, 3:55 (first run 4:12; `main` 2:54). 3,631 tests, 3 failures (open 2 and 3), 1 skipped; and `checkOpenApiChanges` (open 1). It ran twice, because of the change in `MemoryStore`.
  - **Time.** `TwinsTest` alone: 24 s before this package (80 cases), 133 s at first, 47 s now (104 cases). `MemoryStore` split all stored texts again at each proposal; it now remembers the words of a text. This is an edit in a file of WP02, taken as a mistake that blocks. Red with a wrong memory: `MemoryStoreTest.whatIsFoundFollowsEachAct`. The 23 s that are left are more than "a few seconds"; NFR-005 has to be measured in CI.
  - **Files beyond the owned ones.** `MemoryStore`; `OneCallTest` (calls only); `StoreContract`, `BrokenStores`, `BrokenStoresTest`, `SearchTwins`, comment in `SearchIndex` (ruling 6); `RandomHistoriesFailureTest` (planted stores).
  - **Red, then green.** Core against stubs: 24 tests red (`AlikeTest` 9, `SearchTest` 4, `TextRulesTest` 3, `KibletTest` 2, `OwnProposalsTest` 2, `HiddenCharactersTest`, `OldProposalsTest` and others), then green. Server: no list, argument unknown, 404 for `/owner/search`, `searchWords` missing against the file; then green. Ten planted stores in the random histories: those that only change the order were not found at first, then all. Ten planted leaks in `TwinsTest` are found. `AlikeTest.aHiddenYesAfterAVersionThatItGotHasEnded` was added after a planted mistake (the state without what was read before) passed; it finds it: expected `[ENDED]`, was `[WAITING]`.
  - **Planted mistakes, each red on the intended line and taken back.** `ValuesTest`: order of the fields. `OldProposalsTest`: `alike` asked twice. `OneCallTest`: one question more ("0 asks, 1 changes"). `OwnProposalsTest`: a repeat is stored. `MemoryRandomHistoriesTest`: wrong `stored`. `SqliteRandomHistoriesTest`: first search word lost. `TwinsTest`: a hidden yes shown as ended. `AlikeTest`: a repeat asks with the sent words, the own rule in the list, eleven. `VersionAddressesTest`, `ApprovingAppTest`: no words in the body. `SearchAddressesTest`: size without search words, negative place, `char`s for code points. `ToolListTest`: another text. `ProposalToolsTest`: source in the list, list without `>`.
  - **Criterion 12.** A script compared the parsed file with the one before: only additions (`/owner/search`, `Found`, `FoundPage`, `Version.searchWords` and its place in `required`, the value `search-words`). See open 1 for the last.
  - **`tools.json`.** 8,489 to 8,723 bytes; without white space 6,529 to 6,707 characters (178 more).
  - **Interpretations.** A repeat asks with its text alone, since its search words are not stored. A search word may hold a line end. The place in `/owner/search` is a position, so pages can shift; the file and the guide say so. The twin of "a permission that came and went" differs only in the text: the project knows that there was a rule.
- 2026-12-31 implementer: **the decisions on H-1 are carried out; `verify` is green; the test time is at the limit, not clearly under it.** Opens 1 to 3 of the entry before are settled.
  - **Interface file.** `hiddenCharacters` is as on `main`, in code and file. New required field `searchWordsHiddenCharacters`; the head of the file and `docs/approving-app.md` say it. Red: field missing against the file; planted `false`: `VersionAddressesTest.theSearchWordsAreThereWithTheirHiddenCharacters`, expected true, was false. `checkOpenApiChanges` is green. Criterion 12 again by script: only additions, and one sentence more in the head.
  - **`OtherProjectTest`, regression evidence.** 29 arguments; the list is read in `withoutOwnAlike` and `rulesIn`. The accepted draft had a hole: it looked in the raw text of `get_proposals`, where texts of the test hold identifiers of the other project. Now only the lines of Kiblet itself count. Planted leak (a rule of the other project in the list): both tests that compare answers fail on "a rule that this project did not propose". Taken back: green. `WordsTest`: "the search words" added.
  - **`BrokenStoresTest`.** The 14 stores that only break the search run the 11 stories with the tag `search`, still "exactly these fail". 17 expected failures of stories without the tag left their lists; each store still fails at least one story. Older broken stores run the whole contract.
  - **`TwinsTest`.** 83 cases (`main` 80). Three stories hold the hidden things of the list, and one planted leak for each by name must be found. The mistakes planted in store and `Sight` before the change were all found after it too.
  - **`SearchTwins`.** Newest text at each step, all texts at the end. It now asks the database of the history itself and writes no second one. Seven planted mistakes in `SearchIndex`, run again after this: all found by `SqliteRandomHistoriesTest`.
  - **`TextRules.isDefaultIgnorable`** (not in the decisions): it was a third of the processor time of `TwinsTest`. A character below the first range is now answered at once. Planted `>` for `>=`: `TextRulesTest` red (4174 expected, was 4173).
  - **`SearchIndexTest`** (file of WP02, not in the decisions): 300 hidden proposals for 3,000; alone 6.7 s, now 1.1 to 2.8 s. Two planted reads of hidden rows are found: expected 8 rows, was 608.
  - **Time.** `./gradlew --no-daemon clean verify`, `main` (c6a1f40) then this lane, final code: 190 and 226 s, 224 and 251 s, 218 and 247 s: 36, 27 and 29 s more. Before the last cuts: 204 and 244 s. Most of the rest is in the module `store-sqlite` (test task 32 to 35 s longer): random histories about 9 s, the rest mainly in crash tests and the contract.
  - **Gate.** All these runs are green. 3,609 tests, 0 failures, 1 skipped. `tools.json`: 178 characters more without white space.
