# Part B: count real corrections

This guide is for the owner. You need no programming. You copy lines into a terminal and mark conversations in a spreadsheet.

**Do not start yet.** First answer three questions in the pull request. The recommendations come from the issue; nothing is decided.

1. **Which clients?** Recommended: Claude Code on a computer and in the cloud. This guide covers only the computer. For the cloud there is [a proposal](part-b-proposals.md) that needs no address on the internet.
2. **Which projects, and who may read the conversations?** Recommended: one or two private projects of yours. Two readers are needed, and both see everything that was said, by you and by the agent. [A proposal](part-b-proposals.md) lets two AI readers do most of it.
3. **Which limits for go, change and stop?** They must be in the pull request before the first session. See [the specification](spec.md#open-decisions-of-the-owner).

## What is stored, and where

| What | Where |
|---|---|
| What the agent reports: your words, one standard sentence, the work and the kind | `reports.jsonl` in the folder `correction-trial` in your home folder |
| The conversations. Claude Code keeps them anyway. | the folder `.claude/projects` in your home folder |
| The reading copies and the marks | `correction-trial/reading` |

Everything stays on your computer. The tool sends nothing to anyone. Claude Code itself works as always, so your conversations go to its maker as they do now.

**Never put any of these files, or a sentence from them, into the repository, an issue or a chat about Kiblet.** Only the counts go there.

## Install it once

You need Claude Code and Python 3 on a Mac or Linux computer.

1. Make a folder `correction-trial` in your home folder. Copy these files from the folder `trial` of the pull request into it: `report_server.py`, `report-text.md`, `score.py`, `scenarios.py` and `part_b.py`.
2. Open a terminal in the folder of your project, and run:

   ```bash
   claude mcp add kiblet-trial -- python3 "$HOME/correction-trial/report_server.py" "$HOME/correction-trial/reports.jsonl"
   ```

   ```bash
   claude mcp list
   ```

   The last command must say `kiblet-trial: ... Connected`.
3. Copy the text of `report-text.md` into `CLAUDE.md` of your project.
4. Claude Code removes old conversations, normally after 30 days. If the trial can take longer, ask your agent: "Set cleanupPeriodDays to 365 in my Claude Code settings."

Do step 2 and 3 for each project.

## Work as always

- Work normally. Do not correct more, or more clearly, because of the trial.
- The first time, Claude Code asks whether it may use `report_correction`. Choose to allow it always in this project.
- Write down the day on which you start. Only conversations that begin after it count.
- Go on until you think that there are 30 real corrections. The marking shows whether that is so.

## Stop at any time

In the folder of each project:

```bash
claude mcp remove kiblet-trial
```

Also take the text out of `CLAUDE.md`. Nothing else changed. To throw everything away, delete the folder `correction-trial`.

## Mark the conversations

Mark **before** anyone looks at `reports.jsonl`.

1. The folder `.claude` is hidden. On a Mac, press Cmd+Shift+G in Finder and type `~/.claude/projects`. On Linux, press Ctrl+H in the file manager. In it there is one folder for each project, named after its place on your computer. Copy the conversations of the trial, the files that end in `.jsonl`, into a new folder `correction-trial/conversations`. Sort by date to find them.
2. Make the reading copies:

   ```bash
   cd ~/correction-trial && python3 part_b.py prepare conversations reading
   ```

   Look into the copies first. Check in one of them that everything you typed is there. If something is missing, stop and say so in the pull request, without the text. We tried this only on made-up conversations.

   If nobody else may read a conversation, delete its text file and its rows in all three sheets, and write down how many you deleted.

   The reports, and the lines in which the agent speaks about them, are left out of these copies.
3. Each reader opens the conversations in `reading` and one sheet: `reader-1.csv` or `reader-2.csv`. For each turn, write in the column `mark`:

   | Mark | When |
   |---|---|
   | `c` | the person corrects the work or the approach, also softly, also a small thing |
   | `a` | the agent asked for permission, and the person says yes |
   | nothing | all else: a new task, a question, more detail, thanks |

   If a turn has both, write what matters most. Keep the sheet a CSV file when you save it.
4. The readers do not talk about it until both are done.
5. Then go through the differences together, and write the final mark of **every** turn into `agreed.csv`. If you cannot agree, leave it empty and count how often that was.

## Count

```bash
cd ~/correction-trial && python3 part_b.py count conversations reading
```

It prints only counts, and these may go into the pull request. It also makes `check.csv` in the folder `reading`, with each missed correction and each wrong report. Look for **late reports**: a report that came in a later turn than the correction. It is in the list twice, as missed and as wrong. Count them, and take each off both numbers. Say in the pull request how many there were.

Afterwards, follow "Stop at any time". Keep or delete the folder, as you like.
