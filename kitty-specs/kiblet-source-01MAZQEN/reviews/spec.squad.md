# Post-spec squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 reading rules against real records | sonnet | 8 findings |
| R1 | L2 reports, questions and answers | sonnet | 10 findings |
| R1 | L3 security, privacy, source identity | sonnet | 10 findings |
| R1 | L4 fit with the core mission and issues 6 to 8 | sonnet | 10 findings |
| R2 | merge | opus | 31 rows: 29 FIX (4 sev5, 8 sev4, 14 sev3, 3 sev2), 2 REJ, 0 DECISION |
| R3 | refuters A and B | sonnet | 10 survive, 20 amended, 3 refuted; 2 new (1 sev5, 1 sev4) |
| R4 | fixer (spec author) | opus | all surviving rows applied |
| R5 | round 1 | opus | all rows verified; 6 new (4 sev4): HALT |
| R4 | second pass | opus | all 6 applied |
| R5 | round 2 | opus | 6 verified; 5 new (1 sev4): HALT |
| R4 | third pass | opus | 4 applied, 1 sev2 not taken (the newer report holds the whole text) |
| R5 | round 3, only these rows | opus | 4 verified: PASS |

**Most important changes**: the rules about replacements became a contract of their own with fixed examples; a replaced decision does not come back by itself when the newer record is gone or broken; a question stops a waiting report, and the report comes back when the cause is gone; numbers count only inside one source; a source is its name, address, branch, folder and project; readings get a way in that cannot write anything about a rule; everything stored is only added.

**Effect on the real records**: still 74 clean and 16 with a person, but 13 of these as a whole instead of 10. In three records the first rules offered a decision that a later record had changed.

**Operator decision**: `active` with "Proposed" is not accepted yet (decision record `01MAZQRGKFFKBJX84E4G3KZWZ2`).

**Rulings**: a change of one part of a source makes it a new source. A project's "dealt with" counts for that project, the owner's for all; each is stored with who made it, so issue 8 can still choose otherwise.

**Known limits**, named in the contract: a replacement said over two sentences, outside "Status" or in other words is not noticed.

**Carried to the plan**: a limit for one unpacked object, because a small pack can hold a huge one.
