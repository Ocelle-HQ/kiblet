---
work_package_id: WP04
title: "Numbers"
dependencies:
- WP03
requirement_refs:
- FR-014
- FR-016
- NFR-001
- NFR-002
- NFR-003
- NFR-004
- NFR-006
planning_base_branch: feat/kiblet-origin
merge_target_branch: feat/kiblet-origin
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-origin. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-origin unless the human explicitly redirects the landing branch.
subtasks:
- T020
- T021
- T022
history:
- at: '2027-01-01T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: docs/
create_intent:
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/WeeklyMapTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/WeeklyMapTest.java
- docs/operating.md
role: implementer
tags: []
tracker_refs: []
---

# WP04: Numbers

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The numbers of the specification are measured on one computer, before and after, and `docs/operating.md` says what is true now.

## Branch Strategy

Planning and merge branch: `feat/kiblet-origin`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. CI also fails on any new finding of the static analysis: no long methods, no deep nesting, no doubled code.
- Strict where the promise depends on it: projects apart, the rule and its link together, nothing lost.
- A test that proves a criterion of the issue says so in a comment, such as `issue 32, criterion 2`; the criteria are numbered in the order of the issue. Only made-up names in test data.
- A test among your `owned_files` may get new cases. An existing assertion changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Plain short English in every text.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

PD-11. Specification: NFR-001 to NFR-006 and the data sets. Research R-1. The early numbers in the logs of WP01 and WP02.

## Subtasks

### T020: Measure

With a program that is not committed, `-Xmx256m`, nothing else running, each run on a fresh copy; the data come from `MadeUp`.
- Each of the nine addresses over HTTP on each data set A to H, at its largest part: the first call after a start, then after one warm-up call the slowest of 20. Connections also from the middle and near the end. The limit is one second.
- `get_rules` and `propose_rule` without a report, `main` against this branch, the median of at least 200; `propose_rule` with a report, also with 2,000 reports of 15 KB; a hidden report against a made-up one, in turns, with the spread.
- The upgrade of a database that the program of `main` made, with the long records of set E; the growth of the file for each record and each link, for E and F; the free disk that it needs.
- The memory of the process under a steady load of these addresses.
- `waiting_records`, `main` against this branch: a list with nothing held back, and one with 2,000 reports.
- The first request after a start also with the file out of the cache of the system (ruling 9).

The numbers go into this file, in one table with limit and result. A number past its limit is a hand-back with where the time goes, not a change of the code.

### T021: The weekly test

`WeeklyMapTest`, tagged as its neighbours: the sets C, D, G and H of `MadeUp` at full size, each question, at most five seconds each. `verify` does not run it.

### T022: The guide for operators

`docs/operating.md`: layout 6, what it is for, how much a file grows, how long the first start took and how much free disk it needs, in the way of the text about layout 5, and no sentence left that is no longer true.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

### 2027-01-01, java-jenny: T020 to T022

**Computer.** Linux in a virtual machine, 4 processors (Intel Xeon, 2.30 GHz), 15 GB of memory, no swap, Java 25, server with `-Xmx256m`. Measurements ran alone. `main` is a318aa8.

**Data, checked by counting.** Made by `MadeUp`, 2,500 rules and 50,000 records, seed 1; each set made by this branch has 31 sources (B: 1), 150,000 entries, 2,505 current rules (5 with 200 versions), 26,000 versions (F: 51,000), 500 waiting. Standings 73 characters in every set.

| Set | File, bytes | Record text / rule text, characters | Links, to items | `contradicts` | Kinds: rows (different) |
|---|---|---|---|---|---|
| A | 397,787,136 | 1,618 / 400 | 13,340 to 8,081 | 11,750 | 38,798 (10) |
| B | 396,521,472 | 1,620 / 400 | 13,340 to 8,081 | 11,750 | 26,000 (1) |
| C | 484,257,792 | 1,618 / 400 | 26,000 to 10,215 | 11,750 | 1,300,000 (100) |
| D | 466,489,344 | 1,618 / 400 | 13,340 to 8,081 | 469,900 | 39,029 (10) |
| E | 2,898,706,432 | 15,118 / 9,000 | 13,340 to 8,081 | 11,750 | 38,798 (10) |
| F | 159,707,136 | 158 / 40 | 25,799 to 10,142 | 24,376 | 76,417 (10) |
| G | 398,823,424 | 1,618 / 400 | 26,000 to 1,001 | 11,750 | 38,798 (10) |
| H | 489,553,920 | 1,618 / 400 | 13,340 to 8,081 | 11,750 | 1,300,000 (125,250) |

Made by the program of `main` (the same data without links): A 377,012,224, E 2,877,935,616, F 137,674,752 bytes; E with 31,000 records (a project lists 2,000 reports of 15 KB) 1,938,821,120.

**The nine addresses over HTTP**, largest part (`limit=100`), each address after a start of its own. One run.

**Slowest of 20 after one call, ms. Limit 1,000 (NFR-001). `main` has none of these addresses.**

| Address | A | B | C | D | E | F | G | H |
|---|---|---|---|---|---|---|---|---|
| groups by project | 287 | 331 | 388 | 402 | 254 | 497 | 247 | 432 |
| groups by kind | 294 | 285 | 587 | 380 | 423 | 567 | 268 | 649 |
| groups by kind of one project | 277 | 354 | 412 | 396 | 422 | 538 | 334 | 582 |
| connections by project, first | 318 | 308 | 419 | 385 | 621 | 464 | 349 | 406 |
| connections by project, middle | 289 | - | 356 | 454 | 337 | 493 | 258 | - |
| connections by project, near end | 325 | - | 391 | 399 | 537 | 504 | 341 | - |
| connections by kind, first | 499 | 339 | 567 | 403 | 297 | 695 | 378 | 649 |
| connections by kind, middle | - | - | 539 | - | - | - | - | 769 |
| connections by kind, near end | - | - | 533 | - | - | - | - | 607 |
| rules | 302 | 284 | 363 | 381 | 523 | 514 | 249 | 460 |
| one rule | 405 | 271 | 366 | 336 | 697 | 495 | 260 | 520 |
| items of a rule | 381 | 403 | 425 | 269 | 718 | 531 | 238 | 508 |
| clashes of a rule | 248 | 375 | 349 | 388 | 459 | 443 | 293 | 417 |
| items without a rule | 355 | 329 | 362 | 243 | 688 | 660 | 307 | 405 |
| one item | 307 | 277 | 369 | 273 | 468 | 434 | 209 | 401 |
| rules of an item | 324 | 252 | 377 | 357 | 712 | 543 | 281 | 568 |
| rules of an item without any | 508 | 481 | 724 | 505 | 843 | 939 | 494 | 878 |

**The first call after a start, ms: file in the cache of the system / not in it. No limit (ruling 9).**

| Address | A | B | C | D | E | F | G | H |
|---|---|---|---|---|---|---|---|---|
| groups by project | 407 / 807 | 430 / 679 | 563 / 997 | 573 / 1060 | 306 / 1171 | 738 / 1076 | 316 / 627 | 518 / 995 |
| groups by kind | 426 / 863 | 421 / 794 | 664 / 1176 | 513 / 1012 | 481 / 1292 | 608 / 1127 | 297 / 687 | 841 / 1380 |
| groups by kind of one project | 360 / 860 | 472 / 745 | 531 / 1121 | 435 / 996 | 479 / 1214 | 668 / 1144 | 318 / 686 | 527 / 1152 |
| connections by project, first | 465 / 735 | 430 / 753 | 529 / 1061 | 547 / 1064 | 450 / 1194 | 534 / 1125 | 320 / 642 | 504 / 1069 |
| connections by project, middle | 451 / 777 | - | 563 / 1007 | 528 / 962 | 462 / 1264 | 558 / 1159 | 382 / 659 | - |
| connections by project, near end | 392 / 744 | - | 530 / 1057 | 576 / 1016 | 472 / 1119 | 629 / 1127 | 326 / 687 | - |
| connections by kind, first | 367 / 732 | 422 / 713 | 875 / 1254 | 569 / 993 | 645 / 1134 | 626 / 1176 | 324 / 680 | 797 / 1296 |
| connections by kind, middle | - | - | 852 / 1145 | - | - | - | - | 870 / 1326 |
| connections by kind, near end | - | - | 768 / 1270 | - | - | - | - | 802 / 1308 |
| rules | 532 / 805 | 558 / 746 | 632 / 1107 | 457 / 1115 | 749 / 1279 | 707 / 1211 | 401 / 745 | 677 / 1187 |
| one rule | 367 / 665 | 402 / 681 | 374 / 1065 | 550 / 867 | 438 / 1257 | 601 / 1042 | 305 / 645 | 522 / 997 |
| items of a rule | 569 / 731 | 570 / 716 | 768 / 1089 | 501 / 795 | 998 / 1462 | 660 / 1106 | 485 / 695 | 649 / 1118 |
| clashes of a rule | 422 / 734 | 466 / 703 | 513 / 1020 | 866 / 1019 | 623 / 1368 | 613 / 963 | 436 / 635 | 476 / 1118 |
| items without a rule | 576 / 745 | 610 / 684 | 488 / 1013 | 431 / 732 | 838 / 1248 | 549 / 986 | 519 / 800 | 581 / 1059 |
| one item | 432 / 642 | 386 / 559 | 505 / 906 | 387 / 510 | 609 / 1015 | 451 / 812 | 345 / 523 | 487 / 1040 |
| rules of an item | 481 / 595 | 452 / 627 | 455 / 819 | 607 / 940 | 582 / 1143 | 521 / 1102 | 472 / 706 | 587 / 943 |
| rules of an item without any | 648 / 989 | 631 / 905 | 776 / 1208 | 612 / 989 | 637 / 1277 | 1013 / 1553 | 559 / 725 | 1001 / 1391 |


All of the first table are below 1,000 ms. The highest: rules of an item without any, 939 ms on F. For G, `one item` and `rules of an item` are those of the record that led to all 2,500 rules (a part of 100, 69 KB). A first call is measured after a run that emptied the cache, so "in the cache" is not certain for it: the values can only be too high.

**T021, done.** New `kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/WeeklyMapTest.java`, tagged `weekly`: C, D, G and H of `MadeUp` at full size, every question of `MapView` on its largest part, five seconds each. `verify` does not run it.
- Green: `./gradlew :kiblet-store-sqlite:weekly --tests '*WeeklyMapTest'`, 4 of 4 in 4:25 (most of it making the data). Slowest question 736 ms (H, connections by kind).
- Red: in a scratch copy with a limit of 1 ms, 4 of 4 failed, for example `position took 3 ms ==> expected: <true> but was: <false>` (4:15).
- Interpretation: "each question" is each question of the store's `MapView`, not the HTTP addresses.

**T022, written, upgrade numbers taken from WP01's log for now** (2.47 GB: 2.8 s warm, 7.1 s cold, 13.9 MB of growth; ruling 5 for the very long reasons). `docs/operating.md`, section Upgrade: three paragraphs on layout 6. To be replaced by own numbers where the measurement below gives them.

**T020, agents.** MCP over HTTP, one project of set A (`get_rules` answers its first part, 20,037 characters), main-made file, on this branch after its upgrade; `main`, branch, `main`, branch, each on a fresh copy; medians of 300 calls, ms.

| What | Data | Limit | `main` | this branch | Against noise |
|---|---|---|---|---|---|
| `get_rules` | A | +1 ms or 5 % | 31.29, 28.41 | 29.69, 27.50 | not larger: two runs of `main` differ by 2.9, more than the limit itself. `main` always ran first and the times fell from run to run; without this drift the two differ by about 0.2 ms |
| `propose_rule`, no report | A | +5 ms or 5 % | 41.88, 38.09 | 38.31, 36.45 | not larger: two runs of `main` differ by 3.8; not slower |
| `propose_rule` with a report, against without, in turns | A made into 31,000 records of 15,000 characters, rules of 9,000: exactly 2,000 reports for the project | +5 ms | not there | without 54.70, 51.59; with 55.15, 52.21 (300 each, two runs) | +0.45 and +0.62 ms; within the limit |
| `propose_rule` with a hidden report, in turns with made-up ones (refused) | the same, with one held-back report of 990,000 characters added | as made up | not there | medians, two runs of 600: made up 39.53, 34.40; another made up 39.39, 34.53; of another project 39.51, 34.25; held back 39.10, 34.00; quartiles of each some 31.5 to 43 | none: median of the paired differences -0.06 to -0.10 ms, two made-up ones -0.08 and -0.21; above in 287 to 299 of 600 |
| `waiting_records`, nothing held back, 18 reports (2,445 characters) | 31 sources, 279 records | none | 7.78, 8.48 | 8.35, 7.74 | not larger (500 calls each) |
| `waiting_records`, 23 reports from 23 sources of one project | 23 records | none | 8.13, 8.28 | 7.51, 7.50 | a little less than `main` |
| `waiting_records`, 2,000 reports of 15 KB, first part | the 31,000 records | none | 2188 (100 calls), 1910, 2044 (30) | 1864 (100), 2169, 2049 (30) | not larger: runs of one program differ by up to 0.3 s. Slow on both |
| Upgrade, time in the log (first answer after the start; next start) | E, long: 2,877,935,616 bytes, 50,000 records of 15,000 characters, three entries each | 60 s (NFR-004) | not there (next start like this branch's, some 3.5 s) | warm 4.1 s (6.6; 3.5), cold 7.3 s (9.8; 3.6) | within the limit |
| Upgrade, the same | F, short: 137,674,752 bytes | 60 s | not there | warm 3.6 s (6.2; 3.5), cold 3.3 s (5.9; 3.0) | within the limit |
| Growth at the upgrade | E and F | none | - | +14,024,704 bytes on both (0.5 % of E, 10 % of F): 280 bytes for each record | one entry 121, one answer about its report 47, the index of its two reports 112 bytes |
| Growth for each link | E and F as made by this branch (`dbstat`) | none | - | about 102 bytes (13,340 links: 1.37 MB; 25,799 links: 2.62 MB) | each later reading with a report adds about 100 bytes too |
| Free disk that the upgrade needs | E and F, free space sampled every 10 ms | none | - | at most 15.4 MB, about as much as the file grew; journal at most 18 KB | - |
| Nine addresses, slowest of 20 after one call | A to H, largest part (tables above) | 1,000 ms (NFR-001) | not there | 209 to 939 ms | within the limit; highest: rules of an item without any, F |
| The same, first call after a start | A to H | none (ruling 9) | not there | 297 to 1,013 ms; file not in the cache 510 to 1,553 ms | - |

**Checked besides.** The program of `main` on an upgraded copy of F: `this database has layout 6, and this Kiblet knows only up to 5. Use a newer Kiblet.`, exit 1, the file byte for byte the same.

**T022, now with own numbers** for time, growth and free disk. Taken from WP01's log and not measured again: the sentence on very long reasons (50 million characters, more than 256 MB, layout 5 stays).

**Left out**, as the coordinator asked, with no number near a limit: the memory of the process under a steady load (all measurements ran with `-Xmx256m` and none ran out of it; memory has no other limit), repeats of the address numbers (one run, so their noise is not measured), `get_rules` and `propose_rule` on a second data set. `verify` in CI (NFR-006) is measured after the pull request.

**Gate.** `./gradlew verify`, once, at the end: green in 5:24, 4,919 tests, 0 failures, 1 skipped as before. 53 of 70 tasks ran, the others were up to date. No other work ran beside it.

**Files.** `WeeklyMapTest.java` (new) and `docs/operating.md`, both owned. No other file changed, no existing assertion changed. The measuring programs are not committed. T020 to T022 are done, but for what is named under *Left out*.
