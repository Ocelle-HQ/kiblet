# Report: do agents report corrections?

**Part A is done, part B is not.** In made-up conversations the agents reported every correction and every approval, and nothing wrongly. That is a good sign, but it is not a "go": the conversations were too easy to find the limit. Only part B, with real work, can decide.

## Part A: the numbers

50 sessions with Claude Code 2.1.358 without a screen, on 31 December 2026. The ranges are 95% ranges.

| Model | Text for the agent | Sessions | Corrections reported | Missed | Approvals reported | Missed | Wrong reports, as correction | Wrong reports, as approval |
|---|---|---|---|---|---|---|---|---|
| sonnet | only in the server | 20 | 40 of 40 (91 to 100%) | 0 | 20 of 20 (84 to 100%) | 0 | 0 of 40 (0 to 9%) | 0 of 20 (0 to 16%) |
| sonnet | also in the project | 20 | 40 of 40 (91 to 100%) | 0 | 20 of 20 (84 to 100%) | 0 | 0 of 40 (0 to 9%) | 0 of 20 (0 to 16%) |
| opus | only in the server | 5 | 10 of 10 (72 to 100%) | 0 | 5 of 5 (57 to 100%) | 0 | 0 of 10 (0 to 28%) | 0 of 5 (0 to 43%) |
| opus | also in the project | 5 | 10 of 10 (72 to 100%) | 0 | 5 of 5 (57 to 100%) | 0 | 0 of 10 (0 to 28%) | 0 of 5 (0 to 43%) |

- No session broke off, none was without a report, and no report was late or double. No approval failed to come up.
- Clear and soft corrections, English and Dutch, alone or next to a new task: all were reported. [All numbers](trial/results/numbers.md).
- The 150 turns with something to leave alone (tasks, questions, details, thanks) gave no report.
- **The two readers** gave the same marks to all 300 turns, so there was nothing to solve. This says little about real conversations, for three reasons. The sentences come from one script. One reader read all conversations, but set the marks once for each of the 20 numbers, after seeing that the sentences are the same. And in two answers a line about the report was left in by mistake; both were clear planned corrections, so no number changes.
- No report was unclear, so the second step of the readers was not needed.

**The form:** there was no difference in what was reported. By the rule that was set before, `both` goes to part B, only because teams already put a text in their project. One small thing may speak for it: in 4 of the 20 sonnet sessions with the text only in the server, the first call of the tool failed, and the agent tried again with success. The client loads the description of a tool only when it is needed, and the agent had called too early, without any content. With `both` this did not happen in the counted sessions, but it did in one try-out. So it can be chance.

**How the text arrived, found on 31 December 2026 after the count:** Claude Code did not load the project's `CLAUDE.md` by itself in these sessions. In all 25 sessions with the form `both`, the agent read that file with a tool in its first turn, before any correction. So the numbers stand, but they show a text that the agent read, not one that was loaded at the start. Why it was not loaded is not known. For a kept instruction the difference can matter in long conversations.

## The standard sentences

They look alike when the correction is the same. Two sentences about the same correction, from different conversations, often share many words: half of the 360 pairs share about 45% or more. Of the 4,360 pairs about different corrections, at least half share no word at all. But only 23 of the 360 pairs have exactly the same words, so equal text alone does not find them. Two examples from the trial:

- "Lists of dated entries should show the newest first."
- "Sort lists by date with the newest first."

I looked further after the count, so take this as a hint only: two sentences about different corrections never shared more than 30% of their words. 277 of the 360 pairs about the same correction are above that. The other 83 cannot be told apart by their words. The four wordings of each correction were also written by one author, so real ones will differ more.

## Also seen

- In 39 of the 50 sessions the agent also wrote something into its own memory, mostly in a turn with a correction. Such a memory can stop a correction from coming back in the same project, and then there is less to count. The trial did not measure that.
- In 48 of the 150 answers with a report, the agent told the person about it. All 48 were with sonnet.

## What this does not show

- **How agents do in real work.** There corrections are vaguer, rarer and mixed with other things, and conversations are longer. Part A is probably an upper limit.
- **Which form, language or model is better.** All are at the top, so a difference cannot be seen.
- Other clients, other tools next to this one, and a person who says no when the client asks whether the tool may run.
- Whether the choice between "newest first" and "oldest first" always fitted. The readers do not see the files. They found no correction that the conversation shows to be untrue, and a later check of all 100 corrections found none either.
- Later versions of the models. "sonnet" and "opus" are the versions that the client chose on that day.
- Six of the 100 corrections had another subject than planned, because the agent wrote too little code to call it long. They are in the numbers.

More limits are in [the plan](plan.md#what-this-cannot-show).

## Outcome

**Not decidable yet.** With [the limits of the owner](spec.md#decisions-of-the-owner-for-part-b), part A would be in the row "go". But those limits are for real corrections, and part A alone is never a "go".

| Issue | Now |
|---|---|
| #29, and so #30 and #31 | wait for part B. Their specifications can be written. |
| #28, #32, #33, #18 | do not depend on this |

There is no reason in part A to stop or to change the text. If #29 is built, its tool should answer an empty call with what is missing, because that is how these four agents recovered. If part B is bad, look at a step at the end of a session that goes through the conversation once, or at a reminder by the client after each message of the person.

## Part B

The owner chose the client, the projects, the readers and the limits after part A. The owner approved the set-up. [The way to bring in the tool](part-b-guide.md#the-way-to-bring-in-the-tool) was checked in a real cloud session. [Two try-outs](part-b-guide.md#result-of-the-try-outs) passed, and they do not count. Part B runs since 1 January 2027. Part A can be repeated from [trial](trial/README.md). Part B cannot, because its conversations stay with the owner.

## How it was done

The design was reviewed and frozen before the first counted session, and did not change after it ([record](reviews/design.squad.md)). Four try-outs before it are not counted. They too had every correction and approval reported; their files are not kept here. A reviewer counted the results again with other code and got the same numbers.
