# Implementation Plan: Kiblet approval: the owner answers proposed rules

**Branch**: `feat/kiblet-approval` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-approval-01MB0TRN/spec.md`

**Basis**: `main` at `0c18883`, with issues 5 and 6 merged. The plan was written before that and then compared with the code; what changed is in [What the merge changed](#what-the-merge-changed). Issue 8 is built at the same time and merges first, so `main` is merged once more before the pull request.

## Summary

The core already knows what a yes is. It gets one method that stores a text and its yes in one step, one that shows what a yes would do, one for many rejections, and a preview made by the class that answers agents. The server puts eighteen addresses on the owner's door of issue 6. Nothing new is stored: a repeated request is recognised by what is there already.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new
**Storage**: unchanged: no change of the port, no layout file ([research.md](research.md), R-1)
**Testing**: as in the core and issue 6: JUnit, random histories, a real port, a clock set by the test
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: a page with 3,000 rules in about 0.1 s (measured)
**Constraints**: `verify` grows by at most 45 seconds
**Scale/Scope**: one owner, thousands of rules, some requests a second

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved, in the version seen | PD-1 to PD-4 | pass |
| No agent key can approve | PD-7: only the owner's door; the core refuses too | pass |
| Core free of Spring, storage, I/O | PD-1: pure code beside the existing methods | pass |
| Projects apart, nothing revealed | PD-4 | pass |
| Test first, 90 percent, CI budget | PD-9 | pass |
| Public repository | made-up rules only | pass |

## Decisions

- **PD-1 What the core gets.** [contracts/core.md](contracts/core.md): `writeAndApprove`, `yes` with `shownPublic`, `no` for many, `look`, `preview`, two reasons. The approval itself stays one piece of code: the body of `yes` becomes a private method that all ways use.
- **PD-2 Overtaking.** The plain yes stays strict: it names a version, and a newer one makes it fail. `writeAndApprove` names the version *in force* that the owner saw. Only the owner can change that, so an agent has nothing to race with (R-4). It does not refuse a text that equals the waiting one, or an agent could block the owner by proposing the same (R-5).
- **PD-3 Counts once.** Nothing is stored to recognise a repeat. The server first asks the core to do it. If the core refuses, it reads the version (or takes the answer in the refusal) and compares with the table "Sent again" in [contracts/addresses.md](contracts/addresses.md). One class, `Repeats`, holds that table. For a text that the owner writes, the app makes the identifier of the version, so a second request finds the first. Between the refusal and the reading only the owner can change the state, so the comparison cannot be fooled by an agent.
- **PD-4 Preview.** It runs `Sight`, the class behind `ProjectDesk.rules()`, on the rules as they are right after the yes. `Sight` moves into a file of its own, visible in the package; nothing else changes. The random histories take the preview of a version in force before its approval for public projects, and of a waiting version before a yes that this approval follows at once, and compare it with what every public project then gets, also one made after the approval. Counters demand both, and a waiting version that replaces another as a whole.
- **PD-5 One yes for a rule of a public project** (BD-5). The request says `shownPublic`. The core checks it against the project in the same change and adds both acts, so the history shows both. A rule that became public after the owner looked is approved and stays hidden: the reply then has `appliesToPublicProject: true` and an empty list `public`, and the description of the address and the guide say what that means. A plain yes is never refused for that reason, so nothing has to be answered twice.
- **PD-6 Size of a rule** (FR-021). Text, reason, source, kinds, paths and parts of one version together have at most 40,000 characters (UTF-16 units), in `TextRules`, for agents and the owner, only for new content. Today the core allows about a million, but one request may carry 262,144 bytes (PD-15), so the owner could read a proposal and not send it back changed. 40,000 units are at most 240,000 bytes of JSON. Issue 8 builds it and its reason `ProposalTooLong`, and merges first. This mission only names the code in the file and tests the largest rule through address 6 after that merge.
- **PD-7 Addresses.** In `kiblet-server`, package `server.owner`, with the parts of issue 6: `Desks`, `Problems`, the table in `Doors`. New: `ProposalAddresses` (1), `RuleAddresses` (3, 4), `VersionAddresses` (5, 10), `AnswerAddresses` (2, 6 to 9, 11), `QuestionAddresses` (12 to 16), `ReportAddresses` (17, 18), `VersionBody` (the shape *Version*), `Written` (*Write* and the way to `Content`), `StrictContent` (PD-15), `Page`, `Repeats`. Four lines in the table ask for a proof: 6, 7, 11, 14. How 6, 7 and 11 read their content is PD-15. 12 to 18 call `sources()` once for each request, because it reads everything. `Problems` gets the new reasons of the core and of issue 5.
- **PD-8 The file first.** `openapi/owner.yaml` gets all eighteen addresses in the first package. An address that the server does not have yet carries `x-planned: true`. `OpenApiMatchesServerTest` accepts a missing address only with that mark, and fails for an address that exists and still has it. The first package also adds the four lines for the proof to `Doors`; a line without an address opens nothing. `FreshProofAtRealAddressesTest` passes over operations with `x-planned`. Each later package removes its marks and adds to that test what its addresses need to succeed with a proof; the last one removes both exceptions. So `verify` is green all the time and an app maker sees what exists.
- **PD-9 Tests.** Core: an example for each refusal and its order, for each case of `canAppear`, for the preview of a rule for a private project, and for `look` and `preview` when a whole replacement is no longer possible; random histories with the new steps, and a rule that is never broken: what a step approves is exactly what it named. A store that fails at the second act leaves nothing (FR-006). Server: each address against the file, with the helper of issue 6; each row of "Sent again"; the four addresses with a proof join `FreshProofAtRealAddressesTest`, which for each of them also tries a proof 10 minutes old and two yeses with one proof; a yes and a no at once over a real port; read, an agent proposes, save, in this fixed order; a missing or unknown field, or a list, sent to 6, 7 or 11 is 400 and changes nothing; a plain yes after the project became public adds no public approval; `differs` when only the paths changed, `ends` with the other rule's text. Lists: for each filter one entry that must be missing, priorities across two pages, a page cut by size, a proposal overtaken between two pages, two sources with the same record number in pages of 1; a question with `earlierText`. Reports: marked once and twice, gone from the list and from every project; an older one is refused and the newer one waits on; one held back by a question is not listed and is refused; one that one project has dealt with is still listed if its source is for all projects. What an agent key gets, by the existing test of all addresses. `ApprovingAppTest` is a client written from the file and the guide alone. Speed (NFR-001) is measured once outside CI. The modules are built side by side, so tests take free ports and no tight time limits; a check joins a server that a test has started already, because a start costs most. Expected in `verify`: 15 to 25 seconds more.
- **PD-10 Text of an agent.** Everything is returned as JSON text, never as markup. The guide holds what must be on the screen before a yes, first of all `ends` and the complete text. For records it says: show characters that cannot be seen or that change the direction of text as a visible mark; a yes is for the text that was shown, and with `earlierText` agents get that one, so it must be on the screen; show the reasons beside the question and say what a yes does: for a whole record it offers everything in it, and agents get it together with these sentences; a decision in it that another record has replaced is not named at the question, and agents get it as one that no longer counts; when only other text of the record changes later, there is no new question and agents get the new text, marked as changed. No server check tries to judge a text.
- **PD-11 The door is asked again.** A change can wait 10 seconds for the store after the door let the request in. So `Desks` gives an `OwnerDesk` that asks the door again inside each change, before anything is added ([contracts/core.md](contracts/core.md), `forOwner`). The sign-in is read last, after the account, so nothing that ends it while the access file is busy is missed. It is the question that `AfterContent` already asks: the secret of the request is looked up again, and the same rule of the door is asked for the same request. So it covers an ended sign-in, a new password and a proof that ran out, for every change through `OwnerDesk`, also those of issue 6, and there is no second list of addresses. Outside of it stay the keys: making one keeps its own check, and withdrawing only takes away. That check finds an ended sign-in and a new password in the same change, but it takes the time before it waits for the access file: a key can still be made some seconds after the 10 minutes or the 12 hours are over. And a new project first withdraws old keys of its identifier: they stay withdrawn if the door then says no. They opened nothing, because there was no such project. `askAgain` moves out of `AfterContent` into a class of its own that both use; `Desks` gets it lazily, because the door is built with `Desks`. If the answer is no, it is the refusal of the door (401, or 403 for the proof alone) and nothing is stored. **What it does not cover** (R-9): the question is asked after the wait for the begin of the change. Writing it down at the end can wait up to 10 seconds more for a reader, such as a backup; what ends in that time does not stop the change. The lock that would close this makes backups beside a busy server fail, so it stays. While the access file is busy, all users of the rules store wait too, at worst about 20 seconds; then it is 503 and nothing is stored. The order is always the rules store, then the access file, never the other way round, so the two cannot wait for each other. A test holds the store, ends the sign-in, lets go, and finds nothing stored.
- **PD-12 Which addresses need a proof** is final with the first file: 6, 7, 11 and 14. Asking for one later would break apps, and `checkOpenApiChanges` does not notice it. The others give no agent more: 2, 8, 9, 15 and 18 only take away or end a wait.
- **PD-13 A failed store.** It can mean that nobody knows whether the change was stored. The server never repeats by itself, and `Repeats` looks only at refusals of the core. The file and the guide say what to do after it: for a version read it, for a report the list, then decide; for a question send the same answer again.
- **PD-14 Quality gate.** The pull request has to pass SonarQube: no new issue, and at least 90 percent coverage of new code.
- **PD-15 How 6, 7 and 11 read their content.** The server reads at most 16,384 bytes for each request and ignores unknown fields. Both stay for all other addresses. These three take `LongText` of issue 8: at most 262,144 bytes, read as text with strict UTF-8, and given only inside one call, `LongText.with(work)`; over 16,384 bytes two such calls run at the same time in the whole server, and after 10 seconds without a place the answer is 503 `storage-failed`. Inside that call `StrictContent` parses the text and makes the checked content; the wait for the store is outside. It refuses unknown fields and a key that is there twice, takes only `true` or `false` for `shownPublic` and `allProjects`, and allows 2,000 JSON tokens. No other type of content may reach the ordinary JSON reader for these addresses, or it would fill the record without these rules. Why strict: an app that is newer than the server could otherwise show the owner something that the server ignores. Why the tokens: without that limit 511 requests with 87,000 empty links each ended a server with 256 MB (R-8); the largest content that the core accepts has about 650. The door asks again after this content too, because the content is still a `@RequestBody`.
- **PD-17 Characters that a screen does not show** (FR-023). One list in the core, `TextRules.isDefaultIgnorable`. Issue 8 refuses more than two of them in a row. `HiddenCharacters` in the core says which texts of a content hold one, apart from those that belong to an emoji; the server gives it as `hiddenCharacters`. Found by the attack on the core: 144 joiners after "Use tabs." carried a hidden sentence.
- **PD-16 `Problem` and `Problems` get a package of their own**, `server.problem`, because `access` and `owner` use each other today. Only the place changes, in a commit without any other change.

## Project Structure

```
kiblet-core/.../core/          OwnerDesk, Kiblet, Look, Preview, Reason, Sight (moved out of ProjectDesk)
kiblet-store-tests/            Step, Model, RandomHistories: the new steps and the comparison of the preview
kiblet-server/.../owner/       ProposalAddresses, RuleAddresses, VersionAddresses, AnswerAddresses, QuestionAddresses, ReportAddresses, VersionBody, PreviewBody, Written, StrictContent, SourceBody, Page, Repeats
kiblet-server/.../access/      Doors, Desks, AfterContent, DoorAgain
kiblet-server/.../problem/     Problem, Problems (moved)
openapi/owner.yaml             extended
docs/approving-app.md          new
```

## Shared files

| File | Change here | Also changed by |
|---|---|---|
| `OwnerDesk`, `Reason` | new methods, two reasons | issues 5 and 6, merged before; issue 8: `Reason` |
| `ProjectDesk` | `Sight` moves out, word for word | issue 8 makes the same move |
| `Step`, `Model`, `RandomHistories`, `ValuesTest` | new steps, new reasons in the lists | issue 8 |
| `Doors`, `Desks`, `AfterContent` | four lines for the proof; the door asked again (PD-11) | nobody else now |
| `Problem`, `Problems`, `ProblemsTest` | their package (PD-16); new reasons | issue 8: one reason. Git follows the move |
| `EveryAddressTest` | `@RequestParam` is known for `GET` | issue 8 perhaps |
| `openapi/owner.yaml`, `OpenApiMatchesServerTest` | extended | nobody else now |
| `README.md`, `docs/access.md` | a link each | issue 8 |

**Issue 8 and this mission** are built at the same time; issue 8 merges first. Both make the same move of `Sight`. The merge commit gives the two new reasons their words in `Words`. Issue 8 also adds the reasons to `WaitingReport`, for a decision that counts because the owner said yes; the sentence about it in the guide is true only then. This mission does not change that class. **Database**: no layout number is taken here.

**Needed from others**: from issue 5 `answer` with the entry that was seen, `RecordChanged`, the entry in `sources()`, and `Question.yesGives`, whose text is `earlierText` (agreed). Also agreed: `since` for each open question and waiting report, and that a second mark of the owner on the same report succeeds. From issue 8 (agreed): the limit of PD-6, and per key at most 200 proposals in 24 hours and 5 new versions of one rule. Waiting proposals can still add up over days: pages (NFR-002) and rejecting many (FR-013) are the owner's way to deal with that.

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| The app makes the identifier of a version it writes | a lost reply must not make a second rule | a stored list of requests needs a table |
| `x-planned` for some packages | the file comes first and `verify` stays green | a red test for days hides other mistakes |
| A preview for each group of public projects | links differ between projects | one common text would differ from what some project gets |

## Implementation Concern Map

Six concerns, seven work packages: IC-02 is divided into the core (WP02) and the door with the answers for reasons (WP03). IC-03 to IC-06 are WP04 to WP07. Order: WP01 and WP02 together, then one after another; WP07 after `main` with issue 8 is merged.

| Concern | Holds | Only owner of | Depends on | Requirements |
|---|---|---|---|---|
| IC-01 The file | all eighteen addresses with examples and refusals, `x-planned`; the four proof lines in `Doors`; the two exceptions of PD-8 | `openapi/owner.yaml`, `Doors`, `OpenApiMatchesServerTest`, `FreshProofAtRealAddressesTest` | none | FR-018, FR-019 |
| IC-02 Core | [contracts/core.md](contracts/core.md), random histories; `forOwner` with its use in `Desks` (PD-11); `Problems`: the two new reasons, and the status and data that contracts/addresses.md gives to the others; their package (PD-16) | `kiblet-core`, `kiblet-store-tests`, `Desks`, `AfterContent`, `Problem`, `Problems`, `ProblemsTest`; the sentence in `docs/access.md` about a change that waited | none | FR-003, FR-006, FR-007, FR-009, FR-010, FR-013, SC-001, SC-003, C-001, C-002 |
| IC-03 Reading | addresses 1, 3, 4, 5, 10; `VersionBody`, `Page` | these classes and their tests | 01, 02 | FR-001 to FR-003, FR-009, FR-011, NFR-001, NFR-002 |
| IC-04 Answering | addresses 2, 6 to 9, 11; `StrictContent` (PD-15); `Repeats`, races | these classes and their tests | 03 | FR-004 to FR-008, FR-010, FR-012, FR-013, FR-016, SC-001, SC-002, SC-004, SC-006 |
| IC-05 Records | addresses 12 to 18 | `QuestionAddresses`, `ReportAddresses` and their tests | 04 | FR-008, FR-014 to FR-016, FR-022, SC-004, SC-006 |
| IC-06 Guide and whole path | `docs/approving-app.md`, `ApprovingAppTest`, packaged jar, end of `x-planned` | these files, `README.md`, `docs/access.md` | 05 | FR-017, FR-020, FR-021, SC-005 |

Every package: NFR-004, NFR-005, C-003, C-005 to C-007. IC-02 and IC-04 are the heart: opus writes them, another opus reviews them, and one more review tries to approve without being the owner. The others: sonnet.

Shared files, owner IC-01: `openapi/owner.yaml`, `OpenApiMatchesServerTest`, `FreshProofAtRealAddressesTest`. IC-03 to IC-05 remove their own marks and add their addresses to the proof test, IC-06 removes the exceptions. IC-05 adds rows 14 and 15 to `Repeats`. Any other change of these files is asked for in the review and named.

## Existing tests that change

| Test | Now | Then | The guarantee stays because |
|---|---|---|---|
| `ValuesTest` | the list of reasons | two more | the old ones stay in the list |
| `RandomHistories`, `Model` | a yes is one step | also the one-step way and `shownPublic` | the old steps stay; the counters demand that each new one happens |
| `OpenApiMatchesServerTest` (issue 6) | both directions equal | equal except for marked addresses, and equal again at the end | the last package removes the exception; the test shows that a mark on an existing address fails |
| `FreshProofAtRealAddressesTest` (issue 6) | every address with `x-fresh-proof` | the same without planned ones, and all again at the end | the last package removes the exception |
| `FreshProofTest.theseNeedAProof` (issue 6) | two addresses | six | the list is still written out in the test |
| `EveryAddressTest.isKnown` (issue 6) | no `@RequestParam` | allowed for `GET` | one on another method is still a mistake, with a made-up address that shows it |
| `ProblemsTest` (issue 6) | 422 for the other reasons of the core | 404 or 409 with data, as contracts/addresses.md says | no address of issue 6 gives these reasons |
| `OneCallTest` | one call of the store for each call of a desk | also the five new methods | the rule is the same |

## What the merge changed

| Found in the code of issue 6 | Here |
|---|---|
| content has at most 16,384 bytes, not 262,144 | PD-15, with a trial of the memory |
| the file says that unknown fields change nothing | the file names the exception for 6, 7 and 11, and why |
| `AfterContent` asks the door again when the content is read | PD-11 uses the same question inside the change |
| a new key asks again inside the access file, but a project that is made private does not; `docs/access.md` says so | PD-11 covers it up to the limit named there; WP03 changes that sentence |
| `EveryAddressTest` allows no `@RequestParam`, because one can read a form | allowed only if the mapping names `GET` and nothing else and the type is no file: there Tomcat reads no form, and multipart is switched off |
| no test server has a source | WP03 gives one that several tests share already two sources, without a further start |
| `Desks` is made in `DesksTest` and `OneRefusalTest` too | both follow in WP03; what they assert stays |
| `question-answered` carries `yes`, `by`, `at` | the contract follows |
| `checkOpenApiChanges` compares the file with the one where the branch left `main` | the part of issue 6 is safe. Changes inside this branch are not noticed, so after IC-01 each review compares the file with that of IC-01: an app is written from it |

## What can only be seen after the merge

Whether the approving app, which is built elsewhere, needs something that is missing. Additions to the file are possible without breaking anyone.
