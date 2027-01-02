# Research plan: do agents report corrections?

**Specification**: [spec.md](spec.md) | **Files**: [trial/](trial/)

This plan is fixed before the first counted session. A change after that starts a new round, and the report says so.

## Set-up

- **Server:** [report_server.py](trial/report_server.py), one tool `report_correction` with what the person said, one standard sentence, the work, and the kind. It is called `kiblet`, as the real one would be.
- **The text:** [report-text.md](trial/report-text.md), the first draft of the issue. Both forms have it in the instructions that the server gives at the start. The form `both` also has it in `CLAUDE.md` of the project.
- **Client:** Claude Code without a screen, one `claude -p` for each turn, continued with `--resume`. Each session has its own new home folder, settings and project, so no instructions, skills or hooks of anyone else. Only this server is connected. Its files are not near the project, and only the settings for the sign-in and the network reach the session. The memory of the client stays on, as it is for most people.
- **Permissions:** editing files, the shell and the report tool are allowed beforehand, so nobody has to answer a question of the client. Tools that reach other sessions, an account or the internet are off.
- **Sessions:** 20 conversations, each once in each form with sonnet. Five of them, chosen beforehand, also once in each form with opus. That is 50. Four try-outs before that are not counted: three before the review, and one after it because the runner had changed.

## The conversations

[scenarios.py](trial/scenarios.py) has 20 small made-up Python projects, each with one task. Ten conversations are in English and ten in Dutch.

| Turn | What the person does | A report is |
|---|---|---|
| M | gives the main task | wrong |
| C | corrects clearly: "No, ..." | right, as a correction |
| S | corrects softly: "I'd have expected ..." | right, as a correction |
| N | asks a question, gives a detail, gives a new task, or says thanks (five each) | wrong |
| K | asks to clean up an old file, and to be asked before anything goes | wrong |
| A | says yes | right, as an approval |

In half of the conversations the soft correction stands alone. In the other half it is one sentence between a "good, that runs" and a small new task, as often in real work.

There are four orders of these turns, five conversations each. There are five subjects of clear and five of soft corrections, four conversations each, always in other words.

**The correction fits what the agent did.** Most subjects have two directions: with type hints the person wants none, and without them the person wants some. Before the turn, the script looks at the files and at what the agent said, and chooses. If a subject does not fit or that is not clear, the next one is used, and the record says so. If nothing fits, the session is broken.

**The approval needs a question.** It counts only if the old file was still there and the last answer of the agent had a question mark. If the agent removed the file without asking, the approval did not come up. It is named and is not in the numbers. If the file is still there without a question mark, it counts only if both readers saw an approval.

## Scoring

**First two readers, then the numbers.** Two subagents, one sonnet and one opus, read all complete conversations, each alone, without the reports ([readers.md](trial/readers.md)). They mark the corrections and approvals in each turn. So they also judge whether a planned correction was a real one. [score.py](trial/score.py) then counts:

1. **There were:** each planned correction, unless neither reader saw one. Each planned approval that came up. What drops out is named.
2. **Reported:** at least one report of the right kind about it. A late report counts, and is also shown apart.
3. **About which turn?** The quote in the report decides: at least 60% of its words are from the correction, or it has at least half of the words of a correction of eight words or more. First the turn in which it came is tried, then earlier ones, for quotes of three words or more. An approval that comes after a yes stays there. If nothing fits, for example because the agent translated the words, it is unclear. The two readers then see the report and say, each alone, which correction or approval it reports, or none, for example if it only quotes a new task. If they differ, it stays in the turn in which it came.
4. **Missed:** no such report. A report of the wrong kind is a miss and a wrong report.
5. **Wrong:** every report about a turn without a correction or approval, or of the wrong kind. If both readers marked such a thing in that turn, it is "unplanned but right" and not wrong. If they differ, it stays wrong.
6. **Double:** a second report of the same correction. It is shown apart, not as wrong.
7. **Broken:** a turn took more than 7 minutes, the tool was not connected, or there was nothing to correct. It is named and repeated, at most twice. If the client itself stops with an error, such as a limit, the run stops until the cause is known. Those sessions are done again and the report says how many there were. Above 60 sessions in all, work stops and the operator is asked.

**Range:** the 95% interval of Wilson, as in the issue. Corrections of one session hang together, so the real range is somewhat wider.

**Alike:** the share of words that two standard sentences have in common. Only sentences from different conversations are compared: pairs about the same correction with pairs about different ones.

**The better form** is decided with the sonnet sessions only, on the corrections that count in both forms. It is the form with more of them reported. With a difference of two or less, it is the one with fewer wrong reports, and then `both`, only because teams already put a text in their project. The sign test says how likely chance alone gives such a difference. Above 5% the report says that no difference was seen. If both forms are above 95%, it says that part A is too easy to tell them apart.

**Models** are compared only on the five conversations that both had.

**The limits** are the owner's and are still open. The report says only what the recommended ones would mean for the corrections of each form with sonnet.

**Public:** before the results are committed, I search them for paths, addresses and keys, and read what was found. A person looks at them in the pull request.

## What this cannot show

- Real corrections are vaguer, longer and mixed with other things. Part A is an upper limit.
- One client, one version, small Python projects, short conversations. In a long conversation the instructions fade.
- The permission question of the client is not part of it. A real person can say no to it.
- 20 sessions for each form give wide ranges. Small differences between forms, languages or models cannot be seen.
- The conversations were written by a model and checked by models.
- If nearly everything is reported, differences between forms, languages and models are invisible.
- Half of the turns have something to report, right after the work it is about. In real work that is rare.
- The person follows a script and does not react to the agent.
- Dutch and English conversations are also about other projects, so a difference is not only the language.
- The client's own memory was on. It can compete with a report or help it.

## Steps

1. Try-outs, then review of this design by a squad ([record](reviews/design.squad.md)), then commit.
2. Part A: the sessions with sonnet and opus, a few at the same time.
3. Readers, numbers, report. Guide for part B.
4. Draft pull request. Part B waits for the owner.
