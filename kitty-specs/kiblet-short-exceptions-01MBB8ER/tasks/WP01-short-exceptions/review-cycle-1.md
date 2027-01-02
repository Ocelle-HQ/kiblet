---
affected_files: []
cycle_number: 1
mission_slug: kiblet-short-exceptions-01MBB8ER
reproduction_command:
reviewed_at: '2027-01-02T16:42:43Z'
reviewer_agent: reviewer-renata
wp_id: WP01
---

# Review of WP01, round 1: changes requested

One blocking point. Everything else that was checked holds.

## 1. Blocking: one call of `get_exceptions` can hold up every project

`kiblet-core/src/main/java/dev/ocelle/kiblet/core/Exceptions.java`, `thatCount` and `isSameWork`.

`thatCount` brings the work that the agent named into its compared form again for each exception. The call to the store holds the one lock of the SQLite store meanwhile. The work has no limit of 200 characters here, unlike in `report_drift` and `request_exception`: up to 50,000 characters come through the port.

Seen with the packaged server, 5,000 exceptions in one project, and `{"work": "ab " repeated 16,600 times}`:

| Calls at once | `get_rules` of another project meanwhile |
|---|---|
| none | 0.01 s |
| 1 | 4.4 s |
| 4 | 17.8 s |

On `main` no argument can do this. `Turns` exists so that no project keeps the others waiting for long.

**To do**: bring the named work and the named place into their compared form once, before the exceptions are looked through. Use `comparedWork()` and `comparedPlace()` of `Case`, not new rules. Tried on a copy: the same call took 153 ms instead of 3,344 ms in the tools alone, another project waited 3 ms, and all tests of the core and of the agents passed. Put the time before and after in the log; no test measures time (C-003).

## 2. Not blocking, same place: the slower drift report

`Exceptions.here` and `Exceptions.inForce`. With 5,000 of the longest texts a report takes 161 to 196 ms, and 102 to 118 ms on `eaae581`. Each request is brought into its compared form up to three times, and the report's own work each time again. Once for each is enough in `inForce`: 133 to 140 ms on a copy, with the same answers. Please do it with point 1.
