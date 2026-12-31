---
affected_files: []
cycle_number: 1
mission_slug: kiblet-ask-again-01MB68MP
reproduction_command:
reviewed_at: '2026-12-31T17:20:01Z'
reviewer_agent: user
wp_id: WP02
---

# WP02 review: changes requested

## Blocking

**B1. A refused text counts again without a question (FR-001, FR-002, FR-005).**
Story, one source: a record "Zebra." with statuses that disagree, no; repaired, asked, no again. Then "Other. Zebra." counts (a new text, V8, named). Then the same section as a list, "1. Other. / 2. Zebra.": no question, decision 2 counts. Then "Zebra." alone, exactly the text that got two noes: it counts and is given whole, no question.
Without the list step in between, Kiblet asks.
Cause: `LeftOut.count` puts a section without a list into `wholeSections` also when it counted after the no and without a yes. `isReturned` then lets each of its parts return. FR-005 wants "before the no or by a later yes". The guide does not name this way.
A change that worked in a copy: add to `wholeSections` only if no standing no has a refused word in the section.
Wanted: this story as a test, and the random model must know it.

**B2. After a yes Kiblet asks about the same text again (User Story 1.4, FR-003, issue 37 criterion 4, the guide).**
Story: list "1. Aa. Ab. / 2. Bb." with statuses that disagree, no to all. ADR-2 replaces decision 2 for certain, the status is repaired, question about 1, yes. Then decision 1 loses the sentence "Ab.": a new question "You left out the same text before", and agents lose "Aa.". If the yes was about both decisions, the same edit asks nothing.
The same when each decision got its own yes and the two are joined.
Cause: `yes` ends a no only if one yes covers all its refused words. The specification says "the words ... as long as no later yes to them came". This is as PD-2 is written, so PD-2 needs a new sentence from the orchestrator.
A change that worked in a copy: a yes takes its words out of `refused` of each no.

With both changes AskAgainTest, RandomReadingsTest, RefusedTextTest and ReadingDeskTest stay green.

## Not blocking: see the report to the orchestrator.
