# Post-spec squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 approval path and states (reviewer-renata) | sonnet | 10 findings: 4 sev4, 3 sev3, 3 sev2 |
| R1 | L2 projects apart, private and public (paula-patterns) | sonnet | 8 findings: 1 sev5, 3 sev4, 3 sev3, 1 sev2 |
| R1 | L3 transactions, crashes, backup, CI (architect-alphonso) | sonnet | 10 findings: 2 sev5, 5 sev4, 3 sev3 |
| R1 | L4 traceability and wording (lexical-larry) | sonnet | 10 findings: 4 sev4, 5 sev3, 1 sev2 |
| R2 | merge (synthesizer-sam) | opus | 44 rows: 36 FIX (2 sev5, 9 sev4), 8 REJ, 0 DECISION |
| R3 | refuters A and B | sonnet | 16 survive, 19 amended, 9 refuted; 5 new; all REJ stand |
| R4 | fixer (spec author) | opus | 31 rows applied |
| R5 | round 1 (reviewer-renata) | opus | 26 verified, 5 partial, 0 regressed; 7 new, highest sev3: HALT, because partial rows had sev4 and sev5 |
| R4 | second pass | opus | all partial rows and new findings applied |
| R5 | round 2 (reviewer-renata) | opus | 14 anchored rows verified, 0 partial, 0 regressed; 5 new sev2, all applied |

**Most important changes**: a waiting version becomes outdated when its rule is withdrawn or replaced; answers, withdrawals and permissions name a version by an identity that is never used again; a hidden rule of a public project cannot be told from a made-up one; a project cannot narrow a rule for all projects; the source is one link and never reaches a public project; durable database settings are required and read back; backups carry a checksum; a restore is refused beside left-over files.

**Operator decisions**: none needed. Four careful readings can be widened later and are named in the pull request: a partly replaced rule stays in force; a public permission is taken back only by a withdrawal or a new version; kinds and paths are not compared when a rule replaces another; agents do not propose new versions of a rule for all projects.

**Rulings**: a reply "the commit's outcome is unknown" is a matter for the plan, not the spec (row M-19).

**Carried to the plan**: lock file beside the database, never a lock on the database file itself; `VACUUM INTO` with a private temporary file and folder sync; busy timeout for a backup beside the server; layout number read before SQLite opens the file; history guard that works on foreign connections; own table of ignorable characters; cost of crash and random tests measured first.

**Carried to issue 8**: what a public project is told about its own proposal once it is approved without a public permission.
