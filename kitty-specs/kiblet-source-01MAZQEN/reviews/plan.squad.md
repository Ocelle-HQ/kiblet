# Post-plan squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 storage and transactions | sonnet | 9 findings (1 sev5, 1 sev4) |
| R1 | L2 git and security, with trials | sonnet | 9 findings (2 sev5, 3 sev4) |
| R1 | L3 build order and tests | sonnet | 10 findings (3 sev4) |
| R1 | L4 traceability and next issues | sonnet | 8 findings (2 sev4) |
| R2 | merge, with trials | opus | 33 rows, all FIX: 3 sev5, 9 sev4, 11 sev3, 9 sev2, 1 sev1 |
| R3 | refuters A and B | sonnet | 20 survive, 12 amended, 1 refuted |
| R1 | L5 is the storage part too large? (asked by the programme) | opus | a smaller design, adopted |
| R4 | fixer (plan author) | opus | all applied; the refuted row was kept as one line of the comparison |
| R5 | round 1 | opus | all rows verified; 9 new (2 sev4): HALT |
| R4 | second pass | opus | all 9 applied |
| R5 | round 2 | opus | 9 verified, nothing new: PASS |

**Most important changes**

- Storage: 4 tables instead of 10 and 12 port types instead of 19, with the same behaviour in 20,000 random sequences. Reasons, standings and differences are one text of the core; an answer and a mark stay typed.
- What was once replaced stays a question at every later reading, not only at the next one.
- No filter for large files: many hosts and every local repository refuse it, and then the whole fetch fails.
- A local repository is read in place, without a copy and without a write.
- Limits also for unpacked answers, for the walk through a tree and for the whole time; a copy in which a fetch did not end is thrown away.
- A wrong setting never prints its value: Spring's own report would have shown a key.

**Given up for the smaller storage part**: a store cannot search or check reasons and standings; the core keeps a text form readable for ever; the core, not the database, stops a second answer.

**Operator decisions**: none needed.

**Not proven before the code**: the time of `verify` with the HTTPS tests; that the timer ends every kind of hanging read; the final adapter with a real host; everything that needs the core mission's code.

**Carried to the tasks**: compare with what the core mission landed, above all its guard test, its made-up layouts and its statement wrapper.
