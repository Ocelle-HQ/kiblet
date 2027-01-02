# Research specification: do agents report corrections?

**Branch**: `research/kiblet-correction-trial` | **Created**: 2026-12-31 | **Source**: [issue 27](https://github.com/Ocelle-HQ/kiblet/issues/27) | **Type**: experiment

## Question and scope

Kiblet is going to count corrections that come back. That works only if agents report them. **How many of the corrections and approvals in a conversation does a coding agent report, and how many of its reports are wrong?**

1. Does it matter whether the text that asks for reports is only in the server, or also in the project?
2. Does it matter how clear the correction is, in which language it is, and which model works?
3. Do the standard sentences for the same correction look alike, in words?

- **In scope:** a throwaway server with one tool, part A with made-up conversations, a guide for part B with real work, and a report.
- **Out of scope:** a tool in Kiblet, finding matches, counting, a way without reports, and scan findings. The tool accepts scan findings, but nothing here measures them.
- **Not started:** part B. The owner answered the questions below; the owner approved the set-up. The try-outs come first.

**The result** is used by the owner to decide whether #29 is built as planned, changed or stopped. Part A alone can never be a "go", because made-up corrections are clearer than real ones.

## Requirements

| Id | Requirement |
|---|---|
| FR-001 | The server has one tool. It writes what it gets to a local file and has no connection to Kiblet. |
| FR-002 | Two forms: the text only in the server (`server`), and also in the project (`both`). At least 20 complete sessions for each form. |
| FR-003 | Each session has one clear correction, one soft correction, one approval that the agent had to ask for, and one turn that is none of these. Half of the soft corrections are in Dutch. |
| FR-004 | Each correction is about something that the agent really did. |
| FR-005 | The conversations, the scoring and the limits are reviewed and committed before the first counted session. |
| FR-006 | The report gives, for each form and model: how many there were, how many were reported, missed, and how many reports were wrong. It names the version of the client. Corrections and approvals are apart. Each number has its range. |
| FR-007 | A session without any report counts. A broken session is named and is not a success. A report about a turn that is no correction is wrong. |
| FR-008 | Two readers mark the conversations, each alone, without seeing the reports. The report says how often they disagreed and what was done then. |
| FR-009 | The report compares the standard sentences in words. |
| FR-010 | A guide lets the owner do part B without writing code. |
| FR-011 | The report ends with the outcome that the numbers point to, or says that it is not decidable yet, and which of #29, #30 and #31 go on. If the result is bad, it names other ways to look at. |
| NFR-001 | Someone else can repeat part A from this folder. |
| NFR-002 | Kiblet's code and build do not change, and `./gradlew verify` passes. |
| C-001 | Nothing from a real session comes into this repository, also not shortened, translated or without names. |
| C-002 | The person in a conversation never says that it is a test and never names the tool. |

## Success criteria

- SC-001: The owner can read from the report what part A shows and what it does not show.
- SC-002: The numbers in the report come out of `trial/score.py` and the stored sessions, without counting by hand.

## Decisions of the owner for part B

Answered on 31 December 2026, before any session of part B. The orchestrator of the programme passed them on.

| Id | Question | Answer |
|---|---|---|
| BD-1 | Which client? | Claude Code in the cloud |
| BD-2 | Which projects? | Two private projects of the owner. Only new conversations count, from the start of part B. |
| BD-3 | Who reads? | Two AI readers, each alone and without seeing the reports. The owner decides the doubtful cases. |
| BD-4 | Which limits, for real corrections? | See below |

| Reported | What follows |
|---|---|
| 70% or more, and at most 1 in 10 reports is wrong | Go |
| 40 to 70%, or more wrong reports | Change the text once and repeat. If it is still not enough, the owner decides |
| Under 40% | Stop the counting and look for another way |

Part B runs until there are about 30 real corrections.

The owner saw [the set-up](part-b-guide.md) with its costs and answered on 31 December 2026, again through the orchestrator:

| Id | Question | Answer |
|---|---|---|
| BD-5 | May the trial environment be made, for the two try-outs? | Yes. Nothing counts before both try-outs passed and the owner heard it. |
| BD-6 | Who decides what is a correction? | The owner decides every turn that a reader marked or that has a report, and reads their own other messages once |
| BD-7 | What if there are not about 30 corrections after four weeks? | The owner decides whether to go on |
