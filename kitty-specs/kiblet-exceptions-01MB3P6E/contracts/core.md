# Contract: core and storage port

Names are final; comments in the code say the same in the words of the neighbours.

## Types (package `core`)

| Type | Holds |
|---|---|
| `Case(String work, String place)` | as written. `isSame(Case)` compares as *The same case* in the spec says; `isSamePlace(Case)` likewise |
| `ExceptionId(UUID value)` | random, from the `ids` of the core |
| `RequestTexts(String reason, String sideEffects, Optional<String> refutation)` | the long texts |
| `ExceptionRequest(ExceptionId id, ProjectId project, VersionId version, Case about, String wrong, Identity by, Instant at, String digest, Optional<Answer> answer, Optional<Signed> withdrawn, boolean fromBefore)` | light: no long text. `wrong`: the one break that it asks for, as written. `fromBefore`: stored before its project last became public |
| `Asked(ExceptionRequest request, RequestState state)` | a request as the asker or the owner sees it now |
| `Signed(Identity by, Instant at)` | who and when |
| `DriftReport(VersionId version, Case about, String wrong)` | one break: also what a request is about |
| `StoredDrift(long number, ProjectId project, DriftReport report, Identity by, Instant at)` | `number`: its place in the order of storing, only for the owner |
| `RequestState` | `WAITING, APPROVED, REJECTED, WITHDRAWN, ENDED` |

**Digest.** `Cause.fingerprint` (128 bits, in the core already) over one text: each part as its length, a colon and the part; a missing refutation as `-`. So no two rows of parts give the same text. It only finds repeats. Whether a request waits or is approved is decided by comparing `wrong` itself, never by the digest. The core makes it, the store only compares it. For a request: what is wrong, reason, side effects, refutation (none is not blank). For a drift report: version, work, place, what is wrong. Work and place go in as they are compared; other texts without outer white space and with `\n` for `\r\n`.

## Storage port

| Where | Method | Shared promise |
|---|---|---|
| `ProjectView` | `List<ExceptionRequest> exceptions()` | those of the asker stored since it last became public, newest first in the order of storing |
| `ProjectView` | `Optional<RequestTexts> texts(ExceptionId)` | only of a request that `exceptions()` gives |
| `ProjectView` | `boolean hasDrift(String digest)` | whether the asker stored one with it since it last became public |
| `ProjectChanges` | `void ask(Instant, Identity, ExceptionId, DriftReport about, RequestTexts, String digest)` | one more request of the asker, without an answer |
| `ProjectChanges` | `void drift(Instant, Identity, DriftReport, String digest)` | one more report of the asker |
| `OwnerView` | `List<ExceptionRequest> exceptions()` | all of all projects, newest first, each with the right `fromBefore` |
| `OwnerView` | `Optional<RequestTexts> texts(ExceptionId)` | of any request |
| `OwnerView` | `List<StoredDrift> drift(Optional<ProjectId>, Optional<Long> before, int most)` | newest first, only those with a smaller number, at most so many |
| `OwnerChanges` | `void answer(Instant, ExceptionId, boolean yes)` | the core calls it once for a request |
| `OwnerChanges` | `void withdraw(Instant, ExceptionId)` | the core calls it once, after a yes |

- *Last became public*: the newest entry of the history that made the project public from private, also if it is private again now. The order of storing decides, never a time.
- None of this adds to `history()` or changes what `rules()` gives.
- Adapter: for a project it reads only what is of this project; a light list gives no long text (`wrong` is not one); `drift` reads only what it gives.
- Text comes back as stored, times to the millisecond.

## SQLite: `layout/0003-exceptions.sql`

Four tables, only added to, three triggers each: `exception_request` (seq, id, project, after_history, at, who, who_kind, version, work, place, digest, wrong, reason, side_effects, refutation), `exception_answer` (exception, is_yes, at, who), `exception_withdrawal` (exception, at, who), `drift_report` (seq, project, after_history, at, who, who_kind, version, work, place, digest, wrong). All `STRICT`.

- `exception_request` and `drift_report` have `seq INTEGER PRIMARY KEY` and number themselves. `exception_request.id` is `TEXT NOT NULL UNIQUE`, and its trigger against replacing looks at `seq` **or** `id`. The other two are `WITHOUT ROWID` with `exception` as their primary key.
- `after_history`: the last `seq` of `history` when the row was stored. A row is from before if this is smaller than the entry that last made its project public.
- That entry is found by a query of its own. `MADE_PUBLIC` is not the one: it gives nothing for a project that is private now.

```sql
SELECT coalesce(max(e.seq), 0) FROM project_entry e
WHERE e.project = ?1 AND e.is_public = 1 AND
    (SELECT p.is_public FROM project_entry p WHERE p.project = e.project AND p.seq < e.seq
     ORDER BY p.seq DESC LIMIT 1) = 0
```

- A question of a project has `after_history >= ?` in its `WHERE`, so its time does not grow with what was before, and it sorts by `after_history DESC, seq DESC`. Indexes: for requests `(project, after_history, seq, …)` with every column but the long texts, so that a list reads no page with rows of other projects; for reports `(project, digest, after_history)`, and `(project)` for the owner's pages.
- Long texts are the last columns. Foreign keys: version, exception. `PRAGMA user_version` becomes 3.
- `drift_report` also has the index `(project)`, for the owner's pages of one project.

## `ProjectDesk`

`reportDrift(VersionId, Case, String wrong, Predicate<Identity> mayStore)` gives `DriftAnswer`; the first row of FR-001 that fits:

| Row | `DriftAnswer` | Fields |
|---|---|---|
| 1, 2 | `InForce` | `allowed`: the newest 10 exceptions for this version and case, and the number of the others; `asked`: the `Asked` for this version and case that wait, were rejected or were withdrawn, without those whose `wrong` is the same as that of an exception of this case (compared as for a request, and also if that exception is not among the 10), because the yes came later; those that wait first, then the newest, at most 5, and the number of the others; `elsewhere`: only if `allowed` is empty, the newest 3 exceptions of this version at the same place for other work, and the number of the others; `Stored` |
| 3 | `CountedBefore` | `Optional<Current>` |
| 4 | `OwnProposal` | state, `Optional<Current>` |
| 5 | `Unknown` | |

Row 1 is `InForce` with something in `allowed`. The core never says that the reported break is allowed: `wrong` of the report is only stored. Ended requests are in none of the lists.

`Current(RuleId, VersionId, int number)`: a version that the project gets. `Stored`: `NEW, ALREADY, NOT_LIMIT`. `mayStore` is asked only just before storing. Rows 3 to 5 store nothing.

`askException(VersionId, Case, String wrong, RequestTexts, Consumer<Identity> limit)` gives `AskAnswer`: `Waits(id)` when stored; `Already(Asked)`; `Full(List<Asked>)`, the 3 that wait for this version and case; `NotGiven(DriftAnswer)` with a row 3 to 5. Order: texts; project; rows 3 to 5; a request for this version, case and `wrong` that waits or is approved; the newest one for this version and case with the same digest that was rejected or withdrawn; `Full`; `TooManyWaiting(20)`; the limit; store. `wrong` is compared without outer white space and with `\n` for `\r\n`, as in the digest. *Waits* for the 3 and the 20: no answer, and the project gets the version now.

`exceptions()`: the newest 100, as `Asked`. `exception(ExceptionId)`: one with its texts; `UnknownExceptionRequest` for any other. `rulesFor(Work)`: `Applying` also has `Map<VersionId, GivenExceptions(List<ExceptionRequest> newest10, int others)>`, only for the rules it gives.

**State for a project**: withdrawn, else by the answer; but `ENDED` first of all if the project does not get the version now. For the owner: `ENDED` if `fromBefore` or the version is not in force, whatever the public permission is.

A public project that loses the permission of a version cannot happen today: a permission is never taken back.

**Replacement (row 3).** From the version, its rule: a version of it that the project gets. Else step by step: from the rules of this step (first this rule), the next step is every rule with a version in `Sight.known` that replaces as a whole a version of one of them, **by its links as `withoutHiddenLinks` leaves them**. So the replaced version is in `known` too. The first step with a rule that the project gets ends the walk; of several in one step, the one with the lowest text of its identifier. A rule is visited once.

## `OwnerDesk`

`exceptions()` (request and state, all), `exception(ExceptionId)` (request, state, texts, the complete version with its rule, 5 other requests of the project for the same rule and case, earlier or later, as `Asked`: approved first, then the newest; the number of the others), `yes(ExceptionId)`, `no(ExceptionId)`, `withdraw(ExceptionId)`, `drift(Optional<ProjectId>, Optional<Long>, int)`. The three changes go through `inChange`, so the door is asked again inside. Only a person: as for rules.

| New `Reason` | When |
|---|---|
| `UnknownExceptionRequest(ExceptionId)` | there is none, or the project may not see it |
| `ExceptionAnswered(Answer, boolean withdrawn)` | yes or no to one with an answer |
| `ExceptionEnded(ExceptionId)` | yes, no or withdrawal of one that has ended without the asked answer |
| `ExceptionNotApproved(ExceptionId)` | withdrawal of one that waits or was rejected |
| `TooManyWaiting(int limit)` | a project has 20 that wait |

For yes and no the order is: unknown, answered, ended. For a withdrawal: unknown, answered and withdrawn already, not approved, ended. `Reason.Field` gets `WORK, PLACE, WRONG, SIDE_EFFECTS, REFUTATION`.

**Text rules**: work at most 200 characters, place and `wrong` 500, others 2,000, counted as the core counts. All refuse what `TextRules` refuses; work and place also every character that ends a line (LF, CR, VT, FF, NEL, U+2028, U+2029). White space: `Character.isSpaceChar`, the tab and, in the other texts, what ends a line.
