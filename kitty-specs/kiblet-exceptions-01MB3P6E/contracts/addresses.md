# Contract: addresses of the owner

All stand behind the owner's door. Fields that are always there are `required`; unknown fields in answers are allowed, as before.

| # | Address | Proof | Answer |
|---|---|---|---|
| 1 | `GET /owner/exceptions?state=&project=&after=&limit=` | no | page of *ExceptionEntry*, newest first; `state` is `waiting` or left out |
| 2 | `GET /owner/exceptions/{exception}` | no | *ExceptionRequest* |
| 3 | `PUT /owner/exceptions/{exception}/approval` | **yes** | *ExceptionRequest* |
| 4 | `PUT /owner/exceptions/{exception}/rejection` | no | *ExceptionRequest* |
| 5 | `PUT /owner/exceptions/{exception}/withdrawal` | no | *ExceptionRequest* |
| 6 | `GET /owner/drift?project=&after=&limit=` | no | page of *DriftReport*, newest first |

- *ExceptionEntry*: `id`, `state` (`waiting`, `approved`, `rejected`, `withdrawn`, `ended`), `project`, `rule`, `version`, `work`, `place`, `wrong`, `askedBy` (`name`, `agent`, as `proposedBy` of a version), `askedAt`, `answer` (the schema `Answer`) or null, `withdrawn` (`by`, `at`) or null, `hiddenCharacters` (names of `work`, `place`, `wrong`).
- *ExceptionRequest*: all of these, and `reason`, `sideEffects`, `refutation` (a text, or null: nobody tried), `ruleVersion` (the shape *Version*, complete), `others` (5 *ExceptionEntry* of the project for the same rule and case, earlier or later: approved first, then the newest), `othersMore` (a number). Here `hiddenCharacters` can also name `reason`, `sideEffects`, `refutation`. These names are written out: `SourceBody.code` would give `side-effects`.
- *DriftReport*: `project`, `version`, `work`, `place`, `wrong`, `reportedBy` (as `askedBy`), `reportedAt`, `hiddenCharacters` (names of `work`, `place`, `wrong`).
- The number of a request's place is minus its position in the order of storing (0 is the oldest in `OwnerView.exceptions()`), taken before the filters, so the newest comes first. Requests are only added, so it never changes.
- 3, 4 and 5 take no content; content that is sent must be an empty object, as for `public-approval`.

| Refusal | Status | Data |
|---|---|---|
| `unknown-exception-request` | 404 | also for a text that is no identifier |
| `exception-answered` | 409 | `yes`, `by`, `at`, `withdrawn` |
| `exception-ended` | 409 | |
| `exception-not-approved` | 409 | |

**Sent again**

| Request | Already stored when |
|---|---|
| 3 | the answer is yes, also if it was withdrawn or has ended since: the state in the reply says so |
| 4 | the answer is no |
| 5 | it was withdrawn |
