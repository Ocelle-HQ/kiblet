# Mission Specification: Kiblet base: a small server that starts, and light CI

**Mission Branch**: `feat/kiblet-base`
**Created**: 2026-12-28
**Status**: Draft
**Input**: [Issue 2](https://github.com/Ocelle-HQ/kiblet/issues/2), part of [epic 1](https://github.com/Ocelle-HQ/kiblet/issues/1). Baseline: `main` at `d9e029a`.

## Intent

Kiblet has no code yet. Every later mission needs a build, a server that starts, and checks on every pull request. This mission delivers exactly that.

- **Actor**: a member of the Ocelle team, or an agent working for them.
- **Trigger**: they clone the repository, or push to a pull request.
- **Outcome**: one command tells them whether the change is good. The same command decides in CI.
- **Rule that always holds**: CI must not slow development down, and must still protect quality. A check that cannot run says so; it never passes silently.

The issue is the confirmed brief. It has no open product decisions, so there was no discovery interview.

## User Scenarios & Testing

### User Story 1 - Build, test and start from a fresh clone (Priority: P1)

A developer clones the repository with only Java 25 installed, runs one command, and starts the server.

**Why this priority**: Everything else depends on it.

**Independent Test**: Clone into an empty folder, run `./gradlew verify`, start the jar, ask for its health.

**Acceptance Scenarios**:

1. **Given** a fresh clone and Java 25, **When** the developer runs `./gradlew verify`, **Then** it passes without an account, a key or another installed tool.
2. **Given** the built jar, **When** it is started and asked for its health, **Then** it answers that it is up.
3. **Given** default settings, **When** a client asks for health on a network address of the machine that is not loopback, **Then** it gets no answer. **And** the same request is answered when the settings name that address, which proves that the test can see the difference.

---

### User Story 2 - A mistake turns the check red (Priority: P1)

A developer or agent makes a typical mistake. The command names it and fails.

**Why this priority**: A check that never fails protects nothing.

**Independent Test**: Plant each mistake and run the command.

**Acceptance Scenarios**:

1. **Given** a class in the core that uses Spring, storage or an adapter, **When** `verify` runs, **Then** it fails and names the class. A permanent test proves this with a bad example next to a good one.
2. **Given** a module below 90 percent line or branch coverage, **When** `verify` runs, **Then** it fails and names the module and the counter.
3. **Given** a Java file without the licence line, a suppression, or a GitHub action that is not pinned to a commit, **When** `verify` runs, **Then** it fails and names the file.
4. **Given** a Gradle wrapper without a checksum, **When** `verify` runs, **Then** it fails.

---

### User Story 3 - A fast, honest check on every pull request (Priority: P1)

A developer pushes to a pull request and quickly learns whether it is good.

**Why this priority**: All later work passes through it.

**Independent Test**: Open a draft pull request, push twice, mark it ready, and read the results.

**Acceptance Scenarios**:

1. **Given** a draft or a ready pull request, **When** CI runs, **Then** the job `verify` runs the same command as on a computer.
2. **Given** a run in progress, **When** a second push arrives for the same pull request, **Then** the first run is cancelled.
3. **Given** a ready pull request, a push to `main` or the weekly time, **When** it happens, **Then** CodeQL runs beside `verify`. It does not run on a draft.

---

### User Story 4 - Sonar is honest about its state (Priority: P2)

SonarQube Cloud is not in use for Kiblet yet. The check says so now and becomes strict later, without a code change.

**Why this priority**: It must not block work today, and must not be forgotten tomorrow.

**Independent Test**: Try every combination of variable, token and pull request origin against the decision logic, including a person's push to a Dependabot branch. The workflow calls this same logic and does not repeat it.

**Acceptance Scenarios**:

1. **Given** `SONAR_ENABLED` is not `true`, **When** a ready pull request runs, **Then** the job is green and its summary says "Sonar did not run".
2. **Given** `SONAR_ENABLED` is `true` and a trusted ready pull request, **When** the token is missing, the analysis fails, or there is a new issue, **Then** the job is red.
3. **Given** `SONAR_ENABLED` is `true` and a pull request from a fork or from Dependabot, **When** it runs, **Then** it shows the notice, is not red because of Sonar, and never receives the token.

### Edge Cases

- `SONAR_ENABLED` has another value, such as `TRUE` or `false`: only exactly `true` enables it. Anything else gives the notice.
- The quality gate passes, but has no condition for zero new issues: red, because "zero new issues" was not proven.
- The machine has no address besides loopback: the network test must fail with a clear message, not pass silently.
- The port is taken: tests use a free port, so that parallel builds do not collide.
- The started jar does not become healthy, or a test fails: the process is stopped and its output is shown.
- An action is used from a path in this repository: allowed, because it has the same commit.
- A pull request goes from draft to ready: new runs start (FR-010). A run uses the state that the pull request had when the run was triggered. Going back to draft needs no new run.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | One command | `./gradlew verify` runs every check that needs no account, locally and in CI. | 1, 3 | High | Open |
| FR-002 | Locked versions | Versions of all dependencies, plugins included, are locked. A dependency that is not in the lock state fails the build. | 1 | High | Open |
| FR-003 | Core module | The core is its own module without Spring, storage or other I/O. It holds one small real type: a checked project identifier. Example and property tests prove which identifiers are accepted and refused, and that equal text means an equal identifier. | 1, 2 | High | Open |
| FR-004 | Server jar | The server is another module and builds one Spring Boot jar that starts and answers a health request. | 1 | High | Open |
| FR-005 | Loopback by default | The server listens on loopback only, unless its settings say otherwise. A test proves both directions. | 1 | High | Open |
| FR-006 | Coverage gate | `verify` fails when a module has less than 90 percent line or branch coverage, or has code but no coverage data. No class is left out. The start class is tested by starting it. | 2 | High | Open |
| FR-007 | Architecture gate | `verify` fails when the core uses Spring, storage or an adapter. A permanent test applies the same rule to bad examples that fail (one uses Spring, one uses a file) and to a good one that passes. | 2 | High | Open |
| FR-008 | Repository rules | `verify` fails when a Java file lacks the EUPL-1.2 line or contains a suppression (`SuppressWarnings` or `NOSONAR`), when a GitHub action is not pinned to a full commit, or when the Gradle wrapper properties have no `distributionSha256Sum`. | 2 | High | Open |
| FR-009 | Packaged start test | One test starts the packaged jar as a separate process and asks for its health. | 1 | High | Open |
| FR-010 | CI job | One job named `verify` (the maintainer makes it required) runs the build and tests on draft and ready pull requests and on `main`. Marking a draft ready starts a new run of `verify` and of CodeQL for the same commit. | 3 | High | Open |
| FR-011 | Cancel old runs | A new push stops the older run of the same pull request. | 3 | High | Open |
| FR-012 | Cache | Pull requests only read the Gradle cache. Only `main` writes it. | 3 | Medium | Open |
| FR-013 | CodeQL | CodeQL runs beside `verify` on ready pull requests, on `main` and weekly. | 3 | Medium | Open |
| FR-014 | Dependabot | Dependabot proposes updates weekly, in groups, for Gradle and for GitHub actions. | 3 | Medium | Open |
| FR-015 | Sonar notice | While `SONAR_ENABLED` is not `true`, a ready pull request stays green and shows "Sonar did not run" with the reason, and `main` stays green. An untrusted ready pull request gets the same notice, also when the variable is `true`. A pull request is untrusted when its head is not in this repository, or when its author or the actor of the run is Dependabot. All others are trusted. This is decided from the event, never from an empty token. | 4 | High | Open |
| FR-016 | Sonar required | The Sonar steps are part of the job `verify`. Once `SONAR_ENABLED` is `true`, trusted ready pull requests and `main` need an analysis with zero new issues. A missing token, a failed analysis or a missing zero-issue condition makes that job red. | 4 | High | Open |
| FR-017 | Instructions | The README says briefly how to build, test and start. | 1 | Medium | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Draft time | A draft pull request run takes less than 5 minutes. | Performance | High | Open |
| NFR-002 | Ready time | A ready pull request run takes less than 12 minutes. The `verify` job stops at 12 minutes. | Performance | High | Open |
| NFR-003 | Least privilege | The `verify` job has a read-only token (`contents: read`). Only the CodeQL job may write security events. | Security | High | Open |
| NFR-004 | Secret isolation | The Sonar token reaches 0 pull requests from forks or Dependabot, and only the steps that talk to Sonar. | Security | High | Open |
| NFR-005 | Repeatable tests | A property test that fails prints its seed, and running it again with that seed gives the same values. | Reliability | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Versions | Java 25, Gradle 9.9.4, Spring Boot 4.2.1, ArchUnit 1.5.1 (`archunit-junit6`), JaCoCo 0.8.16, JUnit 6.1.3 as Spring Boot brings it. Verified on 28 December 2026; recheck at the start. JaCoCo and ArchUnit are proven together on Java 25 before anything is built on them. | Technical | High | Open |
| C-002 | No jqwik | jqwik is not used. Property tests use JUnit and a random generator. | Technical | High | Open |
| C-003 | Light CI | No check that the issue does not ask for. One required job. | Technical | High | Open |
| C-004 | Out of scope | Rules, storage, sign-in, MCP, any API besides health, releases, native or container builds, macOS and Windows runs, and an API description check. | Business | High | Open |
| C-005 | Public repository | No private rules, customer names, keys or private plans, also not in test data. | Business | High | Open |
| C-006 | No settings changed | Repository settings, secrets and variables are steps for the maintainer. They do not block this mission. | Business | High | Open |
| C-007 | Delivery | One pull request. Tests are written first, every commit is signed off, and an independent review happens before the merge. | Business | High | Open |

### Key Entities

- **Project identifier**: names one project. It is checked when it is created, so an invalid one cannot exist. Equal text means equal identifier.

## Success Criteria

- **SC-001**: A person with a fresh clone and Java 25 gets from clone to a server that answers in two commands.
- **SC-002**: Each of these, tried once in CI and recorded in the pull request with a link to the run, makes the job `verify` red for the right reason: coverage below 90 percent, a missing licence line, a suppression, and an action that is not pinned. For Spring in the core, the permanent test of FR-007 is the proof.
- **SC-003**: A draft run takes less than 5 minutes and a ready run less than 12, elapsed, CodeQL included. Both times are recorded in the pull request.
- **SC-004**: A reader of a green ready pull request can see on its summary that Sonar did not run, and why.
- **SC-005**: After a second push, no run for the older commit of that pull request stays active.

## Assumptions

- "Spring, storage or an adapter" in the core is checked with an allow list. The core's production classes may use only themselves and Java packages that do no I/O: `java.lang` (with `annotation`, `invoke` and `runtime`), `java.util` (with `concurrent`, `function`, `regex` and `stream`), `java.time` and `java.math`. The classes in them that reach files, processes, the console or a log (`ProcessBuilder`, `Process`, `ProcessHandle`, `Runtime`, `Formatter`, `IO`, `System.Logger`) are not allowed. So `java.io`, `java.nio`, `java.net`, `java.sql`, `java.util.logging` and `java.util.prefs` fail too.
- A draft pull request shows no Sonar notice, because Sonar is only for ready pull requests and `main`.
- The project identifier starts small: 1 to 63 characters, only a-z, 0-9 and hyphens, with a letter or digit first and last. Anything else is refused. A later mission may widen it.
- Real Sonar analysis is not part of this mission's proof. The decision logic and the check of the result are proven with stand-ins, and the pull request says so. Correction during the trials: the repository can already see a `SONAR_TOKEN`, and one real analysis ran by mistake (see the rulings in `tasks.md`).

## Maintainer steps, not part of the mission

1. Before the first merge if possible: a rule on `main` that asks for a pull request and the `verify` check.
2. After CodeQL has run once: make it required too.
3. After the merge: set the main branch of the SonarQube Cloud project to `main`, put `Number of issues on new code = 0` in its gate, then set the variable `SONAR_ENABLED` to `true`. The project and a visible `SONAR_TOKEN` exist already.
