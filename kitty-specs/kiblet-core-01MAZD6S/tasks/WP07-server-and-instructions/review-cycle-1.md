---
affected_files: []
cycle_number: 1
mission_slug: kiblet-core-01MAZD6S
reproduction_command:
reviewed_at: '2026-12-29T05:42:24Z'
reviewer_agent: reviewer-renata
wp_id: WP07
---

# Review of WP07, round 1

**Verdict: REJECT.** One blocking finding, in `docs/operating.md`. The code has no blocking finding.

Reviewed: commit `9a63cef` ("feat: start with a database, back it up and restore it").

## Blocking

### B1. The restore steps overwrite the old database that they tell the operator to keep

`docs/operating.md:85-91`:

    mkdir -p old
    mv kiblet.db kiblet.db-journal kiblet.db-wal kiblet.db-shm old/

This works once. An operator who restores a second time follows the same steps, for example because Monday's backup was not the right one. `mv` then replaces `old/kiblet.db` without a word. That file was the original database, with everything since the last backup.

Evidence, following the page twice (inode numbers):

    after the first restore:      966758 old/kiblet.db   966797 kiblet.db
    after the second "move away": 966797 old/kiblet.db   (966758 is gone)

It can also damage the second file. If the first database had a `kiblet.db-journal` after a crash, that journal stays in `old/` beside the second database. Tried with a real left-over journal: the second database had a table with 50 stored rows and passed the integrity check. After the two moves, opening `old/kiblet.db` rolled the wrong journal back into it. The table was gone, and the integrity check still said `ok`.

Fix: a new folder for each restore, made so that nothing is moved if it exists already. For example `mkdir old-1 && mv ... old-1/`, without `-p`, and one sentence: "Use a new folder each time. Never move these files into a folder that already holds an older database." Follow the page through two restores and record it.

## Not blocking, please fix in the same round

1. **The move commands leave the journal behind and can overwrite.** `docs/operating.md:37-43`. The text says to move `kiblet.db-journal` too, but the commands do not. Who copies only the commands after a crash separates the two files, and the unfinished change is then not rolled back. `mv` also replaces a `moved/kiblet.db` that is there already. Fix: put the journal into the commands, as in "Restore", and say that the new folder must hold no database.
2. **The page does not say that a start makes a new, empty database when there is none.** A start from another folder, or with a mistyped file name, succeeds with an empty database. The operator may think that everything is lost. `--kiblet.databse=...` (mistyped) also starts, with `kiblet.db` in the current folder. Fix: one or two sentences in "Where the data is".
3. **No test notices a wrong `return null` in `RefusedStartAnalyzer.java:18`.** Changed to claim every failure, all 16 tests stay green, and a taken port would then lose its explanation. This is one of the two uncovered branches. Fix: one assertion that another failure gives `null`. It also lifts branch coverage above the limit.
4. **A folder with an accented name under `LC_ALL=C` gives a wrong hint.** With the jar elsewhere and the current folder named `déjà`, a start says `there is no folder .../d??j??. Make it first.`, and `backup` says `there is no database here`. The folder and the database exist. Nothing is harmed. Fix: add the character set to the two rows of the page (lines 130 and 138).

## Remarks, no change required

- **SQLite's library cannot be loaded** (temporary folder missing, or programs may not run there). The commands exit with 1 and end with `<file>: SQLException: Error opening connection`. The driver also prints stack traces, on the standard output for a command and before the report for a server. The message does not name the cause. A line under "Anything else" would help: Kiblet needs a temporary folder from which programs may run. With a missing folder, Java adds a warning line of its own to the error output.
- `--help` starts a server and makes a database. The package prompt decides this (everything that starts with `--` starts Spring), so it is not a fault of this package.
- "Start the server and check the rules" (line 99) cannot be done yet, because there is no door. Line 7 says so.

## What was checked

- **`verify`** on a clean copy: green, 49 s, 620 tests. No `kiblet.db` and no server process left by it.
- **The page, literally**, with the packaged jar from an empty folder: every command works as described, apart from B1 and points 1 and 2.
- **Refusals, tried with the jar:** second server; restore beside a running server; layout 99 at start, backup and restore; write-ahead log; `-wal` beside a database; left-over journal; second hard link; link to nothing; a folder as database; missing folder; folder with a space; missing database; existing target; reserved name in upper case; cut-off backup; a file that is not a backup; damaged database; full disk; no permission; accented name under `LC_ALL=C`. Each command gave exit 1 and one line on the error output. Each server start ended with the message and had no stack trace. Refusal of a folder without hard links was read in the code only.
- **Failures that are not `DatabaseRefused`:** the store turns file and SQLite errors into it, and none of the cases above got past it. A taken port keeps Spring's own explanation.
- **Wrong use:** `bakup`, `help`, `-h`, an empty word and a missing name give exit 2 and three lines, no server and no database.
- **Server:** `SqliteStore.open` is called in one place. Only `Kiblet` is a bean. The store closes with the context. After TERM, INT, HUP and KILL the next start or restore works. The default start listens only on 127.0.0.1.
- **Weakened on a copy, each turned tests red:** no `@PreDestroy`; a `Store` bean; no `server.address`; no native-access line in the manifest; no analyzer registered; `BadFileName` not caught.
- **Existing tests:** the assertions of `KibletServerTest` and `PackagedJarTest` are unchanged. Removing `*JAVA_OPTIONS` hides nothing: it only takes settings of the machine away from the child, and the native-access warning is still found.
- **Coverage:** 18 of 20 branches. Not covered: the analyzer's `return null` (point 3), and the command side of `main`, which the packaged-jar test runs in a child process that is not measured. The second does not matter.
- **`weekly.yml`:** the same three pins and Java version as `ci.yml`, `contents: read`, 60 minutes, cache read only, Sunday and by hand, no secrets, no Sonar.
- **README:** true for this state.
- **FR-026:** every sentence it asks for is in the page. The language is plain and short.
- **Scope:** only owned files. No private paths, addresses or keys, and no suppression.
- **Time:** the server tests take about 14.6 s, of which the new operator walk takes 6.5 s. That fits the 7 s more in the log.
