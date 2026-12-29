---
work_package_id: WP08
title: The guide and the whole server
dependencies:
- WP07
requirement_refs:
- FR-004
- FR-021
- FR-022
- FR-026
- NFR-005
planning_base_branch: feat/kiblet-access
merge_target_branch: feat/kiblet-access
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-access. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-access unless the human explicitly redirects the landing branch.
subtasks:
- T032
- T033
- T034
- T035
history:
- at: '2026-12-29T08:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: docs/
create_intent:
- docs/access.md
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/NoReadableSecretTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessPackagedJarTest.java
execution_mode: code_change
model: sonnet
owned_files:
- docs/**
- README.md
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/NoReadableSecretTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessPackagedJarTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/PackagedJarTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP08: The guide and the whole server

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

Someone who follows the guide from an empty folder gets an agent in. No secret is readable in a log, an answer, a file or a backup.

## Branch Strategy

Planning and merge branch: `feat/kiblet-access`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP08 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, refusals, secrets, files.
- Only made-up names in test data; secrets in tests are visibly fake or made at random. A test never waits for real time to pass: it sets the clock.
- A secret, password or fingerprint never appears in a log, an exception message or a `toString`.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes.

## Subtasks

Text: FR-026, PD-15, PD-16, BD-6, and the paragraph on the guide below the concern map in plan.md. Plain English, short sentences, for someone who runs a small server. Read `docs/operating.md` first and keep its style.

### T032: `docs/access.md`

First what an agent can do under the same computer account, and how to avoid it. Then: first start with both commands (service, container), the first sign-in, a project, a key, an agent request; putting Kiblet behind an encrypted connection, with a complete example for nginx (the header line of PD-16 and why) and for Caddy; `kiblet.proxies` and what `proxy-setting` means; `kiblet.origins`; sign in once with each app before agents get access; what to do when a key, a sign-in or the password leaks; what a backup does not hold. Every command can be copied and does not put a secret into the shell's history. Follow the guide once yourself with the packaged jar in an empty folder, and put the output into the Activity Log.

### T033: `docs/operating.md`, `README.md`

"Three ways to call Kiblet" become five. The access file beside the database: what it is, moving it together, not in a backup, never two servers. Messages of the new refusals in the tables. What health says now, and what it does not find. Say plainly that health does not find all damage and is no replacement for backups. The sentence that Kiblet has no way yet to add rules from outside stays as far as it is still true.

### T034: No secret in readable form

`NoReadableSecretTest`: the whole log at `TRACE`, every address once with good and broken requests (the list in PD-9), both commands, then search log, answers, both database files, their journals and a backup for each password, key and sign-in used, also in base64 and as part of a line. A control: the same search finds a text that was planted.

### T035: The packaged jar

`AccessPackagedJarTest`: without an account the server runs, health answers, everything else refuses, the log names the file; on Linux under `script`: `make-owner`, sign in, `new-password`; the old password and sign-ins are refused and an old key still works; a backup from before a withdrawal is restored beside the same access file: the key stays refused and the access file has the same bytes; a restored database in an empty folder has no owner and no keys. With name and passwords piped into standard input, without `script`: both commands end with 1 and the message about the terminal, and the folder is unchanged. Under `script` the test types only after each question, and the output does not hold a password. Share helpers with `PackagedJarTest` without changing its assertions.

## Definition of Done

- [ ] The guide was followed once from an empty folder; the output is in the Activity Log.
- [ ] Red shown for: one logger of PD-9 at its normal level; a planted secret; an owner account inside the backup; the real `Terminal` reading standard input.
- [ ] The time that the mission adds to `verify` is measured: `main` against this branch, three runs each.
- [ ] `./gradlew verify` passes, coverage at least 90 percent in each module.

## Reviewer guidance

Follow the guide yourself, literally, as someone who does not know Kiblet. Which sentence is wrong, missing or promises too much? Nothing internal, no private name or path in public text.

## Activity Log

### 2026-12-29T17:00Z Implementation (java-jenny)

Files: docs/access.md (new), docs/operating.md, docs/adapters.md, README.md; new NoReadableSecretTest, AccessPackagedJarTest; PackagedJarTest (`assertHealthUp` package-visible); PackagedServer (`runWithInput`, `onTerminal`); AccessFileTest of kiblet-store-sqlite (+2).
`verify` green, 2 min 39 s. Tests: core 307, store-tests 60, store-sqlite 247, server 378, checks 157; coverage at least 95 percent of lines and branches per module (lowest: server branches 95.4).

Guide followed from an empty folder, blocks taken from the text, typed on a pseudo terminal (values shortened; no password, key or sign-in appeared in output, shell history or files):
    make-owner  -> "The owner account is made: <folder>/kiblet-access.db" / "This file belongs to the account <account>. ..."
    server      -> "Access file in use: <folder>/kiblet-access.db" ... "Started KibletServer"
    sign in     -> {"id":..,"signIn":"(not shown)","end":..,"passwordSetAt":..}
    project     -> {"id":"demo","name":"Demo","public":false,"kinds":["backend"]}
    proof       -> {"end":..}
    key         -> {..,"project":"demo",..,"withdrawnAt":null,"key":"(not shown)"}
    agent       -> {"project":"demo","key":"My agent (..)","end":..}; same key on /owner/projects -> 401 refused
    withdraw    -> list, DELETE, then the agent gets 401 refused; sign-in: list, DELETE, then 401 refused
    new-password beside the server -> "The new password is set, and all sign-ins have ended: .."
    make-owner again -> "there is an owner account already"; LC_ALL=POSIX -> "Not every letter that was typed could be read"
Service block: run with a throwaway account (Java path replaced), folder 700, files 600, removed afterwards; unit file passes `systemd-analyze verify`.
nginx 1.24 and Caddy 2.6 (own certificate, `tls` line added for Caddy): replace gives 201 and 429 after five guesses with forged headers; empty kiblet.proxies gives proxy-setting; removal lines give 201; nginx without the line lets forged addresses through (no 429).
Untried: the container commands (no Docker daemon), `systemctl`, a certificate that Caddy fetches itself.

| Planted mistake (scratch copy) | Red |
|---|---|
| Http11InputBuffer at the level of the whole log | noSecretCanBeRead: secrets in the log |
| password written to the log at sign-in | noSecretCanBeRead: the log |
| access file appended to the backup | noSecretCanBeRead: the backup |
| Terminal reads standard input | anOwnerIsMade...: piped make-owner ends with 0 |
| password read with echo | anOwnerIsMade...: terminal output holds it |
| store keeps the given path, not the real one | aLinkThatIsPointedElsewhere... |
| restore does not unzip | theAccessFileIsNoBackupToRestore |

Interpretations: NoReadableSecretTest builds on RealPort, whose owner exists already, so `make-owner` runs on a second access file and `new-password` on the server's. A journal is read while a change is held open. Regression: no assertion changed or removed. Approvals have no address yet, so the guide asks to check projects and keys.
