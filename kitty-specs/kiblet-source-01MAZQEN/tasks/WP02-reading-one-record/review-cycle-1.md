---
affected_files: []
cycle_number: 1
mission_slug: kiblet-source-01MAZQEN
reproduction_command:
reviewed_at: '2026-12-29T09:40:47Z'
reviewer_agent: user
wp_id: WP02
---

# Review WP02: Reading one record

**Verdict: REJECT.** Four blocking findings, all small. The basis is good: all 99 numbered real records agree with the prototype, hostile texts are fast.
`S` below is `## Status\nAccepted.\n`, `D` is `## Decision\n`. Every result was seen with the lane's classes.

## Blocking

**B1. A code block that is not indented, behind a list point, is read as text; its end opens a new block that hides what follows.**
`RecordReader.startsFence` sets `codeBase = base` (the column of the open point), also if the fence stands left of it. The next line closes the block at once.
- `S D 1. Use it.\n```\ncode\n\nmore\n```\n\nSuperseded by ADR-0002.`: the last sentence is in no result. Decision 1 looks clear.
- `S D 1. Install.\n```bash\n# install\nnpm i\n```\n2. Keep.`: `# install` becomes a heading of level 1, ends "Decision", and "2. Keep." is lost. With `Superseded by ADR-0002.` behind the block, that is lost too.
- `...\n```\n## Status\n```\n2. Keep.`: fault SECTIONS.

Breaks section 1 ("Headings inside code blocks do not count") and 3.1. The prototype reads it correctly.
Wanted: such a fence has base 0. `codeBase = indent >= base ? base : 0` cured it in my copy; no result for the 468 real texts changed. Tests: the three texts, also in "Status".

**B2. After an indented paragraph that is less deep than the point's text, the next points disappear.**
- `S D 1. a\n\n  more\n2. b\n3. c`: one decision, `[1, "a more 2. b 3. c"]`.
- `S D 9. a\n10. b\n\n   more\n11. c` (three spaces, usual from point 10 on): `[9, "a"], [10, "b more 11. c"]`.

`content` pops the column, `interrupts` then takes "2." as wrapped text. CommonMark does this too, but section 1 says that a point "holds everything up to the next point of the list" and the WP names indented paragraphs. A sentence in point 11 is then said about 10. The present test passes only because a code block stands between.
Wanted: once the list of "Decision" has begun, a number that is not nested is the next point. Tests: both texts.

**B3. "[label]: ..." and a heading by underline hide sentences.**
- `S \n[2026-05-01]: Superseded (see ADR-0002).`: nothing of it is in the result, status ACCEPTED. `[Update]: Withdrawn "for now" by ADR-0002.`: the same. CommonMark (markdown-it) shows both as plain text, because something follows the title.
- `S Supersedes [ADR-0001](0001-a.md).\n\n[^1]: Withdrawn`: a footnote that GitHub shows; hidden here.
- `S \nSuperseded by ADR-0002.\n---\nMore` (empty line before `---` forgotten): the sentence becomes the *name of a section*, "Status" is only "Accepted.". The same in "Decision" behind the last point.

Wanted: (a) a definition gives its target, and its line is still read as a sentence; no `DEFINITION` kind. (b) `underlines` goes; `---` ends the paragraph and the list. "Status\n---" is then the message SECTIONS, so nothing is lost silently. Change the one test with such headings (`headingsInCodeAndCommentsDoNotCount`, third text) to the message, and say in the Javadoc that only `#` makes a heading. No real record uses either form (468 texts, same result without them).

**B4. A no-break space (U+00A0) is not a space.** Common in pasted text. `Character.isWhitespace` is false for it.
- `S Superseded<U+00A0>by ADR-0002.`: ACCEPTED instead of SUPERSEDED_BY (section 2). In "Decision" the same sentence will not fit "begins with a past form followed by ... `by [record]`" of 3.6, so WP03 would stay silent. The prototype sees it.
- Section 4: a change from space to U+00A0 is reported, although "runs of spaces become one space".
- `kind: ADR<U+00A0>`: left alone without a word.

Wanted: `append` and the trimming of field values treat `isSpaceChar` as a space (`isGap` exists). Tests: the three.

## Proportion (own section, as asked)

**Verdict: too long, but not by a quarter. Not blocking by itself.** Of 1306 lines about 200 (16 %) can go without losing a promise. 45 of them go with B3. The real records do not need the rest; hostile and unusual text does, and there the longer code is better than the prototype, which loses a comment mark inside inline code (record 0012), reads code lines, and splits "incl." and "e.g.".

| Part | Needed? | Safe simple form | Lines saved |
|---|---|---|---|
| Setext headings | no, harmful (B3) | text | 20 |
| Reference definitions | the target, yes (3.3: a link that leads to the file); titles, kind, hiding: no | `[label]: target`, line stays text | 25 |
| Emphasis runs | dropping, yes (4); pairing, no | drop `*` unless spaces stand on both sides, `_` only at the edge of a word | 38 |
| Nested lists | marks dropped (4) and "is it nested", yes; stack of columns, no | the column of the present top point | 25 |
| Fences in lists | yes (section 1), with B1 | keep | 0 |
| Indented code | yes: "compared as they are" (4) | keep, or a ruling | 0 (20) |
| Tables | yes (4) | keep | 0 |
| Comments | yes; two places are needed because of inline code | keep | 0 |
| Abbreviations | "e.g.", "i.e." yes; the list of eight no: a split sentence is not exact, so a person is asked | a letter between two stops; small letter follows | 18 |
| Link targets | web address, yes; `unescaped`, `<http..>` as its own case, nesting of brackets: no | bare address stops at `>` | 60 |
| `isBreak`, `normalSpaces` | the rule, yes; so long, no | `allMatch`; one normal form | 18 |

I tried the short form of emphasis in a copy: all tests of emphasis pass, and the 468 real texts give the same result. Strongly recommended with B3.
Split, also recommended: `Markdown` (package-private: `Block`, `Kind`, `Marker`, lines to blocks, about 380 lines) and `Inline` (about 300). `RecordReader` keeps fields, sections, points and text status (about 300), `Sentences` the splitting and normal form (about 200). The orchestrator must add the new files to `owned_files`.

## The recorded choices
- **Unclosed comment as text: accepted.** It hides nothing, and a sentence in it is asked about. Cost: `1. a\n<!--\n2. old` offers "old", which the page does not show. But no test holds the choice: dropping the line of `<!--` survived all tests. Add one.
- **`kind: adr` left alone: accepted**, it is the contract word for word. It is the one way a record goes without a message; a message for other case would be a change of the contract (owner: planner).
- **Abbreviations: accepted, "no." should go.** "Keep it or no. Withdrawn." stays one sentence and no longer begins with "Withdrawn", so 3.6 misses it.
- Empty section name, web addresses as links, inline code kept, title with number: accepted.

## Non-blocking
- `S D x\n\n<!-- c -->```\n- Superseded ...`: a fence directly behind a comment on one line hides the rest; CommonMark does not open one there.
- Survived mistakes of mine: a fence of backticks with a backtick in its first line; a link inside a link; the two-byte limit in `LinkForm` (0x800). One test line each.
- For WP03: `Superseded&nbsp;by`, `Superseded <b>by</b>`, "(Superseded by ...)" and "[x] Superseded by ..." do not *begin* with the words, so `textStatus` is ACCEPTED. WP03 must not rely on it alone.

## What I ran
- `./gradlew --offline verify --rerun-tasks` in the lane: green, 2 m 1 s, 843 tests, 0 failed. `RecordReaderTest` takes 3.0 s of it.
- Real records: 101 files, 99 records, 1 template (watched), 1 left alone. Number, status and decision numbers: 0 differences. List ends: 4 points differ in letters only (inline code with a comment, `__` in names, table marks). Sentences: 31 sections differ, explained by headings and table rows read one by one, "e.g."/"incl.", sentences that begin with a digit, `#` or a sign, and marks inside inline code. No sentence lost.
- All 468 earlier states of the folder: 360 records, 0 differences in number, status and decision numbers.
- 210,000 random texts against markdown-it, 150,000 more with the fixes of B1, B3 and B4: no crash. About 70 texts by hand.
- Hostile: 56 texts of 256 KiB, three readings each, thread with a stack of 256 KiB: worst 266 ms for all three, no overflow.
- 12 planted mistakes in a copy: 8 found, 4 survived (three under "Non-blocking", and the unclosed comment).
- Scope: 12 owned files only, no private data.
