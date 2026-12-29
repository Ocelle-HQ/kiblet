# Post-plan squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 loading (reviewer-renata) | sonnet | 8 findings: 2 sev4, 3 sev3, 3 sev2 |
| R1 | L2 build, kit, CI (architect-alphonso) | sonnet | 5 findings: 1 sev4, 4 sev3 |
| R1 | L3 fit with issues 3, 5 and 6 (paula-patterns) | sonnet | 6 findings: 3 sev3, 2 sev2, 1 sev1 |
| R1 | L4 proofs (lexical-larry) | sonnet | 10 findings: 1 sev4, 6 sev3, 3 sev2 |
| R2 | merge (synthesizer-sam) | opus | 25 rows: 19 FIX (2 sev4, 10 sev3, 6 sev2, 1 sev1), 6 REJ, 0 DECISION |
| R3 | refuters A and B | sonnet | 9 survive, 10 amended, 0 refuted; all REJ stand |
| R4 | fixer (plan author) | opus | 18 rows applied; 1 row (sev2) replaced by BD-1 |
| R5 | verification (reviewer-renata) | opus | 18 verified, 1 partial (BD-1, sev2), 0 regressed; 5 new, highest sev2 |

The partial row and the five new findings were then fixed with the wording of R5. The author checked those edits; no second round was run, because all are text of severity 2 or lower.

**Most important changes**: libraries of an adapter find their own parts while it opens; a failed start always ends with code 1; an empty folder setting never loads the working folder; the version list also reaches the adapter's own code; the example runs the random histories too, and again when the server changes; the tests see whether an adapter was opened and closed.

**Maintainer's decision**: BD-1, what the store setting covers.

**Carried to the tasks**: check the three needs from the core mission; empty the kit folder before publishing; free ports in the tests; a test of `SqliteAdapter` in its own module; `backup` and `restore` load no jar.
