---
affected_files: []
cycle_number: 1
mission_slug: kiblet-source-01MAZQEN
reproduction_command:
reviewed_at: '2026-12-29T10:44:18Z'
reviewer_agent: user
wp_id: WP03
---

# WP03 review: How decisions stand

**Verdict: REJECT** - three blocking findings. The rest is sound: all rows and cells of the contract are tests, the real records give exactly the numbers of the spec, order has no effect.

## Blocking

**B1. "superseded by [record]" in "Decision" is not seen when that record's file is broken, double or gone (contract 3.6).**
Record 1, point 2: "The limit is superseded by ADR-0004."

| File of ADR-0004 | Decision 2 of record 1 |
|---|---|
| good | question |
| does not start with fields (broken) | **counts** |
| two files have the number | **counts** |
| no such file | **counts** |

The same with "[ADR-0004](0004-r.md)", "(superseded by ADR-0004)" and "replaced by ADR-0004". `ITSELF` does not go on, so when the newer file breaks the question disappears and the decision is offered. Section 5 does not name this. Cause: `Replacements.newerThan` accepts only `Kind.RECORD`; `Names` gives `Kind.UNKNOWN` here.
Wanted: `UNKNOWN` behind the "by" also makes the question, with tests for broken, double and missing files. Tried in a copy (stop the search at `isName`, accept `UNKNOWN`): all tests of `core.source` green, real records unchanged (74 / 3 / 13 / 9).

**B2. "by this" anywhere in a sentence switches off rule 4 of 3.4, although another record is named.** In "Status" of record 2:

| Sentence | Record 2 | Record 3 |
|---|---|---|
| "This record was superseded by this newer one: ADR-0003." | **counts** | question |
| "Update: superseded by this record: ADR-0003." | **counts** | question |
| "This was withdrawn, see ADR-0003 (written by this team)." | **counts** | question |

Rule 4 asks about this record "if no other record is named before its past form". It has no exception; "by this" stands only in rule 2, for "none is named". The recorded interpretation widens it, and the newer record is asked about instead of the replaced one.
Wanted: "by this" excuses only a sentence that names no other record. Tried in a copy: real records unchanged; one own test turns red, "Replaced by this record: X." (record 2 then asks, as rule 4 says). If the planner wants that one to stay, the contract must say so first (H-1).

**B3. Two small files stop the process (spec, edge case "broken, too large or hostile": message, and the other records are read; NFR-003).**
Record 1 has many decisions ("1. a"), record 2 repeats "Reverses decisions 1 to N of ADR-1, k x." Each sentence adds one reason to each decision. Heap 2 GiB:

| Files | Result |
|---|---|
| 2 files, 56 KiB (1,000 decisions) | 0.6 s, 631,910 reasons, 33 MiB of `standings` text |
| 2 files, 88 KiB (5,000 decisions) | 4.0 s, 4.9 million reasons, 264 MiB of text for one entry |
| 2 files, 277 KiB (10,000 decisions) | 30 s, then `OutOfMemoryError` |
| 1,000 files, 8.8 MiB, each names all others | 7.5 s, 1 million reasons, 998 MiB of text |

All are within the limits of a folder. The cut at 1,000 characters does not help. `theTimeGrowsOnlyWithTheText` misses it because record 1 has three decisions.
Wanted: a bound on the reasons of one record, whose overflow is a question about the whole record and never "counts", and a test with many decisions. The contract has no such bound, so the planner sets number and wording first (H-1). A bound on the reasons of one record, applied while they are collected, covers the first three rows. The last one (about 1 MiB for each of many records) needs a decision whether it is accepted.

## Not blocking

1. **The hash of a cut sentence is `String.hashCode`.** "... for site Aa" and "... for site BB" behind more than 1,000 equal characters give the same reason, so an answer would outlive the change. Only made on purpose, not by chance. SHA-256 is a few lines, and the form is stored for good after the first release: please change it in this round.
2. **`StandingsText.write` trusts its input.** A reason made by hand with "a\nwhole COUNTS given" comes back as a second standing; a message path with a line break likewise. No file can cause it: 180,000 round trips of texts read from files with line breaks, quotes, arrows, control characters and half surrogates, 0 differ. `write` should still refuse a line break. **WP04 builds on it.**
3. Unnoticed in "Status", in no line of section 5: "It supersedes 0001-r.md / 0001 / record 1 / [[0001-r]] / ADR No. 1 / ADR: 1", and "&#45;" or "&shy;" inside a name or word. With "This record supersedes ..." the first ones ask. Add a line to section 5 (WP07 documents the limits).
4. "As ADR-0001 says, this record was withdrawn in May." asks about 1, and record 2 counts. This follows the words of rule 4. Possible addition: "or if 'this record', 'this decision' or 'this point' with is, was or has been stands before the past form". Not tried on the real records.
5. "This record was withdrawn by this team in May." asks nothing, as rule 2 literally says.
6. In "Decision", "This ADR is superseded." and "This ADR has been withdrawn." ask nothing. Section 5 covers it, but it is common; "this ADR" could join the list in 3.6. Not tried on the real records.
7. Needless questions: "Supersedes [0001-r](0001-r.md)." (file name without ".md"), "Supersedes [`ADR-0001`](0001-r.md).", and an exact sentence followed by the line of a link definition. All in the safe direction.
8. "Supersedes decision 2 of X. Supersedes decision 9 of X.": 2 no longer counts, the rest asks. By row 2 of 3.5 the first should ask too. Safe direction.

## What I checked

- **Gates**, in a copy of the lane: `./gradlew --offline verify --continue` green, 1 m 44 s. Core 863 tests, 0 failed, 1 skipped (`RealRecordsTest`); store-sqlite 155, store-tests 56, server 17, checks 140. The coverage gate passed. A first run was red (2 of 140 in checks) only because the copy was no git repository.
- **Real records** at `fc51234`: 74 clean, 3 in part (45, 55, 63), 13 whole (2, 4, 5, 9, 13, 15, 17, 30, 33, 44, 47, 49, 64), 9 not accepted yet (81, 84, 86, 89 to 94), 0 no longer count, 0 faults. As in the spec.
- **Own sentences**: about 105 in "Status" and 27 in "Decision". Web addresses, `../`, `%30`, `#`, other letter case, tables, quotes and lists behave as the contract says, apart from the above.
- **Order, chains, circles**: 40,000 random sequences of 5 readings with up to four records, some with a double number. Shuffling changed nothing, a second reading added no reason, and no point that had been replaced counted again.
- **Planted mistakes**, 9 of my own, all red: touched record replaces (4 failed), own sentence ignored (1), sentences read forward (34), `#` or `?` part is sure (3), double number accepted (1), question dies with the other file (2), reason of a lost decision dropped (1), a yes before `REPLACED` (1), number beyond the list (3).
- **Data model**: "Reasons go on" and "How does a point stand?" each have a test per line. `goOn` needs the number to be in `records`; the case without a file is WP04.
- **Copied records**: byte for byte those of `fc51234`. Notice, copyright line and licence agree with DocKitty's own NOTICE; nothing in them is secret. Their front matter has a first name under `authors` ("human:..."), which is public in DocKitty; taking it out would break "unchanged".
- **Time**: 2,000 plain records of 15 KB (29 MiB) take 4.3 s in a cold process.
- **Scope and size**: only owned files, no existing assertion changed. `Replacements` and `Names` are long, but each part serves a rule.
