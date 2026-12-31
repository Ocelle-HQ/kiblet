# Post-spec squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 can refused text still reach an agent (paula-patterns) | sonnet | 5 findings: 2 sev4, 1 sev3, 2 sev2 |
| R1 | L2 what must not change, what cannot be done (reviewer-renata) | sonnet | 6 findings: 1 sev4, 3 sev3, 2 sev2 |
| R1 | L3 coverage and wording (lexical-larry) | sonnet | 6 findings: 1 sev4, 3 sev3, 2 sev2 |
| R2 | merge | opus | 14 rows: 4 sev4, 5 sev3, 5 sev2; one of them with a decision |
| R3 | refuter | sonnet | 13 stand, 1 falls (a cut in proportion, kept); 3 new, all sev3 |
| R4 | fixer (spec author) | opus | all applied |
| R5 | verification, two rounds (reviewer-renata) | opus | round 1: one sev4 (two texts in the wrong table), 3 sev3, 2 sev2; all fixed, see round 2 |

**Most important changes**: whether a record was refused comes from the stored answers, never from the state of its newest entry; "counts" is asked of the entry whose words are shown and of the newest one; a report that was listed all the time is a way of its own; the title of a partly refused record goes from the list too; the owner's side is promised as on `main` and not more.

**Decisions**: BD-3 (`01MB5VF0KP4QXP837AHHAGXTDB`) and BD-4 (`01MB5VTKW76KHY6VEC4TRFV12W`), both by the orchestrator of the programme. The operator is told and may turn them.

**Told, not changed**: after a no the owner sees the text only in a report that the list still has, as on `main`. A list of answered questions is issue 17.

**Carried to the plan**: the sentences of the guides that become false; `RandomReadingsTest` asks for the whole text of every record; the port must also name refused records without a report; two tests for W3.
