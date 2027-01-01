# Post-tasks squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only: is every way to a leak built and tested | sonnet | 5 findings: 2 sev4, 2 sev3, 1 sev2 |
| R1 | L2 files, order, size | sonnet | 5 findings: 1 sev5, 1 sev4, 2 sev3, 1 sev2 |
| R1 | L3 can it be built as written | sonnet | 7 findings: 2 sev5, 3 sev4, 2 sev3 |
| R2, R4 | merge and repair, each finding checked against the code | opus (orchestrator) | 17 FIX, 0 DECISION, 0 REJ |
| R3, R5 | refuter, verification and consistency analysis in one seat | opus | 0 refuted, 13 verified, 4 partial; 8 new: 1 sev4, 5 sev3, 2 sev2; all applied |

The sev4 was one sentence that asked for a test that cannot pass: a private project is given rules without a permission too. Its text was replaced as proposed and checked again by the orchestrator against `Sight.isReleased`.

**Most important changes**: a rule is found by all versions that the asker may be found by, and its line is the one of `get_proposals`; the shared tests do not refuse another kind of search, the two stores of this repository are compared exactly; fixtures large enough to show a leak in the order, the count and the cut; a hidden yes is compared, not only counted.
