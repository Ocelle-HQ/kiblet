# Pre-merge squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 the code (paula-patterns) | sonnet | 3 findings: 1 sev3, 2 sev1 |
| R1 | L2 guides, spec, public repository (lexical-larry) | sonnet | 5 findings: 1 sev3, 2 sev2, 2 sev1 |
| R1 | L3 behaviour and tests (reviewer-renata) | sonnet | 3 findings: 2 sev2, 1 sev1 |
| R2, R3 | merge, and each finding checked against the code; no two disagree | opus (orchestrator) | 11 to fix, none rejected |
| R4 | fixer | opus | 11 applied |
| R5 | verification (reviewer-renata) | opus | 10 verified, 1 partly; 1 new, sev2: a decision that is nothing but an empty code block with a language had no words. Repaired by the orchestrator with a test, not reviewed again |

**Applied**: a language tag on a code block, or spaces at the end of its lines, made a refused text a new one; they are no part of a text now. The question says that the no can be from another source with the same project setting, and for a missing file that it is about the last report. The guide gives the rule for the same text exactly. Smaller things in comments and guides.

**Before this**: WP01 needed one more round, WP02 two. The reviewer of WP02 found with stories of their own: a refused text that came back over a list made of a new text, a second question after a yes to a part, and a sibling's later no that was not used while the file was missing.

**Left as it is**: inside a quotation the language of a code block is read as text, so a new one makes a new text. The guide says so.

## Landing review

Four fresh reviewers, all agents, looked at the open pull request at its first head. Not ready: three blocking points and one that had to be repaired.

| Point | Repair |
|---|---|
| A refused decision that shared a sentence with another one counted again without a question | each refused decision is also kept word for word; only sentences of decisions that counted beside it are taken out |
| Taking away only the marks of strike-through made a new text | marks of form are no part of a text; struck-out words are remembered, because they can turn the meaning |
| With 256 MB for Java a reading blocked everybody for a minute or ran out of memory | the past of an unchanged record is not read, and only the last entry of each record is remembered |
| Unrelated sources shared answers, and a public project could notice a no in a source closed to it | only related sources share answers (BD-4) |

Smaller points: a needless question after a yes, a story for a rule that only random tests saw, the words of the question, ten places in the guides.

The first measurement was no proof: its texts repeated many sentences, and Java had more memory. The new one uses a real server, 256 MB and unique sentences, and shows the fault in the first version.

**Independent review of the repair** (reviewer-renata, opus, had not seen the work before): seven findings, two of them sev3: a refused sentence beside its own struck-out form counted without a question, and a placeholder in the guide. The rest were guides and two needless questions. All repaired, and checked again by the same reviewer: PASS. Two leftovers are on the safe side and are named in the plan (PD-1, PD-4): one needless question, and a yes of another source that is seen late in a rare case.
