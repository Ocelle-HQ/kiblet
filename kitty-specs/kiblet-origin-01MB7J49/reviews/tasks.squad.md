# Post-tasks squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only: is every way to a leak shut, and tested by a test that can fail | sonnet | 7 findings: 2 sev4, 3 sev3, 2 sev2 |
| R1 | L2 files, order, size | sonnet | 6 findings: 3 sev4, 3 sev3 |
| R1 | L3 can it be built as written | sonnet | 7 findings: 2 sev4, 4 sev3, 1 sev2 |
| R2, R4 | merge (L2 and L3 met in one) and repair | opus (orchestrator) | 20 FIX, one in another way than proposed, 0 DECISION, 0 REJ |
| R3, R5 | refuter, verification and consistency analysis in one seat | opus | 0 refuted, 17 verified, 3 in part; 10 new: 5 sev3, 4 sev2, 1 sev1; all applied |

**Most important changes**: a test watches which sources the core names when it looks for a report; a text that is no identifier is compared with a made-up one, character for character; the address of one record gives its last text, so that it can still be read when its source is gone; the counting gets the numbers of held items from the store and is never given all items; the example is tested for the overview too.

**In another way**: a reviewer wanted every item given to the counting. That would break NFR-003, so the store gives one number for each project, and only the linked items one by one.
