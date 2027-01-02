# Research

## Sizes and times of the options for BD-2

Measured on `main` at `a318aa8` with a throwaway probe, which is not in the repository: SQLite, 100 rules with about 440 characters each in the answer, 5,000 approved requests. Size: characters of all parts / parts. Time: one call without arguments, median of 5, on one machine.

- **1** (chosen): only the number, with the sentence about `report_drift` (167 characters).
- **2**: 1, and the cases at the files that the agent names, at most 3 for a rule and 10 in the answer.
- **3**: 1, and at most 10 cases for a rule of the work that the agent names.
- **4**: the newest 3, and the number.

| Shape | `main` | 1 | 2 | 3 | 4 |
|---|---|---|---|---|---|
| S1 short texts, spread over all rules | 218,020 / 12 | 61,034 / 4 | 62,795 / 4 | 61,279 / 4 | 111,975 / 6 |
| S2 all on one rule | 46,083 / 3 | 44,519 / 3 | 45,027 / 3 | 44,765 / 3 | 45,027 / 3 |
| S3 longest Latin texts, spread | 861,547 / 50 | 61,034 / 4 | 63,449 / 4 | 61,915 / 4 | 304,983 / 17 |
| S4 longest texts of different Chinese characters, spread | 861,547 / 50 | 61,034 / 4 | 63,449 / 4 | 61,915 / 4 | 304,983 / 17 |
| S5 all in one file, spread | 207,680 / 12 | 61,034 / 4 | 62,693 / 4 | 61,268 / 4 | 108,895 / 6 |
| S6 as S5, with the longest texts | 861,547 / 50 | 61,034 / 4 | 69,163 / 4 | 61,915 / 4 | 304,983 / 17 |
| S7 one exception for each rule | 96,784 / 5 | 60,934 / 4 | 63,350 / 4 | 61,175 / 4 | 85,284 / 5 |
| S4, time | 2,463 ms | 55 ms | 60 ms | 58 ms | 799 ms |

Without exceptions the answer has 44,352 characters in 3 parts. Reading the 5,000 requests takes about 20 to 50 ms of each call. The issue measured with longer rules, so its totals are higher.

The texts of the tools and at connecting have 7,118 of 8,800 characters on `main`.

## The check of a character (FR-005)

`Words.kindOf` builds a text for each new character of each value and lets the core check it; a refusal is an exception. Two predicates that `TextRules` has already say the same. Compared over all 1,114,112 code points: no difference. The old check took 2,487 ms for all of them, the predicates 140 ms.

Kept results that outlive a call would also be fast, but then a call would be faster if another project had used the same characters. So nothing is kept (C-002).

## Before and after, with the finished code (SC-002)

`main` at `eaae581` against WP01; one machine with 4 processors, Java 25, SQLite, 100 rules, 5,000 approved requests (S7: 100). Characters of all parts / parts / ms for the first part, median of 5.

| Shape | Before | After |
|---|---|---|
| no requests | 44,352 / 3 / 4 | 44,352 / 3 / 4 |
| S1 | 218,020 / 12 / 51 | 60,331 / 3 / 47 |
| S2 | 46,083 / 3 / 41 | 46,275 / 3 / 43 |
| S3 | 861,547 / 50 / 85 | 60,331 / 3 / 42 |
| S4 | 861,547 / 50 / 8,274 | 60,331 / 3 / 86 |
| S5 | 207,680 / 12 / 58 | 60,331 / 3 / 40 |
| S6 | 861,547 / 50 / 6,916 | 60,331 / 3 / 92 |
| S7 | 96,784 / 5 / 5 | 60,131 / 3 / 7 |

The first table says 2,463 ms for S4 on an older `main`; this run has its own texts, so only the two columns here are compared with each other. The sizes, NFR-002 and NFR-004 were measured before the review; NFR-004 was measured again with the final code (below); `get_rules` did not change in between.

- **Time (NFR-002)**: 38 to 40 ms with short Latin texts, 87 to 91 ms with the longest Chinese work and place, 104 to 114 ms with all texts at their longest. The reviewer measured the parts of the call in a run of its own, all texts short or all at their longest: the store alone 15 to 19 and 62 to 65 ms, the rest of the call 5 to 12 and about 0 to 6 ms. So the changed NFR-002 is met, and the first one (at most twice as long) was missed.
- **Drift report** with 5,000 of the longest texts on one rule, one run of the reviewer in the second round: 111 to 125 ms on `main`, 89 to 93 ms after. The texts were characters outside the first plane. The log of WP01 has slower values from another run (232 ms on `main`, 348 to 520 ms after); the second one is from before the second round.
- **`get_exceptions`** with only the version, the same 5,000: first part 1,203 ms, all exceptions counted; before 1,738 ms for the newest 100.
- **Memory (NFR-004)**: packaged server with `-Xmx256m`, four of these calls at once, three times, with the final code: all answered in 0.6 to 1.0 s, no `OutOfMemoryError`.
- **Very long arguments** in `get_exceptions` (up to 49,800 characters), 5,000 of the longest exceptions, over the port: another project waits at most 0.18 s for one such call and 0.54 s for four at once. That is the time to read the requests, not that of the long text. In the first round it was 4.4 s and 17.8 s, and the review sent it back.
- **Not measured**: a walk through all parts of the longest list (some hundred, each about a second); another machine; an agent with a language model.
