---
affected_files: []
cycle_number: 1
mission_slug: kiblet-exceptions-01MB3P6E
reproduction_command:
reviewed_at: '2026-12-30T18:03:45Z'
reviewer_agent: claude
wp_id: WP05
---

# WP05 review, round 1: changes requested

The code is right wherever I tried it. Two texts are wrong, and four things that the owner depends on have no test that notices a mistake.

## Must change

1. **`docs/access.md`, *Exceptions after a leak*: "List all requests" lists only the newest 100.** Tried with 126 requests: 100 came, with a `next`. A yes that a thief gave to an older request is not seen. Say what *The rules after a leak* says: when `next` is not `null`, add `&after=` and its value. The same is missing in *Answer a request for an exception by hand*, step 1 (`state=waiting&limit=100`) and at the drift list (`drift?limit=100`); both also stopped at 100.
2. **`openapi/owner.yaml`, `rejectException`, 409, example `exception-answered`: `"yes": false`** cannot happen there. A no that was already given makes the repeat succeed; the text above the example says "the request has a yes". It must be `"yes": true`.
3. **Tests that let a mistake through.** Each of these plants survived `ExceptionAddressesTest`, `DriftAddressesTest`, `PageTest`, `RepeatsTest`, `FreshProofAtRealAddressesTest` and `ApprovingAppTest`:
   - `ExceptionAddresses`: `state=waiting` filtered by "has no answer" instead of `WAITING`: ended requests then stand among those that wait. Check the list with `state=waiting` in `aRequestThatEndedKeepsItsAnswerAndCanNotBeAnswered`.
   - `ExceptionAddresses`: the mark without `project` (`list("exceptions", state)`): a mark of one project is taken in the list of another. The test tries only another `state`. Try another project, as `DriftAddressesTest` does.
   - `ExceptionBody`: `withdrawn.at` filled with the time of the request.
   - `ExceptionBody`: `askedAt` filled with the time of the answer.
   For both times the tests only check that a time is there. The guide tells the owner to judge by these times after a leak, so compare them with the stored ones or with different times of the clock.

## Better, not needed for approval

- `docs/approving-app.md`, *What must be on the screen before this yes*, 3: for a rule for all projects `ruleVersion.project` is `null`, and `appliesToPublicProject` speaks of any project. Say that the name of the request's `project` and whether it is public come from `GET /owner/projects`.
- Same list, 6: `ruleVersion` and each of `others` have a `hiddenCharacters` of their own. Say it in half a sentence.
