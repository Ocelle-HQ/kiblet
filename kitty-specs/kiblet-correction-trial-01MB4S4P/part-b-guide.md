# Part B: count real corrections in the cloud

**Part B runs since 1 January 2027, 18:14:31 UTC.** The owner said "Start trial count". Only conversations that the owner started after that count. The four weeks end on 29 January 2027. The count uses the trial files of commit `6c76249c1886741e569688df65903ba36253a277`. From the begin on, the set-up and the rules of the count change only if the owner says so.

The owner approved the set-up on 31 December 2026. The first way to bring in the tool did not work, the second one does. Both [try-outs passed](#result-of-the-try-outs) on 1 January 2027. The [decisions of the owner](spec.md#decisions-of-the-owner-for-part-b) are the basis. One reviewer attacked the design before the first check: [the findings](reviews/part-b.review.md).

## The way to bring in the tool

The setup script installs a small [plugin](trial/plugin) that starts the server. The documentation names a setup script as a use of [`claude plugin install`](https://code.claude.com/docs/en/discover-plugins.md#install-from-your-shell).

| Checked in a real cloud session, 31 December 2026 | Result |
|---|---|
| **First way:** a server added with `claude mcp add --scope user` | The tool was not there. The list of servers at the start did not name it. Why is not known. |
| **Second way:** the plugin | Connected at the start. Two calls of the tool, one of them after a second repository was attached, answered "Stored.". No question to a person. |
| A plain command in place of the tool | It worked too, but it is further from what Kiblet does. It is the reserve. |

Both checks were started by another session and do not count. In that session the agent had to look up the tool before it could call it, because Claude Code loads such tools only when they are needed. In part A this was so in some sessions. It can lower the number, and it would be the same for Kiblet.

**Lesson:** the first way had worked in all my tests with `claude -p` in a container. Such a test is only a rehearsal.

**Not used:** marking folders as trusted from a script, because it switches off a protection that a person should decide on; and `.mcp.json` in the projects, because it does not load in sessions with several repositories.

## In short

1. The owner makes one new personal environment in Claude Code, only for the trial. It adds the small server and its text to each session that starts in it.
2. Two short try-outs with made-up content show whether that works. They do not count.
3. The owner works as always and starts new conversations in that environment.
4. One session of the owner collects the conversations. Two AI readers mark them. The owner has the last word on every correction.
5. Only numbers go to the pull request. The owner archives the environment.

No repository changes, and no key or address on the internet is needed.

## What changes, exactly

| Where | Change |
|---|---|
| New personal environment | Same network, variables and setup script as the environment the owner uses now. At the **end** of the setup script come the lines of [setup-script.sh](trial/setup-script.sh). `raw.githubusercontent.com` must be an allowed host. If the normal environment has network secrets, the owner enters them again. |
| Environment that the owner uses now | nothing |
| The two private projects | nothing |
| Kiblet | nothing outside this folder |

The lines load a few small files of this trial from a fixed commit, check their sums, bring in the tool, and write the text into the user's `CLAUDE.md` on the machine of the session. If a step fails or hangs, the session starts all the same, without the trial. This was tested in a container: a normal run, a second run, a download that hangs, and a changed file.

**Why an environment, and not the projects:** the owner's long sessions have several repositories. [By the documentation](https://code.claude.com/docs/en/cloud-environments), a server from a project's `.mcp.json` then does not load.

**Why a separate environment:** a setup script runs for every session of its environment, so also for work on public projects and for sessions without a person. In a separate one the owner chooses which conversations are in the trial, and the end is one click. The cost: the owner must pick it for each new conversation, and a later change to the normal environment must be made twice. Sessions that a trial session starts get the same environment by default, so they have the tool too. They do not count.

## What is known, and what only the try-out shows

| Question | State |
|---|---|
| Is a user's `CLAUDE.md` from a setup script loaded? | Yes, by the documentation and in a real cloud session |
| Is the server of the plugin loaded? | Yes, in real cloud sessions: with one repository, after a second one was attached, and with two from the start |
| May the agent call the tool without a question? | In the mode "auto" yes, in a real cloud session too. In modes that ask, no. |
| Can another session read the conversation with all reports? | Yes. The script read all 10 pages of the session that wrote this, and took no message of a tool, helper or other session for a typed one. |
| How is a message marked that the owner typed? | In the list of events it names the app that the owner typed in (`client_platform`) and no other sender (`inbound_origin`). Seen for messages from the web app, in two conversations, also for one typed while the agent worked. A suggested answer that the owner presses looks the same as a typed one. Only such messages count, with refusals and answers to question forms. The first version of the script waited for the sender `human`, which this list does not give, and would have counted nothing. The try-out showed it. An own answer to a question form came as a normal message, next to a note of the app that the script leaves out. A chosen option: **not seen yet**, only planted in a test. |
| Does the server stay after a pause, a rebuilt machine or an added repository? | After a pause of two hours, and after `/compact`: yes. A new conversation that starts from the saved copy of the machine: yes. After a night: yes. A machine that was surely rebuilt: **not seen** |

**The try-out** has two new conversations in the trial environment, on several repositories without private content, in the mode "auto". The second one starts after the first, because only then does it start from the saved copy of the machine, like most later ones.

1. In the first, the owner gives a small task and corrects it: in a normal message, while the agent works, and as an answer to a question form. Once the owner presses a button. Then the agent adds a repository, starts one helper and one other session that sends a message back. The owner types `/compact`, corrects once more, waits until the next day, and corrects a last time.
2. In the second, one task and one correction.

The owner writes down what they typed and pressed. A separate session, which is not used for the count, reads both by [these steps](trial/part-b-tryout.md), and says "passed" or "not passed":

- the server was connected from the first turn to the last, in both,
- the script found exactly the messages that the owner typed,
- each report is there with its full text, and no question appeared.

Not passed means that part B does not start. The set-up is changed and tried again, or the owner hears that it does not work. Refusing a tool is not tried, because the mode "auto" does not ask. A pause of one day does not prove that a rebuilt machine keeps the server; the script therefore leaves out each turn without it.

## Result of the try-outs

**Passed**, 31 December 2026 and 1 January 2027. They had made-up content and do not count.

| | |
|---|---|
| Server | connected at the start of each turn in both conversations, also after an added repository, `/compact` and a night |
| Messages that the owner typed | the script finds 22, and the events hold 22 and one `/compact` |
| Corrections | 8 of 8 reported, each with its full text. The owner says that the other messages were no corrections |
| Wrong reports | none. One approval was reported, rightly |
| Permission | the mode "auto" accepted all 9 calls by itself, and the owner saw no question |

**What they do not show.** How well agents report in real work: most of the corrections were short, clear sentences that the owner was given. A correction typed in the middle of work, a chosen option in a question form, and a message from the phone or desktop app did not come up.

**What was done otherwise.** The owner did not write a list of their messages, so the script was compared with the events instead. This cannot find a message that is missing in the events. The try-outs ran on the two projects of the trial, not on public repositories. The session that wrote the script read them, and not a separate one.

**What they were good for.** The counting script had six faults that the made-up tests had not shown. The worst two: it would have found no typed message at all, and it skipped big pages without a word. All are repaired, each with a planted test.

## What the owner does during part B

- Write down the begin. Start each conversation on the two projects in the trial environment, in the mode "auto". Where possible, do not add a public repository to it.
- Work as always. Do not remind the agent to report.
- On the first day and then once a week, ask a session outside the trial for the "check of the server" in [part-b-count.md](trial/part-b-count.md). A failed set-up shows no message in the conversation, and it can stay for about two days, because the machine is saved after the setup.

## Which conversations and turns count

- A conversation counts if the owner started it in the trial environment, after the begin, on at least one of the two private projects. Then all its turns count, also about another repository in it.
- Sessions that another session or a schedule started do not count.
- **The unit is the turn:** one message that the owner typed, until the next one. A message with two corrections is one.
- Messages from other sessions, helpers, tools and notifications are not the owner's. They are never a turn. A report about one is a wrong report.
- A turn in which the server was not connected is left out and named. A turn that the agent has not answered yet is left out.

## Where the private text is

| What | Where |
|---|---|
| The conversations | where they are now: in the owner's Claude account |
| A report | in its conversation, and in a file on the machine of that session, which is lost with it |
| The copies for the readers, and the marks | on the machine of the session that counts, and in its conversation |
| Numbers only | the pull request, after the owner has seen them |

The session that counts starts **without a repository**, in the owner's normal environment, so it has nowhere to push. Its helpers and readers work inside it. Its conversation holds private text: the owner does not share it, and deletes it when the numbers are accepted. The owner starts it with this message:

> Count part B of the Kiblet trial. Begin: 2027-01-01T18:14:31Z. Trial environment: `<name>`. Projects: `<two names>`. Load `part-b-count.md` from the folder `kitty-specs/kiblet-correction-trial-01MB4S4P/trial` of the public repository Ocelle-HQ/kiblet at the commit `6c76249c1886741e569688df65903ba36253a277`, and follow it exactly.

**The risk that remains:** an agent in the trial could quote a report in a commit, issue or pull request of a public repository. Once a week the orchestrator of the programme searches the public repositories for `kiblet-trial` and `report_correction`. A quote without these words is not found that way.

## Reading and scoring

1. Two AI readers, one sonnet and one opus, mark every turn by [the same rules](trial/part-b-readers.md). Each works alone. They see the message and the end of what the agent said before it, but not the answer after it. Lines that speak of corrections or reports are taken out. A line like "I wrote that down" can still slip through.
2. The owner decides every turn that a reader marked or doubted, or that has a report. The list does not say which. If the owner saw only the doubtful turns, those would be mostly the missed ones, and each one struck would make the result look better.
3. The owner also reads their own messages of all other turns, without the agent's answers. AI readers can miss the same soft corrections as the agent.
4. If the words of a report do not clearly fit the message it came after, the owner says which message it is about, after all marks are fixed.

Points 2 and 3 are more than "the doubtful cases". The owner agreed to them. What it costs:

| Owner's messages for each correction | Messages for 30 corrections | Of these in the short list, only the owner's own words | Time for that at 5 to 10 seconds each |
|---|---|---|---|
| 5 | 150 | about 120 | 10 to 20 minutes |
| 10 | 300 | about 270 | 23 to 45 minutes |
| 20 | 600 | about 570 | 48 to 95 minutes |

To this come the 30 to 50 turns with context, at perhaps half a minute each: 15 to 25 minutes. This is arithmetic, not a measurement: how often the owner corrects is not known.

**The numbers for the limits:**

- *Reported* = turns with a correction that have a report of the kind "correction", divided by all turns with a correction. A report that comes in a later turn counts, and so does a call that was refused, because the agent did report. Both are also given apart.
- *Wrong* = reports of the kind "correction" about anything else, divided by all reports of that kind.
- Approvals are counted too, but have no limit.

**Also given:** the range for each number, the result for each conversation, and before and after the first compaction (when a long conversation is shortened). Turns of one conversation hang together, so with few long conversations the real range is wider than the printed one. If the result changes without the biggest conversation, it is called not firm. With fewer than 25 corrections it is called too few to decide. With 21 of 30, the range alone is 52 to 83%.

## When it ends

- Part B ends when a reading finds about 30 corrections. Before that, nobody looks at the reports or the share.
- If there are not enough after four weeks, the owner decides whether to go on. Keep the conversations until the count is done; some accounts keep them only 30 days.
- The owner can stop at any time by choosing the normal environment again.

**To remove it:**

1. Look whether a scheduled task uses the trial environment, and delete its network secrets if it has any. Then archive it. By the documentation, running sessions go on, so end them, or let them run `claude plugin uninstall kiblet-trial` and take the line with `kiblet-trial` out of `/root/.claude/CLAUDE.md`.
2. Delete the sessions that checked, tried out and counted.
3. The code in `trial` leaves this pull request; the report and the numbers stay.

If the result is "change the text once and repeat", the new text gets a new commit and new sums in the setup script. Only conversations that start after that count, and the counting begins at zero.
