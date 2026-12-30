# Squad before the pull request

**Report only**, 30 December 2026, over the whole change after all seven packages were approved.

| Seat | Question | Model | Result |
|---|---|---|---|
| P1 | Can a project learn about another one, or a public project of what is not cleared for it? | sonnet | no leak; 3 findings about sentences, none above severity 2 |
| P2 | Where does the whole do the wrong thing, or fall over? | sonnet | 7 findings, none above severity 3; no lost or doubled proposal, no deadlock seen |
| P3 | Do specification, code and documents say the same, and is all of it fit for a public repository? | sonnet | 12 findings, none above severity 3; nothing private found |
| Merge | the three lists | orchestrator | each finding read against the code; two pairs were the same |
| Fix | outside the squad | opus | see below |
| Verify | each finding, then a fresh reading, with decision records on the packaged program | opus | all repaired or left on purpose; 1 new of severity 2, 4 of severity 1 |

No refuter was sent, because nothing was above severity 3.

## Repaired

- **The guide promised too much**: that all hidden text is refused, that an agent can never approve, that the owner can reject many at once. It also did not say near the top that no address approves a rule yet.
- **A file name that ends with a sign that draws nothing** (such as U+2800) left a rule out without a word. It cannot be used now, so every rule is given.
- **The exceptions** to "nothing hidden shows" are complete in the specification, in the core's comment and in the operating guide.
- **The limit of four calls of one project** is in the specification, the plan and the data model.
- **An outside storage adapter** is told that the meaning of "proposed by the asker" changed, although its signatures did not.
- **A repeat of a new version that has ended** says how to go on.
- Forms that SonarQube is likely to report.

## Not repaired here

- **Proposals for all projects that wait are loaded at every call of every project.** One full day of one key adds about 0.07 seconds to a call, 30 such days about 2 seconds. They stay until they can be removed. `docs/operating.md` says so; a later change can leave them out when rules are read.
- The notice about a file that cannot be used does not show a character that draws nothing; every rule is given. One refusal has a stray colon from the library.
- An owner's or a key's name with three joiners in a row, stored by an earlier version, would be refused. There is no release yet, and nobody writes such a name.

The last round's finding of severity 2 is repaired: a repeat of a withdrawn version also names a person, because the agent's next try would be refused.
