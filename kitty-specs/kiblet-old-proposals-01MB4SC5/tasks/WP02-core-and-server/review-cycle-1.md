---
affected_files: []
cycle_number: 1
mission_slug: kiblet-old-proposals-01MB4SC5
reproduction_command:
reviewed_at: '2026-12-31T03:40:50Z'
reviewer_agent: user
wp_id: WP02
---

# WP02 review: REJECT (1 blocking, 4 not blocking)

## Blocking
B1. The note of a cut list says something untrue.
`kiblet-server/.../agents/ProposalTools.java:146-150`: "Rules were proposed for this project. Of each, the newest proposal is here, but older rejected and ended ones are not listed."
"Of each" is false when the note is shown: a rule whose newest proposal is cut has no line at all. An agent reads "older ones" as older proposals of the listed rules, which were never listed, so it is not told that rules are missing. FR-004 has the note for exactly that.
Fix, only for `someLeftOut`: "Rules were proposed for this project, and not all are here: older rejected and ended ones are not listed. Of each rule here, this is the newest proposal."
Follow in `ProposalToolsTest.aListThatLeavesSomeOutSaysSoAndNamesNoNumberOfAll`, `TwinsTest` (new test) and the marker in `Twins.lookAtProposals`. The text without a cut stays.

## Not blocking
N1. `OwnerDesk.preview` reads `approved()` without need. Links are read by `version()` and `now()`, and `Sight`, `Look` and `canAppear` use nothing else. Without it: core tests green, and 200 random histories with 15,454 successful previews equal to main. Take it out, with the words in PD-2 (orchestrator).
N2. Comment of `ProjectDesk`, list of exceptions: `TooManyVersions` also shows that a rule had many versions, also ones the project cannot see. It is no more than the number of the next version shows on main, but the list claims to be complete. Add: "and so does {@code TooManyVersions}".
N3. `OldProposalsTest.whatWasReplacedOrWithdrawnTakesNoRoom` repeats `OwnProposalsTest.whatNoLongerWaitsMakesRoom` (replaced, withdrawn). One can go.
N4. `docs/agents.md` is still for WP03 (room, cut, 200 versions).

## Evidence
- `./gradlew verify --no-build-cache`, clean clone of 3ed1c41, alone on the machine: green, 4:22 (main 4:25).
- Differential test (a program of the reviewer, not committed): the same seeded acts on the classes of main and of the lane, all answers written out and compared. Public and private projects, hidden yeses, toggled public, repeats, all links, versions by project and owner, exceptions, drift, looks, previews, the owner's lists and history.
  - in memory: 800 short histories (80 to 100 acts), 12 of 1,100 acts, 20 of 5,000 acts with 653 cut lists: same (main's full list cut by my own reference)
  - SQLite: 25 short ones, 3 of 2,500 acts with 8 cut lists: same
  - In the first run (300 histories) only the order of `endedRules()` differed from my reference, which was not sorted as the address sorts. `Page.of` sorts again, so the address is not changed. Compared as a set after that.
- Room: limit set to 60 characters in a copy, 400 histories, 5,818 stored and 316 refused, each as the sum of what `report_drift` shows as waiting. This includes hidden yeses.
- Version 201: only a project that may name the rule, with every version for it alone, gets the refusal. A repeat, an unknown rule and one not only for it are answered before. The words are true with hidden versions and give no number.
- Own plants, red: 200 before NewVersionsFromOwner (OldProposalsTest); page repeats its last entry, no look ahead (ProposalAddressesTest, PageTest).
- Changed assertions read: each still catches its old mistake, or guards what FR-002 changes on purpose. Not planted again by me; the plants in the log cover them.
- Owner: only `rules()` and `history()` of the desk read all. OwnerReadsTest runs every other method.
- Scope and privacy of the files: nothing found. Extra files are named in the log.
- Not done: the two jars over HTTP with a public project; the implementer's HTTP comparison had none. The core comparison covers public projects.
