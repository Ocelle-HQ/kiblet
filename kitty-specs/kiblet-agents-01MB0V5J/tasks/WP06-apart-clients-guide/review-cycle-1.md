---
affected_files: []
cycle_number: 1
mission_slug: kiblet-agents-01MB0V5J
reproduction_command:
reviewed_at: '2026-12-30T06:58:53Z'
reviewer_agent: claude
wp_id: WP06
---

# Review 1 of WP06: changes needed

`Turns`, the documents and the exceptions hold. `verify` is green (2:18). No leak was found in the real code. What is missing is small.

## Blocking

**1. `TwinsTest` does not compare every tool (T021, SC-002).** `record_done` is only called with identifiers that are refused. No pair compares its answer for a report that the project gets. Planted, all 46 pairs stay green: `record_done` tells how many marks all projects have, how many rules there are, or how many questions wait; and a store that refuses the mark because another project has marked the report. Let each pair mark a visible report as done, once and again, with the answer `Done.`, and look at the list after it. The log says "every tool"; correct that too.

**2. Two hidden things are missing.** Each planted mistake was put into the real code, and all of `TwinsTest` stayed green. Tests in the core or the store tests caught them, so nothing leaks today, but SC-002 names both things.
- *A rule of another project that is in force and allowed in public.* The present pair has no permission, so in the public case the permission alone hides it. Planted: the store shows a public project every version with a permission, whatever its reach.
- *A person's rejected version of a rule that the project gets.* Only a waiting one is there. Planted: rules in one priority are ordered by the number of their rejected versions.

**3. Likely SonarQube issues in new code.** The gate wants none. All are in the profile "Sonar way".
- `Twins.java:215`, `assertTrue(questions.size() == 1, ...)`: S5785, use `assertEquals`.
- `TurnsTest.java:84`, a constant as the actual value: S3415. The same line form is in `LongTextTest.java:241` of WP07; tell the coordinator, it is not yours.
- `TwinsTest.isDone`, a lambda parameter named `record`: S6213. Older code has the same name, so this one may be accepted; another name is free.

**4. The first command of `docs/agents.md` is only for `bash`, and the page does not say so.** `docs/access.md` does. In `zsh`, the usual shell of macOS, `read -p` means something else, so the line fails, the key stays empty, and the reader gets `401` and looks for a wrong key. Say "in `bash`" and how to start it, or give a form that works in both. (Known behaviour of `zsh`; there was none here to try.)

## Not blocking, cheap to do now

- Two more plants stayed green in `TwinsTest` and were caught elsewhere: the time in the refusal of the limit taken from the oldest proposal of all keys (all clocks of the pair show the same time; let the other project reach its limit an hour earlier), and a replacement kept because of a version without permission.
- `docs/operating.md`, "When a project becomes public": two exceptions of `TwinsTest` are not in the list. The number of a version shows that there were others, and "only a person can write a new version" can show that a rule once was for others.
- Ruling 4 in tasks.md names the 503 of a busy server as an exception. The new "Kiblet is busy" can also come sooner because another project slows the store. It shows that Kiblet is busy, not for whom. Ask the coordinator to add it there.
