---
affected_files: []
cycle_number: 1
mission_slug: kiblet-core-01MAZD6S
reproduction_command:
reviewed_at: '2026-12-29T02:42:29Z'
reviewer_agent: reviewer-renata
wp_id: WP03
---

# Review of WP03, round 1: the desks

**Verdict: REJECT.** One blocking finding: a public project can find out that a rule has a link that is hidden from it. The code follows `contracts/rules.md` here; the contract contradicts itself and the spec. It needs a ruling (H-1), one sentence in the contract, a small change and two fixed examples. Everything else on the approval path and between projects held.

Reviewed: commit `0f26f17`.

## What was checked

- Every row of tables 1 to 4, "does not wait", "a link that is kept", "Unchanged" and the orders of section 5: first against the code, then against the fixed examples. The code matches each of them, and each has an example.
- `./gradlew --offline verify` on a copy: green in 46 s. Core coverage as in the log: 535 of 535 lines, 203 of 203 branches.
- 22 mistakes planted one at a time, running only the delivered desk tests. 21 were noticed, among them the five of the reviewer guidance (the public filter on each of the three kinds of link) and a yes that checks in `ask` and writes in `change`. The one not noticed is N1.
- 3,000 random histories of up to 44 steps on `MemoryStore`, written for this review and not delivered. Each ran a second time without the steps of the other project. Every reply, refusal and list of rules of the first project was the same in both. After each step: no version in force without a yes from a person to exactly that version, at most one in force and one waiting for each rule, nothing given to a public project without a permission, and no entry after a refusal. No failure. The histories left out steps that tie rules of the two projects together; for those I relied on reading and the fixed examples.
- Every desk method is one call of the store. All checks except those of text run inside that call, and so do the clock and the ids. An agent cannot get an `OwnerDesk`: the constructor is not public, and `forOwner` refuses first.
- Files: exactly the 13 owned ones, licence line in each, no suppression, no private paths.

## Blocking

**B1. A public project learns of a hidden link from "a link that is kept".** `ProposalRules.java`, `replacedByNewVersion`, as used by `ProjectDesk.proposeVersion`.

The set of kept links is built from every earlier approved version with all its links, also those that this project may not see. If the project may name the old version for another reason, the answer to a proposal depends on the hidden link. Two cases, both run. In each pair `rules()` gives the project the same list:

| Case | Hidden link is there | It is not there |
|---|---|---|
| The rule in force is released and replaced V as a whole. V has no permission, so the link is dropped. The project proposed V itself, and a later version of V's rule is released. It proposes a new version of the first rule that replaces V as a whole | accepted | `NotInForce(V)` |
| Version 1 of a rule replaced V as a whole and was never released. Version 2 is released and replaces a part of V, which is released. The project proposes version 3 that replaces V as a whole | accepted | `NotInForce(V)` |

This breaks table 2 ("A dropped link leaves no trace"), the reason given under "Unchanged" (a refusal must not confirm a guess of a dropped link), FR-015, and assumption 9 (a project never sees what was in other versions). The sentence "For a project, row 7b still applies" was meant to prevent it, but row 7b asks only whether the project may name V, not whether it may know of the link. A private project is not affected: what it could learn was given to it while it was in force.

Fix, for the orchestrator to rule on. Contract: "For a public project an earlier version counts only if it has a public permission, and its link only if table 2 gives it." Code: `ofProject` also takes what is released, and the kept links are filtered by it. Tried on a copy, about ten lines: both cases then give `NotInForce` with and without the link, and all delivered tests stay green. The yes of the owner does not change. Add both cases as fixed examples. This must be settled before `Model` (WP05) is written from the contract.

## Not blocking

**N1. The order of identifiers is not said, and no test shows it.** `OwnerDesk.java` (`ORDER`, class Javadoc), `ProjectDesk.java` (`rules()`). See interpretation 3. "Then by identifier" can be read two ways, and for random ids the two readings disagree on about half of all pairs: `ffffffff-...` comes before `11111111-...` today. Sorting by text instead leaves every test green. WP05 may not read the source, so its model would have to guess.
Fix: sort by the text of the identifier, as projects are, say so in the Javadoc and rules.md, and add one example with an id that starts with `f`.

**N2. The Javadoc gives a wrong order for the checks of text.** `OwnerDesk.java` and `ProjectDesk.java`, class Javadoc. Both say that refusals are listed in the order of the checks, and then list `TooMany`, `TooLong`, `BadCharacter`, `Blank`, `BadPath`. In fact the fields come first, in the order of `Reason.Field`. A blank text with 51 paths gives `Blank(TEXT)`, not `TooMany(PATHS)`. The code is right. Fix: "field by field in the order of `Reason.Field`; within one field in this order".

**N3. The class Javadoc of `ProjectDesk` promises slightly too much.** "No answer or refusal tells anything about another project or about a rule that this project does not get". Assumption 9 accepts two exceptions: a version number shows that other versions existed, and `NewVersionsFromOwner` can show that one applied elsewhere. Fix: name both.

## The interpretations in the log

1. **Lists with only the version in question: accepted.** FR-017 leaves the form open, and the Javadoc says it.
2. **Priority of a rule with several versions: accepted.** PD-2 asks for an order by priority and needs some such choice.
3. **Order of `UUID.compareTo`: allowed by the contract, but better changed**, see N1. It is signed, differs from what a person sees, and is a trap for anyone who writes the same order elsewhere.
4. **`UnknownRule` from `rule(id)`: accepted.** It fits section 5.
5. **Ids taken after all checks: accepted.** A refusal uses none, and the Javadoc gives the order that the random runs need.
6. **Present settings make an entry: accepted.** Table 4 refuses only an unknown project, and FR-018 wants an entry for every change. A refusal would need a new row. It gives nobody more access.
7. **Any kind in a rule for all projects: accepted; the spec decides it.** Edge cases: "A rule for all projects may name any kind", and table 4 says "not checked for all projects". So an agent may use a kind that its project does not have. It learns nothing from it: the proposal is accepted whether another project has that kind or not, and `UnknownKinds` only ever holds the asker's own list. The owner sees the kinds before the yes.
8. **`ReachNotCovered` at the yes: keep it.** It cannot be reached today: where a version applies never changes, and a link that was kept at the proposal is still kept at the yes. FR-011 and table 4 ask for the check at both moments, and both use the same method, so removing it would need more code.

That `OwnRule` before or after `Unchanged` cannot be told apart is also right: stored content never links to its own rule.

## Javadoc for a second model

With N1 and N2 repaired, and B1 in the contract, the public Javadoc and `rules.md` are enough. Refusals, their order, which of several links is named, what counts as "gets" and "may name", and the order in which ids are taken are all there.

## Proportion

`ProposalRules` earns its place: both desks need the same checks, and only one of them may see everything. The methods are short and the comments give reasons. Nothing to remove. The tests are long because the tables are; no example was found that only repeats another.

## Open product questions

None that blocks. What a public project is told about its own proposal after a yes without a permission is already listed for issue 8.
