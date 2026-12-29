---
affected_files: []
cycle_number: 1
mission_slug: kiblet-source-01MAZQEN
reproduction_command:
reviewed_at: '2026-12-29T09:06:36Z'
reviewer_agent: user
wp_id: WP01
---

# Review of WP01: values and storage port

**Verdict: REJECT.** The port, the values and `MemoryStore` are right and need no change. `SourceRecordsContract` misses two promises: wrong stores pass it. Two more tests (about 40 lines) are enough.

## Blocking

### B-1: Answers can leak between sources and records, and nobody notices
Sentences 12, 13 and 15 of store-port.md. Every answer in `SourceRecordsContract` goes to `FOR_ALL`, record 1, when no other source or record exists. `sourcesThatDifferInOnePartOfTheKeyShareNothing` has entries and states, but no answer. Each of these planted mistakes left all 20 tests green:

| Planted in the memory store | Contract |
|---|---|
| `answers` holds the answers of the same number in every source (SQL: `source` left out of the condition) | 20 of 20 green |
| `answers` holds the answers of every record of the source (`number` left out) | 20 of 20 green |
| `answer(at, source, ...)` ignores `source` and writes to the first one | 20 of 20 green |
| `reports()` leaves out a report that an answer stored | 20 of 20 green |

WP05 writes exactly these conditions and relies on this contract. The third mistake puts a person's yes, and the text of one project's record, into another project's source; the fourth loses a report.
**Wanted**: a test with two sources that both have record 1, one of them also a record 2. Answer in the source that was *not* stored first, then for its second record. Each answer is only at its own record and source, the other source is unchanged, and `reports()` shows the report of the answer's entry.

### B-2: The mark of a second project may be lost
Sentence 15: only a second mark of the *same* asker changes nothing. No test lets two projects mark one report. A store that drops the second project's mark (key `entry, is_owner` instead of `entry, project`) passed 20 of 20. That project would be shown the report for ever.
**Wanted**: two projects mark one report; both see it as dealt with, and the owner sees both marks with person and time.

I wrote both tests as a probe in the copy: green on `MemoryStore`, and all five mistakes red.

## Non-blocking

- **N-1 (WP04 builds on it).** `MemoryStore.answer` takes an entry without a question. The change succeeds, and every later read of that source, also `reports()` of a project, throws `NoSuchElementException`. `dealtWith` of an entry that does not exist is silently kept, while SQLite's reference will refuse it. So a mistake in WP04 shows late or not at all. Better: `MemoryStore` throws at the call in both cases. That is no judging, only what the port says the arguments are. No shared test for it.
- **N-2 (WP05).** No part of a `SourceKey` in the tests has awkward text. A store that compares `folder` without case passed. One key with quotes, and one that differs only in case, would do.
- **N-3 (WP05).** Not noticed either: the owner's own mark is missing in `sources()` of the same change (sentence 4); a project's mark is dropped if the owner has marked already.
- **N-4 (WP05).** "Every entry is kept, also an older one" cannot be seen through the port, so no shared test can hold it. WP05's guard and row checks must; the Activity Log should say so.
- **N-5.** `mixesTwoSources` mixes only records in `known()`, which is why B-1 stayed hidden. It need not change once B-1 is tested.

## Judged

- **The store checks nothing about questions and visibility: right.** The contract says so ("the store keeps and does not judge"), as for rules. The core can check inside the same change: `ProjectChanges` has `reports()`, `OwnerChanges` has `sources()` with newest question and answers, and changes run one after the other. A check in each adapter would be a second place for the rule. The price is that WP04 must test it: `dealtWith` for a report of another project is stored if the core forgets. N-1 is about malformed arguments, not about this choice.
- **Interpretations.** A null cause in `SourceFailed`: fine, as in `StoreFailed`. The broken store without the answer, built on the reading side: fine, its named test is red for the right reason.
- **Types and port.** All signatures, names and part orders are those of store-port.md, source-port.md and data-model.md. Sentences 1 to 9 of the source port and 12 to 16 are in the Javadoc with their marks. `SourceChanges` has no way to write a rule, an answer or a mark; `known()` only shows them, as copies.
- **Later packages.** Nothing in the shape stops WP03 to WP05. The time of an entry is not given back; no requirement asks for it (FR-006, FR-017). No shared test asks for an order nobody promised, and I found none that a correct SQL store must fail. That is from reading: no SQL store exists yet.
- **Scope.** Only owned files and the allowed edit of `SqliteStore.java` (new methods throw "WP05"). SPDX lines present; no suppressions; no private data seen.
- **Changed assertions.** `ValuesTest` stays exact, `RandomHistories` leaves out four names. A made-up fifth `Reason` turned both red. I did not repeat the implementer's other reproduction (`OwnRule` not counted).
- **Size.** In proportion. `BrokenStores` grew by 246 lines, mostly passing calls on, in the present style.

## Definition of Done

| Item | Result |
|---|---|
| Contract passes on `MemoryStore`, fails for the four broken stores | yes, but the contract is incomplete (B-1, B-2) |
| `SqliteStore` passes `StoreContract` | yes |
| Red with a fifth `Reason` | yes, reproduced |
| `verify`, 90 percent | yes |

## What I ran (in a copy, deleted afterwards)

- `./gradlew --offline verify --rerun-tasks`: green, 72 s. Tests / failed: checks 140/0, core 279/0, server 17/0, store-sqlite 155/0, store-tests 53/0.
- 21 planted mistakes against `SourceRecordsContract`, and one correct rewrite as a control (green): 13 red, 8 green (4 in B-1, 1 in B-2, 1 in N-2, 2 in N-3).
- The two probe tests: 22 of 22 green on `MemoryStore`; the five mistakes of B-1 and B-2 red.
