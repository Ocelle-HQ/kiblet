---
work_package_id: WP06
title: The git adapter
dependencies:
- WP01
requirement_refs:
- FR-002
- FR-003
- FR-019
- FR-020
- FR-021
- FR-022
- NFR-002
- NFR-003
- NFR-004
- NFR-006
- NFR-007
- C-001
- C-006
planning_base_branch: feat/kiblet-source
merge_target_branch: feat/kiblet-source
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-source. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-source unless the human explicitly redirects the landing branch.
subtasks:
- T025
- T026
- T027
- T028
- T029
history:
- at: '2026-12-29T09:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-source-git/
create_intent:
- kiblet-source-tests/build.gradle
- kiblet-source-tests/gradle.lockfile
- kiblet-source-tests/src/main/java/dev/ocelle/kiblet/source/tests/SourceContract.java
- kiblet-source-tests/src/main/java/dev/ocelle/kiblet/source/tests/MemorySource.java
- kiblet-source-git/build.gradle
- kiblet-source-git/gradle.lockfile
- kiblet-source-git/src/main/java/dev/ocelle/kiblet/source/git/GitSource.java
- kiblet-source-git/src/main/java/dev/ocelle/kiblet/source/git/Door.java
- kiblet-source-git/src/main/java/dev/ocelle/kiblet/source/git/NoSettings.java
- kiblet-source-git/src/main/java/dev/ocelle/kiblet/source/git/Copies.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-source-tests/**
- kiblet-source-git/**
- settings.gradle
- sonar-project.properties
role: implementer
tags: []
tracker_refs: []
---

# WP06: The git adapter

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

Kiblet fetches one folder of one branch, from a local repository or over HTTPS, and gives plain texts of one revision. A hostile or broken repository costs a bounded amount of time and disk and never shows the key.

## Branch Strategy

Planning and merge branch: `feat/kiblet-source`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP06 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what this file asks. No class, option or check beyond it. Comments only where the reason is not visible.
- Strict where the promise depends on it: a decision that is wrongly offered, a report lost or doubled, projects apart, the key, hostile input.
- Only made-up names in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-1, PD-2, PD-7, PD-9 (git). Contract: [source-port.md](../contracts/source-port.md). Traps already found: [research.md](../research.md), R-1 to R-15 and R-17 to R-20; each becomes a test, except R-20. Limits: NFR-003.

### T025: Modules

`kiblet-source-tests` is a library as `kiblet-store-tests` is. `kiblet-source-git` uses JGit 8.0.0.202612020050-r with the version written in its `build.gradle`; `commons-codec` and `slf4j-api` as Spring Boot's list says. Lock files with the README's command, extended by both modules, also in the README, where the two modules get one line each. `sonar-project.properties` gets every folder that has Java. Look at what new licences and packages the lock file really has and note them; anything beyond the four libraries of research.md is reported before you go on.

### T026: Shared tests

`SourceContract` as the contract's last paragraph says. The limits it needs (many files, much text) come from the adapter's test as small numbers. `MemorySource` passes. Five broken sources fail, each for its named test and words, in the way of `BrokenStoresTest`.

### T027: Local repository

`GitSource` for a working folder and a bare one, read in place. `NoSettings` replaces JGit's `SystemReader` for the whole process and gives the time resolution, so that nothing is written. Test: every file of the source with its time and content before and after, and no other file. The walk: PD-7, step 3, with its limits. Links, other repositories inside, bad names, broken UTF-8, 256 KiB and one byte more, a folder that is a file, a branch name that looks like an option or a tag of the same name.

### T028: HTTPS

`Door` as PD-7 says. The test server is the JDK's `HttpsServer` with JGit's own server classes or a small handler, and a certificate made by `keytool` in the test's folder; the way to trust it is package-private. Tests: right key, wrong key, no key; a redirect to another host and on the same one; a packed answer; size, one object, branch list, each with a server that goes on for ever; a server of plain files; an address that ends with a slash works; a source without filters; a second reading with the known revision asks only for the branch and for no object, seen at the server; an address with user, `?`, `#`, another scheme (refused here too, not only in the settings). The time limit, with one second: no answer to a connection; headers, and a chunked body, that trickle; a small pack with many large deltas, sent by a small handler. Each ends as `TOO_SLOW` soon after the limit, and its thread has ended.

Every failure, also an `OutOfMemoryError` (thrown by the test, not caused), becomes a `SourceFailed` whose text holds no key and no address with one. The test with a key searches the log, all errors with their causes, and every file of the copy, for the key and for its Base64 form, with every logger of the JDK at its lowest level. The filter is put on the logger by `Door` and kept in a static field; otherwise the JDK may forget it.

### T029: Copies

`Copies` as PD-7 says: name, mode, the file `fetching`, the lock for the whole folder, cleaning up of copies that are no longer configured, only below names of our form and never through a symbolic link. Tests: both lock files put there by hand; a folder killed half made; 51 packs; a copy larger than twice the size of one fetch, with a small limit; a second process; a rewritten history. A child process is stopped after the question, during the transfer, and before `fetching` is deleted; the next reading gives the newest files each time.

The public way in, for WP07: one factory that takes the folder for copies, the two limits and the configured keys of sources, holds the lock, and gives a `SourceFolder` for a `SourceKey` with an optional supplier of the key. Closing it ends every running reading in the way the time limit does, waits a few seconds at most, and then releases the lock. Its refusals at the start are one exception type with a finished message for the operator, as `DatabaseRefused` is.

## Definition of Done

- [ ] `SourceContract` passes in memory, locally and over HTTPS.
- [ ] Each trial of research.md that is about JGit is a test, except R-20.
- [ ] Red shown for: no limit for one object; JGit's time resolution; the second way of `Content-Encoding`; `fetching` ignored; the redirect followed; a platform thread in place of the virtual one; a monitor that never throws; the server of plain files let through; no filter on the JDK's logger.
- [ ] The added time of `verify` is in the Activity Log, at most 25 seconds for both modules. No test needs a network beyond this computer.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.

## Reviewer guidance

Be the attacker: a host that you control, a repository that you control, and an operator who mistypes. Search for the key after each failure. Look for any call of JGit that reads a file of the user, starts a program or writes into the source. A second reviewer looks at security only.

## Activity Log

### Implementation, 2026-12-29

**Files.** Owned: `kiblet-source-tests/` (`SourceContract`, `MemorySource`, tests), `kiblet-source-git/` (`GitSources` public way in, `SourcesRefused`, `GitSource`, `Reading`, `Door`, `Walk`, `Copies`, `Copy`, `NoSettings`, `Limits`, tests), `settings.gradle`, `sonar-project.properties`. Outside: `README.md`, lock command and list of modules, as the shared-file table allows. Beyond `create_intent`: `GitSources`, `SourcesRefused`, `Reading`, `Walk`, `Copy`, `Limits`.

**Libraries.** JGit 8.0.0.202612020050-r (EDL-1.0), JavaEWAH 1.2.3 and commons-codec 1.23.0 (Apache-2.0), slf4j-api 2.0.20 (MIT). Nothing beyond the four. No other lock file changed. Writing the lock files and the first compile used the network once each: the cached files were not found offline.

**Gates.** `./gradlew --offline verify --rerun-tasks`: green, 110 s with other builds running. Tests / failed: source-git 115/0 (11.3 s), source-tests 19/0 (0.3 s), checks 140/0, core 279/0, server 17/0, store-sqlite 155/0, store-tests 56/0. Coverage: source-git 96.6 line, 96.8 branch; source-tests 100 and 97.1. Three more runs of source-git beside four busy loops: green, 25 to 30 s of tests.

**Red.** The main classes of the git module were written before their tests, so red was shown afterwards, by planting each mistake in a copy:

| Planted | Red |
|---|---|
| no limit for one object | `anObjectThatIsTooLarge...`: OTHER, not TOO_MUCH |
| JGit's time resolution | `alsoTheFirstReadingOfAProcessWritesNothing`: times in the source differ |
| packed answer let through; gzip asked for | `aPackedAnswerIsRefused` |
| `fetching` ignored | two tests of `CopiesTest` |
| redirect followed | `aRedirectIsRefusedAndNotFollowed`: 3 requests, not 1 |
| platform thread; monitor never throws | `TimeLimitTest`: "did not end as it should" |
| plain files let through | asked for `HEAD` and `objects/...` |
| no filter on the JDK's logger; server's words kept in causes | `KeyTest`: "the log holds the key", "the failure of answer 5 holds the key" |
| any host name in a certificate | `aServerThatIsGoneOrNotTrusted...` |
| bytes not counted; no smaller limit for the question | `anAnswerThatNeverEndsIsTooMuch` |
| `fetching` not put before a fetch | all three of `KilledTest` |
| no lock; closing does not stop; user allowed in an address | `GitSourcesTest` |
| packs, size, links, mode, broken copy kept | one test of `CopiesTest` each |
| entries, levels, length of a path, path twice, unknown kind, slash | one test each |

The five broken sources each fail on their named tests and words. Two first versions of tests stayed green for their mistake (packed answer, time resolution) and were corrected.

**Changed assertions.** None of an earlier package.

**Found**
- `transfer.maxObjectSizeLimit` has no effect on a fetch in this JGit. The trials QD, QD2 and T set it, so they ran without that limit. `Copy` sets it on the pack reader, as the earlier trial `Big` did.
- `FileRepository.create` runs `sh` for the umask. `Copies` writes the few files of an empty copy itself.
- JGit logs every line of an answer at debug. A server can write the key it got into such a line, so JGit's log must stay at warnings (WP07).

**Interpretations**
- The question and the fetch use one connection, so the branch cannot move in between.
- A failure that may come from the copy (`OTHER`) puts `fetching` back, so the next reading starts with a new copy.
- A path of more than 4,096 bytes is `TOO_MUCH`. An entry of an unknown kind is passed over like a linked repository.
- 401 and 403 are `REFUSED`, 3xx `MOVED`, any other status than 200 `NOT_REACHED`.
- Causes of a `SourceFailed` keep class names and stack traces, no messages.
- No proxy is used, also not one that the JVM is told to use.

**By hand.** Read and read again from the program git's own server (`git http-backend`), protocol 2 and the older one. `strace` of a first reading, local and over HTTPS: no git settings, no `.netrc`, no program started by the adapter, connections only to the server. No real host was tried.

### After review 1, 2026-12-29

**Files.** Main: `GitSources`, `Reading`, `GitSource`, `Copies`, `Copy`, `Door`; `SourceContract` (new method `removeBranch` in `Repository`), `MemorySource`. Tests of both modules, new `LogChild`. Outside: R-20 in `research.md`, as asked.

**Gates.** `./gradlew --offline verify --rerun-tasks`: green, 109 s. Tests / failed: source-git 127/0 (14.1 s), source-tests 20/0 (0.3 s), checks 140/0, core 279/0, server 17/0, store-sqlite 155/0, store-tests 56/0. Coverage line / branch: source-git 96.5 / 95.9, source-tests 100 / 97.2. Module tests three times beside four busy loops: green, 36 to 40 s for the whole command.

| Point | Red before the change, or with the mistake planted in a copy |
|---|---|
| B1 failure hidden if a revision is known; deleted branch hidden | planted: "expected NO_FOLDER / NOT_REACHED / NO_BRANCH also with a known revision"; the new broken source fails on its three named tests |
| B2 empty or garbage branch file | before: nothing thrown, the older entry was given; without `packed-refs` planted: NO_BRANCH, not OTHER |
| N4 pipe as `config`, `packed-refs`, branch file | before: `TimeoutException` after 15 s |
| B3 thread started outside the lock; lock not released in a `finally` | planted: one test each |
| N2 header claims 1,000,001 or 4,294,967,295 objects | before: OTHER, not TOO_MUCH |
| N5 copy with `rwxr-xr-x` | before: used as it was |
| N6 default of the process accepts every name | before: the reading succeeded |
| 7 `ERR` instead of the branches | before: copy marked as broken |
| N1 logger used and forgotten before the first reading | planted (method does nothing): "the log holds the key" |
| `newest` without `synchronized`; `close` that does not wait | planted: "two readings of one source at once", "a reading goes on after the lock was released" |

Not tested: N7 (order of the two threads) and another owner of a copy (needs a second account). Both by reading.

**Changed assertions**
- `anObjectThatIsTooLarge...`: only the message, now shared with too many objects. It protects that such an object is `TOO_MUCH`. Without the limit for one object: red.
- `aServerThatIsGoneOrNotTrusted...`: same assertion, now with a default of the process that accepts every name. With a check that accepts any name: red.
- `aCopyThatIsALink...`: the target now has the rights of a copy. Otherwise the new check of the rights hid a missing check for links (seen green). Now red.
- `SourceContract`: each failure after a good reading is asked for without and with a known revision. The old question stays.
- 19 older plants for the changed classes repeated: all red.

**Interpretations**
- "Ordinary file" means no pipe, socket or device. A link to a file is allowed; a folder with the name of the branch is still NO_BRANCH.
- A push that comes in the microseconds between reading a packed branch and looking for its file gives one failure `OTHER`; the next reading is right.
- The `ERR` of a fetch still marks the copy: the fetch had begun.
- Still open, and said in a comment: a pipe that `config` includes, and a network folder that no longer answers, outlast the time limit (WP07 says it in `docs/sources.md`).
- After the second review, left as it is: git that packs a local repository during a reading can make this one reading fail (seen in 14 of 8,789 under nonstop packing); no wrong files were ever given.
