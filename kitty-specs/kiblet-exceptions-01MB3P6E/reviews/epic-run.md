# The run of the epic, from the guides only

**All nine steps worked on one fresh server, on made-up data, and the agent of the other project saw nothing.** An agent that had not written the code and saw only the jar, the guides and the README did it on 2026-12-30, with Claude Code as the MCP client. It is criterion 13 of issue 9 and the recorded run of issue 1. The agent that did the run wrote this record; only this paragraph and the last part, *What was repaired*, were added.

One fresh server on port 8080. Made-up data, made-up password. `kiblet/` is my folder. `<key>`, `<password>` and `<sign-in>` stand for secrets. Numbers in brackets like [F3] point to "Places where I got stuck" at the end. `...` marks left-out text.

Set-up of my own, not from the guides: Java 25 on PATH; `CLAUDE_CONFIG_DIR` inside `kiblet/` so that Claude Code did not write into my own settings; the agent ran as `claude -p "<prompt>" --allowedTools "mcp__kiblet__... Read"`. In the agent steps I wrote the prompt; the agent chose the calls (in step 8 I named each call).

## Step 1: first start, owner, sign-in, two projects, two keys

Guide: access.md, "To try it on your own computer" and "Sign in, make a project and a key". Worked from the guide: yes.

    export LC_ALL=C.UTF-8
    java -jar kiblet-server.jar make-owner        (name "Test Owner", <password> twice)
    java -jar kiblet-server.jar
    curl http://127.0.0.1:8080/actuator/health

    The owner account is made: kiblet/kiblet-access.db
    {"status":"UP"}

Then the shell lines of "Sign in, make a project and a key" as printed, with `project-a` for `demo` (`"kinds":["backend"]`), and the project and key lines repeated for `project-b` [F9].

    {"id":"...","signIn":"(not shown)","end":"2026-12-31T07:48:09.341Z","passwordSetAt":"2026-12-30T19:47:26.852Z"}
    {"id":"project-a","name":"Project A","public":false,"kinds":["backend"]}
    {"id":"project-b","name":"Project B","public":false,"kinds":["backend"]}
    {"end":"2026-12-30T19:58:09.821Z"}
    {"id":"3c7b8411-...","name":"My agent",...,"project":"project-a",...,"key":"(not shown)"}
    {"project":"project-a","nameInHistory":"My agent (3c7b8411-...)","end":"2027-03-30T19:48:10Z"}
    (the same two lines for project-b)

## Step 2: a repository with decision records, followed for project A

Guide: sources.md, "Connect a repository", "Settings", "A record". Worked: yes, after a guess about restarting [F2].

A git repository `kiblet/team`, branch `main`, with `docs/adr/0001-logs.md` (the example of the guide). `kiblet/application.properties`:

    kiblet.sources[0].name=team
    kiblet.sources[0].address=kiblet/team          (written as a full path)
    kiblet.sources[0].branch=main
    kiblet.sources[0].folder=docs/adr
    kiblet.sources[0].project=project-a
    kiblet.sources[0].every=1m

Ctrl+C, `java -jar kiblet-server.jar` again.

    Source team: read revision fe9cafdd..., 1 reports, 0 questions

Then committed `docs/adr/0002-money.md` ("Money amounts are stored as whole cents in an integer, never as a floating point number." and a second point about the currency code). After one minute:

    Source team: read revision 3cba58ea..., 1 reports, 0 questions

[F3] The agent of A saw both records in step 3.

## Step 3: agent of A sees the record and proposes rules

Guide: agents.md, "Claude Code on your computer", "Needed: tell the agent to ask", "Decision records". Worked: yes. `claude` signed in, so no SDK was needed.

    printf 'Key: '; IFS= read -rs KEY; echo
    claude mcp add --transport http kiblet http://127.0.0.1:8080/agents/project-a/mcp --header "Authorization: Bearer $KEY"; \
      unset KEY; claude mcp list
    kiblet: http://127.0.0.1:8080/agents/project-a/mcp (HTTP) - ✔ Connected

The text for the team went into `CLAUDE.md`. Prompt, from the guide: "Work through the waiting decision records in Kiblet and propose the rules that they need."

    waiting_records {}
    2 reports wait for this project. Call waiting_records with report to read one.
    Record 1: new. ... > ADR-0001: Logs
    Record 2: new. ... > ADR-0002: Money amounts

    propose_rule {"text":"Store money amounts as whole cents in an integer, never as a floating point number.","reason":"ADR-0002 (Money amounts), decision 1, accepted: ...","kinds":["backend"],"source":"kiblet/team 3cba58ea... docs/adr/0002-money.md"}
    Proposed as rule 17796ba6-... version 1 (345183ad-...), priority P0. It waits for a person and does not count yet. You need not check back.

Three more proposals the same way (two about logs, one about the currency code), then `record_done` twice: "Done. This report no longer waits for this project."

## Step 4: owner reads and approves

Guide: access.md, "Approve a rule by hand". Worked: yes. The answers are one long line each [F4].

    curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/proposals?limit=100"; echo
    {"items":[{"id":"345183ad-...","rule":"17796ba6-...","number":1,"state":"waiting","text":"Store money amounts as whole cents ...", ... "hiddenCharacters":[]}, ...3 more],"next":null}
    IFS= read -rp 'Id of the version: ' VERSION       (345183ad-...)
    IFS= read -rsp 'Password: ' PASSWORD; echo         (<password>)
    ... POST $KIBLET/owner/proof          -> {"end":"2026-12-30T20:01:47.049Z"}
    curl ... "$KIBLET/owner/versions/$VERSION"; echo   -> "state":"waiting","inForce":null,"differs":[],"ends":[],"others":[]
    curl -sS -X PUT ... "$KIBLET/owner/versions/$VERSION/approval"; echo
    "state":"in-force" ... "answer":{"approved":true,"by":"Test Owner","at":"2026-12-30T19:51:51.576Z"}

The other three proposals were left waiting.

## Step 5: agent of A gets the rule, reports drift, asks for an exception

Guide: agents.md, "Exceptions". Worked: yes.

Made-up `pr7.diff` for `shop/price.py`: `total()` now returns a float in units (`i.cents / 100.0`).

    get_rules {"files":["shop/price.py"]}
    1 approved rule applies. Follow it.
    P0 rule 17796ba6-..., version 1 (345183ad-...)
    Rule: Store money amounts as whole cents in an integer, never as a floating point number.

    report_drift {"version":"345183ad-...","work":"https://git.example.invalid/demo/shop/pull/7","place":"shop/price.py","wrong":"total() now divides each item's cents by 100.0 and holds and returns the money amount as a float in units, instead of whole cents in an integer."}
    Send the work back: this rule counts.
    The report is stored.

Second prompt with the reason, side effect and what "a second agent" found:

    request_exception {"version":"345183ad-...","work":".../pull/7","place":"shop/price.py","wrong":"(as above)","reason":"An old accounting export reads the total in units as floating point. The export cannot be changed until next quarter.","side_effects":"Totals in that export can be off by a rounding cent. ...","refutation":"As reported by the user: a second agent tried to show the reason is wrong and found ..."}
    The request 1fe82234-... waits for a person. That can take days. Do not wait and do not send it again; you or a later session can ask with get_exceptions. Until a person says yes, follow the rule, or stop this work and tell your person.

## Step 6: owner sees the request and approves

Guide: access.md, "Answer a request for an exception by hand". Worked: yes.

    curl ... "$KIBLET/owner/exceptions?state=waiting&limit=100"; echo
    {"items":[{"id":"1fe82234-...","state":"waiting",...}],"next":null}
    IFS= read -rp 'Id of the request: ' REQUEST
    curl ... "$KIBLET/owner/exceptions/$REQUEST"; echo
    ... "reason":"An old accounting export ...","sideEffects":"...","refutation":"As reported by the user: ...","ruleVersion":{...},"others":[],"othersMore":0
    (password, POST /owner/proof)
    curl -sS -X PUT ... "$KIBLET/owner/exceptions/$REQUEST/approval"; echo
    "state":"approved" ... "answer":{"approved":true,"by":"Test Owner","at":"2026-12-30T19:52:57.238Z"}

## Step 7: agent of A sees the answer; same break, other break, other pull request

Guide: agents.md, "Exceptions". Worked: yes. What the answers would look like I learned only by trying [F1].

    get_exceptions {}
    Only an approved request allows anything, and only the break under Wrong:, in its work and at its place. If you are not sure that it is the very same break, send the work back.
    Request 1fe82234-..., version 345183ad-...: approved.

    get_rules {"files":["shop/price.py"]}
    A person allowed 1 exception from this rule. It covers only the one break that its request describes, not the whole work or place. ...

Same break again (same words):

    report_drift {... pull/7, shop/price.py, "total() now divides ..."}
    Send the work back, unless what you found is one of the breaks below: for this work and place, a person allowed only these. If you are not sure that it is the very same break, send the work back. Any other break can have a request of its own.
    Exception 1fe82234-...:
    > total() now divides each item's cents by 100.0 and ...
    It was stored already.

The agent concluded: same break, need not go back.

Second, different break at the same place (`with_tax()` computes tax as a float):

    report_drift {... pull/7, shop/price.py, "with_tax() now computes the tax as cents * 0.19, ..."}
    Send the work back, unless what you found is one of the breaks below: ...
    Exception 1fe82234-...:
    > total() now divides ...
    The report is stored.

The agent concluded: not covered, send back.

Same break in pull request 9:

    report_drift {... pull/9, shop/price.py, "total() now divides ..."}
    Send the work back: this rule counts.
    For other work, a person allowed exceptions from this rule at this place. They do not count for this work. Report only what this work adds or changes. Use a name below only if it is the very same work. get_exceptions with the identifier shows what was allowed.
    Exception 1fe82234-... is for the work:
    > https://git.example.invalid/demo/shop/pull/7
    The report is stored.

## Step 8: agent of project B

Guide: agents.md. Worked: yes. Connected as in step 3, with `project-b` and its key.

| Call | A's identifier | Made-up identifier |
|---|---|---|
| get_rules {} and {"files":["shop/price.py"]} | "No approved rule applies." "Kinds of work here: backend." | - |
| waiting_records {} | "No report waits for this project." | - |
| waiting_records {"report":...} | "This report is not there. Call waiting_records for the list as it is now." | the same words |
| get_proposals {} | "Nothing was proposed for this project." | - |
| get_exceptions {} | "No request of this project is here." | - |
| get_exceptions {"request":...} | "This project has no such request. Nothing shows that anything is allowed." | the same words |
| report_drift {"version":...} | "This project has no such version. Nothing was checked, so do not take this as a pass. Take the version from get_rules, in brackets behind the rule, and report again." | the same words |
| request_exception {"version":...} | "Nothing was stored. This project has no such version. ... and report again." [F6] | the same words |

B was sent A's pull request address and file as well. B saw nothing of A. The owner's drift list afterwards held only reports of project A.

## Step 9: take the exception back, make a backup

Guide: access.md, "Answer a request for an exception by hand"; operating.md, "Backup". Worked: yes [F8].

    curl -sS -X PUT ... "$KIBLET/owner/exceptions/$REQUEST/withdrawal"; echo
    "state":"withdrawn" ... "withdrawn":{"by":"Test Owner","at":"2026-12-30T19:55:07.581Z"}

Agent of A:

    get_exceptions {"request":"1fe82234-..."}  -> ...: withdrawn.
    get_rules {"files":["shop/price.py"]}      -> the rule, with no exception behind it
    report_drift {... pull/7, "total() now divides ..."}
    Send the work back: this rule counts.
    It was stored already.

Backup:

    mkdir -p backups
    java -jar kiblet-server.jar backup kiblet.db backups/kiblet-monday.kiblet.gz
    Backup made: backups/kiblet-monday.kiblet.gz

(My first try ran in a terminal with an older Java and ended with `UnsupportedClassVersionError`. That was my mistake; the guide says Java 25. I did not test a restore.)

The server was stopped with Ctrl+C.

## Places where I got stuck, had to guess or read twice (worst first)

F1. agents.md, "Exceptions". Expected: after a yes, reporting the allowed break tells the agent it may pass, as point 2 says "The answer says whether to send the work back." Happened: the answer begins "Send the work back, unless what you found is one of the breaks below". Kiblet never says "let it pass"; the agent must compare the text itself. I read the guide and the answer twice. Smallest change: add "For an allowed break the answer still begins 'Send the work back, unless ...': Kiblet cannot tell two breaks apart, so the agent compares what it found with the listed text and lets only that one pass."

F2. sources.md, "Connect a repository". Expected: how to make a running server read the new settings. Happened: it says "Start the server", but access.md had me start it and "Leave it running". No guide says settings are read at the start only, or how to stop the server (Ctrl+C was a guess). Smallest change: "Stop the server (Ctrl+C) and start it again; Kiblet reads settings only at the start."

F3. sources.md, "Connect a repository" and "The log". Expected: to see that the new record arrived, and how long it takes. Happened: the line said "1 reports" again after the second record, while two reports waited; `<n>` is not explained. The 5 minute wait is only in the table under "Settings". Smallest change: under the example line: "The numbers count what is new at this reading. A new commit is read after `every` (5 minutes)." (That `<n>` counts only the new ones is my reading of what I saw.)

F4. access.md, "Approve a rule by hand" (and "Answer a request ..."). Expected: something a person can "read all of". Happened: one line of JSON with all proposals, or a whole request with the rule inside, several thousand characters. Smallest change: end the reading commands with `| python3 -m json.tool` (or `jq .`), and say that it is optional.

F5. agents.md, "Exceptions" or "Limits"; access.md, "What agents reported as broken". Expected: each report counted. Happened: a repeat answers "It was stored already.", also after the yes was taken back, so the owner's list keeps the first time only and does not show that the break was found again. The list also keeps the report of a break that was later allowed, with no mark. No guide says either. Smallest change: "The same report is stored once; finding it again changes nothing in the list. An exception does not remove or mark a report."

F6. Answer of `request_exception` (no guide heading). Expected: advice about the request. Happened: "Nothing was stored. This project has no such version. ... and report again." An agent that follows it may call report_drift in place of asking again. This needs a change of the answer, not of a guide: "... and ask again."

F7. agents.md, "Claude Code on your computer". Expected: how to allow the tools when nobody can answer the question (`claude -p`, as in a script or check run). Happened: only "Claude Code asks you before it uses a tool." I used `--allowedTools` with `mcp__kiblet__get_rules` and so on, known from Claude Code, not from the guide. Smallest change: one example line with `--allowedTools`.

F8. access.md, "Answer a request for an exception by hand", step 3. Expected: whether taking a yes back needs a fresh proof. Happened: "A yes needs a fresh proof ... A no needs none"; nothing about `withdrawal`. My proof was still valid, so I did not find out. Smallest change: "A withdrawal needs none" (or "needs one").

F9. access.md, "Sign in, make a project and a key". Small: a second project needs `demo` changed in three places, and `KEY` is overwritten. Smallest change: set `PROJECT=demo` once and use it in the lines.

F10. agents.md, "Proposing rules". Small: the proposals sent without a priority became P0, the higher one. The guide explains P0 and P2 but not the default. Smallest change: "Without one, a rule is P0."

F11. operating.md, "Is Kiblet well?" or "When Kiblet refuses". Small: each agent session left a log line "The MCP library answered with the error -32601". No guide mentions it; I did not know whether something was wrong. Smallest change: one sentence that it is harmless, if it is.

## What was repaired

| Place | Repair |
|---|---|
| F1, F5, F7, F10 | said in docs/agents.md or docs/access.md |
| F2, F3 | said in docs/sources.md |
| F4, F8 | said in docs/access.md |
| F6 | request_exception now ends with "ask again" |
| F9 | left as it is: the lines work as printed |
| F11 | said in docs/operating.md: a client asks for something that Kiblet does not have, and goes on |

The builder of the last package tried the changed commands. The whole run was not repeated.
