---
affected_files: []
cycle_number: 1
mission_slug: kiblet-agents-01MB0V5J
reproduction_command:
reviewed_at: '2026-12-30T03:49:29Z'
reviewer_agent: claude
wp_id: WP03
---

# WP03, review 1: changes requested

One blocking finding. Everything else holds.

## Blocking: a yes to a missing file can give a decision without its reasons (FR-007, T011)

This is the open point of the log. Sequence, with the fixture of `RecordsTest`:

1. Record 1 is accepted with three decisions, and is read.
2. The words of decision 2 change, and record 2 says "Supersedes ADR-0001 in part." Both are read. Record 1 waits for an answer.
3. The file of record 1 is removed, and is read.
4. A person sees both reasons (the sentence of ADR-2, and that the file is gone) and says yes.

The project gets the last report: decisions 1, 2 and 3 COUNT, and `unclear` is empty for each. If the words did not change in step 2, `unclear` has `ASKED 2 Supersedes ADR-0001 in part.` and `NO_FILE` for each.

Why it matters: an empty `unclear` means "counts without a doubt" in the comment of `Decision`. So an agent takes a decision that may be replaced in part for a plain one, and the tool will not add "Look whether a part is replaced before you propose a rule." FR-007 asks for each reason. The new paragraph in `docs/sources.md` promises it without an exception.

Smallest change: text, title, revision, file, link and how each decision stands stay those of the last report. Only `unclear` is taken from the newest entry. In `Records.waiting`, give `shown` the standings of `now` too. For a decision that counts: the reasons of the whole record and those of the point with the same number in the newest entry. If the last report was about the whole record: all reasons of the newest entry, each once. With the same words the result is as today. The person's question (`yesGives`) stays as it is.

Tests, first red:

- The sequence above, with the exact reasons at each decision.
- The last report without a list, the newest text with one, and the other way round.
- A decision that is left out by this yes still has no reasons.
- Four tests of `ReadingDeskTest` compare the whole report and turn red: `whatWasStillOpenIsAskedWithTheMissingFile`, `aYesToAMissingFileDoesNotOfferWordsThatWereInQuestion`, `aYesToAMissingFileGivesBackAlsoADecisionThatHadLeftTheText`, `aYesToAMissingFileOffersNoOtherWordsAlsoIfADecisionIsLeftOut`. Their guarantee is that no other words are offered. Keep it: compare everything except `unclear` as before, and state the expected reasons. This file is in no package, so the orchestrator has to allow this edit in the shared-file table first.

## Not blocking

None.
