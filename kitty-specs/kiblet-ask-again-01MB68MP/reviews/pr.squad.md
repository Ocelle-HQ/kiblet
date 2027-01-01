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

## Delta review of the repair

Fresh reviewers, all agents, looked at the repaired head. The behaviour held: in their random histories no refused text came through. One blocking finding, the rest small.

| Point | Repair |
|---|---|
| With sentences of about 100 characters the memory was full again, even for a folder that never got a no: a reading kept a second copy of all sentences of each record | the words are computed from the text, and only for records that ever got a no; `ReadingMemoryTest` fails on the version before |
| Reading an old text did the work of a whole reading | a smaller read from the same splitting of the text |
| A strike-through tag around several blocks was forgotten at the next block | open tags are carried on |
| Some tags and signs made a new text; the guide did not say which are known | more are known, and the guide names all of them |
| A closed source over the same files as an open one is removed: a public project can notice its no | accepted, because it can read these files; named in the guide |
| An answer could store one entry too many for an ended decision | the reason of an ended decision is not compared |
| Times in the guide were too low, two slow starts were missing | measured again with short sentences |

The measurement before this was again no proof: its sentences were long, and it had no folder without answers. The first new one was none either: the version with the fault passed it. Only files that are almost all decisions show the fault: 2,000 files of 15 KB, 256 MB, no answers. There the version before ends with too little memory, and this one is as fast as `main`.

`main` with the word search (#40) is merged in. The only conflict was between two helpers in `SqliteStore`.

**Independent review of this repair and the merge** (reviewer-renata, opus): PASS, nothing new in the code. In 600,000 generated texts the smaller read gives the same words as the full one before, except where the repair was meant to change them. 18,000 histories against a check written from the specification: nothing unsafe. 5,000 histories without a no are the same as on `main`.

## Final review

Nothing wrong in the repairs; nine planted faults were all noticed. One older hole was left: a closing strike-through tag closed an open one with another name, so that a yes to the plain text also counted for the text with struck-out words. Open tags are now counted by name, with a test that failed before. Marks that do not belong together at all are in the guide as a way that stays open. The limit of `ReadingMemoryTest` is 5.0, because a busy computer gave 4.4; the version with the fault gives 6.3 and 6.5.
