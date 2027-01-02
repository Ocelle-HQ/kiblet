# What the tools say

This replaces the section `get_rules` of the [earlier contract](../../kiblet-exceptions-01MB3P6E/contracts/tools.md), and adds to what it says for `report_drift` (rows 1 and 2) and `get_exceptions`. All else there stays. `<n>` and `<k>` are numbers; for 1 the words around it are in the singular, as *In the singular* says.

## `get_rules`

Behind each rule with exceptions that count, in the same entry, and nothing else:

> A person allowed &lt;n&gt; exceptions from this rule. Before you send back or undo work for it, call report_drift; for an old break, get_exceptions.

If any rule of the whole answer has one, every part has this after the other lines of its beginning:

> Some rules have exceptions. Each exception allows one break in one work at one place. For everything else the rule counts, and the number alone allows nothing. With report_drift, report every break that the work you check or change adds: the answer shows what a person allowed, or how to see more. If you may not call it, or for an old break that was there before this work, call get_exceptions with the version of the rule, and with work or place for fewer. Ask a person before you undo an old break, and, if you need get_exceptions and may not call it, before you send work back or undo it.

## `report_drift`, when the project gets the version

The core counts the exceptions of this version that count now and that the answer does not show. Besides those for this case beyond the 10 that are shown, each is in exactly one of these:

- **nearby**: only if nothing is allowed for this case. For this place, or for this work at another place.
- **others**: all the rest. If something is allowed for this case, all that are not for this case.

| When | What changes against `main` |
|---|---|
| more than 10 for this case | The first line is FIRST-ALLOWED. The sentence behind the list is MORE, or with *others* MORE-AND-OTHERS; then OTHERS is left out. |
| something is allowed for this case, not more than 10, and there are *others* | The first line is FIRST-ALLOWED. |
| *nearby* | The first line is FIRST-NEARBY. The sentence before the exceptions for other work is ELSEWHERE, and "There are `<n>` more." behind them is left out. NEARBY stands before the last line, with `<n>` = *nearby* and *others* together, `<k>` = *nearby*. |
| *others*, no *nearby*, and not more than 10 for this case | OTHERS stands before the last line. If nothing is allowed for this case, the first line is FIRST-OTHERS. |
| exceptions for other work at this place are shown, and none is hidden | The first line is FIRST-OTHERS. |

- FIRST-ALLOWED: "Read this to the end. Send the work back, unless what you found is one of the breaks below: for this work and place, a person allowed these. If it is the very same break, let that one pass. If you are not sure, send the work back. Any other break can have a request of its own."
- MORE: "There are &lt;n&gt; more for this work and place. Unread, they allow nothing: first call get_exceptions with this version, work and place, or ask a person."
- MORE-AND-OTHERS: "There are &lt;n&gt; more for this work and place, and &lt;k&gt; others from this rule. Unread, they allow nothing: first call get_exceptions with this version, or ask a person. One counts only for the very same work, place and break."
- FIRST-NEARBY: "This rule counts, and nothing is allowed for exactly this work and place. Before you send the work back or undo it, look at the exceptions not shown here: yours may be written in another way."
- ELSEWHERE: "For other work, a person allowed exceptions from this rule at this place. They do not count for this work. Report only what this work adds or changes. Use a name below only if it is the very same work." The last sentence of `main` is gone here, because NEARBY names the call.
- FIRST-OTHERS: "Read this to the end. Send the work back, or repair it if it is yours: this rule counts."
- NEARBY: "Not shown: &lt;n&gt; exceptions, &lt;k&gt; of them for this place or this work. Call get_exceptions with this version, and work or place for fewer. One counts only for the very same work, place and break. If you may not, ask a person."
- OTHERS: "Not shown: &lt;n&gt; other exceptions from this rule. If yours may be written in another way, first call get_exceptions with this version, or ask a person."

In the singular: "A person allowed 1 exception from this rule." "There is 1 more for this work and place. Unread, it allows nothing:". "Not shown: 1 exception, for this place or this work." when both numbers are 1, and "Not shown: 5 exceptions, 1 of them for this place or this work." as it stands. "Not shown: 1 other exception from this rule." MORE-AND-OTHERS has always "they", and "1 other" for one.

In every other case the answer is that of `main`, character for character. The words of Kiblet in one answer have at most 1,200 characters: counted as `TextsOfAgentsTest` does, with 5,000 exceptions and the full lists, the longest have 1,193 (*nearby*), 1,150 (MORE-AND-OTHERS) and 1,077 (OTHERS).

The description of the tool says "before you send it back, undo it or let it pass".

## `get_exceptions`

| Argument | Description |
|---|---|
| `version` | "From get_rules, the identifier in brackets after the version number. With version, work or place you get every exception that counts now and fits, also old ones." |
| `work` | "Only those for this work." |
| `place` | "Only those at this place." |

- `request` goes before the three, and then they are not looked at.
- With one or more of the three: the beginning and the entries of today's list, only approved ones, the newest first, in parts, without a limit. With `work` or `place` the beginning also says, before its sentence about the lines with >: "These are only the exceptions that fit what you named, and each counts only for the version beside it. With only a version you get every exception from it."
- None fits, for whatever cause: "No exception that counts fits what you named. Nothing shows that anything is allowed. Take the version from a new answer of get_rules, the identifier in brackets after the version number, and try with only that." This is no error.
- Without an argument, and with 100 requests in the answer, the beginning also says, at the same place: "These are the newest 100 requests. To get every exception that counts, also older ones, name a version, work or place."

# What the core gives

- `Applying.exceptions()`: the number for each version in `rules` that has any. `GivenExceptions` goes away.
- `DriftAnswer.InForce`: `nearby` and `others` in place of `moreElsewhere`.
- `ProjectDesk.exceptionsThatCount(Optional<VersionId>, Optional<String> work, Optional<String> place)`: approved ones of this project that fit all that is given, the newest first. Compared as in `Case`. Refuses only `UnknownProject`.
- `TextRules.isRefused(int)` and `TextRules.isInvisible(int)` are public, as `isDefaultIgnorable(int)` is.
