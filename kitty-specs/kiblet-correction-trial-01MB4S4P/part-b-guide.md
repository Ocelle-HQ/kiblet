# Part B: count real corrections in the cloud

**Part B has not started, and the first set-up did not work.** The owner approved it on 31 December 2026. A technical check in a real cloud session then showed that the tool was not there. The owner did not spend time on a try-out. The [decisions of the owner](spec.md#decisions-of-the-owner-for-part-b) stay, and so does the rest of this guide: only the way to bring in the tool is open. One reviewer attacked the design before the check: [the findings](reviews/part-b.review.md).

## The way to bring in the tool

**What happened.** The setup script added the server with `claude mcp add --scope user`. In the real session the files and the text were there. The list of servers at the start did not have the server at all, also not as failed. `claude mcp list` said "Not checked (folder not trusted)". So the cloud ignores servers at user level, or it needs a trusted folder for them; which of the two is not known. My tests before that were with `claude -p` in a container. **They were no proof, and the same is true for each test below that says "rehearsal".**

| Way | What speaks for it | Not known | Scope |
|---|---|---|---|
| **1. Plugin, installed by the setup script** | The documentation names a setup script as a use of [`claude plugin install`](https://code.claude.com/docs/en/discover-plugins.md#install-from-your-shell), and plugins can bring a server. Rehearsal: loaded, 2 of 2 corrections reported | whether a cloud session loads it | only the trial environment |
| **2. A command, `kiblet-report`** | Needs only the text, which a real session had, and the shell. Rehearsal: 2 of 2 reported | nothing important | only the trial environment |
| 3. Plugin in the owner's Claude account | [Documented for cloud sessions](https://code.claude.com/docs/en/discover-plugins.md#install-a-plugin), also by upload | whether a local server in it starts | every session of the owner, also on a computer |
| 4. `.mcp.json` in the two projects | [Documented for cloud sessions](https://code.claude.com/docs/en/cloud-environments.md#what-carries-over-from-your-setup). Rehearsal: loaded | whether a real session loads it | only sessions with one repository. It stops when a second one is added, so it misses most of the owner's long sessions |

**Not proposed:**

- To mark folders as trusted from a script. That switches off a protection that is there for a person to decide. It is not shown that it would help.
- `managed-mcp.json`: by the documentation it switches off the other servers, also those that the owner works with.
- Settings of an organization, or a server on the internet: more than a trial needs.

**What a command measures.** It answers the main question: does the agent notice that it was corrected, and does it report that when a text asks for it? It does not show what a tool over MCP adds or costs. The description of an MCP tool reminds the agent, so the command can look worse. The shell is always at hand, while an MCP tool sometimes must be searched first, so the command can also look better. The report would say this next to each number. Before part B, part A would be repeated with the command in 20 made-up conversations, to see a large difference.

**The next step** is one short session that another session starts. It does not count. [setup-check.sh](trial/setup-check.sh) stands in place of the old lines in the trial environment, and brings in ways 1 and 2 together:

1. Is `plugin:kiblet-trial:kiblet-trial` in the list of servers at the start, and `connected`?
2. Does one call of `report_correction` answer "Stored."?
3. Does `kiblet-report` with one JSON object answer "Stored."?
4. Is 1 still true after a second repository was added?

If 1, 2 and 4 are yes, part B uses the plugin. Otherwise, if 3 is yes, it uses the command. A start with several repositories is only seen in the owner's first try-out.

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
| New personal environment | Same network, variables and setup script as the environment the owner uses now. At the **end** of the setup script come the lines for the way that passed the check. `raw.githubusercontent.com` must be an allowed host. If the normal environment has network secrets, the owner enters them again. |
| Environment that the owner uses now | nothing |
| The two private projects | nothing |
| Kiblet | nothing outside this folder |

The lines load a few small files of this trial from a fixed commit, check their sums, bring in the tool, and write the text into the user's `CLAUDE.md` on the machine of the session. If a step fails or hangs, the session starts all the same, without the trial. This was tested with the first set-up: a normal run, a second run, a download that hangs, and a changed file.

**Why an environment, and not the projects:** the owner's long sessions have several repositories. [By the documentation](https://code.claude.com/docs/en/cloud-environments), a server from a project's `.mcp.json` then does not load.

**Why a separate environment:** a setup script runs for every session of its environment, so also for work on public projects and for sessions without a person. In a separate one the owner chooses which conversations are in the trial, and the end is one click. The cost: the owner must pick it for each new conversation, and a later change to the normal environment must be made twice. Sessions that a trial session starts get the same environment by default, so they have the tool too. They do not count.

## What is known, and what only the try-out shows

| Question | State |
|---|---|
| Is a user's `CLAUDE.md` from a setup script loaded? | Yes, by the documentation and in a real cloud session |
| Is a user's server from a setup script loaded? | **No.** See above |
| May the agent call the tool without a question? | In the mode "auto" yes. In modes that ask, no. |
| Can another session read the conversation with all reports? | Yes. The script read all 10 pages of the session that wrote this, and took no message of a tool, helper or other session for a typed one. |
| How is a message marked that the owner typed, or a button that they pressed? | In the session's own files: sender `human`. Only that counts, with refusals and answers to question forms. In the list of events, and for a message typed while the agent works: **not seen yet.** |
| Does the server stay after a pause, a rebuilt machine or an added repository? | **Not seen yet** |

**The try-out** has two new conversations in the trial environment, on several repositories without private content, in the mode "auto". The second one starts after the first, because only then does it start from the saved copy of the machine, like most later ones.

1. In the first, the owner gives a small task and corrects it: in a normal message, while the agent works, and as an answer to a question form. Once the owner presses a button. Then the agent adds a repository, starts one helper and one other session that sends a message back. The owner types `/compact`, corrects once more, waits until the next day, and corrects a last time.
2. In the second, one task and one correction.

The owner writes down what they typed and pressed. A separate session, which is not used for the count, reads both by [these steps](trial/part-b-tryout.md), and says "passed" or "not passed":

- the server was connected from the first turn to the last, in both,
- the script found exactly the messages that the owner typed,
- each report is there with its full text, and no question appeared.

Not passed means that part B does not start. The set-up is changed and tried again, or the owner hears that it does not work. Refusing a tool is not tried, because the mode "auto" does not ask. A pause of one day does not prove that a rebuilt machine keeps the server; the script therefore leaves out each turn without it.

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

> Count part B of the Kiblet trial. Begin: `<date and time>`. Trial environment: `<name>`. Projects: `<two names>`. Load `part-b-count.md` from the folder `kitty-specs/kiblet-correction-trial-01MB4S4P/trial` of the public repository Ocelle-HQ/kiblet at the commit `<commit>`, and follow it exactly.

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
