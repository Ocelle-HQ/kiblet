---
work_package_id: WP04
title: Numbers
dependencies:
- WP03
requirement_refs:
- FR-013
- NFR-001
- NFR-002
- NFR-003
- NFR-005
planning_base_branch: feat/kiblet-word-search
merge_target_branch: feat/kiblet-word-search
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-word-search. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-word-search unless the human explicitly redirects the landing branch.
subtasks:
- T018
- T019
history:
- at: '2026-12-31T07:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: docs/
create_intent: []
execution_mode: code_change
model: sonnet
owned_files:
- docs/operating.md
role: implementer
tags: []
tracker_refs: []
---

# WP04: Numbers

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The numbers of the specification are measured on one computer with the data of `main`, and `docs/operating.md` says what is true now.

## Branch Strategy

Planning and merge branch: `feat/kiblet-word-search`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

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

NFR-001 to NFR-003 and data A and B in [spec.md](../spec.md), PD-11, `docs/operating.md`.

## Subtasks

### T018: Measure

With `-Xmx256m`, `main` and this branch, same data, fresh copies, nothing else running. Data A, data B, 10,000 short rules. Each: `get_rules`, `propose_rule` with a short and the longest text and 40 search words, from a project outside data A and from one with 124 waiting; a yes; the first page of the owner's search for a common and a rare word; the first page of what waits; upgrade time; size of the file before and after, and the free disk that the upgrade needed. Medians of at least 30 calls. A number past its limit is a hand-back, not a sentence.

### T019: `docs/operating.md`

How much the file grows, for short and long rules; the time and the free disk of the first start; every sentence about times, sizes, disk space or the layout that is no longer true. No other change.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

### 2026-12-31, WP04 (java-jenny): tests of ruling 11, measurements, `docs/operating.md`

**Files** (lane d, not committed). Owned: `docs/operating.md`. Out of map by ruling 11: `CharterInServerTest`, `AgentRulesAddressTest`, `SearchIndexTest`, `docs/approving-app.md`. `openapi/owner.yaml` is not changed. No file under `src/main`.

**Gates.** `./gradlew verify` green in 4 m 12 s (70 tasks, 49 executed, 21 up to date), after the three tests and the sentence. After `docs/operating.md`: `:kiblet-checks:check` and `checkOpenApiChanges` green. Focused: `CharterInServerTest` 4, `AgentRulesAddressTest` 7, `SearchIndexTest` 8, no failure.

**New tests, red first** (planted leak in a scratch copy, then green in the lane). No assertion was changed or removed.
- `nothingThatTheServiceGetsHasASearchWord`, `noSearchWordIsInWhatAgentsGet`. Plant: `SqliteStore.readVersions` adds the search words to the reason. Red: `[PUT /api/v1/packs/kiblet-test] Expecting value to be false but was true`; the answer of `agent-rules` had `"reason":"Mistakes show early. xylograaf"`.
- `anOwnProposalForAnotherProjectHasNoRowThatTheProjectAsks` (through the store, the core refuses such a proposal). Plant: the reach filter of `SearchIndex.addProposed` taken out. Red: `expected: <[9 o_kaas, 9 o_melk]> but was: <[9 a_apple_kaas, 9 a_apple_melk, 9 o_kaas, 9 o_melk]>`. Without that line the count is red too: `the rows that apple reads, public: true ==> expected: <4> but was: <604>`.

**Measurements** (T018). Before: `origin/main` 5a6a737. After: lane 55d096a (the changes above touch no production code). Java 25, `-Xmx256m`, 4 processors, real server over HTTP, a fresh copy of the data for each run, before and after in turns, 3 rounds. An idle Gradle daemon that this work package did not start was running. Medians in ms (slowest call), before -> after. get_rules: 200 calls a round after 100; other calls: 40 a round after 5 or 10.

| Call | Data A | Data B | 10,000 short | Limit |
|---|---|---|---|---|
| get_rules, outside project | 4.2 (13) -> 4.2 (12) | 269 (356) -> 275 (385) | 228 (338) -> 226 (398) | +1 ms or 5 % |
| get_rules, project-0 | 3.7 (10) -> 3.6 (11) | 268 (375) -> 276 (395) | 227 (374) -> 223 (345) | the same |
| propose short, outside | 7.5 (16) -> 22 (36) | 126 (153) -> 191 (259) | 206 (283) -> 288 (367) | +10 ms or 10 %: **past on A and B** |
| propose short, project-0 (A: 124 waiting) | 49 (67) -> 63 (107) | 128 (150) -> 194 (281) | 207 (346) -> 298 (391) | the same: **past on A and B** |
| propose longest, outside | 31 (46) -> 56 (76) | 164 (203) -> 199 (263) | 239 (355) -> 267 (394) | +100 ms or 10 % |
| propose longest, project-0 | 62 (76) -> 90 (120) | 152 (190) -> 184 (226) | 227 (295) -> 258 (338) | the same |
| yes, short | 8.7 (21) -> 9.9 (21) | 7.9 (24) -> 9.2 (24) | 8.1 (13) -> 8.2 (13) | +50 ms |
| yes, longest | 14 (21) -> 21 (38) | 18 (30) -> 24 (46) | 18 (34) -> 24 (59) | +50 ms |
| first page of what waits | 1224 (1348) -> 1239 (1351) | empty list: 2.1 -> 2.6 | empty list: 2.7 -> 2.7 | none |
| search, common word | 122 (171) | 24 (47) | 49 (82) | A 3 s, B 1 s |
| search, rare word | 106 (163) | 7.1 (20) | 3.7 (6) | the same |
| first start, s | 3.0-3.2 -> 24.7-25.5 | 3.0-3.3 -> 11.5-12.9 | 3.1-3.4 -> 5.1-6.6 | 60 s |

**Past a limit, hand-back (H-1): NFR-001, propose_rule with a short text, on A and on B.** Nothing was tuned. Diagnostic (outside project, 2 rounds of 40, fresh copy for each variant), medians before / after with 40 words / after with no search words / after with 40 words that no rule has: A 12-14 / 28-32 / 21-26 / 27-32; B 138-144 / 208 / 170-187 / 171-175; 10,000 short 209 / 303-328 / 300-316 / 293-314. So it stays past the limit without search words: the cost is mostly the list of what may look alike, which `main` does not have (the answer names 10). The made-up texts share very common words with every rule, so this is a hard case.

**Memory, steady load** (data A, 4 minutes a run, 6 agents on 6 projects calling get_rules, propose_rule with a short text, get_proposals; the owner lists, says yes and, after, searches a common and a rare word). All runs: alive, no `OutOfMemoryError`, no `ERROR` in the log, no failed call. The only refusals were the expected `too many proposals that wait` (35-77 a run). Heap after a full collection 19 MB in all runs.

| Run (two of each) | Largest process, MB | get_rules median / slowest, ms | propose_rule | get_proposals | owner page | yes | search |
|---|---|---|---|---|---|---|---|
| before | 499, 498 | 1412/2896, 1381/2754 | 1480/3065, 1449/2984 | 1439/2007, 1413/2785 | 1536/1843, 1488/1741 | 144/508, 126/473 | none |
| after, with search | 474, 488 | 345/1767, 337/1931 | 387/1812, 373/1975 | 357/1906, 369/1985 | 1488/1751, 1523/1915 | 133/500, 132/364 | 278-345/623 |
| after, owner does not search | 490, 480 | 1394/2040, 1420/2243 | 1540/3422, 1603/3493 | 1439/2129, 1542/2153 | 1575/1970, 1667/2021 | 140/490, 156/411 | none |

The run with search is not the same load: agents got more calls through (about 2,200 against 1,300). Why was not looked into. The last row is the fair comparison.

**File and disk.** Size before -> after the upgrade, bytes: A 598,056,960 -> 620,249,088 (+22,192,128, 3.7 %; 5,919 per waiting long proposal, not Latin); B 58,781,696 -> 80,039,936 (+21,258,240, 36 %; 7,086 per long rule); short 16,433,152 -> 21,946,368 (+5,513,216, 34 %; 551 per short rule). Short rules do **not** grow relatively more than long ones here. Free disk at the highest point, watched with `statvfs`, the folder, the temp folder and unlinked open files every 10 ms: A 23 MB, B 27 MB, short 7 MB; journal under 14 KB; temp folder 1.1 MB (the SQLite library). The older jar refuses each upgraded file (`layout 5 ... only up to 4`).

**Longest proposal, room in the file** (100 proposals, not Latin, 40 search words of 60 letters): waiting 160 -> 192 KB, rejected 86 -> 117 KB each.

**Backup.** B and the short rules, upgraded: backup, restore, start; the search found a rule by its search word and by its text. `words=C%2B%2B` found a rule with `C++`; `words=C++` found nothing.

**Interpretations.** "Short" is 140 + 100 characters, as data C; "longest" is 40,000 characters not in Latin letters with 40 search words of 60 letters; `main` gets no search words. "Outside project" is project-30. On B and the short rules project-0 has nothing waiting. The common word is the most frequent made-up word; the rare one is a 12-letter word (short: 4 rules, B: 14; on A every word is in at least 20). "First start" is the time from starting Java to `Started KibletServer`.

**Not measured.** NFR-005 (CI time). A power cut. The upgrade from a layout older than 4 (the sentences of the page about it keep the earlier figure). Rejected proposals in Latin letters with search words. The measuring programs are in the scratch folder of the mission and are not committed.

### 2026-12-31, WP04 second part (java-jenny): `propose_rule` within NFR-001 (ruling 12)

**Files** (lane d, not committed). Out of map by ruling 12: `SearchIndex`, `Proposals`, `SqliteStore`, `SearchIndexTest`. Owned: `docs/operating.md`. The work of the first part stays. Layout, port, core and ranking are not changed.

**Where the time went**, short text, outside project, timers inside a scratch copy of the server, medians of 60 calls in ms. The timers and a server that is not yet warm make these higher than the table below. `main` has no search.

| Part | A: main | A: first part | A: now | B: main | B: first part | B: now |
|---|---|---|---|---|---|---|
| Whole call over HTTP | 11.1 | 27.5 | 18.1 | 131 | 218 | 129 |
| Reading before the search (approved, waiting) | 0.7 | 0.8 | 0.7 | 105 | 117 | 71 |
| All writing before the commit | 1.3 | 2.9 | 2.5 | 1.3 | 3.0 | 2.1 |
| of it the index | none | 0.6 | 0.5 | none | 0.7 | 0.6 |
| Word queries (150) | none | 7.5 | 1.5 | none | 26 | 14 |
| Rule of each hit | none | 0.3 | 0.1 | none | 13 | 2.7 |
| Hits put together by rule | none | 0.3 | 0.1 | none | 11 | 2.4 |
| Ranking | none | 0.3 | 0.2 | none | 12 | 5.6 |
| Which version to show | none | 0.7 | 0.3 | none | 0.8 | 0.3 |
| Texts of the ten rules | none | 2.6 | 2.3 | none | 0.9 | 0.0 |
| Second `Sight` | none | 0.1 | 0.1 | none | 3.1 | 2.3 |
| Commit | 2.5 | 3.1 | 2.7 | 2.4 | 3.1 | 2.8 |

"Ranking" now is what is left of the search after its other parts. The text of the reply had no timer of its own: the tool outside the core took 1.1 ms on A and 1.3 on B now (0.6 and 1.2 on `main`). B had about 3,060 rules and 69,000 hits a question.

**Changes.**
1. One statement gives the rules of all hits (a JSON list of numbers), and the statement for a word is prepared once. In memory a number stands for a rule.
2. The hits of a word come as one text, not as thousands of rows.
3. The index had 24 parts on A after 90 proposals, and each word is looked for in every part. Each act now merges about 16 pages (`merge`), and the upgrade ends with `optimize`. Same words, same rows.
4. A private project that has no yes for itself, or none for all, does not ask those words. It may know of every such yes, so this tells nothing. A public project always asks.
5. What a project has read in a call is not read twice. This map lives in the transaction, and what an act changes is taken out.
6. `readVersions` sorts in Java: SQLite copied all long texts to sort them. For a project it no longer looks for the answers, which a project does not get. This makes `get_rules` faster too.
7. The statements for the search words of a proposal and for the version to show are prepared once.

**New tests** (`SearchIndexTest`, now 10). No existing assertion was changed or removed. Red in a scratch copy, then green.
- `howManyStatementsAQuestionNeedsDoesNotGrowWithWhatItFinds`. Plant: `SearchIndex` of the first part. Red: `expected: <[34, 14]> but was: <[334, 314]>`.
- `aQuestionAfterAChangeInTheSameCallSeesTheChange`. Plant: the line that takes changed versions out of the map is gone. Red: `expected: <[WAITING, OUTDATED]> but was: <[WAITING, WAITING]>`.

**Gates.** One complete `./gradlew verify` after the last change, also of the page: green in 2 m 24 s (70 tasks, 25 executed, 45 up to date). `SqliteRandomHistoriesTest` 2, `SqliteStoreContractTest` 38, `SearchIndexCrashTest` 4, `ProjectQuestionTest` 7, `TwinsTest` 83, no failure.

**Measured again** as in the first part: `main` 5a6a737 and the final code in turns, 3 rounds, fresh copies, `-Xmx256m`. Medians in ms (slowest call), before -> after. An idle Gradle daemon was running.

| Call | Data A | Data B | 10,000 short |
|---|---|---|---|
| get_rules, outside | 4.9 (13) -> 4.8 (13) | 275 (385) -> 254 (371) | 231 (338) -> 247 (367) |
| get_rules, project-0 | 4.1 (10) -> 3.9 (12) | 278 (386) -> 252 (403) | 241 (333) -> 242 (356) |
| propose short, outside | 8.8 (12) -> 12.4 (17) | 135 (172) -> 141 (174) | 222 (302) -> 270 (350) |
| propose short, project-0 | 54 (76) -> 62 (84) | 134 (203) -> 140 (181) | 235 (338) -> 281 (377) |
| propose longest, outside | 34 (76) -> 52 (80) | 164 (208) -> 158 (203) | 258 (328) -> 280 (428) |
| propose longest, project-0 | 66 (92) -> 87 (114) | 146 (182) -> 158 (199) | 237 (548) -> 273 (375) |
| yes, short | 10.7 (16) -> 10.3 (15) | 9.3 (22) -> 9.2 (16) | 9.0 (13) -> 9.7 (13) |
| yes, longest | 16 (22) -> 23 (41) | 18 (54) -> 25 (46) | 19 (27) -> 29 (54) |
| search, common word | 107 (159) | 14 (27) | 23 (51) |
| search, rare word | 100 (137) | 7.4 (13) | 4.1 (8) |
| first start, s | 23.9-29.3 | 12.9-13.4 | 5.9-6.6 |

All rows of A and B are within NFR-001 to NFR-003. The tightest: short, project-0 on A, 8.0 ms more of the 10 allowed. NFR-001 names only A and B; on the 10,000 short rules a short proposal takes about 20 percent longer than on `main`.

**The file.** The upgrade of the 10,000 short rules now makes the file 8.4 MB larger (51 percent), not 5.5, because `optimize` writes the index once more. A +25.2 MB (4.2 percent), B +21.3 MB as before. Free disk at the highest point: A 27 MB, B 23, short 10. A longest proposal takes 191 KB waiting, 117 KB rejected, as before.

**`docs/operating.md`**: time of a short proposal, times of the first and a later start, growth with short rules.

**Not measured again.** Memory under a steady load, and backup and restore.

### 2026-12-31, WP04 fix round 1 (java-jenny): review-cycle-1 and ruling 14

Form only, no change in what the code does, except the page and one new test. Lane d, not committed.

**Findings.** Fixed:
- S127: `SearchIndex.addMatches` and `Words.addPairs` use a `while` loop.
- S107: `SqliteStore.readVersions` gets its four queries for parts as one record, `PartsOf`; `Proposals.copies` too.
- S1117: `Parts` calls the local name `isPublicNow`.
- S2184 and S6878: `RandomHistories` adds to `1L`, and one record pattern.
- S1172: `BrokenStores.ranked` now says in `@param` what `everything` is for. Four wrong stores override the method and use it, so it stays. The rule accepts a documented parameter of a method that can be overridden.
- S1128, S1612: `SearchIndexTest`. S5778: `SearchIndexCrashTest`, `UpgradeTest`. S6126: `ProposalToolsTest`. S5838: `CharterInServerTest` 317.
- Names that differ only in capitals: `BEGINNING` is `CHARS_SHOWN`; `GIVEN`, `GIVEN_IN_PUBLIC` and `RULES` in `SearchIndex` are `ROW_GIVEN`, `ROW_GIVEN_IN_PUBLIC` and `RULES_OF_ENTRIES`.

Left: fields and methods that clash in the same way on `main` too (such as `APPROVED` in `Proposals`), and types beside a method or value of the same name (such as `Found`), as `main` has many.

**Analyser** (sonar-java 8.46, the rules of its Sonar way profile and S1845, main and test sources of the files changed against 5a6a737): `main` 86 findings, lane before 100, lane now 86, none new. Three lines have moved text or a new line number: S6539 `ProjectDesk`, S1192 `Proposals` and `SqliteStore`, each as often as on `main`. S1845 raised nothing on either side, so the names were looked for with a script.

**N-1.** New test `SearchIndexTest.aPublicProjectAsksForTheSameWordsWhenThereIsAYesThatItDoesNotGet` (now 11 tests), for a rule for all and for the project alone. Plant in a scratch copy: `hadAYes(on, reach)` for all. Red, alone among the 388 tests of the module: `expected: <["b_apple_1_kaas" *, "b_apple_1_boter" *]> but was: <["b_apple_1_kaas" *, "p__kaas" *, ...]>`. With the plant only for the project's own reach it is red too, for `OneProject`.

**Changed assertions.** Each still fails on a fault, in a scratch copy: search words put into the text of the rule (`CharterInServerTest`), other words in the reply (`ProposalToolsTest`), the order of the ranking turned round (`SearchIndexTest`), a newer layout accepted (`UpgradeTest`, `SearchIndexCrashTest`).

**N-2.** `docs/operating.md` says now that most of the time goes into reading the rules that the project gets, and that the search takes about a fifth with 10,000 short rules. The numbers there are still true and stay.

**Measured again**, `main` and now in turns, fresh copies, `-Xmx256m`; A and B 4 rounds of 40 calls, 10,000 short rules 2. Medians in ms (slowest call), before -> after.

| propose short | Data A | Data B | 10,000 short |
|---|---|---|---|
| outside | 7.6 (16) -> 12.3 (20) | 129 (160) -> 134 (187) | 190 (221) -> 243 (276) |
| project-0 | 53 (84) -> 58 (80) | 126 (166) -> 136 (191) | 196 (224) -> 248 (330) |

A and B are within NFR-001 (10 ms or 10 percent). The tightest is project-0 on B: 10.3 ms, 8.2 percent, more. One round of B was slower than the others (152 and 150 ms).

**Gates.** One complete `./gradlew verify` after the last change, also of the page: green in 4 m 2 s (70 tasks, 40 executed, 30 up to date).
