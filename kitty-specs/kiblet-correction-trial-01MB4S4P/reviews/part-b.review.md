# Review of the design of part B

One reviewer (opus, read only) attacked the design and ran the script with planted events, on 31 December 2026, before anything was switched on. 15 findings, all accepted.

| Finding | What changed |
|---|---|
| The owner judged again only the missed corrections. Planted: 19 of 30 became 19 of 26, a "go" | the owner decides every turn with a mark or a report |
| A failed set-up can be saved and stay silent for days | a check of the server on the first day and each week; a second try-out conversation |
| A download that hangs stops each session start | time limits, tested |
| Readers could see that something was reported | the answer after the message is not shown, and more lines are taken out |
| The try-out could be counted | the script takes only the named conversations; another session reads the try-out |
| A late report in other words counted twice against the agent | the owner places each report that does not clearly fit |
| It was not said whether a refused call counts | it counts, and the number is given |
| Corrections in a question form were lost | they are turns now, and in the try-out |
| "Go" was possible with one correction | "too few" under 25, and "not firm" in the same line |
| A server that never came up counted as misses | such turns are left out and named |
| The try-out left out what long sessions do | compaction, a pause, a helper and another session are in it |
| Network secrets and scheduled tasks were forgotten | in the set-up and in the removal |
| Nobody could start the count without asking | a ready message |
| The search for leaks came late and was narrow | each week, by a named role; what it cannot find is said |
| The session that counts could see reports | helpers fetch all pages |

**Found while repairing:** a warning text for a failed set-up did not appear, so the check of the server replaces it. Later it turned out that the test itself was at fault: in those sessions the user's `CLAUDE.md` was not loaded at all. So it is not known whether such a warning would work. And real pages of a session showed that an error text with the words "the user said:" was taken for a typed message; that is repaired and planted. The repairs were tested, but not reviewed a second time.

**What the review and I both missed:** the set-up was tested only with `claude -p` in a container. A real cloud session did not load the server.
