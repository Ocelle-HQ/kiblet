# Squad before the pull request

Target: the whole change of the code after the merge with main, without the guides.

Seats: hidden rules (paula-patterns), failures and security (java-jenny), fidelity and simplicity (randy-reducer), all sonnet. A fourth seat (reviewer-renata, sonnet) tried to refute each finding.

Result of the first look: 10 findings, none above severity 2 of 5. The seat for hidden rules had none.

| Id | Severity | Finding | Decision |
|---|---|---|---|
| P-1 | 2 | Variables that Kubernetes makes for a Service named `kiblet-charter` stop the start, also with the add-on off | Fix in the code: such names are no settings |
| P-2 | 2 | A token file that is a pipe blocks the publishing thread for good | Fix: only a regular file is read, else `token-file` |
| P-3 | 1 | An upload that adds more than about 12,000 rules gives one false `bad-answer` | Accepted: the next attempt succeeds, which was tried with the stand-in |
| P-4 | 2 | Tests against a real service use an unclear name for their packs | Fix |
| P-5 | 2 | Four test classes can run beside others | Fix; no test is dropped |
| P-6 | 1 | Comments in tests that are wrong or unclear | Fix |
| P-7 | 1 | A constructor that only tests use | Fix |
| P-8 | 1 | A field of `AgentGets` that only tests read | Fix |
| P-9 | 1 | Three unclear sentences | Fix |
| P-10 | 1 | The OpenAPI file does not say that one of several kinds is enough | Fix |

Tried for the first time: a stop while requests, a reading and a publication all hang takes 5.5 s with the packaged jar, as with the add-on off.

Check of the repairs (reviewer-renata, opus): all ten verified. It found four new ones, all repaired:

| Id | Severity | Finding |
|---|---|---|
| N-1 | 2 | The repair of P-1 also passed over `kiblet.charter.port=8090`, which is a mistake of the operator. Now the value has to look like one of Kubernetes too; the test was red first |
| N-2 | 1 | A comment about test classes that run side by side was no longer true |
| N-3 | 1 | `research.md` asked for one right too many for the key of an agent |
| N-4 | 1 | A sentence in a log spoke of comments that are gone |
