---
affected_files: []
cycle_number: 2
mission_slug: kiblet-source-01MAZQEN
reproduction_command:
reviewed_at: '2026-12-29T09:57:09Z'
reviewer_agent: user
wp_id: WP02
---

# Review 2 of WP02: Reading one record

**Verdict: REJECT.** B1 to B4 and the contract line on `kind` are done. One new blocking finding, a regression of the cuts, with a fix of one word.

## Blocking

**B5. A code block in a deeper list never ends and hides the rest of the point.** `Markdown.startsFence` now takes `codeBase` from the top point, and `continuesCode` accepts the end mark only if `indent < codeBase + 4`. In a deeper list the end mark stands further right.

    ## Decision                      ## Status
    1. a                             Accepted.
       - b                           - a
         - c                           - b
                                         - c
           ```                             ```
           x                               x
           ```                             ```
                                           Superseded by ADR-0002.
           Superseded by ADR-0002.
    2. d

Left: the sentence is only inside the code text of point 1, so no sentence is read and decision 1 looks clear. Right: status ACCEPTED instead of SUPERSEDED_BY. The version before (15cea7e) read both, and CommonMark does. Two levels are enough if the inner one is indented by four: `- a\n    - b\n\n      ```\n      x\n      ```\n    - Superseded by ...` in "Decision" loses the last point.
Wanted: the end mark is measured from where the block starts, `indent < codeIndent + 4`. In my copy this cured all three texts, and all 468 real texts gave the same result. Tests: the two texts above.

## B1 to B4 and `kind`: done
- B1: own texts with `#`, `1.`, `-` and empty lines in a block left of the point, `~~~` and backticks, both sections: nothing lost.
- B2: `1. a\n\n  more\n\n2. b\n\n  x\n3. ...` and points from 9 to 11 keep their numbers.
- B3: `[Note]: Superseded by ...` (also over two lines), a footnote, a sentence above `---` or `===`: all read.
- B4: U+00A0, U+202F, U+2007, `&nbsp;`, also at the start of a line and around field values.
- `adr`, `Adr # c`, `'aDr'`, and one with no-break spaces: BROKEN_FIELDS. `ADRs` and `Guide`: left alone. As the contract says.

## What the cuts changed
- Emphasis without pairs, addresses, link targets, abbreviations: accepted. A title as it is written: accepted; **WP03 must compare a link's text with the title in the normal form**.
- A target keeps its backslash (`a\_b.md`), so WP03 finds no such record and must ask.
- "U.S. Withdrawn." and "J.R. Withdrawn." stay one sentence. The rule is in the Javadoc; rare.

## Readable, no dead parts
Yes. Four classes with one task each, no unused code found. 1269 lines instead of my estimate of about 1100: fine.

## Non-blocking
- After a table that is not indented, text with five spaces is code. It follows from the contract (the table ends the list). Rare.
- `<!-- c --># Not` is read as a heading; CommonMark shows text. Before the cuts too. Rare.

## What I ran
- `./gradlew --offline verify --rerun-tasks`: green, 1 m 40 s, 873 tests, 0 failed.
- 468 real texts (all states of the folder, 360 records), before against after: number, title, statuses, decision numbers equal. 4 differ in sentences ("incl. Spec Kitty dark" split), 2 in a section text (angle brackets of an address). Nothing lost.
- 150,000 random texts against markdown-it and against the version before: no crash, no point too few. In 18,261 texts the version before hid text that is read now. 164 texts hide something only now; with the fix of B5 115 are left. Those I looked at (the seven shortest) are all the table case above.
- 42 hostile texts of 256 KiB, stack of 256 KiB: worst 247 ms for two readings.
