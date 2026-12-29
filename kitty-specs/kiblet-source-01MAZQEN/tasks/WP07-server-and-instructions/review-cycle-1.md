---
affected_files: []
cycle_number: 1
mission_slug: kiblet-source-01MAZQEN
reproduction_command:
reviewed_at: '2026-12-29T13:54:38Z'
reviewer_agent: user
wp_id: WP07
---

# Second review of WP07 (lane-g at ae57be7; same code as part3)

**Verdict: REJECT, for one small point (B1 is closed for YAML, not for JSON).** Everything else is closed. With the change below and its test I need no third review.

## Blocking

**B1b. A key without quotes in `SPRING_APPLICATION_JSON` is printed in full.** `{"kiblet.sources[0].key": ghp_...}` ends the start with `Unrecognized token 'ghp_...': was expecting (JSON String, ...`; the same with `--spring.application.json=...`, with and without `--debug`. Forgotten quotes are a likely slip, and FR-021 and SC-005 allow no hit. My first review said that broken JSON prints nothing: that was wrong, I had tried only another slip.
*Wanted*: the same answer in `RefusedStartAnalyzer` for `org.springframework.boot.json.JsonParseException` (no cause, no text), and one test. Tried in a copy: eight broken forms, 0 hits (3 of 8 before).

## Closed

- **B1, YAML**: 196 starts with slips by hand and by chance (seed 5) in `application.yml`, `.yaml`, `config/`, a profile file, an imported file and a variable read as YAML, with none, `--debug` or `--trace`. No key printed by a parser error; line numbers right where I looked. Left: `key: !!int <key>` and `!!float` print it (`NumberFormatException`). Nobody writes this by mistake, so not blocking. A key put under another setting, such as `logging.level` or `spring.config.import`, is printed by Spring; outside this contract.
- **B2, B3**: the page has the missing limit, up to three hanging sources, a first record that stands alone, the line after a restart, and `KeyFileNotReadable`. All true as tried.
- **B4, N1, N3, N4**: six plants of these mistakes, all red now. The race is gone by construction. `keepKeyOutOfLogs` in `main` stays without a test; accepted.
- **Page followed again**, with text taken from it: first record `1 reports, 0 questions`; the newer one with the "Status" section shown `2 reports, 0 questions`; missing key file named, once more after a restart, and no longer named once the file is there (tried with a new start); YAML mistake: line 4, no text.

## T037 and the rest

- Port, `MemoryStore`, SQLite, example, promise table and Javadoc say and do the same; no new column. A project's desk gives no time. Planted, all red: time of the last instead of the first question, time of the newest entry for the report, times cut to seconds, a time for the project, none for the owner, "nothing" always, a lasting failure said at every reading.
- "A yes gives agents nothing." comes exactly when no counted decision was last reported. Right.
- `Copies`: the author is right. The JDK's `FileLockTable` keeps a strong set of the locks of a channel, and `Copies` holds the channel. Tried after 20 collections, also with `-Xint` and the serial collector: the lock lives, a second one is refused.
- 20 s in place of 2 s for `aHostileTextEndsInTime`: right, it only has to tell quadratic from linear.

## Not blocking

- `docs/sources.md`, last section: "A YAML file with a mistake ends it too" stands before the sentence it refers to. Swap the two.
- `SourceWiringTest`: the comment "A host that takes the connection ..." now stands above another test, and the imports of `org.yaml` in `RefusedStartAnalyzer` are out of order.

## Gates

`./gradlew --offline verify --rerun-tasks`, with `check-memory-store`: green, 4 min 25 s at load 6 to 10 on 4 CPUs (a first run at load 10 to 13: green, 6 min 20 s). Other agents worked beside it, so these times say little about GitHub; the first ready run there must show it.

| Module | Tests | Failed | Skipped |
|---|---|---|---|
| kiblet-core | 1038 | 0 | 1 |
| kiblet-server | 145 | 0 | 0 |
| kiblet-source-git | 127 | 0 | 0 |
| kiblet-source-tests | 20 | 0 | 0 |
| kiblet-store-sqlite | 196 | 0 | 0 |
| kiblet-store-tests | 59 | 0 | 0 |
| kiblet-checks | 140 | 0 | 0 |
| examples/memory-store | 44 | 0 | 0 |
| **All** | **1769** | **0** | **1** |
