---
work_package_id: WP02
title: Server that stays on loopback
dependencies:
- WP01
requirement_refs:
- FR-004
- FR-005
- FR-009
planning_base_branch: feat/kiblet-base
merge_target_branch: feat/kiblet-base
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-base. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-base unless the human explicitly redirects the landing branch.
subtasks:
- T007
- T008
- T009
- T010
history:
- at: '2026-12-28T22:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/KibletServer.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/**
role: implementer
tags: []
tracker_refs: []
---

# WP02: Server that stays on loopback

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, `tasks.md` (Shared-file protocol, Hand-back points, Rulings), `plan.md`, and the parts of `spec.md` and `contracts/` named here.

## Objective

One Spring Boot jar starts, answers a health request, and listens on loopback only unless its settings say otherwise. Real processes prove it. (PD-6, `contracts/health.md`)

## Branch Strategy

Planning and merge branch: `feat/kiblet-base`. Work only in the lane worktree that the claim prints; lanes come from `lanes.json`. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first. For every new check, first show it red for the right reason, then green. Put the command and the decisive output line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation named `Generated`.
- Plain, short code. Comments only where the reason is not visible in the code. No new dependency and no extra check beyond this file.
- Gradle: set `OC_SCRATCH` to the value in the dispatch message; `source $OC_SCRATCH/env.sh` sets Java 25. Add `--offline` once the downloads are cached. When Maven Central answers 429, use `$OC_SCRATCH/bin/retry-gradle.sh <dir> <log> <args>`; one build at a time per agent.
- No git writes and no GitHub writes.

## Subtasks

### T007: Module build

`kiblet-server/build.gradle`: Spring Boot plugin, `implementation project(':kiblet-core')`, `spring-boot-starter-webmvc`, `spring-boot-starter-actuator`; tests with `spring-boot-starter-test`. `bootJar` writes `build/libs/kiblet-server.jar`; the plain `jar` is off. The `test` task depends on `bootJar` and has the jar as an input; its path goes to the test as a system property. Refresh `kiblet-server/gradle.lockfile`.

### T008: Start class and settings

`dev.ocelle.kiblet.server.KibletServer` with `main`. `application.properties`: `server.address=127.0.0.1`, `management.endpoints.web.exposure.include=health`, `management.endpoints.web.discovery.enabled=false`. Nothing else unless a test needs it. Write the tests of T009 and T010 first and see them red.

### T009: Start through `main`

`KibletServerTest` starts the application through its `main` method on a random port (`@SpringBootTest(useMainMethod = ALWAYS, webEnvironment = RANDOM_PORT)`), so the start class is covered by starting it. It asserts: `/actuator/health` answers 200 with status `UP`; `/actuator` and an unknown path answer 404.

### T010: The packaged jar as a process

`PackagedJarTest`:

- Starts `${java.home}/bin/java -jar <jar> --server.port=0`, without inherited `SERVER_*`, `SPRING_*`, `MANAGEMENT_*` variables, output captured. Reads the port from the log line that says on which port Tomcat started. Waits at most 60 seconds; if the process ends or the time is over, the failure shows its output. The process is always stopped, also after a failure.
- Default settings: health on `127.0.0.1` is 200 and `UP`; a direct socket connection to the same port on **every** other usable address of the machine is refused (`ConnectException`; anything else fails the test).
- Second start with `--server.address=<first usable other address>`: the same connect code with the same time limit now connects to that address, and health answers there. This proves that the first result means something.
- Usable: interfaces that are up, not loopback, no link-local, no multicast. IPv4 and IPv6 both count for the refusal; IPv4 is preferred for the second start. If there is none, the test fails and says that it needs a network address.
- No proxy: use a client or socket that ignores proxy settings.

## Definition of Done

- [ ] `./gradlew verify` passes; coverage of the module is at least 90 percent without exclusions.
- [ ] Shown red once each: `server.address` line removed (the loopback test fails and names the address); `server.address=0.0.0.0`; a jar that ends at once (the failure shows its output).
- [ ] After a green and after a red run no server process is left (`pgrep -f kiblet-server.jar` is empty).
- [ ] The jar starts by hand with the two commands from `quickstart.md`.

## Reviewer guidance

Remove the address line yourself and see red. Check the process handling for leaks and for tests that could pass without a connection attempt. Check that a set `SERVER_ADDRESS` in the shell does not change the result.

## Activity Log

- 2026-12-28T22:30:00Z – system – Prompt created.
- 2026-12-28T23:00Z – java-jenny (sonnet) – T007 to T010 implemented, not committed.
  - Files, all owned: kiblet-server/build.gradle, kiblet-server/gradle.lockfile, KibletServer.java, application.properties, KibletServerTest.java, PackagedJarTest.java.
  - Gate: `./gradlew verify` green. Server tests: KibletServerTest 3, PackagedJarTest 2, no failure or skip. Server coverage: lines 3/3, the module has no branch; no exclusion. PackagedJarTest takes about 5.4 s (two starts).
  - Red first, `./gradlew :kiblet-server:test` before application.properties existed: "the server must refuse a connection on 192.0.2.2" and, for the actuator list page, "expected: <404> but was: <200>".
  - Shown red on a scratch copy, `:kiblet-server:test --rerun`:
    - server.address line removed: byDefaultOnlyLoopbackAnswers, "the server must refuse a connection on 192.0.2.2".
    - server.address=0.0.0.0: the same test and line.
    - main only prints and returns (`--tests *PackagedJarTest`): both fail, "the server ended before it started", server output shows "planted: ends at once".
    - restored: green.
  - No server process left (`pgrep -f` on the jar name empty) after green runs and after each red run. Five repeated runs green.
  - SERVER_ADDRESS (0.0.0.0, or the other address with SERVER_PORT=1) set in the shell: green.
  - By hand: `java -jar` the built jar; health on 127.0.0.1:8080 is 200 UP, the other address refuses.
  - Regression coverage: no existing assertion changed or removed.
  - Interpretations:
    - Found by a failing run: Tomcat logs its port before the application is ready, and health is 503 until then. The packaged test repeats the request while it is 503, within the 60 second limit.
    - KibletServerTest sets server.address=127.0.0.1, so a SERVER_ADDRESS in the shell cannot move it; the default itself is proven by PackagedJarTest. Other shell settings, such as MANAGEMENT_SERVER_PORT, still reach that in-process test (seen red); only the packaged test removes them.
    - The health body also lists the groups liveness and readiness (Spring Boot default); the contract forbids only details.
- Follow-up after approval: `PackagedJarTest` asks for health once more after the refusals, so they cannot come from a server that had ended.
