---
affected_files: []
cycle_number: 1
mission_slug: kiblet-access-01MAZQMQ
reproduction_command:
reviewed_at: '2026-12-29T13:12:28Z'
reviewer_agent: user
wp_id: WP06
---

**Verdict: changes needed.** One test is missing. The code is right as it is; `verify` is green. The two security reviews report on their own.

**Issue 1 (T025, "`addSignIn` with the checked hash"; Definition of Done, "sign-in added although the hash changed")**: a change of the password while the check runs is not proven. `SignInTest.aPasswordThatWasChangedMeanwhileIsWrong` changes the password only inside the call of `addSignIn`, after the check. Plant in `SignInAddresses.signIn`: `access.addSignIn(signIn, account().passwordHash())`, so that the hash is read again after the check. `SignInTest`, `LockOutTest`, `EveryAddressTest`, `ProxyTest` and `QuietLogTest` stay green. With it, a sign-in made with the old password is stored after `new-password` when the change falls into the check, which takes about 0.3 seconds with the real hash. Fix: one more test that changes the password after the account was read and before the check, for example `with(before("earlierSignIn", () -> access.newPassword(other, NOW)))` and a `NewSignIn` with any `earlier`; expect `wrong-password` and no sign-in. Tried: green on the code, red with the plant.

**Not blocking**
- `AgainstTheFile.check` does not look at `code`, nor at `status` in the content: 403 `fresh-proof-needed` for a sign-in passes, and any code with 404, 405, 406 or 415. WP07 relies on it for more codes. Cheap: the code must be one of the examples of that answer, and `status` the one of the answer.
- The contract and `openapi/owner.yaml` say that a number may be sent for a text. For `password` and `earlier` it gives 400 (`Secret` takes only a text); for `app` it works, and `true` is taken as a name too. Say it only for names, or drop the sentence.
- `Names.check` and `Commands` (line 182) hold the same rule and limit; one is enough.
- `assertCode`, `prove` and `WRONG` stand in `SignInTest` and in `LockOutTest`; WP07 needs them too, so `AgainstTheFile` is a better place.
