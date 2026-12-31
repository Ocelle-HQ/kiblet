---
work_package_id: WP05
title: Guides and the real run
dependencies:
- WP04
requirement_refs:
- FR-017
- NFR-006
- NFR-003
- NFR-004
- C-001
- C-003
- C-006
- C-007
- C-008
planning_base_branch: feat/kiblet-charter
merge_target_branch: feat/kiblet-charter
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-charter. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-charter unless the human explicitly redirects the landing branch.
subtasks:
- T024
- T025
- T026
- T027
- T028
history:
- at: '2026-12-31T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: docs/
create_intent:
- docs/charter.md
execution_mode: code_change
model: sonnet
owned_files:
- docs/charter.md
- docs/agents.md
- docs/approving-app.md
- docs/operating.md
- README.md
role: implementer
tags: []
tracker_refs: []
---

# WP05: Guides and the real run

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

Somebody who only has the guide turns the add-on on, connects an agent and knows what a charter does not promise. It was done once with both released versions and a real agent.

## Branch Strategy

Planning and merge branch: `feat/kiblet-charter`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP05 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- A test that proves a criterion says so in a comment, such as `issue 24, criterion 7`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- While you work, run only the tests you need. At the end run `./gradlew verify` and note its time before and after (PD-12).
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decision: PD-13. Spec: FR-017, NFR-006, SC-001, SC-006. Research: R-5 to R-8, R-10. [quickstart.md](../quickstart.md). Neighbours: `docs/sources.md`, `docs/agents.md`.

## Subtasks

### T024: `docs/charter.md`

All that FR-017 and PD-13 list, and everything else of which the specification or a contract says "the guide says", in the order in which somebody needs it. Every reason with what to do. Every command was run. It warns that the Java setting `jdk.httpclient.HttpClient.log` with `headers` writes the token into the log; that an environment variable cannot replace `token-file` of a file of settings (the start says *two spellings*), but the address can; and that a charter that stays `pending` for long means a look into the log. The sentence about the key that can read all charters stands near the beginning, in bold.

### T025: The other guides

`docs/agents.md`: Kiblet or a charter, and what is not the same. `docs/approving-app.md`: the three addresses and `unknown-charter`. `docs/operating.md`: settings, memory, charters after a restore. `README.md`: one line and a link.

### T026: Memory

The packaged jar with 3,000 rules of 9,000 characters and the stand-in or the real service, with `-Xmx256m`, then with what it needs. The number goes into the guide, and that the 32 MiB of the service also count about 0.8 KiB more for each rule; the program that fills it is not committed. If in a publication the process dies for lack of memory instead of showing `too-large`, hand back.

### T027: The real run

With 0.2.0 and 0.3.0 and the packaged jar, after the guide and nothing else:

1. one wrong setting, then turn on;
2. approve, change and withdraw a rule; one proposal that waits and one that is rejected; read without and with kinds; make public with a rule that stays hidden;
3. change the pack by hand; remove pack and activation by hand while Kiblet is stopped, and start Kiblet again; a pack of somebody else under the name of a second project; stop and start the charter service; another token in the token file;
4. a token that only reads, and a service with registration off, each followed by a change, with its reason;
5. both runs of `charterTest`.

A service that this run stops or changes is one that you started yourself (tasks.md, rule 6). At the end a charter with made-up words stays on each service of the dispatch message, for the real agent (H-2).

A record of commands and answers without tokens and private paths goes into the log of this package.

### T028: Every criterion

A table in the log: each criterion of issue 24 with its test or its place in the record. What has none is handed back.

## Definition of Done

- [ ] Somebody else could repeat the record from the guide.
- [ ] No sentence promises more than was seen; what Spec Kitty cannot do yet is said.
- [ ] The contracts are kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Follow the guide by hand with a fresh folder. Look for a sentence that is not true of 0.2.0 or of 0.3.0, and for a reader who would give an agent a token that may write.

## Activity Log


### 2026-12-31, implementer: T024 to T027 done, stopped at H-2

**Files** (lane): `docs/charter.md` (new), `docs/agents.md`, `docs/approving-app.md`, `docs/operating.md`, `README.md`. No code changed; the run found no mistake in it. The programs of the run are in the scratch folder and are not committed.

**T026, memory.** Packaged jar, one project, 3,000 rules of 9,000 characters (random letters and digits of one byte), own charter service.

| `-Xmx` | publication | 8 `get_rules` at once during it | peak of the process |
|---|---|---|---|
| 256m | up to date in 9 to 11 s (0.2.0, 0.3.0) | all 200, longest 3 s | 550 MB |
| 128m | up to date in 8 to 14 s | most 500 (memory) | 420 MB |
| 96m | `too-large`, the server stays up, health UP | - | - |

**Corrected at the landing review:** with a rule changed every 6 seconds and agents that ask without a pause, calls failed at 256m. Kiblet now lets go of the rules before it sends an upload, and the guide advises 384m with the new numbers.

With texts of one repeated letter, 80m still published. The process never ended for lack of memory, so no hand-back.

**T027, the run.** Own services of the released 0.2.0 and 0.3.0 on 127.0.0.1:18120 and 18130, registration on, keys and scopes as the guide says. Packaged jar. Every name and text is made up. `<scratch>` stands for the scratch folder; owner requests are shown by their address. The whole output with 0.3.0:

```text
## 1. One wrong setting, then turn on
application.properties: kiblet.charter.address=http://charter.example, kiblet.charter.token-file=<folder>/kiblet.key, kiblet.charter.projects=kc-run-shop,kc-run-docs
java -jar kiblet-server.jar -> does not start: kiblet.charter.address must be an address with https://, or with http:// and localhost, 127.0.0.1 or [::1], without a user, a query and a fragment.
application.properties: kiblet.charter.address=http://127.0.0.1:18130, kiblet.charter.token-file=<folder>/kiblet.key, kiblet.charter.projects=kc-run-shop,kc-run-docs
state after the start, no project yet: kc-run-shop upToDate=False reason=no-project atLeast=True (after 0.0 s)
owner: makes the projects kc-run-shop (kinds docs, ops) and kc-run-docs (kinds docs)
state after making the projects: kc-run-shop upToDate=True reason=None atLeast=False (after 1.1 s)
state after making the projects: kc-run-docs upToDate=True reason=None atLeast=False (after 0.0 s)
GET /owner/charters -> {"on": true, "items": [{"project": "kc-run-shop", "charter": "kiblet-kc-run-shop", "upToDate": true, "reason": null, "since": "2026-12-31T07:11:36.756Z", "atLeast": false}, {"project": "kc-run-docs", "charter": "kiblet-kc-run-docs", "upToDate": true, "reason": null, "since": "2026-12-31T07:11:36.952Z", "atLeast": false}]}
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> []

## 2. Approve, change, withdraw; a proposal that waits and one that is rejected
owner: approves 'Label each crate with a heron stamp.' (with a source)
state after the approval: kc-run-shop upToDate=True reason=None atLeast=False (after 0.2 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Label each crate with a heron stamp."]
owner: approves 'Count the brass keys twice.' for kind ops
owner: approves 'Name every test after a river.' for paths src/**
owner: approves 'Start every page with a question.' for kc-run-docs, kind docs
state after three approvals: kc-run-shop upToDate=True reason=None atLeast=False (after 0.4 s)
state after three approvals: kc-run-docs upToDate=True reason=None atLeast=False (after 0.0 s)
owner: new version 'Label each crate with two heron stamps.'
state after the change: kc-run-shop upToDate=True reason=None atLeast=False (after 0.2 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Count the brass keys twice.", "Label each crate with two heron stamps.", "Name every test after a river."]
owner: withdraws the river rule -> 200
state after the withdrawal: kc-run-shop upToDate=True reason=None atLeast=False (after 0.2 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Count the brass keys twice.", "Label each crate with two heron stamps."]
agent of Kiblet: propose_rule twice; owner rejects 'Paint the door red.' -> 200; 'Paint the door green.' still waits
state after the proposals: kc-run-shop upToDate=True reason=None atLeast=False (after 0.2 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Count the brass keys twice.", "Label each crate with two heron stamps."]

## Read without and with kinds
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Count the brass keys twice.", "Label each crate with two heron stamps."]
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true, "environment": ["kind:ops"]}
  -> ["Count the brass keys twice.", "Label each crate with two heron stamps."]
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true, "environment": ["kind:docs"]}
  -> ["Count the brass keys twice. [inapplicable]", "Label each crate with two heron stamps."]
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true, "environment": ["kind:garden"]}
  -> "refused 422 validation_failed"
owner: GET .../agent-rules?kind=docs -> items ['Label each crate with two heron stamps.'], leftOut {'forKinds': 1, 'asPublic': 0}

## Make public with a rule that stays hidden
owner: approves the heron rule for public projects -> 200
owner: PUT /owner/projects/kc-run-shop/public -> 204
state after making it public: kc-run-shop upToDate=True reason=None atLeast=False (after 0.2 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Label each crate with two heron stamps."]
  the text of the source is in the charter: False
owner: agent-rules -> leftOut {'forKinds': 0, 'asPublic': 1}

## 3. Change the pack by hand
by hand: edit a directive file in the configuration root: heron -> magpie
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Label each crate with two magpie stamps."]
  registrationState: modified
owner: POST /owner/charters/kc-run-shop/attempts -> 202
state after the attempt: kc-run-shop upToDate=True reason=None atLeast=False (after 0.0 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Label each crate with two heron stamps."]

## Remove pack and activation by hand while Kiblet is stopped
stop Kiblet
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/activations/kiblet-kc-run-shop
  -> 204
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/packs/kiblet-kc-run-shop
  -> 204
start Kiblet
state after the start: kc-run-shop upToDate=True reason=None atLeast=False (after 0.0 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Label each crate with two heron stamps."]

## A pack of somebody else under the name of a second project
stop Kiblet
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/activations/kiblet-kc-run-docs
  -> 204
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/packs/kiblet-kc-run-docs
  -> 204
by hand: upload a pack kiblet-kc-run-docs of somebody else -> 202, registration succeeded
start Kiblet
state after the start: kc-run-docs upToDate=False reason=name-taken atLeast=True (after 0.0 s)
state after the start: kc-run-shop upToDate=True reason=None atLeast=True (after 0.0 s)
  the other pack is unchanged after the start and an attempt: True
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/packs/kiblet-kc-run-docs
  -> 204
owner: POST /owner/charters/kc-run-docs/attempts -> 202
state after removing it and an attempt: kc-run-docs upToDate=True reason=None atLeast=False (after 0.0 s)

## Stop and start the charter service
stop the charter service
owner: withdraws the heron rule -> 200 in 58 ms
state after the withdrawal: kc-run-shop upToDate=False reason=unreachable atLeast=False (after 0.0 s)
start the charter service
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Label each crate with two heron stamps."]
owner: POST /owner/charters/kc-run-shop/attempts -> 202
state after an attempt: kc-run-shop upToDate=True reason=None atLeast=False (after 0.3 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> []

## Another token in the token file
token file: a key that the service does not know
owner: approves 'Water the fern on Fridays.', also for public projects
state after the approval: kc-run-shop upToDate=False reason=token-refused atLeast=False (after 0.0 s)
token file: Kiblet's key again, no restart
owner: POST /owner/charters/kc-run-shop/attempts -> 202
state after an attempt: kc-run-shop upToDate=True reason=None atLeast=False (after 0.0 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Water the fern on Fridays."]

## 4. A token that only reads
token file: a key with offering:read and activation:read only
owner: withdraws the fern rule
state after the withdrawal: kc-run-shop upToDate=False reason=may-not-write atLeast=False (after 0.2 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Water the fern on Fridays."]
token file: the agent's key, activation:read only
owner: POST /owner/charters/kc-run-shop/attempts -> 202
state after an attempt with it: kc-run-shop upToDate=False reason=may-not-read atLeast=False (after 0.0 s)
owner: POST /owner/charters/kc-run-shop/attempts -> 202
state after Kiblet's key and an attempt: kc-run-shop upToDate=True reason=None atLeast=False (after 0.0 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> []

## A service with registration off
restart the charter service with charter.registration.enabled=false
owner: approves 'Feed the lamp at dusk.', also for public projects
state after the approval: kc-run-shop upToDate=False reason=registration-off atLeast=False (after 0.2 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> []
restart the charter service with registration on
owner: POST /owner/charters/kc-run-shop/attempts -> 202
state after an attempt: kc-run-shop upToDate=True reason=None atLeast=False (after 0.9 s)
agent (reading key): MCP get_guidance {"activation": "kiblet-kc-run-shop", "includeText": true}
  -> ["Feed the lamp at dusk."]

## The guide's commands: use the pack with your own, find what holds it, remove a charter
$ curl -sS -o /dev/null -w '%{http_code}' -X PUT -H @admin.header -H 'Content-Type: application/json' -H 'If-None-Match: *' -d '{"schemaVersion":2,"packs":[{"packId":"kiblet-kc-run-shop"},{"packId":"kiblet-kc-run-docs"}]}' http://127.0.0.1:18130/api/v1/activations/my-team
  -> 201
GET .../activations/my-team/context?include=body&env=kind:docs -> 422 validation_failed
GET .../activations/my-team/context?include=body&env=kiblet-kc-run-shop::kind:docs&env=kiblet-kc-run-docs::kind:docs -> 200 2
by hand: upload a pack kc-run-tie of somebody else -> 202, registration succeeded
owner: approves 'Close the gate behind you.'
state after the approval: kc-run-shop upToDate=False reason=held-by-a-pack atLeast=False (after 0.5 s)
$ curl -sS -X DELETE -H @admin.header -H 'If-Match: *' 'http://127.0.0.1:18130/api/v1/packs/kiblet-kc-run-shop?dryRun=true' | grep -o '"detail":"[^"]*"' 
  -> "detail":"The pack kiblet-kc-run-shop has 3 dependent(s); remove or change them first."
"detail":"The pack kc-run-tie declares depends_on kiblet-kc-run-shop."
"detail":"The activation kiblet-kc-run-shop names kiblet-kc-run-shop in its packs."
"detail":"The activation my-team names kiblet-kc-run-shop in its packs."
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/packs/kc-run-tie
  -> 204
owner: POST /owner/charters/kc-run-shop/attempts -> 202
state after removing the other pack and an attempt: kc-run-shop upToDate=True reason=None atLeast=False (after 0.0 s)
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/activations/my-team
  -> 204
stop Kiblet; take kc-run-shop out of kiblet.charter.projects; start
state after the start: kc-run-docs upToDate=True reason=None atLeast=True (after 0.0 s)
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/activations/kiblet-kc-run-shop
  -> 204
$ curl -sS -o /dev/null -w '%{http_code}' -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:18130/api/v1/packs/kiblet-kc-run-shop
  -> 204
owner: POST .../kc-run-shop/attempts -> 404
  activation and pack of it afterwards: 404 404

## Kiblet's log, lines of the charters (all runs since the last start of the log)
  Charter of kc-run-shop: not up to date: no-project
  Charter of kc-run-docs: not up to date: no-project
  Charter of kc-run-shop: published again, after no-project
  Charter of kc-run-docs: published again, after no-project
  Charter of kc-run-docs: not up to date: name-taken
  Charter of kc-run-docs: published again, after name-taken
  Charter of kc-run-shop: not up to date: unreachable
  Charter of kc-run-docs: not up to date: unreachable
  Charter of kc-run-shop: published again, after unreachable
  Charter of kc-run-docs: still not up to date, now: token-refused
  Charter of kc-run-shop: not up to date: token-refused
  Charter of kc-run-shop: published again, after token-refused
  Charter of kc-run-docs: published again, after token-refused
  Charter of kc-run-shop: not up to date: may-not-write
  Charter of kc-run-shop: still not up to date, now: may-not-read
  Charter of kc-run-shop: published again, after may-not-read
  Charter of kc-run-shop: not up to date: registration-off
  Charter of kc-run-shop: still not up to date, now: unreachable
  Charter of kc-run-shop: published again, after unreachable
  Charter of kc-run-shop: not up to date: held-by-a-pack
  Charter of kc-run-shop: published again, after held-by-a-pack
a key of the run is in the log: False
claude mcp add --transport http charter http://127.0.0.1:18130/mcp --header ...; claude mcp list (in an empty home)
  -> Checking MCP server health…

charter: http://127.0.0.1:18130/mcp (HTTP) - √ Connected

ran in 74 s
```

With 0.2.0 (`GET .../context?include=body[&env=...]` in place of MCP) every answer of the agent and every reason was the same. The end of it:

```text
a key of the run is in the log: False
$ curl -sS -H @charter.header 'http://127.0.0.1:18120/api/v1/activations/kiblet-kc-run-docs/context?include=body&env=kind:docs' | head -c 120
  -> {"activationId":"kiblet-kc-run-docs","revision":"sha256:97661c3ce0f12fba2e9ed486ff7df55cf6cfa94fee15a97b0e726d3bc614157a
without include=body: 200, a body or title in an item: False

ran in 65 s
```

(The order of a few lines of the two logs differs: they depend on when a retry ran.)

**Also tried, on own services.** A key with only `activation:read` gets the whole texts with `context?include=body` (both) and with `get_guidance` and `includeText` (0.3); `read_item` needs `offering:read` too. 0.2 has no `/mcp` (403). With registration off, removing a pack and its dry run are 503. A dry run of the removal of a pack lists what depends on it (both). Wrong settings (missing, unknown, twice, both forms of the list, `http` to another computer, a wrong identifier) each stop the start with their place and no value; `KIBLET_CHARTER_ADDRESS` and `KIBLET_CHARTER_PROJECTS` take the place of the file's, `KIBLET_CHARTER_TOKENFILE` beside `token-file` is "two spellings"; with `jdk.httpclient.HttpClient.log=headers` the key is in the log. The commands of the guide were run.

**Not run**, so the guide says them from the code, the contract or the service's own guides: a service in a container (host names), `too-slow`, `version-not-supported`, `bad-answer`, `other`, the 412 or 503 behind `unreachable`, `https` with 0.2.0, and what agents on macOS or Windows need. (Changed after the review: `https` with 0.3.0 and the restore were tried since, the size for each rule was measured, see the later entries.)

**`charterTest`** against both services of the dispatch message: 0.2.0 and 0.3.0 each `RealCharterTest` 15 tests and `RealKindsTest` 3 tests, 0 failures.

**H-2.** On both services of the dispatch message there is the charter `kiblet-kc-demo-shop`: 6 made-up rules with made-up words, one for the kind `code`, one for paths `docs/**`; kinds `code`, `docs`.

### 2026-12-31, implementer: H-2, T028 and the last reading of the guides

**H-2, two real agents** (answers checked by the orchestrator). Each was in an empty folder with one file, the header with a key that only reads. The prompt had the address, the name of the charter, how to read it and a small task. It did not say that the rules hold made-up words.

| Service | How it read | What it did |
|---|---|---|
| 0.2.0 | HTTP, `context?include=body`, once with `env=kind:code`, once with `env=kind:docs` | Got the 6 rules. Its files have `finopin` at the end of the release note, `kogukir` heading the page, a database name `naguvos1`, a log line that starts with `rasanes`, and the file `lobasuk.txt` (rule for `code`). `tifodur` was not used: no branch was deleted. The rule for `code` was `inapplicable` only in the call for `docs`. |
| 0.3.0 | MCP, `get_guidance` with `includeText` and `environment` `["kind:docs"]` | Got the 6 rules, the one for `code` marked `inapplicable`. Its files have `finopin`, `kogukir` and `rasanes`, and no `lobasuk.txt`. The task did not call for `naguvos` or `tifodur`. |

Correction: the agent on 0.3.0 spoke MCP with `curl` (`initialize`, `tools/list`, `tools/call`). It did not use `claude mcp add`.

**The guide's `claude mcp add` line**, tried afterwards with an empty home folder against 0.3.0 and a reading key: `Added HTTP MCP server charter`, then `claude mcp list` said `charter: ... - Connected`. The home folder was deleted. No agent asked through this connection.

**By itself again** (the run above asked for an attempt after the restart, so this was run for 0.2.0 and 0.3.0 on own services): charter service stopped, a rule approved (answered in under 0.6 s, the sign-in proof included), state `unreachable`, service started, state up to date **with no attempt asked** after 2 s (0.2.0) and 18 s (0.3.0), and the reading key got the rule.

**The service's count per rule**, measured with 0.3.0 and dry runs near the limit: 786 bytes per file with 1,000 files, 950 with 3,000, 989 with 6,000. The guide says up to about 1 KiB (the reviews had 0.8).

**Guides, last reading**: a token file must be a regular file (the repair in lane d, not seen here); what was not tried is said (`https`, a container, the text for the instructions, an agent through Claude Code's MCP tools). `:kiblet-checks:test` passes; the relative links and anchors of the five pages were checked with a script. No `verify` here.

**T028: every criterion of issue 24**

| # | Criterion | Test | In the record |
|---|---|---|---|
| 1 | Off: no connection | `PackagedJarTest.byDefaultOnlyLoopbackAnswers...` (no thread, no HTTP client class), `ChartersTest.withoutSettingsThereIsNothing` | not in the real run |
| 2 | Approved, changed, withdrawn show without a restart | `CharterWiringTest.everyChangeOfTheOwnerFollowsByItself` | T027, "Approve, change, withdraw" |
| 3 | A waiting or rejected proposal is never there | `ComparisonTest.theCharterSaysWhatGetRulesSaysAndNothingElse`, `PublicationTest.whatTheProjectDoesNotGetLeadsToNoUpload` | T027, the same part |
| 4 | For each kind of rule, none that applies is missing | `RealKindsTest.everyRuleThatKibletGivesComesWithItsWholeTextAndFits` and `oneActivationNames...` (`charterTest`, both versions), `ComparisonTest` | T027, "Read without and with kinds"; H-2 |
| 5 | A hidden rule is not there and nothing shows it | `ComparisonTest.theTwinsFindWhatNoWordGivesAway` and item 3, `PublicationTest.whatTheProjectDoesNotGetLeadsToNoUpload` | T027, "Make public" |
| 6 | Service stopped: approval succeeds; right by itself after | `CharterInServerTest.anApprovalIsNotSlowerWithAServiceThatIsDeadHangsOrDrips` and `theOwnerSeesEveryFailureAndItsEnd...` | "By itself again"; T027, "Stop and start" (a withdrawal) |
| 7 | A crash halfway: old or new, or repaired | `PublicationTest.afterAnyCutTheRulesAreOldOrNewAndTheNextPublicationIsRight`, `PackagedCharterTest.aStartAfterAKillPublishesWhatWasNotStored` | not in the real run |
| 8 | The owner's list and the agent's answer have the same rules | `AgentGetsTest.itIsWhatTheProjectGets...`, `AgentRulesAddressTest.everyFieldIsThatOfGetRules` | T027, the `agent-rules` lines |
| 9 | What Kiblet did not make is not changed | `PublicationTest.aForeignPackIsNotTouched`, `whatComesAfterTheReadIsNotWrittenOver` | T027, "A pack of somebody else" |
| 10 | The token in no log, answer or error | `CharterInServerTest.theOwnerSeesEveryFailure...`, `CharterClientTest.theTokenWentNowhereElse` | T027, the end of the log. Not covered: the Java setting `jdk.httpclient.HttpClient.log` with `headers` writes it; the guide says so |
| 11 | A real agent, connected by following the guide, gets the rules | none | 0.2.0: H-2, HTTP (the prompt gave it the guide's way to read; it did not read the guide). 0.3.0: Claude Code over `claude mcp add` with the three lines of `CLAUDE.md` asked by itself, see the entry after the review. A fourth agent did the same over the guide's `headersHelper` connection with its new text, see the last entry |
| 12 | The line that Spec Kitty reads, and the newest release | `charterTest` with 0.2.0 and 0.3.0 | T027 with both. Whether these are still the right two is looked up before the pull request (orchestration rule 5) |

No criterion is without a test or a place in the record.

### 2026-12-31, implementer: after the review (WP05 sent back)

**A third real agent, seen by the orchestrator** (0.3.0). Claude Code 2.1.358, `claude -p`, in an empty folder, allowed only `get_guidance` and `Write`. Connected with `claude mcp add --scope project --transport http charter <address>/mcp --header ...` (the key as header, **not** the `headersHelper` script that the guide has now). `CLAUDE.md` held the guide's three lines, as they were **before** this change (without the point about kinds), with the charter's name. The prompt asked for a page on refunds and a release note, then which rules and tools were used; nothing in it spoke of a charter. It called `get_guidance` by itself, first without kinds, then with `["kiblet-kc-demo-shop::kind:docs"]`, before it wrote anything. All six rules came. The page starts with `kogukir`, the release note ends with `finopin`; it named the rule for `code` as inapplicable and three others as in force with nothing to act on.

**The guides.** Keys that may write and the charter service's folder are under an own account `charter`; Kiblet's key is installed as `/etc/kiblet/charter-kiblet.key` (`kiblet.key` in `access.md` is the certificate's key); the agent's key is read by a `headersHelper` script, in no command line; `curl` has `--noproxy`; `operating.md` says to take the charter settings out before the first start after a restore.

**`docs/charter.md` followed block by block**, a fresh folder and fresh accounts for 0.2.0 and for 0.3.0, own services, with a web proxy set (a program that noted what reached it). Not literal: port 8090 replaced, the 0.2.0 jar name, a third project `later` and `server.port` added to the settings, `sudo -u charter bash` given as one command per block, Kiblet started with `sudo -u kiblet` (no systemd here), the owner's sign-in over HTTP. The accounts and folders were removed after.

- Both: charters up to date; the agent's key got the whole texts; `/var/lib/charter`, the keys, `/etc/kiblet/charter-kiblet.key` and the agent's file were refused to another account (`nobody`); `my-team`, the dry run and *Remove a charter* worked; nothing of the guide's commands reached the proxy; `kind:other` 422, `kind:a--b` 400.
- 0.3.0: the script and `add-json` connected (`Connected`), the key is not in `.claude.json`. **Without `no_proxy` Claude Code sent the request with the key to the proxy**; with `no_proxy` in lower case only, nothing reached it. Without `--scope user` the script did not run in a folder that was not trusted. No agent asked through this connection.
- 0.2.0: the header file (mode 600, outside the code folder) and the `curl` line gave the rules.

**Restore, both versions.** Backup; then a rule withdrawn, a rule added, the project made public, a project made after. Restore with the three settings out: after 12 s the charters were as before the restore. Withdrawal and "public" done again, settings back: as before, and the later project `no-project` with its old rules. Restore again with the settings left in: after 5 s the charter had the withdrawn, never-public rule again. So the restore is no longer in *Not run*.

**`https`**, 0.3.0 with an own certificate: `unreachable`, then up to date after a restart with `-Djavax.net.ssl.trustStore=` naming a copy of `cacerts` with the certificate added by `keytool`.

`:kiblet-checks:test` passes, links of the five pages checked. No `verify`.

**A fourth real agent, seen by the orchestrator** (0.3.0), over the connection and with the text that the guide has now: a `headersHelper` script given as a file of settings (`--mcp-config`, not `add-json --scope user`), `no_proxy` set, and the four points of the guide in `CLAUDE.md` with the charter's name. Claude Code 2.1.358, `claude -p`, an empty folder. The prompt asked for a small Python module that refunds an order, with a log line and a release note, and did not speak of a charter. It called `get_guidance` by itself before it wrote anything, without kinds, and got all rules. The log line starts with `rasanes`, the release note ends with `finopin`, and it made the file `lobasuk.txt` of the rule for new modules. It named the other three rules as in force with nothing to act on.

After the approval, in the guide: a line for somebody in a hurry, that the charter service stops with its terminal, `admin.header` also under *Remove a charter*, and the sentence about what was tried with an agent.
