---
affected_files: []
cycle_number: 1
mission_slug: kiblet-exceptions-01MB3P6E
reproduction_command:
reviewed_at: '2026-12-30T20:47:20Z'
reviewer_agent: claude
wp_id: WP06
---

# WP06, review 1: two points to repair, both small. The product code is right.

1. **T033 and T035 were taken with a jar that still had planted errors in it.** The jar of these runs was built at 18:29, while the mutations for AtOnceTest were in `ProjectDesk` and `OwnerDesk` (its classes look outside the change in `reportDrift`, `askException` and `answer`). It is not the jar of the lane. The log says "the packaged jar". Correct the log. The reviewer measured again with the jar of the lane, and all limits hold, so you can take these numbers and say whose they are:
   - `-Xmx256m`: start 4.8 s, every question answered, peak resident 502 MB, no OutOfMemoryError.
   - Longest entry: 128,404 characters; 1, 4, 8 and 20 at once all answered, slowest 14.6 s, peak 420 MB.
   - get_rules, lane minus main, 200 pairs, 4 runs: median +16, +28, +23, 0 ms.
   - verify: main 213 and 220 s, lane 233 and 258 s.
   - The SDK client run and the copy of `main.sqlite`: same answers as in the log.
   Run the three tasks of the agent again with the jar of the lane, or say in the log that they ran with the other jar.

2. **The twins do not compare whether an answer is marked as an error.** `Twins.Server.call` keeps only `text()`, but an agent gets `isError` too. Plant: for a hidden version in a public project, `report_drift` gives the same words without the mark. All tests of kiblet-server stay green, so issue 9, criterion 4 ("exactly the answer of a made-up rule") is not proven for this part. Repair, tried on a copy (green without the plant, 22 failures with the plant for any hidden version):

       var answer = turns.take(desk.project().id(), () -> tool.call(desk, sent));
       return answer.text() + (answer.isError() ? "\nan error" : "");

Please do in the same go, not blocking:
- `TwinsTest.fourLooks` says "issue 9, criterion 7"; it proves criteria 4 and 10.
- The four looks do not call `get_proposals`; a plant that turns its order round when hidden requests exist stays green. One line, `twins.allProposals()` beside `allRules()`, closes it.
- `repeatDriftAndRequests` sends all hidden identifiers, 400 for "another project at its limit". `.limit(20)`, as `repeatWhatIsHidden` has it, takes these two pairs from about 4 s to 1.5 s each.
- README: after the new sentence, "The owner approves them" no longer says what "them" is. Write "The owner approves rules".
- Table of criteria: 9.5 add ToolListTest (a missing argument is refused by the schema); 21.1 add RuleToolsTest.everyValueOfARuleIsIndentedAfterEveryLineEnd and aKindOfWorkWithALineEndCannotExist, because the named test has no path, kind or replaced part.
