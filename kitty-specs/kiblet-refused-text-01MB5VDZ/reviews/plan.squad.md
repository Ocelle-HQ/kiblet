# Post-plan squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 does the mechanism hold (paula-patterns) | sonnet | 3 findings: 1 sev4, 1 sev3, 1 sev2 |
| R1 | L2 port, types, tests (java-jenny) | sonnet | 4 findings: 1 sev3, 3 sev2 |
| R1 | L3 coverage and wording (lexical-larry) | sonnet | 6 findings: 1 sev4, 3 sev3, 2 sev2 |
| R2 | merge | opus | 8 rows: 2 sev4, 3 sev3, 3 sev2; one of them new |
| R3 | refuter | sonnet | none falls; M2 lowered to 3, M4 and M5 to 2; two parts dropped |
| R4 | fixer (plan author) | opus | all applied but the two dropped parts |
| R5 | verification, two rounds (reviewer-renata) | opus | round 1: M1 to M8 fixed, one new sev3; round 2: fixed, nothing open |

**Most important changes**: the reasons of a report come from the newest entry and its text can be older, so a sentence of the record itself is given only with the words of the newest entry. This way was open in the first plan; it was shown by a run on the classes of `main`. The random readings now mark title, heading and sentence too, because as first planned they could not find it. A reason keeps the number of another record when its sentence goes. A report `NEW` of a refused record names no differences in any form.

**Dropped**: a test for FR-006, because the specification shows W8 and W9 by what they read; a change of `listReports` in `openapi/owner.yaml`, because nothing there becomes false.

**Corrected by the author before the squad ended**: the query for the refused records has no `DISTINCT` and names its index; else SQLite reads the rows.
