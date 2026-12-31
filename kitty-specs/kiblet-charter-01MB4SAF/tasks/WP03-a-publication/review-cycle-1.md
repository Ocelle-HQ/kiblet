---
affected_files: []
cycle_number: 1
mission_slug: kiblet-charter-01MB4SAF
reproduction_command:
reviewed_at: '2026-12-31T04:17:11Z'
reviewer_agent: claude
wp_id: WP03
---

# WP03, first review: rejected, two small mistakes

The rest holds: nothing foreign is written over or deleted, rules are old or new and never a mix, `charterTest` passes on 0.2.0 and 0.3.0 (15 + 3 each), `verify` passes (3626 tests, 0 failures, 1 skipped, 2:55). 24 plants: 21 were seen, the other three are below.

## Blocking

**1. The token goes to a proxy if the scheme is written in capitals (FR-012).** `CharterClient` takes the proxy of Java away only if the address starts with `http:`. Java also calls `HTTP://127.0.0.1:8080`, and then a proxy set with `http.proxyHost` gets the request with the token. Seen: the second stand-in got `Authorization: Bearer ...`.

- Fix: no proxy unless the scheme is `https`, for example `if (!"https".equalsIgnoreCase(URI.create(address).getScheme()))`.
- Test: `overHttpAProxyOfJavaIsNotUsed` with `http` and `HTTP`. The second is red now (`expected: <200> but was: <404>`) and green with the fix.

**2. A wrong "right" after a 404 (a lost upload).** Rules A are published. The upload of B is lost and held. The rules go back to A. The next `GET` of the pack is answered 404 by something before the service, such as a proxy that starts again. `pack()` takes that as another state and drops the mark. The upload with `If-None-Match: *` gets 412, the second look finds A without a mark, and the end is right with nothing written. Then B arrives and is in force, although it was withdrawn.

- Fix: a 404 does not drop the mark. In `pack()`: `if (pack.isPresent() && !mark.map(...)...)`. If the pack is really gone, the upload that makes it again drops the mark when it succeeds. The contract then says: the mark goes when an upload is seen to succeed, or when `GET` shows another pack.
- Test: as above, with one 404 for `GET` of the pack and the held upload released at the end. It is red now (`expected: <[A.]> but was: <[A., B.]>`) and green with the fix. All other tests of the package stay green.

## Not blocking

3. A proxy that answers `CONNECT` with 407 gives an answer without a body (`null`). `json` then throws an `IllegalArgumentException`, and the end is `other`. It should be `bad-answer`: use `MissingNode` for a body that is `null`. The token was not in the `CONNECT`.
4. `hasWritten` stays false if the answer to the `PUT` of the activation is lost, although its comment and the log say that it is true if an end was not seen. Set it before the call as for the pack and take it back after a refusal, or say in the comment that this holds for the pack only.
5. `moreThanThirtyTwoMebibytesAreNotSent` spends 4.1 of 4.3 s in the text checks of `proposeRule`. Put the 150 rules straight into the `MemoryStore` with `Act.Proposed` and `Act.Approved`: the same proof, and the class takes 2.5 s instead of 5.5 s.
6. Plants that stayed green: no `shutdownNow()` in `close()` (a test can wait until no thread of the client is left); `isOwn(now)` when the pack is read back (the version already covers it, so it can go); no proxy for `https` either (a test, or leave it).
7. `StandIn` judges the condition before the identifier and a used number; the code of both services does it the other way round once an upload is accepted (read, not run). A foreign pack that comes in that short time would end as `refused` (422) and only the next publication would say `name-taken`. Nothing is written over. Put the order right in `StandIn`, and say it in the contract.
8. For the guide (WP05): `jdk.httpclient.HttpClient.log=headers`, a setting of Java, writes the token into the log.
