# Pre-merge squad: PASS

| Seat | Model | Result |
|---|---|---|
| Review of WP07 and of the late fixes in WP05 and WP06 (reviewer-renata) | opus | approved; 6 notes, 5 corrected in the guide |
| Attack with both doors at once: approve without being the owner (reviewer-renata) | opus | no way found; 5 findings, highest sev3 |
| Spec against code, SonarQube, public repository (paula-patterns) | sonnet | 11 findings, highest sev4; no missing behaviour |

**Attack**: about 216,000 rules read by agents while others proposed, answered and moved projects. None lacked a yes, came after its withdrawal, or lacked the approval for public projects. 1,308 requests to the owner's addresses without a sign-in: all refused.

**Changed**: a simpler test for the memory of a page, small findings of the style check, evidence for each requirement. The guide or the interface file now says:

- a rule for all projects applies to all work of a project that lacks one of its kinds;
- agents that had a report of a record get its new text also after the owner left it out, marked as no longer counting;
- a line end in a source or a path, and a single unusual space, are not in `hiddenCharacters`;
- a source is a claim that Kiblet does not check.

**Left as it is, reported to the maintainer**: whether that text should be sent after a no (behaviour of the sources, issue 5); a source or path with line ends looks like a rule of its own in `get_rules` (issue 8); a call of an agent that already waits still gets its answer after its key is withdrawn.
