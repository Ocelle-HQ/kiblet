# Mission Specification: Kiblet access: separate doors for the owner and the agents

**Mission Branch**: `feat/kiblet-access`
**Created**: 2026-12-29
**Status**: Draft
**Input**: [Issue 6](https://github.com/Ocelle-HQ/kiblet/issues/6), part of [epic 1](https://github.com/Ocelle-HQ/kiblet/issues/1). Baseline: `main` at `317df70`, plus the core mission ([issue 3](https://github.com/Ocelle-HQ/kiblet/issues/3)), whose contracts are on `feat/kiblet-core`.

## Intent

Only a person may approve a rule. The core already refuses an agent that answers. This mission makes sure that nobody else can come in as that person, and that Kiblet knows which agent it talks to.

- **Actors**: the owner, who is one person; an approving app that the owner uses; agents, each with a key for one project; the operator, who runs the server. The owner and the operator are often the same person.
- **Trigger**: someone starts Kiblet for the first time, an app signs in, the owner makes a project or a key, or an agent calls its address.
- **Outcome**: the owner reaches the owner's addresses, an agent reaches the addresses of its own project, and everyone else gets one and the same refusal.
- **Rule that always holds**: no agent key, in any request, is ever treated as the owner. What is not explicitly opened is closed.

The issue is the confirmed brief. Issues 7 (approving) and 8 (agents) build on these doors.

## Binding decisions

| ID | Decision | By |
|---|---|---|
| BD-1 | The owner signs in with a password. There is one owner account. No passkeys, no codes from a phone. | maintainer, in the issue |
| BD-2 | Some actions ask for the password again. That proof counts for 10 minutes from the moment the password is given, is not made longer by use, belongs to one sign-in and ends with it. | maintainer, in the issue |
| BD-3 | A command on the server's own computer sets a new password and ends all sign-ins. Projects and keys stay. | maintainer, 29 December 2026, DM-01MAZQSZ3VM61NBQSPQCXEXG5C |
| BD-4 | A backup does not hold the owner account, sign-ins or keys. They live in a file of their own beside the rules. After a restore on a new computer the owner makes them again. | maintainer, 29 December 2026, DM-01MAZQT4QKMWGAP397XQVZWXE5 |
| BD-5 | Making a public project private needs a fresh proof, the other direction does not. The general line: what gives an agent more than before asks for it, what takes something away does not. | orchestrator of the programme, not the maintainer, who can overrule it; DM-01MAZR305R0G2NA93KV4G9WCM1 |
| BD-6 | While someone guesses passwords without a pause, an app that never signed in can be kept out until the attack is stopped. This is accepted, and the guide says so. A command that gives a one-time code can be added later. | orchestrator of the programme, not the maintainer, who can overrule it; DM-01MAZT9FWD4R2ZSKDZK0WZ0AR9 |

## Domain Language

| Term | Meaning | Avoid |
|---|---|---|
| **Owner** | The one person who may approve. | admin, user |
| **Owner account** | The owner's name and password, kept once. | |
| **Sign-in** | What an app gets after the password was right. It is a secret that expires and can be withdrawn. | session, token |
| **Fresh proof** | The password given again, for one sign-in, counting 10 minutes. | step-up, sudo |
| **Key** | The secret of an agent, for one project, with an end. | token |
| **Fingerprint** | A value made from a secret, from which the secret cannot be found. | |
| **Door** | A set of addresses with one kind of visitor: the owner's door and the agents' door. | |
| **Refusal** | The one answer for a missing or unusable key or sign-in, an address without a door, an unknown origin, and any owner address while there is no account. A wrong password, a waiting time and a missing fresh proof have their own answers, described in the OpenAPI file. | |
| **Access file** | The file with the owner account, the sign-ins and the keys. | |
| **Origin** | The web page from which a browser sends a request, as the browser reports it. | |

## User Scenarios & Testing

### User Story 1 - The owner account is claimed safely (Priority: P1)

The operator makes the owner account on the server's own computer. Nobody can do it over the network, however early they come.

**Why this priority**: whoever claims the account can approve everything. It is the most sensitive moment.

**Independent Test**: Start from an empty folder. Try to claim over the network and twice on the computer.

**Acceptance Scenarios**:

1. **Given** a new Kiblet, **When** the operator runs one command on the server's computer and types a name and a password, **Then** the owner account exists and the owner can sign in once the server runs.
2. **Given** a running server without an owner account, **When** anyone sends any request over the network, **Then** no request can make the account, every owner address refuses, and the server's log says what to do.
3. **Given** an owner account, **When** someone runs the command again, **Then** it is refused and nothing changes.
4. **Given** no account, **When** two attempts run at the same moment, **Then** exactly one account exists afterwards, with the password of the one that was told it succeeded.
5. **Given** a password that is too short, **When** the operator runs the command, **Then** it is refused with the rule, and no account is made. The same without a real terminal.
6. **Given** a forgotten or leaked password, **When** the operator sets a new one on the server's computer, **Then** the old password and every sign-in stop working, also in a running server. Keys and projects stay, and the next sign-in tells when the password was set.

---

### User Story 2 - An approving app signs in (Priority: P1)

An app on another web address asks the owner for the password and gets a sign-in.

**Why this priority**: without it nobody can use the owner's door.

**Independent Test**: With only the OpenAPI file, write a small client that signs in, looks at the sign-ins and withdraws its own.

**Acceptance Scenarios**:

1. **Given** the right password, **When** an app signs in with its name, **Then** it gets a sign-in with an end time, and can use the owner's addresses.
2. **Given** an expired or withdrawn sign-in, **When** it is used, **Then** the very next request gets the refusal.
3. **Given** two sign-ins, **When** the owner withdraws one, **Then** the other still works.
4. **Given** the app's page is on the list of known origins, **When** the browser asks and sends the request, **Then** it works, and the app can read the answer, refusals included.
5. **Given** any other page, **When** a browser sends a request from it, also with a right key or sign-in, **Then** it is refused before anything else happens.

---

### User Story 3 - A fresh proof for sensitive actions (Priority: P1)

Before Kiblet makes a key, it wants to know that the owner is there now.

**Why this priority**: issue 7 needs the same proof for every yes.

**Independent Test**: Try to make a key with every combination of sign-in and proof, with a clock that the test sets.

**Acceptance Scenarios**:

1. **Given** only a normal sign-in, **When** the owner makes a key, **Then** it is refused, and the answer says that a fresh proof is needed.
2. **Given** a fresh proof, **When** the owner makes several keys within 10 minutes, **Then** all are made, and the end of the proof does not move.
3. **Given** a proof of exactly 10 minutes old, or older, **When** the owner makes a key, **Then** it is refused.
4. **Given** a proof of sign-in A, **When** sign-in B makes a key, **Then** it is refused.
5. **Given** a proof, **When** its sign-in is withdrawn or expires, **Then** the proof is gone too.

---

### User Story 4 - The owner manages projects and keys (Priority: P1)

**Why this priority**: without a key no agent can come in.

**Independent Test**: Make a project and a key, use the key, withdraw it, use it again.

**Acceptance Scenarios**:

1. **Given** a sign-in, **When** the owner makes a project, **Then** it is private until the owner says otherwise, and its name, public or not, and kinds of work can be changed. Making a public project private needs a fresh proof.
2. **Given** a fresh proof, **When** the owner makes a key for a project with an end, **Then** the key is shown in that answer and never again.
3. **Given** keys, **When** the owner asks for the list of a project, **Then** each has its identifier, name, project, begin, end and when it was withdrawn, but not the key.
4. **Given** a key, **When** the owner withdraws it, **Then** the next request with it is refused. No fresh proof is needed, so that it is quick.

---

### User Story 5 - An agent reaches only its own project (Priority: P1)

**Why this priority**: projects stay apart.

**Independent Test**: Compare the complete answers to every kind of wrong key.

**Acceptance Scenarios**:

1. **Given** a valid key for A, **When** it is used on the address of A, **Then** the agent gets in, and Kiblet knows which key it was.
2. **Given** a key for A on B, a wrong, expired or withdrawn key, or no key, **When** the address of B is called, **Then** each gets exactly the same answer, and the same as for a project that does not exist.
3. **Given** an agent key, **When** it is used on any owner address, **Then** it gets the refusal. **Given** a sign-in, **When** it is used on any agents' address, **Then** the same.
4. **Given** a developer adds an address without giving it a door, **When** it is called, **Then** it is closed, and the test that lists all addresses fails.

---

### User Story 6 - Wrong passwords are slowed down (Priority: P1)

**Why this priority**: the password is the only thing between a stranger and every approval.

**Independent Test**: Send many wrong passwords from one address while the owner works from another.

**Acceptance Scenarios**:

1. **Given** many wrong passwords from one place, **When** the next attempt comes from there, **Then** it is refused for a while without looking at the password, and the answer says how long.
2. **Given** a stranger who keeps trying from one address, **When** the owner signs in from another address, **Then** it works.
3. **Given** a stranger who keeps trying, **When** the owner with a valid sign-in gives a fresh proof, **Then** it works.
4. **Given** a stolen sign-in, **When** someone guesses the password through the fresh proof, **Then** they are slowed down in the same way.
5. **Given** a waiting time, **When** it is over, **Then** the right password works. No waiting time is forever, and none is longer than 15 minutes.
6. **Given** someone who guesses without a pause from the same address as the owner, **When** the owner signs in with an app that signed in before, **Then** the right password works at the first attempt.

---

### User Story 7 - An app maker needs only the file (Priority: P2)

**Independent Test**: Change the OpenAPI file in a harmless and in a harmful way and look at CI.

**Acceptance Scenarios**:

1. **Given** the OpenAPI file, **When** a developer builds an app from it, **Then** it explains signing in, how to send the sign-in, the fresh proof, waiting times, refusals and the setting for the app's origin, with examples.
2. **Given** a change that breaks existing apps, **When** CI runs, **Then** it is red. A harmless addition passes.
3. **Given** an address of the owner's door that is not in the file, or the other way round, **When** the tests run, **Then** they fail.

### Edge Cases

- Several keys or sign-ins in one request, another scheme, an empty or a wrong value: the refusal.
- Addresses written in unusual ways (encoded, doubled slashes, dots, semicolons, upper case): never reach another project or another door.
- The clock goes back: a proof or a wait that began in the future does not count.
- Many attempts at the same moment: they count before the password is checked, so they cannot slip past the limit together.
- Kiblet stands behind a proxy, so that all visitors seem to come from one address: see FR-027; the guide says why it matters.
- The rules are restored from an older backup: keys and sign-ins that were withdrawn since then stay withdrawn. On a new computer there is no account and no key: the operator makes the account, the owner makes new keys.
- A key exists, but its project does not (an old backup of the rules): the refusal.
- The owner closes a browser without signing out: the sign-in expires by itself, and the owner can withdraw it from another app.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | Claim | The owner account is made only by a command on the server's own computer, by someone who may write Kiblet's files. No request over the network can make it. It works once; a second attempt, also at the same moment, is refused and changes nothing. The owner's name has at most 100 characters and passes the core's rules for names before anything is stored. | 1 | High | Open |
| FR-002 | Password rules | The password has at least 15 characters (Unicode code points) and at most 72 bytes in UTF-8. The commands ask for it on a real terminal, twice and without showing it. They do not take it from standard input or as an argument; without a terminal they are refused and change nothing. It is stored only in a slow, salted form that cannot be read back. | 1 | High | Open |
| FR-003 | New password | A command on the server's computer sets a new password and ends every sign-in (BD-3). Without an owner account it is refused, names the access file and makes nothing. Both commands find the access file with the same settings as the server, and print the full path of the file they changed. Run under another account than the owner of an existing access file, they are refused. When the claim makes the file, it also prints the account that owns it, because the server must run under that one. A sign-in or fresh proof whose password check began before the change is not given. Both commands work while the server runs, and the server follows from the next request on. | 1 | High | Open |
| FR-004 | No account yet | Without an owner account the server runs, health answers, every other address refuses, and the log names the access file and says how to make the account. | 1 | High | Open |
| FR-005 | Sign in | With the right password and the name of the app, an app gets a sign-in. It works for 12 hours and is not made longer by use. The app's name passes the same rules as the owner's. The answer also says when the password was last set, so that the owner can notice a change that was not theirs. | 2 | High | Open |
| FR-006 | Sign-ins | The owner can see all sign-ins that work (app name, begin, end, which one is this), and withdraw each, also the own one. It is refused from the next request on. | 2 | High | Open |
| FR-007 | Fresh proof | With a valid sign-in, giving the password again starts a fresh proof for that sign-in. The answer says when it ends. It follows BD-2. Signing in alone is no fresh proof. | 3 | High | Open |
| FR-008 | Refused without proof | An action that needs a fresh proof is refused without one, with an answer that differs from the refusal and says that a proof is needed. Only a visitor with a valid sign-in can get that answer. Making a key and making a public project private need a fresh proof (BD-5). Issue 7 can ask for it for any owner address. | 3 | High | Open |
| FR-009 | Slowing down | The 5th wrong password in a row from one place starts a wait of 1 second, and each further wrong one doubles it, up to 15 minutes. During the wait nothing is checked, and an attempt then neither counts nor makes the wait longer; the content of the answer says how long. A place is the visitor's network address when signing in (for IPv6 its /64 network; all loopback addresses together are one place), and the sign-in itself for a fresh proof. An app that signed in during the last 90 days can send that earlier sign-in with the password, also when it has ended (older ones are forgotten at the next sign-in); then that sign-in is the place, not the address. It opens nothing: it only says where wrong passwords are counted. Someone who finds an old one can learn that it is real, and make this one app wait; the app can then sign in without it. The right password sets the count of that place back. An attempt counts before the check, and for one place only one check runs at a time. | 6 | High | Open |
| FR-010 | No lock-out | No wrong passwords from one place delay another place. So someone who never stops guessing can keep an app that never signed in out of the same address, but not an app that signed in before. Someone with very many addresses, or who can invent them (FR-026), can do so from everywhere (assumption 7). At most a fixed number of password checks run at the same moment; at least two of them are kept for fresh proofs and apps that send an earlier sign-in, and at least two for all others. An attempt for which no check is free, or whose place already has one running, is refused at once with a short waiting time and does not count as wrong. Agents and signed-in apps are still answered. | 6 | High | Open |
| FR-011 | Projects | The owner can make a project, list projects, change its name and kinds of work in one action, and make it public or private in another. Neither action touches what the other one sets, so a form that was opened earlier cannot make a public project private again. What the core refuses is passed on with its reason. Before a project is made with an identifier that no project has, every key still stored for that identifier is withdrawn. If the identifier is taken, no key changes. | 4 | High | Open |
| FR-012 | Make a key | The owner can make a key for one existing project with a name and an end. The end is a point in time with its offset, later than now; from that moment on the key is refused. The name follows the same rules as the owner's. The key is in that answer only. Kiblet stores it only as its fingerprint. | 4 | High | Open |
| FR-013 | Keys | The owner can list the keys of a project, also expired and withdrawn ones, and withdraw one. Each entry has identifier, name, project, begin, end and when it was withdrawn, never the key. Withdrawing twice is no error. | 4 | High | Open |
| FR-014 | Agents' address | Each project has its own address for agents. Key and address must belong to the same project. The first address there tells the agent its project and the end of its key, so that a connection can be tried. | 5 | High | Open |
| FR-015 | Who asks | Every request that gets in carries either the owner or one key of one project, never both. While a request is answered, only the access part uses `Kiblet`; other code gets its desk from that part. The server's architecture test checks this. Work that no request starts, such as reading a source, is not covered. In the history an agent's name is the key's name followed by the key's identifier. The identifier is random, so no two keys share it, also after the access file is lost. The list of keys shows the same text, so that an entry can be matched to one key. | 5 | High | Open |
| FR-016 | Doors apart | An agent key is refused on every owner address, a sign-in on every agents' address. The refusal comes before the content is read and before any other code runs. | 5 | High | Open |
| FR-017 | One refusal | No key, wrong, expired, withdrawn, for another project or door, for an unknown project, or for an address without a door: the status, headers and content are the same. No name, project or reason is in it. This also holds with a broken content, another method or an unknown path. The date, and what a named page needs to read the answer, may differ. What the web server cannot read as a request at all is outside this rule. | 5 | High | Open |
| FR-018 | Closed by default | Only the health request is open to everyone, and signing in needs only the password; the preflight question of FR-019 is the only other exception. Every other address is closed until it belongs to a door. A test lists every address of the running server, tries an agent key on each owner address, and fails for an address without a door. | 5 | High | Open |
| FR-019 | Origins | The operator can name the web pages of approving apps, for the owner's door only. The list is empty at first. Each entry is an exact origin (scheme, host, port); with any other entry, such as `*` or `null`, Kiblet does not start. On the agents' door no page is known yet; issue 8 can add a list. For a named page, the browser's preflight question is answered without a secret on every address that is not an agents' address, in the same way whether the address exists, and no code of the address runs. That page can read every answer, refusals and waiting times included. A request with an `Origin` that is not named for its door, or with any `Origin` on the health request, is refused before anything else, also when it equals the address the request was sent to. A request without `Origin` is not refused for that reason. | 2 | High | Open |
| FR-020 | How secrets travel | Keys and sign-ins open a door only in the `Authorization` header, and are never sent in an address or a cookie. Only an ended or earlier sign-in is also sent in the content, when an app signs in again (FR-010). Secrets start with a fixed text that says what they are, so that a leaked one can be recognised. | 2, 5 | High | Open |
| FR-021 | Secrets stay secret | No password, key or sign-in appears in readable form in logs, errors, stored data or a backup, also when the operator sets the whole log to the most detailed level; a test does this. The one exception is a logger of the web server for raw requests that the operator names itself; the guide warns of that. | 1, 4 | High | Open |
| FR-022 | Backups | A backup holds no owner account, sign-in or key (BD-4). Restoring one neither changes nor needs the access file, so it never brings back a withdrawn key, an ended sign-in or an old password. | 4 | High | Open |
| FR-023 | OpenAPI file | The owner's door is described in one OpenAPI file in the repository, with examples and with every refusal. It is enough to build an app from. Every answer of an address that is not a success has one shape with a code; all refusals at the door have the same one. The refusal of a method that a named page may not use comes from Spring and has no code. The file says that new codes and new fields in answers can come, and that an app must accept ones it does not know. | 7 | High | Open |
| FR-024 | File check | CI checks that the file is valid, that its examples fit, and that a change does not break existing users. It compares with the file on the target branch, if there is one, and follows the rule of FR-023. | 7 | High | Open |
| FR-025 | File equals server | A test proves that the addresses of the owner's door and those in the file are the same, and that real answers fit the file. | 7 | High | Open |
| FR-026 | Guide | A guide explains the first start, with the call of both commands for a service and for a container (with a terminal, under the account of the server), the encrypted connection and the proxy setting, the origins, and what to do when a key, a sign-in or the password leaks. It says plainly: an agent under the same computer account as Kiblet can make the owner account, set a new password, or change the access file, and then approve as the owner; asking on a terminal does not stop it. So run Kiblet under an account that agents cannot use, or on another computer. Only that account may be able to write the settings and the folders of the access file and the rules database. If the password suddenly fails, or was set at a time the owner does not know, set a new one and check keys and projects, and approvals as soon as they have addresses (issue 7). An agent on the owner's computer may also find the password or use an open app. Visitors behind one address share one waiting time. Whoever can reach Kiblet from the address of a named proxy can invent visitor addresses and is not slowed down. The same holds for a visitor whose own address is in a named network, so name only the proxies, and let the proxy replace `X-Forwarded-For`. A program that takes Kiblet's port while Kiblet is stopped gets the password from the app: where agents run on the same computer, let Kiblet itself hold a certificate that the app checks (a proxy on the same computer does not help, because it hands the password to whoever has the port), or keep the agents in a container or on another computer; and write 127.0.0.1, not localhost. If agents run on the computer of the proxy, only the proxy may be able to reach Kiblet's port, for example in a container network of their own; otherwise leave the setting empty and let the proxy remove `X-Forwarded-For` and `Forwarded`; then all visitors behind the proxy share one waiting time, and anyone who can reach the proxy can keep out an app that never signed in. The access file is not in the backup: on a new computer the account and the keys are made again. A copy of the whole folder or machine does hold it, and restoring that brings back the old password and withdrawn keys: then set a new password and withdraw the keys before others can reach Kiblet. | all | Medium | Open |
| FR-027 | Behind a proxy | A setting names the addresses of the operator's proxies. It is empty at first. Only for a request from such an address does Kiblet read the forwarded visitor address: the last one that is not itself one of these proxies. From any other sender the header is never believed, and a sign-in that carries one is refused with an answer of its own that names the setting, before the password is looked at: so a forgotten setting shows at the first sign-in. A test sends a forged header directly and through the proxy. | 6 | High | Open |
| FR-028 | Access file | The owner account, sign-ins and keys are in a file of their own. By default it is in the folder of the file that the setting for the rules database names, also when another adapter is used; a setting names another place. A start that is refused because of the rules adapter does not make it. Its layout changes are numbered and only go forward; a newer or foreign file is refused and left untouched. | 1 | High | Open |
| FR-029 | Health asks | The health answer says that the server is up only when the rules store and the access file answer. It says no more than up or down, and nothing about the cause; the log has it. A stranger who asks without a pause causes at most one such question in 10 seconds. It finds a store that gave up and damage in the projects and rules it reads, not damage in every part of the file. | 5 | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Unguessable | Every key and sign-in holds at least 256 random bits. | Security | High | Open |
| NFR-002 | Same work | Every kind of wrong key takes the same steps up to the refusal: one look-up by fingerprint, no question about the project. Only for a key that is good for this address does Kiblet ask whether the project exists; if not, the refusal. No timing test is made. | Security | Medium | Open |
| NFR-003 | Survives a crash | A confirmed account, key, withdrawal or new password survives a killed process, with the same database settings as the rules. | Reliability | High | Open |
| NFR-004 | Private files | On a system with POSIX permissions, only the account that runs Kiblet can read or write the stored access data. | Security | High | Open |
| NFR-005 | Light CI | A draft run stays under 5 minutes, a ready run under 12. The pull request says what this mission adds; more than 90 seconds is discussed first. | Performance | High | Open |
| NFR-006 | Coverage | At least 90 percent line and branch coverage in every module. | Maintainability | High | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Existing parts | Spring Security's own parts come before own security code. Own code is named and justified in the plan. | Technical | High | Open |
| C-002 | Pure core | The core stays free of Spring, storage and other I/O. | Technical | High | Open |
| C-003 | Other adapters | A storage adapter for rules from outside this repository does not have to store accounts, sign-ins or keys. | Technical | High | Open |
| C-004 | Loopback | The server listens on loopback by default. | Technical | High | Open |
| C-005 | Pinned | Every new dependency or tool has an exact version, and a checksum where it is not covered by the lock files. | Technical | High | Open |
| C-006 | Out of scope | Proposals and answers, MCP, more than one owner, roles, passkeys, signing in through another service, any screen, deleting projects. | Business | High | Open |
| C-007 | Public repository | No private rules, customer names, keys or private plans, also not in examples. | Business | High | Open |
| C-008 | Delivery | One pull request, tests first, every commit signed off, and one review that looks only at security. | Business | High | Open |
| C-009 | Port | Access data is reached through its own port, and its tests are written against that port. | Technical | High | Open |

### Key Entities

- **Owner account**: name, protected password, when it was last set. At most one.
- **Sign-in**: identifier, fingerprint, app name, begin, end, begin of the fresh proof if there is one.
- **Key**: identifier, fingerprint, project, name, begin, end, when withdrawn.
- **Origin list**: web pages of approving apps, from the settings.

## Success Criteria

- **SC-001**: On 100 percent of the owner's addresses an agent key is refused, and on 100 percent of the agents' addresses a sign-in is refused.
- **SC-002**: The complete answers to all kinds of wrong keys are the same, in 100 percent of the compared cases.
- **SC-003**: With a stranger trying without a pause from one address, the owner signs in from another at the first attempt.
- **SC-004**: Someone who follows the guide once from an empty folder has an owner, a project, a key and an agent request that gets in.
- **SC-005**: A test client written from the OpenAPI file alone signs in, gives a fresh proof and makes a key.
- **SC-006**: Every harmful change in a prepared set makes the check red, and every harmless one passes.

## Assumptions

1. **Claim on the computer.** The issue says that the account is made at the first start and works once. A command on the server's computer is the careful reading: there is no moment in which a stranger can be first.
2. **A new password** and **the access file outside the backup** are decided (BD-3, BD-4).
3. **Whoever controls the server's computer account** can change its files, so Kiblet does not defend against that. The guide says so.
4. **12 hours** for a sign-in: every sensitive action asks for the password anyway.
5. **Other changes to a project** need only a sign-in. Making a project public shows nothing without the separate yes of the core.
6. **The owner's name** is asked once, because the history keeps who answered.
7. **A flood from very many addresses** is for the proxy or firewall, not for Kiblet. It can keep out an app that never signed in while it lasts, but no app that is signed in or signed in before. Someone who may open some thousand connections and holds them open can keep everybody out while it lasts; afterwards Kiblet answers again without a restart. Limit the connections of one address in the proxy or firewall.
