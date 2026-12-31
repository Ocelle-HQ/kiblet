---
work_package_id: WP03
title: Numbers and guides
dependencies:
- WP02
requirement_refs:
- FR-010
- NFR-001
- NFR-002
- NFR-003
- NFR-004
- C-004
planning_base_branch: feat/kiblet-old-proposals
merge_target_branch: feat/kiblet-old-proposals
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-old-proposals. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-old-proposals unless the human explicitly redirects the landing branch.
subtasks:
- T015
- T016
- T017
history:
- at: '2026-12-31T01:10:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: docs/
create_intent: []
execution_mode: code_change
model: sonnet
owned_files:
- docs/agents.md
- docs/operating.md
- docs/approving-app.md
role: implementer
tags: []
tracker_refs: []
---

# WP03: Numbers and guides

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The numbers of the specification are measured on the same computer and data as those of `main`, and the guides say what is true now.

## Branch Strategy

Planning and merge branch: `feat/kiblet-old-proposals`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: projects apart, the same answers as `main`, nothing lost.
- A test that proves a criterion of an issue says so in a comment, such as `issue 18, criterion 4`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-11. Spec: FR-010, NFR-001 to NFR-004. The dispatch message names the folder with the program, the databases and the numbers of `main`.

## Subtasks

### T015: Measure

The same program, data and order as for `main`, after `verify` is over and nothing else runs: NFR-001 (ten projects with 125 rejected ones, the same waiting, and a project with 1,000 rejected ones of its own), NFR-002 (30 full waiting projects with `-Xmx256m`: start, health, eight calls at once from eight projects, all rejected in calls of 100, then the rules in force and the list of ended rules), NFR-003 (the upgrade of that database with `-Xmx256m`), and how much a rejected proposal takes on the disk. NFR-004: the time of `verify` against 4:25 on `main`. Each number of NFR-001 is the median of at least 30 calls. The tables with before and after go into the Activity Log. A number past its limit is a hand-back, not a sentence in a guide.

### T016: `docs/agents.md`

*Limits*: what counts now and that a yes or a no makes room; the exception for a public project; 200 versions, and where the owner sees it (the number of the newest version in the list of the versions of the rule). *Proposing rules*: the 100 rejected and ended ones. Look for every other sentence that is no longer true, also in `docs/approving-app.md`.

### T017: `docs/operating.md`

*Many agents at once*: the two paragraphs about proposals say what is true now, with the new numbers, and what stays: closed proposals take room on the disk only, how much, and that Kiblet cannot remove them. *Upgrade*: how long the first start takes and that the older Kiblet refuses the database after it; make a backup first. Plain words, as short as before.

## Definition of Done

- [ ] Every number of the specification is in the log, before and after.
- [ ] No guide says something that is no longer true; every link works.
- [ ] `./gradlew verify` passes (it checks the guides too).

## Reviewer guidance

Follow the guides as an owner and as an agent. Compare each number with the log.

## Activity Log

### WP03, implementer, 2026-12-31

**Past its limit, then repaired.** The first measuring (jar before commit `f57dbec`) found a new proposal 7.0 to 8.1 ms slower than without old proposals (B, C, G), limit 5 ms. The cause was the project's own waiting texts (60 to 80 after the warm-up), read from `version`; they are now read from a copy in `waiting_version`, and all numbers below are from that jar (`new2.jar`, same bytes as built from lane-c).

**Files.** `docs/agents.md` (limits, the list of proposals), `docs/operating.md` (*Upgrade*, *Many agents at once*). `docs/approving-app.md`: read, nothing in it became untrue.

**How.** `-Xmx256m`, 4 processors, JDK 25, main's data A to D from `measure/data`; G (A and 1,000 rejected ones of "quiet" of 40,000 characters), H (A and 3,000 approved rules of 9,000 characters) and L (as G, Latin letters) filled with the lane's store. Main's program, changed in a scratch copy: milliseconds with one decimal, 20 calls to warm up, 60 measured, also `report_drift`. Three rounds of A, B, C, D, G, A, each on a new server, one after the other, no Gradle running. No call failed, no OutOfMemoryError.

**NFR-001**, median of the three rounds in ms (A' is A again at the end of each round): met.

| | A | B | C | D | G | A' |
|---|---|---|---|---|---|---|
| get_rules | 15.4 | 15.6 | 16.8 | 15.8 | 16.0 | 16.1 |
| get_proposals | 11.8 | 11.7 | 11.2 | 11.9 | 142.2 | 12.4 |
| the same proposal again | 10.3 | 9.7 | 10.7 | 10.5 | 10.6 | 10.3 |
| a new proposal | 14.2 | 15.6 | 16.1 | 17.2 | 16.8 | 14.7 |
| report_drift | 10.8 | 12.0 | 12.0 | 12.7 | 13.4 | 12.2 |

Largest increase: a new proposal +3.0 (D, 30 projects), +2.6 (G). G `get_proposals` has no limit (the project's own closed ones). Before (main, one run): a new proposal 23 ms on A, 1,050 ms on B and C; get_rules 23 and 1,090 ms. Main had less warm-up and fewer calls (25 on A, 7 or 8 on B and C, one run), so the difference on A is no gain; that on B and C is far beyond this.

**NFR-002**, D, upgraded at this start: met. Health UP 9.8 s; 8 get_rules at once from 8 projects 0.29 s; all 3,834 waiting ones rejected in 153 calls of up to 100 in 159 s; 221 rules in force (0.07 s); one rule withdrawn, list of ended rules 1 (0.01 s); health 200 after; second start 4.7 s; peak memory 430 MB. Before (main): never UP, OutOfMemoryError.
Also on D: 8 get_proposals at once from the 8 full projects 1.3 s; 8 propose_rule all refused for room; one full project's get_rules 9 ms, get_proposals 190 ms; a new rule of the owner 19 ms, eight at once 0.10 s; the first page of waiting proposals (20, 810,000 characters) 1.6 to 1.8 s (C: 0.71 s; main: B 0.50 s, C 0.59 s); a page of 100 during the rejections 0.93 s.

**NFR-003**: met. Start with the upgrade of D: 7.3, 8.0, 8.1, 9.8 s (limit 60); without: 3.6 to 4.7 s. A 4.4 s, B 4.9 s, C 5.1 s.

**NFR-004**: met here. Clean `./gradlew verify --no-build-cache --rerun-tasks` after the guides: 4:49, main 4:25, +24 s (limit 30; this computer, not CI; load 2.7 at its start). Green: memory-store 70, checks 157, core 1658 (1 skipped), server 911, source-git 129, source-tests 21, store-sqlite 350, store-tests 156.

**Disk.** A rejected proposal of 40,000 characters after the upgrade: 87 KB not in Latin letters (B against A: 108,765,184 bytes / 1,250; G, filled new: 95 KB), 54 KB in Latin letters (L). While it waits: 161 KB (C against A). D: 325,849,088 bytes before the upgrade, 604,778,496 after; the upgrade used 280 MB of free disk at most. After all rejections 276 MB of the file are free pages; the file does not shrink.

**Approved rules** (H, for the guide): 3,000 of 9,000 characters: one get_rules 0.40 to 0.43 s; eight at once 3.2 to 4.5 s, three tries, no OutOfMemoryError.

**Guides.** Taken out as not measured again: the sentence about ten full projects with 1,000 answered requests and 10,000 drift reports each. Kept as they were, not measured again: the table *What one project sent at once*, the 341 connections, the stop in up to 12 seconds (none is about proposals).

### WP03, after its review (orchestrator)

Approved, with four small corrections: `docs/operating.md` says that the times are medians and what a single new proposal could take, and 55 KB in place of 50; two sentences of this log.
