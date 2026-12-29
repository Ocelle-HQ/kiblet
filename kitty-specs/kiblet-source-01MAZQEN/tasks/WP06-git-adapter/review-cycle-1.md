---
affected_files: []
cycle_number: 1
mission_slug: kiblet-source-01MAZQEN
reproduction_command:
reviewed_at: '2026-12-29T10:21:51Z'
reviewer_agent: user
wp_id: WP06
---

# Review of WP06, the git adapter (everything except the attack on server and key)

**Verdict: REJECT.** Three blocking findings, each with a small repair. The rest is sound.

Reviewed: `6be4e89` in lane f. (When I began, the work was still uncommitted; my copy equals the commit.)

## Blocking

**B1. No test notices a source that hides a failure when the caller knows a revision.** That is the normal call of the runner (PD-5), but every failure in `SourceContract` and in the adapter's tests is asked for with `Optional.empty()`. Planted:

| Planted | Result |
|---|---|
| `GitSource.newest`: every failure gives "nothing changed" if a revision is known | all 115 tests of the module green |
| `GitSource.read`: a missing branch gives "nothing changed" if a revision is known | 115 green |
| `readThrough`: a deleted branch gives the last revision of the copy | 115 green |
| wrapper of `MemorySource`: any failure gives `Optional.empty()` if a revision is known | 14 of 14 of the contract green |
| the same, but gives an empty folder | 14 of 14 green |
| gives the last files when the folder is gone after a good reading | 14 of 14 green |

The code itself is right: with a known revision I got NOT_REACHED, NO_FOLDER and NO_BRANCH over HTTPS, and NO_FOLDER and NO_BRANCH locally.
*Wanted:* `SourceContract` asks for each failure of sentence 5 also with the last known revision and after a good reading: repository away, folder removed, branch removed. The last one needs one more method in `Repository` ("remove the branch"). One more broken source, "says nothing changed when it cannot read", fails for its named tests.

**B2. A damaged branch file in a local repository silently gives an old revision** (contract, sentences 1 and 5). If `refs/heads/main` is empty (a power cut can leave this) or holds garbage, and `packed-refs` has an older entry, JGit ignores the file and takes the older entry. Tried on a repository made by the program git: the known revision was `62e88cd` (text "three"); with the branch file emptied the adapter gave `34dcba0`, text "one", as the newest. Git itself says "ignoring broken ref" and refuses `main`. Kiblet would report old decisions as changes. Without `packed-refs` the answer is NO_BRANCH, which is at least a failure.
*Wanted:* a `SourceFailed` (`OTHER`), for example when the ref came from `packed-refs` although a loose file for it exists; with a test for both the empty file and garbage.

**B3. `GitSources.close()` can throw and keep the lock.** `run` puts the reading into `running` before `Reading.run` starts its thread. If `close` comes in between, `Thread.join` throws `IllegalThreadStateException: Thread not started`. Then `Copies.close` is never called, and the other readings are not waited for. Rare: 3 of 20,000 closes that raced a reading; in all 3 the folder stayed locked. The package promises that closing ends every reading and then releases the lock, and WP07 builds its stop on it.
*Wanted:* the thread is started before `close` can see the reading, and the lock is released in a `finally`. A test that does not depend on luck: stop and wait for a reading that was not started.

## Not blocking

1. **The time limit does not hold for local file access.** With `include.path` in the local `.git/config` naming a pipe, `newest` had not returned after 20 s with a limit of 5 s. A hanging network drive should do the same (not tried). PD-7 speaks only of connections. It costs one of the runner's four threads. Say so in a comment and in `docs/sources.md` (WP07).
2. **Untested promises**, planted and green: `newest` without `synchronized` (a copy with two users), and `close` that does not wait for the readings. One test each would do. My own run of 60 readings from 8 threads on a moving branch was right.
3. **`OTHER` before the fetch also throws a good copy away.** An `ERR` line in answer to the question made the next reading fetch everything again. Setting `fetching` only for failures after the question would be lighter on the source (NFR-004).
4. A SHA-256 repository fails visibly, but only with "cannot be read (MissingObjectException)". WP07 should name it as not supported. Reftable works and is only read.
5. `https://host/a/../b` and a port with a leading zero pass the check at the start; then every reading says that the server does not speak the protocol. Better refused at the start.
6. A second `GitSources` for the same folder **in the same process** is refused, but the refusal closes a channel on the lock file and so releases the system lock of the first (`/proc/locks` empty afterwards). Harmless with one server per process; WP07 must not open two.
7. Size: 1,622 lines of main code in both modules, 1,207 of them in the git module, in proportion to the promises. By reading, the overrides `setHostnameVerifier` and `configure` in `Door` have no caller as long as no settings are read; they are a second fence of 8 lines. I would keep them. Nothing else is idle.

## Interpretations

| Recorded | Judgement |
|---|---|
| After `OTHER` the next reading starts with a new copy | right: it healed both lock files, a cut pack, an empty pack and a full disk. See 3 |
| Never a proxy | right by sentence 7 and FR-020. An operator behind a proxy cannot use HTTPS sources, so WP07 must say it |
| A path over 4,096 bytes is `TOO_MUCH` | acceptable: visible, nothing is given. One such path stops the whole source; name the limit in WP07's page |
| Unknown kind of entry passed over; question and fetch on one connection; status codes; causes without messages | fine |

## What held

- **Crash, disk, two users.** On a disk of 1 MiB: failure each time, right files as soon as there was room. Cut, empty and `ERR` answers are failures, never "no change". A second process is refused.
- **Local.** Repositories of the program git: plain, packed, with bitmap, shared, linked working folder. A hostile `.git/config` (`fsmonitor`, `hooksPath`, `sshCommand`, `worktree`, `include`, `gc.auto`, filter) started nothing. Times and sizes of all files were the same before and after; `strace` showed no program, no connection and no write in the source. Branch file or `packed-refs` without the right to read: `OTHER`.
- **Contract.** Seven more broken sources of mine were noticed: twice, always all, trimmed text, unreadable left out, stays away, wrong "known", part instead of `TOO_MUCH`.
- **Build.** Only the four libraries; no file of another module changed; README command, module list, `settings.gradle` and sonar right. Licences BSD-3-Clause (EDL), Apache-2.0 twice, MIT: no conflict with EUPL-1.2 that I know of. The repository has no list of libraries beyond each mission's `research.md`, and there they stand.

## What I ran

- `verify --rerun-tasks` in a copy: green, 101 s. source-git 115/0, source-tests 19/0, checks 140/0, core 279/0, server 17/0, store-sqlite 155/0, store-tests 56/0. Coverage source-git 96.6 line and 96.8 branch, source-tests 100 and 97.1. (A first try was red in two tests of `kiblet-checks` only because my copy was no git repository.)
- Module tests five times, all 115 green: 11.6, 12.8 and 13.0 s; beside six busy loops on 4 processors 27.0 and 27.0 s. Within the 25 s for both modules when the machine is free. Sleeps only in the slow test servers.
- All 115 also green in a network namespace that has only the loopback device.
- 10 mistakes planted in the adapter: 3 noticed; 7 green, of which 3 are B1, 2 are point 2, 1 changes no promise (ref not forced), and 1 is a small gap: that files which are not UTF-8 count towards the 32 MiB (NFR-003) has no test. 10 broken sources against the contract: 7 noticed, 3 are B1.
- Not done: attacks by a hostile server and the search for the key (second reviewer); a real host; a power cut.
