---
work_package_id: WP07
title: Long content
dependencies: []
requirement_refs:
- FR-008
- FR-020
planning_base_branch: feat/kiblet-agents
merge_target_branch: feat/kiblet-agents
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-agents. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-agents unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-agents-01MB0V5J
base_commit: 0529df4151de41dfaed13998b31110e367c8c266
created_at: '2026-12-30T01:39:17.504312+00:00'
subtasks:
- T013
history:
- at: '2026-12-30T00:40:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/LongText.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/LongTexts.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/LongTextTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/LongText.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/LongTexts.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/LongTextTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/TestAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/Connections.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/ConnectionsTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP07: Long content

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

An address behind a door can take up to 262,144 bytes as one text, and the server does not run out of memory when many send such texts at once. The approval mission uses it too and waits for it.

## Branch Strategy

Planning and merge branch: `feat/kiblet-agents`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP07 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the style of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where projects are kept apart, in refusals and in what text an agent may take for a rule.
- All examples are made up. No private path, name, address or key.
- Tests take free ports and no tight time limits, and start no server that another test has already.

## Read

Plan, "What the access mission landed"; in the code `AfterContent`, `EveryAddressTest` (above all `isKnown`), `TestAddresses`, `RealPort`, `Problems`, `Connections`, `SignInTest`.

## Subtasks

**T013 `LongText`.** `public record LongText(AtomicReference<ByteBuffer> utf8)` in `server.access`, and `LongTexts`, the only converter that may fill it. A record because `EveryAddressTest` asks for one. The text is given only inside `<T> T with(Function<String, T> work)`. A trial showed why: 500 long texts that are parsed at once end a server with 256 MB.

- At most 262,144 bytes. One more is 400 `bad-request` as at every address, and not much more than the limit is read. The array grows by doubling (`readNBytes` needs twice the memory at the last byte), so that a held connection costs its bytes and no more. JSON is not parsed here: the address does that, inside `with`.
- `with`: for content over 16,384 bytes only 2 run at once in the whole server, in the order in which they came; shorter content never waits. After 10 seconds without a place: 503 `storage-failed`, the present answer for a busy store, without a stack trace in the log (`throw Problem.storageFailed()`, which becomes public for this), and the work has not run. A place is given back also when the work throws, and what it throws comes through unchanged. The bytes are let go before the text is made, so `with` works once; a second call is a mistake of the caller (`IllegalStateException`). `toString` shows no content. The comment at `with` says: give back only something small, and do not wait for the store inside.
- `Connections.MEMORY_FOR_ONE` becomes 768 KB: with 512 KB the worst case that was tried used 252 of 256 MB. `ConnectionsTest` changes its numbers (341 connections at 256 MB, half with sources). If a document names the number of connections, it changes too.
- Strict UTF-8, checked while reading without making a text of the whole: broken bytes are 400, never a replaced character, also a character that is cut at the end. A mark for the order of bytes at the beginning: decide, say what JSON readers do with it, and test it.
- `application/json`, also with `charset=utf-8`. Every other type is 415, also `application/example+json` and content without a type. No other converter may read this record: Spring's own would fill it from JSON with a field of the same name, with 200. So `canRead` is true for this record with every type, and `read` throws `ResponseStatusException` 415 unless type and subtype are `application/json`.
- `@RequestBody(required = false) LongText`: without content, also without a type, it is null and the door is asked again.
- Only for this type. The setting of 16,384 bytes for all other content stays; a test shows that a neighbour address is still refused above it.
- The door is asked again after the content: a key and a sign-in that are withdrawn while the content is held get the refusal, and the code of the address does not run.
- `EveryAddressTest` holds without a change; the new addresses for tests are in `TestAddresses`, and none of them makes another test red.

Tests of `with` take no 10 seconds: the wait can be set for a test. One more than the places waits and then runs; a short text passes it.

By hand, in the log, in a test server of your own outside `verify`, with 256 MB of heap: what one held connection with 262,143 bytes costs after a collection; then as many connections as it takes send their last byte at once to an address that reads the text into a tree of JSON inside `with` and gives back a number: one long text with a character outside Latin-1, and very many field names. Each gets its answer or the 503, no `OutOfMemoryError`, health answers within 30 seconds after the last byte was sent. If not, stop and report the numbers.

## Done when

`./gradlew verify` is green, no new server start, coverage of new code at least 90 percent.

## Activity Log

### 2026-12-30, implementer: T013 done, not committed

**Files.** New: `LongText`, `LongTexts`, `LongTextTest`. Changed: `Connections` (768 KB), `ConnectionsTest`, `TestAddresses` (`/owner/test/long`, `/agents/{project}/test/long`; `ENTERED` counts the first of them too). Outside, as allowed: `Problem.storageFailed()` is public. No document names the number of connections, so none changed.

**Gate.** `./gradlew verify`: BUILD SUCCESSFUL, 2,354 tests, 0 failed, 1 skipped, 1:53 (3:04 in the run before, on a busy computer). `LongTextTest`: 17 tests, 0.5 s, in the shared server of `RealPort`. `LongText`, `LongTexts`, `Connections`: all lines and branches covered. `EveryAddressTest` is unchanged and green.

**Red first.** `./gradlew :kiblet-server:test --tests '*LongTextTest' --tests '*ConnectionsTest'` with a record that only decodes and a converter that is not registered: 22 tests, 14 failed. Decisive lines: `expected: <341> but was: <512>`; `it did not wait`; `22ff22 ==> Expected HttpMessageNotReadableException`; `application/json ==> expected: <13 characters> but was: 500` (Spring's own converter had filled the record from `{"utf8":null}`).

**Planted mistakes**, one at a time in a copy, each red in the test that is meant for it:

| Mistake | Red |
|---|---|
| the array grows without its content | `theTextIsWhatWasSent...` |
| the mark for the order of bytes is dropped | `aMarkForTheOrderOfBytes...` |
| `canRead` only for JSON; no check of the type | `onlyJsonIsRead` (500; 200) |
| one byte more allowed; everything is read | `oneByteMoreThanTheMost...` |
| a decoder that replaces | `brokenBytesAreRefused...` |
| place not given back after a throw | `whatTheWorkThrows...` |
| three places; not fair; a place for 16,384 bytes | `onlyLongContentTakesAPlace` |
| bytes kept; interrupt forgotten; the 503 logged | `theBytesAreLetGo...`; `whoIsInterrupted`; `withoutAPlace...` |
| door not asked after long text; not after missing content | `whatEndsWhileTheContentIsHeld...` (200 for 401); `alsoWhenThereIsNoContentInTheEnd` |
| the limit of 16,384 raised for all | `aNeighbourIsRefusedAsBefore` |

"One byte more allowed" stayed green at first: the test sent only a part, and the time limit of Tomcat gave the same 400. The test now sends everything and looks at the converter by itself. Two tests waited for ever when a place was lost; they now fail at once.

**Changed assertions.** `ConnectionsTest`, only numbers. They protect that the connections follow the memory, that sources halve them, and the borders of 1 and 8,192. Regression: back to 512 KB. Red with it (`<341>` was `<512>`, `<170>` was `<256>`), green after.

**Interpretations.**
- Mark for the order of bytes: it stays in the text. RFC 8259 forbids to send it and lets a reader ignore it. Jackson refuses it in a text and skips it in bytes, both in the test. So content with it is refused by the address, as JSON that is broken, while the other addresses, which read bytes, accept it.
- Another `charset` than UTF-8 is not looked at: for JSON it has no meaning, and the bytes must be UTF-8 anyway.
- After a 503 the bytes are still there, because the work has not run. "Once" counts from the moment the text is made.
- A thread that is interrupted while it waits gets the same 503 and stays interrupted.
- Fairness is tested by asking the semaphore. The moment in which an unfair one lets somebody pass cannot be made to happen in a test.
- `with` cannot turn JSON that is broken into a 400. An address that lets the exception of its JSON reader out answers 500, so it must catch it.

**Measured by hand**: packaged jar with one more address (tree of JSON inside `with`, gives back the number of nodes), 4 processors, G1 unless said, the most connections less 4 for the questions about health. One run each. "Text": one long text with a euro sign. "Names": 29,612 field names. "Heap": most MB after any collection.

| Heap, connections | Content | Source | Answers | Last answer | Heap | Health, slowest |
|---|---|---|---|---|---|---|
| 256 MB, 337 | text | none | 337 x 200 | 1.8 s | 218 | 0.9 s |
| 256 MB, 337 | names | none | 337 x 200 | 3.0 s | 220 | 0.5 s |
| 256 MB, 337, Serial | names | none | 337 x 200 | 2.0 s | 155 | 0.4 s |
| 256 MB, 166 | text | 100 records, 1.6 MB | 166 x 200 | 0.5 s | 125 | 0.3 s |
| 256 MB, 166 | names | 100 records, 1.6 MB | 166 x 200 | 1.1 s | 142 | 0.3 s |
| 256 MB, 166 | names | 2,000 records, 30 MB | 166 x 200 | 2.9 s | **255** | 0.4 s |
| 1 GB, 678 | names | 2,000 records, 30 MB | 678 x 200 | 5.6 s | 630 | 0.2 s |

- No 503, no `OutOfMemoryError`, no process ended; health was 200 also 30 s after the last byte.
- One held connection with 262,143 bytes: 395 to 399 KB after a collection, as an average of all; one alone cannot be told apart from the rest of the heap (-0.27 to 0.30 MB).
- With a source every record was changed just before, and the last bytes were sent when the next reading was due. The reading ended without a failure each time. 30 MB of records at 256 MB is less memory than `docs/sources.md` asks for (1 GB); it passed once, without a margin.
- Not measured: a locked store, other work after `with`, and content at the same time from other addresses.

**30 December, after the approval.** `withoutAPlaceItIsTheAnswerOfABusyStoreAndNothingRuns` failed once in another run, because it compared the log of the whole process. It now looks for a line that names `LongText`, as a stack trace does. Green; red when `with` throws a failure of the store that is logged with its stack trace. A single line without a stack trace would not be noticed.
