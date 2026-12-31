# Squad on the design

One squad for specification, plan and trial files together, because the design is one small piece.

| Seat | Question | Model | Findings (severity 5/4/3/2/1) |
|---|---|---|---|
| L1 | Does it measure what the issue asks? | sonnet | 0/1/4/2/0 |
| L2 | Does the scoring count right? | sonnet | 0/2/3/1/0 |
| L3 | Is the runner sound, and does each correction fit? | sonnet | 0/2/4/1/0 |
| L4 | Is all of the issue covered, and is it fit for a public repository? | sonnet | 0/2/4/1/1 |
| Two blind readers | Is each planted sentence what the plan says? | sonnet, opus | 128 sentences, both the same marks |

**Departure from the usual rounds:** the orchestrator merged the findings and checked them against the files. All were accepted, so there was nothing to refute, and that round was left out.

| Found | What changed |
|---|---|
| A report that only quoted a new task counted as the correction (4) | the quote must fit the correction; else readers decide |
| A translated or late report went to the wrong turn (4) | shown as unclear; readers decide |
| The person could say that a date or order is wrong when it was right (4, 3, 3) | both directions must be seen, or another subject is used; readers see every planned correction |
| Models compared on different conversations (4) | only the five that both had |
| An error of the client used up a session (4) | the run stops, and can go on later |
| A session could end without a record (3) | every end is recorded, with the unfinished turn |
| The agent could find the trial, or show private things of the computer (4, 3, 3) | files apart, a short list of settings, paths taken out |
| The sign-in on a normal computer would fail (4) | said in the README |
| The answer of the agent told the readers about reports (3) | those lines are left out |
| "Better form" was not exact, and the script did not compute it (3, 3) | fixed in the plan and computed, with the sign test |
| Likeness of sentences was measured on the same conversation (3) | only between different ones |
| Steps for readers were missing (3, 3) | `readers.md` and commands |
| Wrong reports were not split by kind; outcome and next issues were missing (3, 3) | added |
| Smaller ones: short quotes, approval that quotes the question, limits of the trial, Dutch wording (3 to 1) | done |

## Check of the changes (opus)

First check: **stop.** Nothing had become worse, 6 of 28 findings were only partly solved, and 11 were new. The first three came before the freeze; the rest was done too.

| New finding | What changed |
|---|---|
| The question to the readers let a report about only the new task count (4) | the question asks which correction it reports |
| After an error of the client the next series started, and attempts were lost (4) | the whole run stops, and no attempt is used |
| Readers could refuse a real correction because they do not see the files (3) | they believe the person unless the conversation shows otherwise |
| Part B lost some messages of the person, and counted late reports as missed (4, 4, 3, 3, 2) | the helper reads all ways to say something, lists what to look at, and never overwrites marks |
| The home folder of a session led to the reports (4, 3) | in a folder of its own |
| Smaller ones (2) | done |

**Left as it is:** the choice of "newest or oldest first" can be wrong if the agent showed no dates and sorts something else the other way round. The readers do not see the files, so they will mostly not notice it. This is a known gap.

**Second check: pass.** Everything else is solved, and nothing new of severity 3 or more. The design is frozen with the commit that adds this record.
