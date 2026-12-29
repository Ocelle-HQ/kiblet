---
affected_files: []
cycle_number: 1
mission_slug: kiblet-core-01MAZD6S
reproduction_command:
reviewed_at: '2026-12-29T05:17:26Z'
reviewer_agent: reviewer-renata
wp_id: WP05
---

# Review of WP05, round 1: random histories against a second opinion

**Verdict: REJECT.** One blocking finding, and it is small: nothing proves the part of `Model` that ruling 4 asked for. The test named after it proves another rule. The fix is two examples in `ModelTest`, about 30 lines, tried and working. `Model` itself is right, and no fault was found in the desks, the stores or the random run. N1 is one line and belongs in the same round.

Reviewed: commit `c1fb7a9`.

## What was checked

- **`Model` against the contract**, read before the desks: tables 1, 2 and 4, "does not wait", "a link that is kept", "Unchanged", the order of the checks. Every rule is there and in the right order. The exception is N1, where a rule is borrowed from the core.
- **Independence.** The logic is not that of the desks. `Model` keeps one flat list and changes the state of a version directly. The desks build sets first (`Sight`, `ProposalRules`) and return acts. `Model` decides "approved earlier" by the answer, the desks by the state. Some names are the same (`Known`, `mayName`, `given`), which fits the log: the names of private helpers were seen, the bodies were not.
- **`./gradlew --offline verify`** on a copy: green, 1 min 28 s at load 9 to 15, and 39.5 s at load 2 to 3 with all tasks run again.
- **`./gradlew --offline weekly`**: green, `20000 random histories of at least 20 changes`, 7 min 0 s, load about 4 to 7 at the start and falling to almost none.
- **Coverage** of `kiblet-store-tests` with `-Pseed=1`: 98.5 % lines, 98.4 % branches.
- **Counters** of the fixed run: every act, state, refusal and one-field change is reached. The rarest are `RuleWithdrawn` 3, `TooLong` 5 and `RuleReplaced` 8.
- **Files**: the eight owned ones and the Javadoc of `OwnerDesk`, which the log names. Licence line in each, no suppression, no private paths.

### My own mistakes

Fresh seeds, 3,000 histories each on `MemoryStore`, 400 on SQLite. The last column is the chance that the 200 histories of one run in `verify` miss the mistake. `verify` has two such runs for a mistake in the desks.

| Mistake | Found in | Missed by 200 |
|---|---|---|
| Replacing checked only at the proposal (WP03) | 131 | 0.01 % |
| An outdated version answered (WP03) | 1,038 | under 0.01 % |
| Waiting version of a replaced rule left alive (WP03) | 72 | 0.8 % |
| Leak: `NotInForce` instead of `UnknownVersion` for a hidden version | 358 | under 0.01 % |
| Leak: a refused `contradicts` link tells of a hidden rule | 282 | under 0.01 % |
| The same leak, twin run alone | 41 | 6 % |
| Twin run alone: the store gives a project all rules | 1,461 | under 0.01 % |
| The source given to a public project | 314 | under 0.01 % |
| A kept link not accepted at the yes | 102 | 0.1 % |
| A public project may name its old proposal | 89 | 0.2 % |
| Links checked before `NewVersionsFromOwner` | 64 | 1.3 % |
| "Unchanged" confirms a waiting text | 41 | 6 % |
| Row 7b: a link that the project gets is not enough | 34 | 10 % |
| A kept link never accepted for a project | 31 | 13 % |
| "Unchanged" compares the stored content: source, dropped link | 24 | 20 % |
| `versionsLeftOut` ignored by the desk | 10 | 51 % |
| Row 7b: a dropped link is enough | 7 | 63 % |
| `RuleWithdrawn` given where `RuleReplaced` is right | 1 | 94 % |
| Ruling 4, each condition alone and both | 0 | never found |
| Memory store: `everInForce` only of visible versions | 0 | never found |
| Memory store: `versionsLeftOut` always false | 10 | 51 % |
| Memory store: every project's proposal counts as the asker's | 36 | 9 % |
| Memory store: an approval loses `OUTDATED` | 72 | 0.8 % |
| SQLite: part of a link lost; links in reverse; wrong newest state; a no read as a yes; wrong person of a permission; paths lost; `everInForce` wrong | 67 to 378 of 400 | under 0.01 % |
| SQLite: the history loses `OUTDATED` of an approval | 7 of 400 | 3 % |

The fixed examples of the core catch every desk mistake in this table with a chance of 6 % or more, ruling 4 included. The twin-run rows are the exception: there `Model` was switched off on purpose. `StoreContract` catches the store mistakes about `everInForce` and `versionsLeftOut`. The two other store mistakes above 1 % (asker's proposals 9 %, history on SQLite 3 %) were not tried against `StoreContract`. The mistakes that T023 asks for are found well within 200 histories.

### Is there a cheap change of the generator?

- **Ruling 4: no. Fixed examples are enough.** With 40 changes, one of the two conditions was found once in 8,000 histories; with 80 changes, 5 times. The other was never found. Only a scripted beginning would reach them, and that is a fixed example in a more complicated form.
- **The confirmed waiting text and most other rare rows: yes, see N2.**

### Threads

- The fixed run prints the same counters with one thread and with four, in different processes and on both stores.
- A mistake of my own on SQLite failed with `-Pseed=-3223262553448678483`, `step 46 of 47`. Two new processes with that seed failed at the same step with the same call and the same comparison.
- Histories share only the map of counters, which is safe for threads. Model, numbers, generator and place belong to one history. The folder of the SQLite test belongs to one thread.
- The first failure in time is kept with its own seed and step. The others finish or fail and start nothing new. Closing the pool waits for all, so the run ends as soon as every `newPlace()` and store call returns.
- SQLite on a quiet machine: 4.3 s and 2.0 s with four threads, 11.1 s and 4.3 s with one.

### Time in `verify`

At load 2 to 3: SQLite 6.3 s, memory 1.3 s. At load 9 to 15: 16.7 s and 3.4 s. In that loaded run they were 20 s of the 67 s that all tests together took.

## Blocking

**B1. The two conditions of ruling 4 in `Model` are proven by nothing.** `Model.java`, `isKept`; `ModelTest.java`, `aLinkIsKeptForAPublicProjectOnlyIfItMaySeeIt`.

Evidence: in `isKept`, replace the condition for a project with `true`, or remove only the part about the old version, or only the part about the permission of the earlier version. All tests of `kiblet-store-tests` stay green in all three cases. The random runs do not reach this case, as the log says. The test whose name promises it expects `UnknownVersion`, and that comes from row 7b, before the kept link is looked at. The log says that "only the fixed examples prove it". Those examples prove the desks, not `Model`. If this sentence of `Model` breaks later, the first sign would be a rare false alarm in a weekly run.

Fix: two examples in `ModelTest`, the same two cases as in `ReplacingTest`. Both expect `NotInForce(old)`:
1. The old version was replaced as a whole by a released rule and has no permission itself. A later version of its own rule is in force and released, so the project may name the old one.
2. The old version is released. Version 1 of the rule replaced it as a whole and was never released. Version 2 is released and replaces a part of it.

Tried on a copy: both are green as the code is, and each fails when its condition is removed. Give the present test a name that says what it shows (row 7b), and correct the sentence in the log.

## Not blocking

**N1. `Model` takes the rule "only a person" from the core.** `Model.java`, `owner(Identity)` calls `new Owner(by)`, which does the check. T020 allows only `TextRules`, and the Javadoc of `Model` says that only the rules for text are shared. Evidence: with the check removed from `Owner`, the comparison finds nothing in 3,000 histories, although agents then approve rules. When `Model` states the rule itself, 1,525 of 3,000 find it. It does not get through `verify` today: the counter `refused NotAPerson` of the fixed run, `ModelTest` and the tests of the core notice it. But this is the first promise of the product, and a second opinion should not ask the first.
Fix: `refuseIf(by.kind() != Identity.Kind.PERSON, new Reason.NotAPerson());` and then `TextRules.check(by)`. Tried: no difference in 2,000 histories.

**N2. A cheap gain for the rare cases.** `RandomHistories.java`, `CHANGES` and `proposeVersion`. With `CHANGES = 40`, and for a project in 20 % of its new versions exactly the newest stored content of the rule (four lines), 200 histories miss much less:

| Mistake | Now | Then |
|---|---|---|
| Waiting text confirmed | 6 % | under 0.01 % |
| Stored content compared | 20 % | 0.05 % |
| Kept link never for a project | 13 % | 0.3 % |
| Row 7b, link that it gets | 10 % | under 0.01 % |
| `versionsLeftOut` ignored | 51 % | 10 % |

Cost: 200 histories on SQLite took 10 s instead of 5 s with three threads. The weekly run would take about twice as long, still well inside its 60 minutes. The four lines alone cost nothing and bring the waiting text to 0.4 %. Fixed examples cover all of these, so this is a choice, not a need. If it is taken, the table of T023 and the times in the log change.

**N3. The Javadoc for authors of adapters leaves out two things.** `RandomHistories.java`, `histories()`. It does not say that the number is 200 unless overridden, nor that a subclass may raise it for a long run, as the weekly class does. The rest is enough: what a place is, who closes the store, that several threads call `newPlace()`, how to repeat a seed. `SqliteRandomHistoriesTest` is in another package and module and uses only what the module exports; JUnit finds and runs both inherited tests there.

## The interpretations in the log

1. **One compared project for each history**: agreed. PD-9 speaks of "the compared project", and all three take turns.
2. **A rule for all projects proposed by another project is never approved in that history**: agreed. It follows from what PD-9 leaves out.
3. **Two lists not asked again after a refusal**: agreed. Both are views of what was just compared.
4. **The weekly run cannot end below its number without failing**: agreed. The number is asserted.
5. **`ReachNotCovered` at a yes is not asked for**: agreed, and it cannot happen. Where the two versions apply never changes after the proposal, and there it was checked.
6. **How `Model` was written**: accepted. The log says openly what was seen, and the code shows its own structure.
7. **Order of `waitingProposals()`**: agreed. Each entry shows one version, so its priority is the one a reader sees. The new sentence in `OwnerDesk` says so and changes no behaviour.

## Proportion

`RandomHistories` has 664 lines, about half of them the generator. Each kind of step and each odd content is needed by a counter or a row above. Nothing to remove.

## Definition of Done

| Item | Result |
|---|---|
| 200 histories of at least 20 changes on SQLite in `verify`, time in the log | met |
| A failing run repeats with its seed | met, repeated here |
| One full weekly run | met, repeated here |
| `verify` passes, 90 percent with the fixed seed | met |
| T020, ruling 4: `Model` follows the sentence | the code does, the proof is missing (B1) |
