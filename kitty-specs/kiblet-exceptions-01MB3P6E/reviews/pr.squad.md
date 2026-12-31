# Pre-merge squad: PASS

| Seat | Model | Result |
|---|---|---|
| Do projects stay apart? Only this question (reviewer-renata) | opus | nothing in any answer; 2 findings about reply time, highest sev2 |
| Can work pass wrongly, can an agent get a yes? (reviewer-renata) | opus | no way found; 5 findings about what the owner is told, highest sev3 |
| Spec against code, quality, public repository, guides (paula-patterns) | sonnet | nothing missing; 8 findings, highest sev2 |
| Refuter and verifier of all findings and repairs (reviewer-renata) | opus | all findings true; HALT for one sentence in docs/access.md, repaired and looked at again |

**Projects apart**: 140 random histories on two servers that differ only in what is hidden, 31,048 pairs of calls of all eight tools, no difference. 31,586 calls while the owner answered, withdrew keys and made the project public and private 47 times: no leak.

**Wrong pass**: 16 kills while agents and the owner worked, about 32,000 answers and 42,700 exceptions shown: none without a yes that counted. Calls that overlapped a change were not judged. An upgrade from a database of the version before was killed 60 times: no row was lost.

**By hand**: an agent's key is refused at all six new addresses of the owner. With a proof that ran out, a yes is refused. Of 22 requests with one key, 20 are stored.

**Changed**: the guides now say

- that an earlier no is found only for a work and place that are written the same, and how to see all requests of the project before a yes;
- that Kiblet does not check the refutation, and that a yes stays when the work changes later;
- what to look at after a key leaked and after a restore;
- how to keep the old jar before an upgrade, and which ten methods an own storage adapter needs.

Two pieces of code that were there twice are there once.

**Left as it is, reported to the maintainer**: a reply can take about 0.2 ms longer, of about 5 ms, when other projects stored much in between; it shows at most that others store much, not who or what. C-003 in the spec promises a little more than that.

**Not checked**: a power cut, a full disk, a kill during a backup or restore, reply times with far more than 11,000 rows, SonarQube.
