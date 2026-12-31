# Mission Specification: Kiblet charter: publish approved rules for Spec Kitty

**Mission Branch**: `feat/kiblet-charter`
**Created**: 2026-12-31
**Status**: Draft
**Input**: [Issue 24](https://github.com/Ocelle-HQ/kiblet/issues/24). Baseline: `main` at `5c1dee4`.

## Intent

Some people already use the [charter service](https://github.com/open-kitty/spec-kitty-charter) of Open Kitty. It gives agents and Spec Kitty missions the guidance of a project. This add-on copies the rules of a Kiblet project into a charter there and keeps the copy right.

- **Actor**: the person who runs Kiblet turns it on. The owner looks at its state. Agents read the charter.
- **Trigger**: the owner approves, changes or withdraws a rule.
- **Outcome**: the charter of that project follows without anyone doing something.
- **Rule that holds after every successful publication**: a charter has exactly the rules that an agent of that project gets from Kiblet. It is a copy that can be thrown away, and never changes a rule.

The issue is the confirmed brief; there was no discovery interview.

## Domain Language

| Term | Meaning | Avoid |
|---|---|---|
| **Charter service** | The program of Open Kitty. Somebody else runs it. | |
| **Pack** | A set of rules that the charter service stores as one unit, with a version. | |
| **Activation** | What the charter service calls the choice of packs that counts for one project. Agents name it when they ask. | |
| **Charter** | The pack and the activation that Kiblet makes for one project. Both have the same name. | |
| **Named project** | A project that the settings name for publishing. | |
| **Publication** | One attempt to make the charter of one project right. Kiblet reads what is there, writes only what differs, and reads back what it wrote. | sync, look |
| **Up to date** | The last publication that ended found pack and activation at the service as Kiblet would send them, apart from the number of the version, and the owner stored no change since it began. | synced |
| **Kinds** | Kinds of work of a project, as in Kiblet. | |

## User Scenarios & Testing

### User Story 1 - The charter follows the rules (Priority: P1)

The owner approves a rule, and an agent that reads the charter gets it.

**Independent Test**: a Kiblet with a stand-in for the charter service that keeps what it is sent; recorded once against the real one.

**Acceptance Scenarios**:

1. **Given** a named project, **When** a rule is approved, replaced by a newer version, or withdrawn, **Then** its charter shows that without a restart of anything.
2. **Given** a change that is not about one rule: the kinds of the project change, it becomes public or private, a rule gets a public permission, or a rule for all projects changes, **Then** each charter it touches follows.
3. **Given** a proposal that waits, was rejected or has ended, **Then** neither it nor its number appears in a charter.
4. **Given** Kiblet was stopped while the charter was changed or lost, **When** it starts, **Then** the charter becomes right.
5. **Given** a project without rules in force, **Then** its charter exists and has no rules.

### User Story 2 - The charter never says more, and never less (Priority: P1)

**Independent Test**: random rules in private and public projects; the content of the charter is compared with the answer of `get_rules` without kinds and files.

**Acceptance Scenarios**:

1. **Given** any history of rules, **Then** the charter has exactly the rules of that answer, with the same text, reason, version and links.
2. **Given** a public project and a rule or version without a public permission, **Then** its charter is the same, letter by letter, as without it, except for the number that orders the versions of a pack. Nor does it lead to a new version. One thing can be noticed, as in `get_rules`: if it replaced a rule that the project had, that rule is gone, and nothing says why.
3. **Given** a project becomes public, **Then** the next publication removes what it may no longer see.
4. **Given** a rule only for some kinds, **When** an agent tells the charter service another kind that the pack declares, **Then** the service marks the rule as one that does not fit, and still returns it. **When** it tells no kind, the rule is returned too.
5. **Given** a rule that has paths, or a kind that the pack does not declare (FR-006), **Then** it has no condition, and the charter shows beside its text the kinds and paths that it is for.

### User Story 3 - The charter service is away or in the way (Priority: P1)

**Independent Test**: the stand-in refuses, hangs, answers slowly or wrongly, loses answers, and comes back.

**Acceptance Scenarios**:

1. **Given** the charter service is stopped, hangs or answers nonsense, **Then** an approval, `get_rules`, and the start and stop of Kiblet work and do not wait for the charter service.
2. **Given** it comes back, **Then** the charter becomes right by itself; the next attempt is due at most 10 minutes later.
3. **Given** Kiblet is killed at any moment of a publication, or the answer is lost, **Then** the charter has the old or the new rules (at the first publication perhaps none yet), never a mixture, and becomes right with the next attempt or after the next start.
4. **Given** rules change while a publication runs, **Then** the last state of the rules is what ends up in the charter.
5. **Given** a person changed Kiblet's pack or activation by hand, **Then** the next publication puts Kiblet's own back; it is due at most 10 minutes later. If the activation no longer names Kiblet's pack, the name is taken (scenario 6).
6. **Given** a pack or an activation with the name that Kiblet would use, which is not Kiblet's (FR-011), **Then** it is not changed, and the owner sees that the name is taken.

### User Story 4 - The owner sees and asks (Priority: P1)

**Acceptance Scenarios**:

1. **Given** the add-on is on, **When** the owner asks, **Then** each named project says whether its charter is up to date, since when, and if not what went wrong and since when.
2. **Given** a failed publication, **When** the owner asks for a new attempt, **Then** it begins as FR-007 says, and the request does not wait for it.
3. **Given** a project and kinds of work, **When** the owner asks what an agent gets, **Then** the answer has exactly the rules of `get_rules` for them, how many rules are left out because of the kind, and how many because the project is public. This works with the add-on off too.
4. **Given** the add-on is off, **When** the owner asks for the state, **Then** the answer says that it is off.
5. **Given** a key of an agent, **When** it calls one of these addresses, **Then** it gets the usual refusal.

### User Story 5 - Turning it on (Priority: P1)

**Acceptance Scenarios**:

1. **Given** no setting for it, **Then** Kiblet makes no connection, starts no thread for it, and says nothing about it in the log.
2. **Given** settings that are wrong (no address, no name of a token file, no project, a wrong identifier, an address over HTTP to another computer), **Then** Kiblet does not start and says which setting is wrong, without its value.
3. **Given** somebody follows the guide with a released charter service, **Then** a real agent gets the rules of its project from the charter.
4. **Given** the token file gets another token, **Then** the next attempt uses it without a restart.

### Edge Cases

- A named project does not exist yet: nothing is published, the owner sees why, and it is published when it is made.
- The token may read but not write, or registration is off in the charter service: the owner sees which of the two it is.
- The name of a charter is `kiblet-` and the project identifier. If the charter service does not accept that (two hyphens in a row, or too long), it gets another name that begins the same. The name is made from this identifier alone and is always the same for it. That two projects get the same name is so unlikely that Kiblet does not prevent it; the second then sees that the name is taken (FR-011). The owner sees the name.
- The text of a rule has quotes, line ends, emoji, or looks like YAML: it arrives unchanged.
- The pack or the activation was removed by hand, or Kiblet stopped between making the two: what is missing is made. The clock of the computer went back: publishing still works.
- A project is taken out of the settings, or the add-on is turned off: the charters stay as they were and grow old. The guide says so, and how to remove them after that: while Kiblet still names a project, it makes a removed charter again.
- Two Kiblets publish a project with the same identifier to one charter service: not supported. The guide says so.
- Another pack of the charter service can stand in the way: it refers to a rule that has to leave the charter, or it depends on Kiblet's pack with a version range that the next version is outside. The service then refuses the whole publication. The charter stays as it was, Kiblet keeps trying, and the owner sees `held-by-a-pack`. Kiblet does not change the other pack and puts nothing in the place of the rule. The guide says how to find and remove that tie, and advises to name the pack in an activation instead of depending on it or referring to its rules.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | Off by default | Without its settings the add-on does nothing, as in story 5. | 5 | High | Open |
| FR-002 | Settings | Address, token file and named projects. The projects, `kiblet.charter.projects`, are a list as Spring binds lists: `shop,docs`, or numbered entries such as `kiblet.charter.projects[0]`. Both forms at once stop the start with a message, because Spring would pass over the numbered ones and say nothing. The address is `https`, or `http` to this same computer: the host is written as `localhost`, an IPv4 address of 127.0.0.0/8, or `[::1]`, and no name is looked up to decide it. It has no user, query or fragment. Once any setting of the add-on is there, one that is missing, badly formed or unknown, or a project named twice, stops the start with a message that names the place and shows no value. The variables that Kubernetes makes for a Service are not settings. The token file is read at each publication, not at the start. If it is missing, is not a regular file, or is not one line of visible ASCII characters, that is the failure `token-file`. | 5 | High | Open |
| FR-003 | One charter for each | A successful publication leaves a named project one pack and one activation of the same name, which hold nothing that Kiblet did not put there. Kiblet sends nothing for a project that is not named; a rule for all projects reaches the service only in the charters of named projects. Anyone with an activation of their own can name the pack in it. | 1 | High | Open |
| FR-004 | Exactly the rules | The content is made from one answer of the project's own desk, the one that `get_rules` gives without kinds and files. Nothing else about rules is read. Nothing in the pack or the activation shows more about a rule that was left out than `get_rules` does. | 2 | High | Open |
| FR-005 | A rule in the charter | It shows what `get_rules` shows of it: priority, identifier of rule and version, number, text, reason, "for all projects", kinds, paths, source, links. Rules of every priority are to be followed. Exceptions are not sent. One fixed sentence says that they are asked for in Kiblet; it is always there, whether one exists or not. One activation can name the packs of several projects, also when they share a rule. The charter service also lists rules by a title alone: the title never looks like the whole rule if it is not, and shows nothing that the rule itself does not show. | 2 | High | Open |
| FR-006 | Kinds as a condition | The pack declares every kind of its project that the charter service accepts as a name, also one that no rule names; it does not accept two hyphens in a row. A rule that has kinds, no paths, and only kinds that the pack declares, gets the condition that one of them fits. Every other rule has none, so in doubt the agent gets it. A read that names a kind that the pack does not declare is refused by the charter service and gives no rule, where Kiblet would give rules. Kiblet cannot change that; the guide says that the agent then asks again without kinds. | 2 | High | Open |
| FR-007 | Follows changes | Every change that the owner makes, and a start of Kiblet, leads to a publication of every named project. Nobody else can change what a project gets. A project also gets one after 10 minutes without one, at the end of a wait (FR-009) and when the owner asks (FR-014). It begins within 2 seconds, also during a wait; if another one runs, when its turn comes. One runs at a time, and the projects take turns. Changes that come before it begins share it. A charter that is known to be right is not written; after an upload whose end was not seen it is not known. | 1, 3 | High | Open |
| FR-008 | Whole or not at all | The rules of a project change in the charter service in one step. | 3 | High | Open |
| FR-009 | Tries again | After a failure Kiblet tries again by itself, first after 5 seconds, then after longer waits, never more than 10 minutes. | 3 | High | Open |
| FR-010 | Never in the way | No call to the charter service is made inside a change, a read or write of the store, or a request of an agent or the owner. Every call has a time limit until its whole answer is read, and a limit for the size of the answer. A publication as a whole ends after at most 2 minutes. Whatever ends it early counts as a failure, and later ones still happen. | 3 | High | Open |
| FR-011 | Only its own | Kiblet changes only what is its own, checks that at the moment of writing, and never removes a pack or an activation. **A pack is Kiblet's** if it declares the pack identifier that Kiblet makes from the project identifier. **An activation is Kiblet's** if it names the pack of the same name and that pack is Kiblet's. Kiblet reads both before it writes either. If the pack is not Kiblet's, the name is taken and nothing is written. Otherwise the pack is made or kept right, and then the activation. An activation that the service cannot read because the pack is missing is judged after the pack is made. If it is not Kiblet's, or the service itself still calls it unreadable, the name is taken too: it is not written, but the pack is still kept right, because others may name it. A service that is down, slow or refuses the token never means that the name is taken. | 3 | High | Open |
| FR-012 | Token | The token goes only to the address in the settings. Kiblet builds every address from that one, its own names and, to ask how a publication stands, the identifier that the service gave for it, used only if it has the form of one. It follows no redirect, link or address from an answer. Over `http` it uses no proxy. The token never appears in a log, an error, the state for the owner or a name, and no text or reason of a rule appears in a log, an error or that state. Nothing that the charter service answers is shown or logged except numbers, and words that Kiblet knows. | 5 | High | Open |
| FR-013 | State for the owner | The owner's addresses give for each named project: the name of its charter; whether it is up to date and since when; if not, the reason from the list below and since when. A time is when the change was stored or when Kiblet first saw the state. If a publication after a change finds nothing to write, the charter counts as up to date since the same time as before. What may have been so before the last start is shown as "since at least the start", never with a guessed time. The log says when a failure begins, when its reason changes and when it ends, with the same reason. | 4 | High | Open |
| FR-014 | New attempt | The owner can ask for a new attempt for one named project; it begins as FR-007 says. For any other project, or with the add-on off, the request is refused. | 4 | High | Open |
| FR-015 | What an agent gets | For any project, named or not, and kinds of work: the rules as `get_rules` picks them without files, from the same code and in the same order, with the fields of FR-005; whether the kinds could be used; and two numbers. *Left out because of the kinds*: the rules that the project gets without kinds but not with these; 0 if the kinds could not be used. *Left out because the project is public*: the rules in force for this project or for all projects that it does not get because they have no public permission; 0 for a private project. Exceptions are not part of it; the owner reads them where they are today. | 4 | High | Open |
| FR-016 | Versions of the service | Kiblet asks for the version of the charter service before it writes, at each attempt. It publishes to 0.2.x and 0.3.x. With any other it writes nothing, and what was published before stays there. The owner sees `version-not-supported`, and since when (FR-013). | 5 | High | Open |
| FR-017 | Guides | A guide `docs/charter.md`: turning it on; the scopes that the token of Kiblet and the one of an agent need; how an agent is connected and names its kinds, for each supported line (0.2 has no MCP, so there an agent asks over HTTP); how it gets the whole text of every rule, because the usual list has only titles; how to use the pack in an activation of one's own, also with Spec Kitty, and with packs of several projects (then a kind is written with the name of the pack before it); what is not the same as asking Kiblet; removing a charter; every reason of FR-013 and what to do. It says clearly that **a key that may read one charter can read all of them**. So one charter service holds only projects whose agents may read each other's rules. A private project that others must not read needs a charter service of its own, and an agent of a public project gets no key to a service with a private one. Kiblet publishes to one service only. An agent never gets a token that may write, because it could change what other agents read. `README.md`, `docs/agents.md`, `docs/approving-app.md`, `docs/operating.md` and `openapi/owner.yaml` say what is new. | 5 | High | Open |
| FR-018 | Pack version | The version of a pack is made only from the clock, what the service says about versions of this pack, and the content that is sent. Nothing about history, other projects or rules left out goes into it. It is higher than the stored one, also after a person uploaded a higher one or the clock went back. If the service says that a number was used before, Kiblet takes a higher one. If it has taken none when the publication ends (FR-010), that is `refused`. | 2, 3 | High | Open |

**Reasons why a charter is not up to date** (more can come; an app shows one that it does not know as it is):

- `pending`: no failure; a change is not yet published, or the first publication since the start has not ended. A publication after 10 minutes does not make a charter that is right `pending`. A failure stays the reason, also during new attempts and after new changes, until a publication succeeds or fails for another reason.
- In Kiblet: `no-project` (the project does not exist), `own-store` (Kiblet cannot read its own rules; nothing is sent), `token-file`.
- Access: `token-refused`, `may-not-read`, `may-not-write`, `registration-off`.
- The service: `unreachable` (also TLS), `too-slow`, `version-not-supported`, `bad-answer` (not understood, too long, or the charter is not right after the service said that it is).
- The content: `name-taken`, `held-by-a-pack` (another pack stands in the way), `too-large`, `refused` (for another cause).
- `other`.

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Quick | With the charter service on the same computer and one named project of 100 rules, a change is in the charter within 5 seconds. With more projects it can take longer, because they take turns. | Performance | High | Open |
| NFR-002 | No cost when off | With the add-on off, the start loads no class of an HTTP client for it, and no thread of it exists. | Performance | High | Open |
| NFR-003 | Light CI | `verify` needs no charter service and grows by at most 30 seconds. Tests against a released charter service are in the repository and run with one command that gets its address and its token file; SC-003 uses them. | Performance | High | Open |
| NFR-004 | Coverage | At least 90 percent line and branch coverage in every module. | Maintainability | High | Open |
| NFR-005 | Stop | A stop of Kiblet stays within its 10 seconds while a call to the charter service hangs. | Reliability | High | Open |
| NFR-006 | Memory | The guide says how much memory Kiblet needs with the add-on on, measured with 3,000 rules of 9,000 characters of one byte. It also says that the charter service takes at most 32 MiB for one project, and that above that no change reaches the charter (`too-large`). | Performance | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Pure core | The core stays free of Spring, storage and HTTP. No language model. | Technical | High | Open |
| C-002 | One guard | `ProjectDesk` with `Sight` decides what a project gets. There is no second filter. | Technical | High | Open |
| C-003 | No table | No table, no migration, no file. The state is found again from the charter service. | Technical | High | Open |
| C-004 | Existing apps | The change to the OpenAPI file breaks no existing app. | Technical | High | Open |
| C-005 | Used again | What notices a change and tries again knows nothing about charters and hears of every stored change, whoever made it, so that issue 33 can use it. | Technical | Medium | Open |
| C-006 | Out of scope | Exceptions and drift in the charter; rules from other packs; starting, installing or cleaning up a charter service; reading rules from a charter; Spec Kitty itself; two Kiblets that publish a project with the same identifier to one charter service. | Business | High | Open |
| C-007 | Public repository | No private rules, customer names, keys or private plans. | Business | High | Open |
| C-008 | Delivery | One pull request, tests first, signed-off commits. | Business | High | Open |

### Key Entities

- **Named project**: project, name of its charter.
- **State of a charter**: up to date or not, since when; the reason and since when, as in FR-013. Only in memory.

## Success Criteria

- **SC-001**: Every acceptance criterion of issue 24 has a test or a recorded run that names it.
- **SC-002**: Over random histories, for private and public projects, the rules in the charter equal those of `get_rules` in every field of FR-005, and a hidden rule changes nothing in what is sent, except that a rule which it replaced is gone.
- **SC-003**: For each form of rule (no kind, kinds, paths, both, a kind that the project does not have, a kind with two hyphens in a row) and each choice of kinds that the pack declares, also none, every rule that Kiblet gives is returned with its whole text, when asked for as the guide says, by the real charter service and not marked as one that does not fit. A read with any other kind is refused, and the same read without kinds gives every rule. An activation that names the packs of two projects with a shared rule is accepted.
- **SC-004**: With the charter service killed, hanging or answering slowly, an approval takes no longer than 100 ms more than without the add-on.
- **SC-005**: A test cuts a publication after each single call, and loses each answer. After each cut the charter has all the old or all the new rules (at the first publication perhaps none yet), and it becomes right at the next attempt. A service that never finishes, and one that reports success and stores nothing, end as not up to date.
- **SC-006**: One recorded run against released services of every supported line shows stories 1 to 3 and 5, with a real agent that is connected as the guide says for that line.
- **SC-007**: A token with a known text is in no line of the log, no answer and no error over all failures of the tests, also when its file has two lines or a character that cannot be sent.
- **SC-008**: For every reason of FR-013 a test shows it to the owner, and "up to date" after the cause is gone. After a restart, what may have begun before it is shown as "since at least the start". A request of the owner does not wait for the next retry.
- **SC-009**: Over random histories and kinds, the owner's list and `get_rules` have the same rules in the same order, and these plus the two numbers of FR-015 are all rules in force for this project or for all projects.
- **SC-010**: A pack or activation that is not Kiblet's is byte for byte the same after publications, a new attempt and a restart. If only the activation is not Kiblet's, Kiblet's pack still follows the rules. What is Kiblet's and was changed by hand, also with a higher version, is put back.

## Decisions

- **BD-1 Versions of the charter service.** Answered on 31 December 2026 by the orchestrator of the programme, not by the operator, who is told and can still turn it (`01MB4SD6DVTENFS2TP37R1G9T0`): 0.2 and 0.3 are supported and tested. With any other version Kiblet publishes nothing, and the owner sees why, and that the charter is behind and since when.

Taken earlier by the operator, not reopened: the charter is only a copy of approved rules and off by default; a charter never changes a rule; agents never approve; projects stay apart; no language model inside Kiblet.

## Assumptions

1. **A project that is taken out of the settings keeps its charter.** Kiblet never removes one, so nobody loses something that they built on it.
2. **A publication after 10 minutes without one** is how a change by hand is noticed. It is a fixed value, no setting.
3. **While Kiblet does not or cannot publish, the old charter stays**, also with rules that the project may no longer see. Only a person can remove it. While the add-on is on and the project is named, the owner sees that it is not up to date.
4. **The numbers of what is left out are only for the owner.** No agent sees them.
