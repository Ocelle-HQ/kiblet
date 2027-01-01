---
affected_files: []
cycle_number: 1
mission_slug: kiblet-ask-again-01MB68MP
reproduction_command:
reviewed_at: '2026-12-31T15:34:58Z'
reviewer_agent: user
wp_id: WP01
---

The stores are right. One gap in the shared tests has to be closed, and two comments corrected.

**Issue 1 (blocking): no test sees a value of `leftOutRecords` that comes from a source for all projects**

In `SourceRecords.LEFT_OUT`, change the outer `WHERE s.project = ?1` to `WHERE s.project IN (?1, '')`. A reader of a project then gets, as the value of a left out number, the last entry of a source for all projects. All 61 tests of `*SourceRecords*` and `*ProjectQuestionTest` stay green. This is an easy mistake to make, because `reports` and `refusedRecords` do read both settings. The contract says that neither method gives anything of another project setting, and the package asks for tests in both directions.

Reason: `aReadingSeesNothingOfAnotherProjectSetting` compares the value only for record 1, and there the source for all is stored first, so its entry is never the last one. For the record of its own (`index + 2`), where the others add their entries later, only the key is compared.

Fix: keep the identifier of the no for both records of each source, and compare the whole map with `leftOut(reader)`. Tried on a copy: green with the right SQL, red with the mistake above. Add a broken store that gives a reader of a project the value from a source for all; `LeaksTheOtherSettings` uses `putIfAbsent` and so never changes a value. Show the plant red in the log.

**Issue 2 (not blocking, please correct in the same round): two comments contradict the contract**

The contract now says that `each` calls nothing of the store. `SourceSide.past` in the example ("Collected first, so that what goes through them may add entries") and `MemoryRecords.past` ("so that what goes through it may add entries") say the opposite. Take the reason out; in the example the `toList()` is then not needed.
