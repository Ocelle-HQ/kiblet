# Mission Specification: Kiblet source: notice new, changed and replaced decision records

**Mission Branch**: `feat/kiblet-source`
**Created**: 2026-12-29
**Status**: Draft
**Input**: [Issue 5](https://github.com/Ocelle-HQ/kiblet/issues/5), part of [epic 1](https://github.com/Ocelle-HQ/kiblet/issues/1). Baseline: `main` at `317df70`, plus the core mission ([issue 3](https://github.com/Ocelle-HQ/kiblet/issues/3)), which is not merged yet.

## Intent

Many teams write their decisions down. Kiblet follows those records and notices when one is new, changed or replaced, so that an agent can turn it into a proposed rule.

- **Actor**: the operator names a source. Kiblet reads it. Later missions show the result to agents (issue 8) and to the owner (issue 7).
- **Trigger**: a new revision on the configured branch.
- **Outcome**: each change is reported once: to agents when it is clear, to a person when it is not.
- **Rule that always holds**: Kiblet notices, it does not interpret. If it cannot tell, a person decides. Nothing in a source ever changes an approved rule.

The issue is the confirmed brief.

## Domain Language

| Term | Meaning | Avoid |
|---|---|---|
| **Source** | A folder on one branch of one git repository, named by the operator. | feed |
| **Record** | One file in a source that says `kind: ADR`. Known by its source and the number in its title. | document, ADR |
| **Decision** | One numbered point of the "Decision" section. A record without such a list is one decision. | rule |
| **Page status** | The field `doc_status`. | |
| **Text status** | What the "Status" section says. | |
| **Counts** | A record or decision that both statuses give as accepted, and that no other record replaces. A record that a person answered "accepted" counts too, while the answer holds. It does not replace another by that. | valid, active, in force |
| **Reading** | One look at the newest revision of a source. | sync, poll |
| **Report** | The entry Kiblet makes when a record changed in a way that matters. | event |
| **Question** | What waits for a person: a record, the decisions it is about, and the reason. | task |
| **Dealt with** | An agent or the owner has looked at a report; it no longer waits. | done |

"In force" is only said of rules.

## What happens with a record

```mermaid
flowchart TD
    F[File in the folder] --> R{Can it be read?}
    R -- no --> M[Clear message for the owner]
    R -- "yes, not a record" --> X[Nothing]
    R -- yes --> S{Do both statuses agree?}
    S -- no --> P[Waits for a person]
    S -- "yes, not accepted yet" --> W[Watched, nothing reported]
    S -- "yes, ended" --> E[No longer counts: reported only if agents had it]
    S -- "yes, accepted" --> C{Does another record replace it?}
    C -- "yes, the whole record" --> E
    C -- "no" --> A[Reported to agents]
    C -- "yes, and exactly which decisions" --> A
    C -- "yes, but not clear what" --> P
```

## User Scenarios & Testing

### User Story 1 - A decision is noticed (Priority: P1)

A team merges a decision record. Without anyone telling Kiblet, it waits for an agent, with its text and a link to exactly that text.

**Why this priority**: This is what the mission is for.

**Independent Test**: Make a local repository, commit records, read, and look at what is reported.

**Acceptance Scenarios**:

1. **Given** a source with accepted records, **When** Kiblet reads it for the first time, **Then** each record that counts is reported once, with revision, file and link.
2. **Given** a source that was read, **When** the same revision is read again, **Then** nothing is reported. The same holds for a new revision that changes no record.
3. **Given** a record that was reported, **When** its words change, **Then** it is reported once as changed, and the report names the sections and decisions that differ.
4. **Given** a record of which only line breaks, spacing, emphasis or `updated` changed, **When** it is read, **Then** nothing is reported.
5. **Given** a record on another branch or in a pull request, **When** Kiblet reads, **Then** it is not reported.
6. **Given** a reading that is cut off at any point, **When** Kiblet starts again, **Then** each change is reported once: none is lost and none is double.
7. **Given** a file that got another name, with the same number and words, **When** it is read, **Then** nothing is reported, and the link leads to the new place.
8. **Given** a reported record, **When** a newer one says exactly "Supersedes" it, **Then** it is reported once as no longer counting.

---

### User Story 2 - Kiblet does not guess (Priority: P1)

Something in the records does not fit together. A person gets one question with the reason, and agents are not given the record as a decision.

**Why this priority**: A wrong guess would put a decision that no longer counts in front of the owner as if it did.

**Independent Test**: Read copies of DocKitty's records 0045, 0064 and 0095, and made-up records for every row of the tables below.

**Acceptance Scenarios**:

1. **Given** record 0064 with the page status `active` and the text "Superseded by", **When** it is read, **Then** it waits for a person and is not offered to agents.
2. **Given** records 0045, 0064 and 0095 together, **When** they are read, **Then** decisions 4, 5 and 6 of 0045 are reported to agents as they are. Decisions 1, 2 and 3 wait for a person.
3. **Given** a record that counts and says exactly "Supersedes decision 2 of" an older one, **When** it is read, **Then** decision 2 of the older record is reported as replaced and by which record. Its other decisions stay as they are.
4. **Given** a record that says it supersedes a part of another without naming a decision, **When** it is read, **Then** the older record waits for a person, with that sentence as the reason.
5. **Given** a record that is `active` but "Proposed", **When** it is read, **Then** it is never offered to agents as a decision (FR-010). **When** its text later says "Accepted", **Then** it is reported as new.
6. **Given** a question that a person answered, **When** a later revision changes only other text of that record, **Then** the person is not asked again. **When** the reason or the decision itself changes, **Then** they are.
7. **Given** a reported record that still waits for agents, **When** its page status stops agreeing with its text, **Then** its report no longer waits and one question opens. **When** the status is put right with the same words, **Then** the report waits again.
8. **Given** the question about decisions 1, 2 and 3 of 0045, **When** a person answers "left out", **Then** decisions 4, 5 and 6 stay as they are.
9. **Given** a record that replaced another one, **When** its file is gone or it is only proposed again, **Then** a person is asked about what it had replaced. It is not offered as a decision again by itself.

---

### User Story 3 - A source never changes a rule (Priority: P1)

A record is replaced, removed or unreadable, or the whole source is gone. Every approved rule stays in force until a person answers.

**Why this priority**: It is the promise of the product.

**Independent Test**: Approve rules, then remove, replace and break records and take the source away. Compare the rules before and after.

**Acceptance Scenarios**:

1. **Given** an approved rule that comes from a record, **When** that record is replaced, removed or broken, **Then** every rule and its history are the same as before.
2. **Given** a record that counted, **When** its file is gone, **Then** a person gets a question.
3. **Given** a source that cannot be reached, or whose branch or folder is gone, **When** Kiblet reads, **Then** nothing is reported as removed, the owner can see since when and why it fails, and other sources are still read.
4. **Given** that source comes back, **When** Kiblet reads, **Then** it goes on, and only what changed is reported, once.

---

### User Story 4 - One bad file does no harm (Priority: P2)

A file is broken, too large or hostile. The owner gets a clear message, and the other records are read.

**Why this priority**: The text comes from outside. A mistake in one file must not stop the rest.

**Independent Test**: Put one file of each bad kind beside good records.

**Acceptance Scenarios**:

1. **Given** a file with broken fields, one without a "Status" section, one that is not UTF-8, one above the size limit, and a symbolic link, **When** Kiblet reads, **Then** each gives a message with the file and the reason, and all other records are reported.
2. **Given** two files with the same record number, **When** they are read, **Then** both give a message and neither is reported.
3. **Given** a record that was fine and is now broken, **When** it is read, **Then** a person gets a question, and its earlier report no longer waits for agents.
4. **Given** a record with a link, a script or instructions for an agent in its text, **When** it is read, **Then** Kiblet follows and runs nothing and returns the text as it is.

---

### User Story 5 - The operator connects a source safely (Priority: P2)

The operator writes a source in the settings, with a key if the repository is private.

**Why this priority**: Without it nothing is read, and a leaked key harms more than Kiblet.

**Independent Test**: Follow the documentation once with a local repository. Read a private one with a test key and search everywhere for that key.

**Acceptance Scenarios**:

1. **Given** a source for one project, **When** another project asks for reports, **Then** it gets nothing of it, not even a count. **Given** two sources that both have a record 2, **When** a replacement is read in one, **Then** nothing changes in the other.
2. **Given** a test key, **When** readings succeed, fail and are refused, **Then** the key is not in logs, errors, the database or a backup.
3. **Given** a wrong setting, such as an address that is neither HTTPS nor a local folder, or a key inside the address, **When** the server starts, **Then** it stops with a message that names the setting and not the value.

### Edge Cases

- Several revisions arrive between two readings: only the newest is read. A change that was undone in between is not reported.
- The history of the branch was rewritten: the folder is compared as it is now; nothing is reported double.
- A record goes from "Proposed" to "Accepted": it is reported as new, because agents did not have it before.
- A record that counted becomes a proposal, a draft or deprecated: it is reported as no longer counting.
- A record is already replaced or deprecated when Kiblet first sees it: nothing is reported, because no rule can come from it.
- A replacing record is itself only proposed: it has no effect on the older one.
- A replacing record itself waits for a person, in whole or in part, was replaced, is gone, cannot be read or is no longer accepted: what it had replaced becomes a question, and what it had put in question stays one. If it only no longer says so, this holds for what it had replaced ([contract](contracts/reading.md), 3.8). Neither holds if the older record's own statuses say that it no longer counts.
- A template with `kind: ADR`, the page status `draft` and no number: watched, no message.
- A record says that it supersedes itself: no effect. It names a record or a decision number that does not exist: never a clean replacement, a person is asked.
- The text says in different places both "Accepted" and "Superseded by": it does not count as accepted. Either it agrees with the page status or the newer record, or a person is asked.
- A setting is removed: what was reported from that source stays stored but no longer waits. It comes back with the setting.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | Configure a source | The operator names each source in the settings: a name, the address, the branch, the folder, and whether it belongs to one project or to all. Optional: a key, the form of links, whether public projects may see it, and the time between readings. The address is HTTPS or a local folder. The project may not exist yet: the source is still read, and the log says so. A source is its name, address, branch, folder and project. If one of them changes, it is a new source: it starts empty, and nothing of the old one is shown or counted as gone. Who may see a report follows the setting for public projects as it is now, also for older reports. | 5 | High | Open |
| FR-002 | Read a revision | Kiblet reads the newest revision of the configured branch at a regular interval, and nothing else: no other branch, no pull request, no submodule. Every reading is of one exact revision. | 1 | High | Open |
| FR-003 | Which files | Every regular `.md` file in the folder and its subfolders is looked at. A file that says another kind than `ADR` is left alone. A symbolic link is never followed and gives a message. | 1, 4 | High | Open |
| FR-004 | What a record is | Read are the fields `title`, `doc_status` and `kind`, the "Status" section and the "Decision" section. A decision is a point of the one numbered list at the top level of the "Decision" section, numbered as a reader sees it. No list, more than one, or one below a sub-heading means that the whole section is one decision. | 1, 2 | High | Open |
| FR-005 | Report once | A record that counts is reported as new when agents do not have it (never reported, or last reported as no longer counting), and as changed when its words or the decisions that count differ from what was last reported. The report, and what Kiblet remembers of the record, are stored together or not at all. | 1 | High | Open |
| FR-006 | What a report holds | The source, the record's number and title, the kind of change, what differs, the decisions and how each one stands, the revision, the file, the text, and a link to exactly that text. Without a form of links, the link is the address, the revision and the file. | 1 | High | Open |
| FR-007 | What is not a change | Line breaks, spacing, emphasis, comments, the marks of a list or table, and every field except `title` and `doc_status` are not compared. | 1 | High | Open |
| FR-008 | Do the statuses agree | Page status and text status are compared with the table "How a record stands". If they do not agree, or the text status is not one of the known words, the record waits for a person. | 2 | High | Open |
| FR-009 | Follow a replacement | Numbers, links and replacements count only inside one source. Replacements are followed per decision as "What a replacement does" says. Only a record that counts can replace. What is not exact makes a question. | 2 | High | Open |
| FR-010 | Active but proposed | A record that is `active` while its text says "Proposed" is not accepted yet (issue 5, decision 1): it is watched and nobody is asked. | 2 | High | Open |
| FR-011 | Questions | A question holds what a report holds (FR-006), the decisions it is about, and every reason in plain words with the sentence that caused it. For a file that is gone or broken, the text is the last one that could be read. A record has at most one open question. | 2 | High | Open |
| FR-012 | Answer a question | Only a person can answer: treat it as accepted, or leave it out. The answer covers only the decisions that the question names, and only the record as the person saw it: if anything about the record has changed since, the answer is refused and the person looks again. A question that has an answer is refused with that answer, also when it is no longer open. "Accepted" lets the named decisions count; they are reported from the newest text of the record, as FR-005 and FR-015 say. For a file that is gone or broken, what agents had stays. "Left out" gives agents nothing of them; what they had is reported as FR-013 says. Neither makes, changes or ends a rule. The answer holds until the reason, a status or the text of a named decision changes; then, or when that happens before an answer, a new question takes the place of the old one. A file that is gone or broken for a time does not end an answer. When the cause is gone, the question is closed. An answer to an old or closed question is refused. | 2 | High | Open |
| FR-013 | No longer counts | A record or decision that agents had, also if it waited for a person since, and that is replaced, left out, deprecated or no longer accepted is reported once: as "no longer counts" for the whole record, as "changed" for some decisions, with the record that replaced it if known. If no file gives the number of a record that counted (file gone, other kind, other number), it makes a question. | 2, 3 | High | Open |
| FR-014 | Rules stay | Nothing that a reading does can add, change or end a rule, a version, an answer or a permission. A reading has its own way into the core and the storage port, beside those of a project and the owner. It can store records, reports, questions, messages and the state of a source, but no answer, no mark and nothing of a rule. | 3 | High | Open |
| FR-015 | List for agents | A project can ask which reports wait for it: those of its own sources and of sources for all projects. A public project gets only those of sources that the operator marked as public. It never learns that others exist. A report waits until it is dealt with (FR-016), a newer one of the same record takes its place, or its source is no longer configured. When a question opens about something that it offers, it stops waiting in the same step; if other decisions of the record still count, a report "changed" with only those takes its place. As soon as the record again counts exactly as last reported, that report waits again for every project that had not dealt with it. | 5 | High | Open |
| FR-016 | Dealt with | An agent, for its project, or the owner can mark one exact report as dealt with. Doing it twice changes nothing. Who and when is stored. A project's mark ends the wait for that project only. The owner's ends it for all projects, also later ones. A report that the project could not list is refused like one that does not exist. Identifiers are random, as in the core. | 1 | Medium | Open |
| FR-017 | List for the owner | The owner can read the open questions, all waiting reports, the messages about files, and for each source the last revision that was read and when it was first read, and since when and why it fails. | 3, 4 | High | Open |
| FR-018 | Messages about files | A file that cannot be read gives a message with the file and the reason: no fields, no `kind` or broken fields, a field twice, no or two "Status" or "Decision" sections, no number (unless the page status is `draft`), an unknown `doc_status`, not UTF-8, too large, a symbolic link, or a number that another file also has. It is logged once and goes away when the file is fine or gone. If the record counted before, it makes a question too. | 4 | High | Open |
| FR-019 | Source out of reach | If the repository, the branch or the folder cannot be read, or the whole reading passes a limit, nothing of that source changes. The failure is visible (FR-017), is logged when it starts and when it ends, and the next reading tries again. | 3 | High | Open |
| FR-020 | Read only | Kiblet never writes to a source. It runs nothing from it, follows no link in it, and contacts only the configured address. | 4, 5 | High | Open |
| FR-021 | Key | The key comes from the settings or from a file that they name. It is sent only to the configured host. It never appears in a log, an error, the database or a file that Kiblet writes. | 5 | High | Open |
| FR-022 | Port and shared tests | The core reaches a source only through a port, and one shared set of tests describes it, as a library that another adapter can use. It fails against sources that are broken on purpose. | 1 | High | Open |
| FR-023 | Instructions | The documentation explains the settings, the form of a record, and when Kiblet asks a person. It asks the operator to protect the branch, because Kiblet cannot see whether it is, and to use a key that can only read this one repository. It shows the two exact forms of a replacement and says to put them last in the "Status" section. It names what Kiblet does not notice and which harmless sentences ask a person, and says that a renamed source starts again. | 5 | Medium | Open |
| FR-024 | Only added | Everything that the storage port holds is only added, as in the core. What is true now is the newest entry. An entry is made when something changes, not for every reading. | 1, 3 | High | Open |

**How a record stands** (FR-008). The text status is the first word of the "Status" section. But a sentence in that section that begins with "Superseded by", "Deprecated", "Rejected" or "Withdrawn" goes before it.

| `doc_status` | Accepted | Proposed | Draft | Superseded by | Deprecated, Rejected, Withdrawn | Anything else |
|---|---|---|---|---|---|---|
| `active` | counts | not accepted yet | question | question | question | question |
| `durable` | counts | question | question | question | question | question |
| `draft` | question | not accepted yet | not accepted yet | question | question | question |
| `superseded` | question | question | question | no longer counts | question | question |
| `deprecated` | question | question | question | no longer counts | no longer counts | question |

A record that is not accepted yet has no effect on others, and nothing is asked about it. What any other record says about a replacement is read, also when that record does not count itself.

**What a replacement does** (FR-009). A replacement is a sentence in "Status" with a form of *supersede*, *replace*, *withdraw*, *reverse*, *revoke* or *repeal*. *Amends*, *extends*, *refines* and similar words are none: the older decision still counts, and the newer record is reported with its own text.

| The newer record says | The older record |
|---|---|
| exactly "Supersedes [record]." | no longer counts |
| exactly "Supersedes decision 2 of [record]." or a list of numbers that exist there | those decisions no longer count, the others stay |
| something else that ties every decision it mentions to a number, without a word such as "except" or "only" | a question about those decisions, the others stay |
| anything else | a question about the whole record |

A record that says about itself that it, or one of its decisions, is superseded is a question too, unless the newer record says exactly the same. A sentence that names no record or one that does not exist is a question about the record that says it. The precise rules, with fixed examples, are in [the reading contract](contracts/reading.md). If the two differ, the contract holds.

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Few questions, no wrong ones | Tried once outside CI on all 99 records of DocKitty at `fc51234`, with the numbers in the pull request: every record is read or gives a correct message, at most 20 wait for a person, and none that says it is superseded or proposed is offered as a decision. | Usability | High | Open |
| NFR-002 | Exactly once | A process killed at each step of storing a reading, and once during a fetch, loses no change and reports none twice, in 100 percent of cases. | Reliability | High | Open |
| NFR-003 | Limits | A file has at most 256 KiB, a folder at most 2,000 `.md` files. The files read from one folder have at most 32 MiB together. A fetch takes at most 200 MiB and 5 minutes, and no single object in it is larger than 100 MiB unpacked. The operator can change the size and time of a fetch. | Security | High | Open |
| NFR-004 | Light on the source | A reading without a new revision asks the host only for the newest revision and takes under 5 seconds on a normal connection. The interval is 5 minutes by default and at least 1 minute. | Performance | Medium | Open |
| NFR-005 | Light CI | A draft run stays under 5 minutes and a ready run under 12. This mission adds at most 90 seconds. Tests make their own repositories and need no network. | Performance | High | Open |
| NFR-006 | Coverage | At least 90 percent line and branch coverage in every module. | Maintainability | High | Open |
| NFR-007 | Private files | On a system with POSIX permissions, only the account that runs Kiblet can read its copy of a source. | Security | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Pure core | The core knows no Spring, git, files or network. What a record says is decided in the core. | Technical | High | Open |
| C-002 | No interpretation | No language model, and no turning of text into rules. | Business | High | Open |
| C-003 | Contracts of the core mission | This mission adds to the storage port and the database only in new files and new methods. Its layout change is a file of its own. What is already stored keeps its meaning. | Technical | High | Open |
| C-004 | Start after the core | No code before the core mission is merged; the plan is then checked against what landed. | Business | High | Open |
| C-005 | Out of scope | Other kinds of documents and sources, showing the lists to people (issue 7) or agents (issue 8), managing sources from the web, importing an organisation, SSH addresses, and messages pushed by a git host. | Business | High | Open |
| C-006 | Public repository | No private records, names, keys or plans. Copied test records are only the three of DocKitty, with its notice (EUPL-1.2 or later). | Business | High | Open |
| C-007 | Delivery | One pull request, tests first, every commit signed off, independent review before the merge. | Business | High | Open |

### Key Entities

- **Source**: name, address, branch, folder, one project or all, public or not.
- **Record**: source, number, file, title, page status, text status, decisions, text.
- **Report**: record, kind (new, changed, no longer counts), what differs, how each decision stands, revision, file, link.
- **Question**: record, decisions, reasons; its answer with person and time.
- **Message**: source, file, reason.

## Success Criteria

- **SC-001**: On DocKitty's 99 records, each one is read, waits, or has a message, and the numbers are written in the pull request. None is lost without a word.
- **SC-002**: Reading the same revision 10 times gives 0 reports after the first time.
- **SC-003**: In all recorded kills, 0 changes are lost and 0 are reported twice.
- **SC-004**: After every scenario of story 3, 0 rules differ.
- **SC-005**: A search for the test key in all output, errors, files and the database finds it 0 times.
- **SC-006**: At least four sources that are broken on purpose each make the shared tests fail for the expected reason.
- **SC-007**: An operator who follows the documentation once, from an empty folder, sees the records of a local repository waiting.

## What the real records showed

A trial of the tables above on 29 December 2026, with all 99 numbered records of DocKitty at `fc51234`:

| Result | Records |
|---|---|
| Read cleanly and reported to agents | 74 |
| Some decisions reported, some wait for a person | 3 |
| The whole record waits for a person | 13 |
| `active` but "Proposed": watched (FR-010) | 9 |
| Refused with a message | 0 |

Beside them were a hub page (left alone) and the template (watched). Of the 16 that wait, one has statuses that disagree (0064). The others are older records of which a later one says it replaced something. If "amends", "refines" and "corrects" were also questions, 27 would wait, 26 of them whole. The trial also read all 223 earlier states of the folder. Two files had the same number in five cases.

## Assumptions

These follow from the issue or are the careful reading of it. Each can be changed later.

1. **Any changed word is a change of the record**, also outside the "Decision" section, because DocKitty keeps amendments in other sections too. The report says where, so an agent can pass over it.
2. **"Amends" is not "replaces".** The issue itself says that only decision 1 of 0045 and one default value were replaced, while another record amends decision 4.
3. **Inside a source, the number is the identity.** Two records with one number are a mistake in the source.
4. **"Restores" is not followed.** 0095 restores decision 1 of 0045. Kiblet asks a person about it.
5. **The answer and "dealt with" are built here** in the core, because they are stored here. Their addresses and tools come with issues 7 and 8.
6. **Private until a person says otherwise** also holds for a source: public projects get nothing of it unless the operator says so.
7. **Only the "Status" section of the newer record is read**, one sentence at a time. A replacement said elsewhere, over two sentences or in other words is not followed.
