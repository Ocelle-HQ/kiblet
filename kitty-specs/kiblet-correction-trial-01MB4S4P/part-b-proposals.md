# Two proposals for part B

**Nothing here is decided.** The owner chooses. The [guide](part-b-guide.md) covers Claude Code on a computer. These proposals are for an owner who works mostly in Claude Code in the cloud.

## 1. The cloud, without an address on the internet

The same small server runs inside each cloud session. Its file is lost with the session, but that does not matter: each report also stands in the conversation, and the count comes from there.

**What the owner does**

1. Choose a private project. In a cloud session of that project, ask the agent to add the trial with one pull request, and merge it. It adds:
   - `report_server.py` and `report-text.md` in a folder `kiblet-reports`,
   - the text of `report-text.md` in `CLAUDE.md`,
   - this file `.mcp.json`, or this entry in it:

     ```json
     {"mcpServers": {"kiblet-reports": {"command": "python3", "args": ["kiblet-reports/report_server.py", "/tmp/kiblet-reports.jsonl"]}}}
     ```

2. Work as always, in sessions with the permission mode "auto".
3. At the end, start one cloud session and ask it to collect, mark and count. The message for that is written when the owner chooses this way.

To stop, undo the pull request. No environment, key or network setting changes.

**What was tried, in a cloud container with Claude Code 2.1.358**

| Question | Result |
|---|---|
| Does the server start from `.mcp.json`? | Yes, without a question |
| May the agent call the tool? | In "auto" yes, without a question. In the modes that ask, the owner must allow it. An "allow" rule in the repository does not help. |
| Does a refused call count? | It can: its whole text is still in the conversation |
| Can a later session read the conversations? | Yes, with its tool `list_events`. A script found the messages and each call with its full text. |

**What was not tried:** a new cloud session of a private project from start to end, and a message typed by a person in the list of events. So the first session of part B is a try-out and does not count.

**Limits**

- [By the documentation](https://code.claude.com/docs/en/cloud-environments), the server starts only in sessions that began with one repository and got no other. Threads of a project in Claude do not load it. Such sessions have no tool, so they are left out and named.
- The session that counts reads the private conversations. It runs in the owner's own account, and only its counts leave it.
- Do not delete the sessions before the count.
- `part_b.py` cannot read the list of events yet. That is a small addition, made only if the owner chooses this way.

**Recommendation:** this way, if the owner works mostly in the cloud.

## 2. Two AI readers, and the owner for the doubtful cases

Two separate AI readers, one sonnet and one opus, mark each conversation without seeing the reports. The owner then decides:

- every turn in which the two readers differ,
- every turn in which the readers and the reports do not fit. The list does not say which of them saw something,
- a check of the turns that nobody marked.

**What it saves:** no second person needs to read private conversations, and the owner does not mark every turn.

**What it costs in trust**

- **The readers can miss the same things as the agent.** They are the same kind of model. A soft correction that all of them miss is never counted, so the share of reported corrections looks too good. This is the main cost, and it pushes toward "go".
- **That two AI readers agree proves little.** In part A they agreed on all 300 turns, but those sentences were made to be clear.
- **A small sample does not repair it.** If the owner checks 30 unmarked turns and finds nothing, up to 11% of all unmarked turns can still be corrections. With 300 such turns that is up to 34, more than the 30 corrections that the trial counts. With 100 checked turns it is up to 4%.

**A better check than a sample:** the owner reads only their own messages of all unmarked turns, one after the other, without the answers of the agent. They know best when they were correcting. The report then says how many corrections the AI readers had missed.

**Recommendation:** AI readers with this full check of the owner's own messages, not with a small sample. If the owner wants only a sample, take at least 100 turns, and the report names the result a weaker one.
