# Post-spec squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only the approval: can anyone act as the owner? (reviewer-renata) | sonnet | 10 findings: 1 sev4, 5 sev3, 4 sev2 |
| R1 | L2 app makers, agents, operation (architect-alphonso) | sonnet | 10 findings: 2 sev4, 8 sev3 |
| R1 | L3 fit with the core and storage (paula-patterns) | sonnet | 10 findings: 1 sev4, 6 sev3, 2 sev2, 1 sev1 |
| R1 | L4 traceability (lexical-larry) | sonnet | 10 findings: 3 sev4, 5 sev3, 2 sev2 |
| R2 | merge (synthesizer-sam) | opus | 27 rows: 24 FIX (3 sev4, 15 sev3, 5 sev2, 1 sev1), 1 DECISION, 2 REJ |
| R3 | refuters A and B (reviewer-renata) | sonnet | 11 FIX rows survive, 12 amended, 1 refuted; both REJ stand; 1 new |
| R4 | fixer (spec author) | opus | all standing rows applied |
| R5 | verification (reviewer-renata) | opus | 26 verified, 2 partial (sev3 and lower), 0 regressed; 6 texts, highest sev3 |
| R4 | second pass | opus | all 6 applied |

**Most important changes**: the forwarded visitor address counts only from a named proxy; an agent's name in the history holds the random identifier of its key; the browser's preflight question is answered for named pages; a password check that ends after a reset gives no sign-in; keys left over for a project are withdrawn before that identifier is used again; at most a few password checks at once, with some kept for fresh proofs; both commands say which file they changed.

**Decisions of the maintainer**: BD-3 (DM-01MAZQSZ3VM61NBQSPQCXEXG5C), BD-4 (DM-01MAZQT4QKMWGAP397XQVZWXE5). **Ruling of the programme orchestrator**: BD-5 (DM-01MAZR305R0G2NA93KV4G9WCM1), which the maintainer can overrule.

**Rulings of the mission orchestrator**: the password is asked only on a real terminal, and a reset leaves one trace, the time in the answer to a sign-in; both were asked for. No list of earlier resets. The commands compare the account only with the owner of an existing access file, because a check of the folder would refuse normal container volumes.

**Rejected**: a second clock for proofs; a warning at start when Kiblet is not on loopback.

**Carried to the plan**: the core's check of names must be callable from the server; both commands go into the core's list of commands; the access file works with several processes; what the history shows when the access file is lost; an architecture test for the server.
