# Research

Throwaway programs outside the repository, 29 December 2026, on `main` at `6c88c53`. Java 25.0.5, sqlite-jdbc 3.55.0.0, SQLite store with its real settings. The mechanisms were tried in a copy of the core with about 120 more lines.

| # | Question | Result | Decision |
|---|---|---|---|
| R-1 | Are lists fast enough without a new method in the storage port? 3 versions per rule, texts of 400 characters | Reading and sorting every rule, median of 15: 32 ms with 1,000 rules, 100 ms with 3,000, 167 ms with 5,000. `waitingProposals()` takes the same | Pages and filters are cut in the server from one read. No change of the port |
| R-2 | 100 rejections at once | One by one: 34 ms each with 1,000 rules, 97 ms with 3,000, 160 ms with 5,000, so 100 would take 10 s with 3,000. In one change: 101 ms with 3,000 | A method of the core for many versions |
| R-3 | One change with "proposed" and "approved" | The second act sees the first (`WAITING`), then `IN_FORCE`; 2 entries. Refused after the first act: 0 entries | `writeAndApprove` is one change |
| R-4 | An agent that proposes without a pause, 30 rounds, 244 versions of the agent | The plain yes was refused 30 of 30 times. `writeAndApprove` was in force 30 of 30 times | FR-006; the plain yes stays strict |
| R-5 | The agent proposes the same text as the owner | `proposeVersion` refuses it as `Unchanged`, so an agent could block the owner. `writeAndApprove` compares only with the version in force: accepted | contract of the core |
| R-6 | The same request again | `VersionExists`, 0 entries; `yes` again: `AlreadyAnswered` with the answer | Repeats are recognised from what is stored; nothing new is stored |
| R-7 | Does the preview equal what a public project gets? 40 random histories, 2 public and 1 private project, links of both kinds, seed 42 | 864 comparisons, 0 different; 366 with links, 196 with all links left out | The preview runs `Sight` on the state after the yes. Tried again with waiting versions and whole replacements (3,000 histories): 4,586 comparisons, 0 different; for a project made later 2,033, 0 different |

**Supply chain**: no new dependency and no new tool.

**Not tried**: the new addresses in the server (issues 5 and 6 are not merged), very large proposals, and a flood over the web. Issue 8 sets the limits for what one key can propose.

## R-8 Long content and the memory

The server allows one connection for each 512 KB of memory, measured for content of 16 KB. A packaged server with 256 MB got 511 requests of 262,144 bytes at once, each without its last byte, and then all last bytes together.

| Content | Read as bytes first, then as JSON | The same with at most 2,000 tokens |
|---|---|---|
| one long text | 511 answers | 511 answers |
| one text of escaped characters | 511 answers | 511 answers |
| 87,000 empty links | **the server ended** | 511 times 400 |

While they were held, about 224 MB were in use. So no connection has to be taken away, but there is little to spare: whoever makes the limit larger tries this again. All of this needs a sign-in; others are refused before their content is read.

Later issue 8 let all requests finish at the same moment and parsed them all at once: about 500 long texts ended the server, also with 512 MB. So only two long texts are parsed at a time (PD-15), and WP05 repeats the trial with this shape.

## R-9 Two waits of a change

A prototype of PD-11 over a real port, with a project that is made private, a change that waits, and the sign-in or the proof that ends meanwhile.

| The store is held by | It waits | New password, sign-in ended or over | Proof over | Access file away |
|---|---|---|---|---|
| another change | at its begin | 401, nothing stored | 403, nothing stored | 503, nothing stored |
| a reader, such as a backup | at its end, up to 10 seconds | **stored** | **stored** | **stored** |

With `BEGIN EXCLUSIVE` the second row is refused too, but then the test of a backup beside a busy server fails. The change was sent while sign-in and proof still counted, so the limit is named instead.
