# Post-tasks squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 hidden rules, and nothing else | sonnet | 11 findings: 6 sev3, 5 sev2 |
| R1 | L2 each package as its implementer | sonnet | 16 findings: 6 sev3, 8 sev2, 2 sev1 |
| R1 | L3 every promise and its test | sonnet | 22 findings: 15 sev3, 6 sev2, 1 sev1 |
| R2 | merge (synthesizer-sam) | opus | 37 FIX (19 sev3, 16 sev2, 2 sev1), 0 DECISION; 12 parts rejected |
| R3 | refuters A and B | sonnet | 1 refuted, 3 new (sev2, sev2, sev1); better texts for 18; all rejections stand |
| R4 | fixer | opus | 39 applied, the refuted one not |
| R5 | verification (reviewer-renata) | opus | 40 verified; 3 new (1 sev3, 2 sev2), all applied by the orchestrator |

**Most important changes**: tests that could pass with a broken promise now cannot: only a heard change can move a charter in T021; uploads are unpacked before they are searched; every call is held while an approval, `get_rules` and a new attempt are timed; the stop is measured and not only killed; the mark of an upload is tried with rules that go back. One table says what is public between packages.

**Changed in the specification**: FR-002 says how the projects are written, and that both forms at once stop the start.

**Decisions**: none new. WP04 stays one commit, because both halves would write the same class.
