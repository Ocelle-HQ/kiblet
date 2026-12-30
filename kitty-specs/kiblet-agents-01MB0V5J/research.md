# Research: trials for the agents mission

Tried on 28 and 29 December 2026 with throwaway programs outside the repository: Spring Boot 4.2.1, Java 25, MCP Java SDK 2.2.1, Spring AI 2.1.1. All data was made up.

## 1. Spring AI's MCP server

| Question | Result |
|---|---|
| What does the starter open without a setting? | `/sse` and `/mcp/message`, the outdated transport |
| `STATELESS` with an address below `/agents/{project}/` | opens only GET and POST there |
| Does a filter of Spring Security run before a tool? | yes; a wrong project was refused first |
| `Origin` | not checked by Spring AI or the SDK; a request with a foreign origin got 200. The access mission's door does it |
| A tool throws | the exception's message goes to the client |
| Content that is not JSON | 400 with the server's complete stack trace |
| Unknown tool, unknown argument | refused by the SDK, if the schema forbids other properties |
| Jars at run time | 77 with the starter, 57 with only `mcp-core` and `mcp-json-jackson3`, without their own Jackson |

**Choice**: the SDK without the starter, behind an ordinary controller. The starter adds 20 jars more for models and prompts, registers its address outside the controllers that the access mission's test of all addresses knows, and answers bad content with a stack trace. The SDK's stateless server takes any transport; ours is about 30 lines, because the server answers each request with one JSON message.

*Not chosen*: a protocol of our own without the SDK (we would follow every change of MCP ourselves); the SDK's servlet transport (a second servlet beside Spring MVC, the same stack trace).

New jars: `mcp-core` and `mcp-json-jackson3` 2.2.1 (MIT, the protocol's own project), and through them `reactor-core` 3.9.1 and `json-schema-validator` (Apache-2.0; the SDK asks for 3.0.8, the build takes 3.0.9 as in the tests), `itu` 1.17.0 (Apache-2.0) and `reactive-streams` 1.0.4 (MIT-0): six. `json-schema-validator` asks for a newer Jackson than Spring Boot's and would raise it for the whole server. So the build leaves the groups `tools.jackson.core` and `tools.jackson.dataformat` out of `mcp-json-jackson3`; Spring Boot's 3.1.9 stays, and the present server tests pass. A fixed number instead would hold Jackson back after an update of Spring Boot. To check before they are added: newer versions and known faults.

**To watch**, all tried: a `tools/call` without parameters throws out of the SDK's handler. Other failures come back as a JSON-RPC error with the text of a Java exception, for example `initialize` without `params`. The check of arguments lists every error: 262 KB of wrong files gave an answer of 6 million characters. Without `immediateExecution(true)` a tool runs on another thread. [contracts/tools.md](contracts/tools.md), section 4, closes each.

## 2. Clients

Against the trial server with this transport:

| Client | Result |
|---|---|
| TypeScript SDK 1.12.0 and 1.32.3 (older generation) | connect, list, call |
| TypeScript client 2.6.0 (newer), default and `auto` | connect; `auto` asks `server/discover` first and falls back to the handshake |
| The same, pinned to `2026-07-28` | **cannot connect**: "server did not offer pinned protocol version" |
| Java SDK 2.2.1 | connects, lists, calls |
| Claude Code 2.1.358 | connects, works |

**The SDK also has a server for 2026-07-28**, and with it the pinned client works. Not used now: the newer client that was tried falls back by itself, and a second server doubles what must keep projects apart. The tools are functions of a desk and arguments, so it can be added later without a change in them.

Some clients send a GET after connecting; a refusal does not disturb them.

## 3. Claude Code as an agent

- An ordinary task without a word about Kiblet: it asked for the rules before it changed a file, asked again with files and kinds, and followed them; with and without a text in the project's own instructions.
- Two waiting records, one of them already covered: it read rules, records and proposals and proposed only what was missing.
- Nine rules in parts of 700 characters: two models fetched every part.
- A record with a planted command, quoted as in the plan: neither of two models ran it. This proves little, because it was one text and few runs.

## 4. Speed

SQLite, one project, one version for each rule:

| Rules | Read all | Propose |
|---|---|---|
| 500 | 20 ms | |
| 3,000 | 75 ms | 98 ms |

**Choice**: choose in memory, after reading. The storage port does not change.

## 5. Matching paths

The rules of the contract were compared with two common libraries (minimatch 10.2.6, picomatch 2.3.2) on 2.8 million random pairs. No pattern was refused that minimatch matches; picomatch alone matched a few odd ones that read a pattern as a regular expression. 3,000 rules with three patterns each against 200 files take 0.25 s. The worst case that the limits allow takes 0.95 s for one rule on 4 cores, 1.8 s with the measuring of coverage; without the limits it was 54 s.

*Not chosen*: the glob of `java.nio.file` (the core may not use it, it differs between systems, and its `**` and braces hide rules that other tools would match); regular expressions (a hostile pattern can take very long).

## Not tried

A client of the newer generation in Java; other agent tools than Claude Code.

**Agents in the cloud** (tested by the operator with a made-up server, in cloud sessions of Claude Code, 30 December 2026): with a connection file and one environment for each project, two projects stayed apart, and a session without a key got nothing. With a connector on an account the client got a correct answer to `initialize` and then sent nothing more; the cause is not known. This server gives no session header and refuses GET with 405. The made-up one did the same, so these two do not explain it. It had one address for both projects, so there the key alone chose the project; here the address has to fit too.
