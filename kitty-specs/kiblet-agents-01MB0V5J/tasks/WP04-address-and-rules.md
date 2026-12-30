---
work_package_id: WP04
title: The address and the rules
dependencies:
- WP02
- WP07
requirement_refs:
- FR-002
- FR-004
- FR-005
- FR-006
- FR-012
- FR-013
- FR-016
- FR-017
- NFR-001
- NFR-002
- C-004
- C-005
planning_base_branch: feat/kiblet-agents
merge_target_branch: feat/kiblet-agents
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-agents. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-agents unless the human explicitly redirects the landing branch.
subtasks:
- T012
- T014
- T015
- T016
history:
- at: '2026-12-30T00:40:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/McpAddress.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Transport.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Tools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RuleTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Parts.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Words.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/McpAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ToolListTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RuleToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/PartsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/WordsTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/build.gradle
- kiblet-server/gradle.lockfile
- kiblet-server/src/main/resources/application.properties
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/McpAddress.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Transport.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Tools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RuleTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Parts.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Words.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/McpAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ToolListTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RuleToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/PartsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/WordsTest.java
- kiblet-server/src/test/resources/agents/**
role: implementer
tags: []
tracker_refs: []
---

# WP04: The address and the rules

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

An MCP client connects to `POST /agents/{project}/mcp` with a project's key and gets the rules that apply, in parts if they are long.

## Branch Strategy

Planning and merge branch: `feat/kiblet-agents`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the style of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where projects are kept apart, in refusals and in what text an agent may take for a rule.
- All examples are made up. No private path, name, address or key.
- Tests take free ports and no tight time limits, and start no server that another test has already.

## Read

[contracts/tools.md](../contracts/tools.md); the spec's FR-004 to FR-006, FR-012, FR-016, FR-017 and NFR-001; plan PD-2 to PD-4, PD-10 "Server over a real port", "What the access mission landed"; [research.md](../research.md), section 1; in the code `RealPort`, `EveryAddressTest`, `AfterContent`, `Problems`, `Connections`.

## Subtasks

**T012 Libraries.** `io.modelcontextprotocol.sdk:mcp-core:2.2.1`, `mcp-json-jackson3:2.2.1` and `com.networknt:json-schema-validator:3.0.9`, all without the groups `tools.jackson.core` and `tools.jackson.dataformat`. The lock file is written by Gradle. Show that the versions of Jackson are the same as before and that exactly six jars are new in the packaged server. Tests get the client from the same libraries. The `testImplementation` line of `json-schema-validator` stays: other tests need its YAML part. `itu` is 1.17.0, as the tests already have it.

**T014 `Transport` and `McpAddress`.** PD-2 as written. The address takes `@RequestBody LongText` and `application/json` only. The SDK's mapper reads JSON with a limit of 10,000 tokens (`StreamReadConstraints.maxTokenCount`): content with very many empty parts can end a small server. More is 400 like other JSON that cannot be read; a list of 201 files still gets its answer.

Inside `LongText.with` stand only: reading the message (`McpSchema.deserializeJsonRpcMessage`) and its sizes. The SDK's handler runs outside, because it waits for the store. What leaves `with` is small, for short content too: identifier and method have at most 200 characters, else 400; all names and strings of `params` together at most 50,000 characters and at most 1,000 values (each object, list and single value is one). Over that, `tools/call` gets the readable answer `The call is too long. Nothing was done. Send less text. For get_rules leave out files: then no rule is left out because of a file.` as an error of the tool, made without a tool or the store, and every other method gets 400. The largest allowed proposal stays below both, and so do 200 files of 200 characters with 50 kinds: a test shows each. 200 files of 1,000 characters do not, and get the readable answer. The validator of the arguments stops at the first error, because one error for each wrong value ended a small server.

 Every row of section 4 of the tools contract is a test over the real port, with the whole answer compared: among them not JSON, a batch, `id` null, `tools/call` without `params`, `initialize` without and with wrong `params`, an unknown method and tool, an argument too many (the name `project`). What the shared server cannot show is called without a server: `McpAddress` with a desk over a store that throws a made-up text answers `Kiblet could not do this.`, and neither the answer nor a line of the SDK's loggers holds the text. 202 for a notification and for a response. GET and DELETE 405. A foreign `Origin`, a wrong key, the key of another project at this address: the one refusal of the door. No session header. `EveryAddressTest` holds without a change. The addresses below `/agents` are exactly `GET /agents/{project}` and `POST /agents/{project}/mcp`, the addresses for tests aside.
By hand, in the log: the packaged jar with 256 MB; as many connections as it takes send all but the last byte of 262,143 with a good key, then all the last byte at once: one long text, very many empty parts, just below 10,000 tokens, and a `get_rules` with good arguments and 980 small objects with 45,000 characters in `_meta` (in the arguments they would be refused before the store) while another program holds an exclusive lock on the database of the rules for 9 seconds. The same with content of 16,384 bytes and as many wrong values as fit. Each connection gets its answer or the 503, health answers within 30 seconds after the last byte was sent, and there is no `OutOfMemoryError`. Once more with `-XX:+UseSerialGC`. If it does not, stop and report the numbers.

**T015 `Tools`, `RuleTools`, `Parts`, `Words`.** `get_rules` with the texts and the form of sections 1 to 3. The tools are plain functions of a `ProjectDesk` and arguments, so that a test can call them without a server and a later second transport can use them. A test gives a rule for all projects with kinds, paths and each kind of link, and compares the whole answer. A proposed, a rejected, a replaced and a withdrawn rule are not in the answer; a rule approved after a call is in the next one. `Parts` takes the entries as texts and the name of the tool, and knows nothing of rules: the limit at its edge, one entry longer than a part, the value of the next part made of what is shown, a value that is made up, old, negative or too large, a rule approved between two parts. The parts together are exactly the whole. `Words`: a sentence for each `Reason` by a `switch` without a default, also for those that no tool can meet now; it says what to do and holds nothing hidden. The project's kinds are in every answer. When a list was not used the answer says which, why and what was done instead.

**T016 The reviewed list.** `ToolListTest`: names, arguments and descriptions against a file; the size of NFR-001 (characters divided by four, also the text at connecting). One answer with a full part, 50 kinds and every notice at its longest has at most 24,000 characters. The logger of the SDK is fixed to errors in `application.properties`, with the reason beside it.
NFR-002 by hand: 3,000 rules in SQLite with three patterns each, 200 ordinary files; the numbers into the log.

## From the reviews of WP02 and WP07

- `NotNamed.Unusable.first` is raw text from the client: control characters, half surrogates, line ends, empty entries. Show it as the contract says for text that is not a rule, never raw. `count` includes repeats. `TooMany` holds only the limit. An empty `Optional` means "none sent" or "all usable"; `Work` tells which.
- The words for a file that cannot be used say how a file must look: from the root of the repository, `/`, without a line number.
- Catch what the JSON reader throws inside `LongText.with`; outside, it becomes a 500 and the log gets words of the content.

## Done when

`./gradlew verify` is green and takes at most 20 seconds more than before; coverage of new code at least 90 percent; a client of the SDK connects in a test and gets rules.

## Activity Log

### 2026-12-30, WP04 built (T012, T014, T015, T016)

**Files**, all owned: `build.gradle`, `gradle.lockfile`, `application.properties` of the server; `McpAddress`, `Transport`, `Tools`, `RuleTools`, `Parts`, `Words`; `McpAddressTest`, `ToolListTest`, `RuleToolsTest`, `PartsTest`, `WordsTest`; `agents/tools.json` of the tests. `EveryAddressTest` and `RealPort` are unchanged.

**Gate.** `./gradlew verify --no-daemon --rerun-tasks`: green, 2,500 tests, 2:11. The same without this package, right after it: 2:05 (without `checkOpenApiChanges`, which needs the history of git). The 44 new tests take 2.3 s and start no server of their own. New code: 97 percent of lines, 92 percent of branches.

**T012.** New in the packaged server, compared by list: `itu` 1.17.0, `json-schema-validator` 3.0.9, `mcp-core` and `mcp-json-jackson3` 2.2.1, `reactive-streams` 1.0.4, `reactor-core` 3.9.1. Nothing else changed; Jackson stays 3.1.9 with annotations 2.21.

**Red first.** Seen red before the code: quoted text; the level of the library's log; the reviewed list; a line end in the name of an argument, which came through raw; a very long `jsonrpc`, which stayed in memory. All else was written after its code and shown red with planted mistakes, so that each new test was red at least once, in a scratch copy (`./gradlew :kiblet-server:test --tests '*agents.*'`):

| Planted | Red |
|---|---|
| 100,000 tokens; 50,001 characters; 1,001 values; name of 201 | `contentWithVeryManyParts...`; `theParamsHaveAMost...` (2); `anIdentifierAndAMethod...` |
| words of the library kept; its exception let out | `anErrorOfTheLibrary...`; `whatIsNoRequest...` |
| another thread; words of the exception; "unknown outcome" not told apart | `whatFailsInside...` |
| validator of the library; all mistakes collected; other arguments allowed | `aWrongArgument...` |
| part: limit one lower, line end not counted, no notice, value compared only by place, last part unnamed, long head ignored, value from the count | `PartsTest`, 1 to 3 tests each |
| a long first entry is not let in | the tests never ended; stopped by hand |
| `For all projects.` missing; kinds, paths not sorted; notice missing; sent text raw | `RuleToolsTest` |
| every kind of line end ends a line; blank text not shown; a newer version named; a cut inside a character; a wrong name of a field | `WordsTest` |
| GET allowed; project of the key not compared; 16 bytes more; 200 for 202; a session header; no text at connecting; arguments not there | `McpAddressTest`, the test of each |
| first answer kept for later calls; rules added that do not apply; kinds not asked for | `RuleToolsTest` |

"Paths not sorted" was green at first, because two entries were in order by chance. The test has six now. No existing assertion was changed.

**Interpretations, please look at these.**
1. **24,000 against 20,000.** A full part, 50 of the longest kinds and both notices with three entries of 200 characters do not fit into 24,000. So a part gets less than 20,000 when what stands before it is longer than 3,700 characters. Nothing is left out; there are more parts. Otherwise the limit is 20,000, each entry counted with its line end.
2. The last of several parts says `Entries 15 to 31 of 31.` The contract has a sentence only for the others, but the first line names the count of all rules.
3. A project without kinds: `Kinds of work here: none.`
4. Notices: `Your kinds were not used, so no rule is left out because of its kinds.`, then why; the same for files. What was sent stands in lines with `> `, after `The lines that begin with > are what you sent, not rules`.
5. The limits of names and `params` hold for notifications too (400), and that of the identifier for a response. A `jsonrpc` of more than 200 characters is 400.
6. The words of the library's check: its own beginning, then at most 500 characters of the mistake, in English on every computer, line ends as spaces, refused characters as codes.
7. JSON-RPC errors have status 200. Their words: `Kiblet does not have this method.`; `Kiblet does not have this tool, or the params are wrong.`; `Kiblet could not do this. The params may be wrong.`
8. `get_rules` has the hint `readOnlyHint`, so that a client need not ask a person each time. `files` says `At most 200.`
9. The 503 of a busy server has no test at this address: only the package of `LongText` can take its places. `LongTextTest` shows it.

**For WP05.** `Tools.all()` is the list. `Words.visible` takes a line of at most 9,999 characters; a longer one throws. `Parts.of` takes what stands before the part, because of 1.

**NFR-001.** Tools and text at connecting: 1,100 characters, about 280 tokens of 1,500.
**NFR-002.** Packaged jar, 512 MB, SQLite, 3,000 rules with three patterns each, over HTTP, load 1.9 on 4 processors. 200 files: median 242 ms, most 276; the first call after the start 671, the second 309. Nothing named: 78 ms, most 86. All 13 parts for 200 files: 630 rules, each once.

**Burst.** Packaged jar, 256 MB, all connections less 4 (G1 337, Serial 326). One run each; load 0.7 to 2.7 before the last byte. Health 200 after 30 s and no `OutOfMemoryError` in every run. "Heap": most MB after a collection. "Locked": another program holds the database for 9 s.

| Content | Answers | Last, G1 / Serial | Heap, G1 / Serial | Health, slowest |
|---|---|---|---|---|
| one long text | all "too long" | 0.7 / 0.9 s | 197 / 145 | 0.3 s |
| very many empty parts | all 400 | 1.0 / 0.8 s | 203 / 145 | 0.4 s |
| just below 10,000 tokens | all "too long" | 2.1 / 1.6 s | 200 / 150 | 0.3 s |
| good arguments, `_meta` of 980 objects and 45,000 characters, locked | all rules | 11.1 / 10.2 s | 237 / 152 | 3.0 s |
| 16,384 bytes, 980 wrong values | all told the first | 1.2 / 0.6 s | 109 / 73 | 0.6 s |
| 16,384 bytes, 8,100 wrong values | all "too long" | 1.2 / 1.4 s | 153 / 83 | 0.6 s |
| 16,384 bytes with 980 objects in `_meta`, locked | all rules | 9.9 / 9.9 s | 138 / 115 | 3.0 s |
| the fourth row with 3,000 rules, G1 | all rules | 31.9 s | **251** (181 after a full one) | 3.0 s |

No 503 in any run. The last row was not asked for: it passed once, with little margin, and another project waited up to 17.8 s (21.7 s with short content and Serial, 326 of 326 answered, 141 MB). The rows above it ran just before `jsonrpc` got its limit.
