---
affected_files: []
cycle_number: 1
mission_slug: kiblet-core-01MAZD6S
reproduction_command:
reviewed_at: '2026-12-29T03:13:35Z'
reviewer_agent: reviewer-renata
wp_id: WP04
---

# Review of WP04, round 1: the SQLite store

**Verdict: REJECT.** Two blocking findings. Each needs about one line of code and one small test. Everything else that was attacked held.

Reviewed: commit `2950e6c`. Checked on a copy; the lane was not changed. Paths below are in `kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/`, unless they name a test.

## Blocking

### B-1. A view used from another thread can store an act of a change that was refused

`SqliteStore.java:203-222` (`Transaction.run`). `over` is an ordinary field that is only looked at when a view method starts. If another thread is past that look when the call ends, its statements run after `ROLLBACK`, with no transaction open. SQLite then stores each of them alone.

- Evidence: a function starts a thread that adds acts through the view, and then throws. In 80 of 400 rounds the change was reported as failed, and the history was longer afterwards. This breaks sentence 1 of store-port.md and the objective "whole changes or none". The history cannot be corrected later.
- The planned core does not do this, so it needs a mistake in a later caller. The port does not forbid it, though, and the store says nothing.
- Fix: a transaction remembers the thread that made it, and `run` throws `IllegalStateException` for any other thread. With this change the same probe gave 0 of 400. No `volatile` is needed then.
- Tests: a view used from another thread during its call; and a view kept from a change that **threw**. The second is not tested today: with `over = true` only on the normal path, all 79 tests stay green, although a kept view then writes without a transaction. `aViewCannotBeUsedAfterItsCall` covers only a change that returned.

### B-2. Kiblet does not start under some system languages

`Layout.java:23`. `"%04d-...".formatted(i + 1)` uses the default language of the system. Some languages write other digits, so `0001-rules.sql` does not match.

- Evidence: with `-Duser.language` and `-Duser.country` set to `ar EG`, `fa IR`, `mr IN` or `bn BD`, `SqliteStore.open` throws `IllegalArgumentException: layout files are named 0001-name.sql, ...: [0001-rules.sql]`. That is also not a `DatabaseRefused`, and the message sends the operator the wrong way. `de DE` and `th TH` work.
- Fix: `String.format(Locale.ROOT, ...)`. Tried: starts under `fa IR`. Test: make a `Layout` with the default language changed, and set it back afterwards.

## Not blocking

1. **References between tables are not tested.** Removing `REFERENCES` from `effect.version` or from `answer.seq` leaves all tests green. data-model.md says that every `seq` points to `history` and every `version` to `version`. Fix: in `HistoryGuardTest`, for each table, compare `pragma_foreign_key_list` with its columns `seq` and `version`. New tables are then covered too.
2. **`Database.close()` twice is dangerous.** `Database.java:178` frees the hold inside this process each time. Shown: open, close, open again, close the first one again; a third open in the same process then fails with a raw `OverlappingFileLockException`, and closing its channel frees the operating-system lock. After that a second process opened the database while the first still had it open. `SqliteStore` closes only once, so the server cannot do this today. WP06 will use `Database` and `Lock` directly, and `everyFileIsPrivateFromTheMomentItIsMade` already closes twice. Fix: `Lock.close` does something only the first time.
3. **A question without `BEGIN` is not noticed.** The tests stay green, because "no transaction is active" is accepted at the end. Only a foreign writer would make a difference. Fix: one line in `aFailedQuestionIsKnownAndTheNextOneWorks`: the first statement is `BEGIN`.
4. **Opening without the `CREATE` flag is not tested** (PD-8, step 5). Leaving out `resetOpenMode` stays green. Fix: `Database.connect` on a missing file throws and makes no file.
5. **A first start through a link to a folder is not tested.** Using `folder` instead of `folder.toRealPath()` in `realPath` stays green. The code is right (tried by hand).
6. **After a failed rollback the first cause is lost.** `SqliteStore.java:170-178`: the `StoreFailed` names only the failed `ROLLBACK`, not the failed statement or what the function threw. Fix: add it with `addSuppressed`.
7. **For WP06 and WP07, no change here.** (a) No test shows a missing sync: emptying `sync` or `syncFolder` stays green. WP06 already has to say so. (b) On a really full disk a small change usually fails at `COMMIT`. By PD-7 the outcome is then unknown and the server must be restarted. That is allowed and safe, but `docs/operating.md` should say it.

## What was attacked and held

- **Really full disk** (a 256 kB file system, 600 changes, functions that catch the failure and go on): 231 confirmed, 264 failed with a known outcome, 105 failed at `COMMIT` with an unknown one. After each, the history was exactly the confirmed changes; no half change; integrity and references fine. A first start on a full disk is refused, and the next one works.
- **Failed statements, `COMMIT`, `ROLLBACK`:** read and mutated. Except for B-1, no path goes on in a state the store does not know.
- **Opening:** the six steps are in the order of PD-8. Three processes at once at a first start, 25 rounds: always one winner and two clear refusals. 40 `SIGKILL`s around the first start: the next start always worked. Most of these came after the file had its name; the package's own tests cover each step.
- **Names:** unicode, `?`, `#`, `%`, `:memory:`, `file:x`, `resource:x`, `x?mode=memory`, quotes, a backslash, a line break, relative paths, a link to a folder: each made exactly the named file.
- **Settings read back from the open connection:** `journal_mode` delete, `synchronous` 3 (EXTRA), `foreign_keys` 1, `busy_timeout` 10000, `locking_mode` normal.
- **Guard:** 17 more tries over a foreign connection, among them `UPDATE OR REPLACE`, upserts, `INSERT OR IGNORE`, keys given as another type, `oid` and `rowid`, `recursive_triggers` on and off. All refused, nothing changed.
- **Projects apart:** a project view returns what sentence 6 says; four planted mistakes there were all found. The content may name hidden rules in links. The contract leaves that to the core.

## Interpretations in the log

| Interpretation | Judgement |
|---|---|
| Path as a file URI | right; PD-8 now says it. The plain path fails two tests |
| Questions end with `ROLLBACK` | right |
| `StoreFailed` before what the function threw | right, sentence 10 |
| Gives up after a failed rollback, outcome known | right: no `COMMIT` was sent, and nothing more goes through that connection. After a busy `COMMIT` it correctly says unknown |
| Any exception inside a view counts as a failure | right. It covers `RuntimeException`, not `Error`; enough, since an `Error` that is not caught rolls back |
| `IllegalStateException` for a late view and for `close()` inside a call | right, but incomplete: B-1 |
| Two refusals not in commands.md | they are there now, and the messages fit |
| Header beside an old journal put together from real files | acceptable: the pages are real and the test proves that the rollback happened |

**Can the server drop SQLite's own locks by reading the header (`checkHeader`)?** No. The header is read only while this process holds the path and before the connection exists. A second open in the same process is refused before any file is opened; a hard link is refused by looking at the link count only. `backup` is a process of its own. The only way found is item 2. Tests in WP06 and WP07 must not run `backup` in the process that has the store open and is writing.

## Tests, time, proportion

- `verify`: green twice, 37 and 38 s. The module: 79 tests, about 7.5 s of test time, of which `DatabaseTest` 4.5 s, the contract 1.5 s, `LayoutCrashTest` 1.0 s.
- The module's tests repeated: 22 of 22 green (8 s each), and 22 of 22 green with 12 busy loops on 4 processors (18 s each, 21 s at most). No process and no file left behind in `/tmp`.
- Cheaper: the first start is killed before every statement, including each setting and each read of it. Most of these kills leave the same files. Kills from `BEGIN` to `COMMIT` plus the file steps show the same with fewer new processes; the failures in the same process already cover the rest. T016 asks for every statement, so the orchestrator decides.
- Not test first: 36 mistakes of the reviewer's own choice or from the Definition of Done were planted. 27 were found, among them four of the five of the Definition of Done and a close variant of the fifth (the store commits after a caught failure, instead of not rolling back). Nine stayed green: B-1 (kept view), items 1 (two), 3, 4 and 5, item 7a (two), and one without a visible effect (when `closed` is set). The tests are strong where data is at stake, except for B-1.
- Only owned files and the allowed lines of `sonar-project.properties`. No suppression, private path, key or address. Nothing that no task asks for; `Files.link` and `Files.step` are for WP06, as T016 says.
- Definition of Done: met, apart from the blocking findings.
