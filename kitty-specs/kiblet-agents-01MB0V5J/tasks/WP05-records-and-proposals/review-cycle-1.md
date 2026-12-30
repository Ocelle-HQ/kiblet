---
affected_files: []
cycle_number: 1
mission_slug: kiblet-agents-01MB0V5J
reproduction_command:
reviewed_at: '2026-12-30T05:28:11Z'
reviewer_agent: claude
wp_id: WP05
---

# Review of WP05: one change needed

Everything else holds: `verify` is green, 16 planted mistakes were red, and identifiers of another project, of a person's waiting proposal and made-up ones get the same answers.

## Blocking

**A hidden message in a record passes when it is spread over lines (FR-015, FR-021, T017).** `Words.quoted` calls `visible` for each line, so the count of invisible characters begins again at every line end. For FR-021 white space is not visible, so a line end does not end the row; the core counts on. FR-015 wants every character that the core refuses in a proposal shown as its code, and T017 names the third "and all after it without a visible character between".

Shown with a record whose text ends in 50 times `U+200C U+200D LF U+FE0E U+FE0F LF`: `waiting_records` gave all 200 characters raw and none as a code. The same text in `propose_rule` is refused at the third. In the record a person sees only empty lines.

Asked for:

1. Count over the whole value, not over one line. A line end counts as white space.
2. A test in `QuotedTest` (a row over LF and over CRLF, also with empty lines between) and one through a record in `RecordToolsTest`, both red before.
3. Correct the sentences that say "one line" in the comment of `visible`, and the interpretation in the Activity Log.

One pass over the whole value also removes the cost below: what is known of a character is then kept for the value, not for each line.

## Not blocking

- **Cost of a large report.** What `visible` knows of a character is made anew for every line, with an exception for each space. A record of 256 KiB (the largest) with accents took about 1 s for each part, 11 parts or more; the same size in plain ASCII 0.16 s. It runs outside the store's lock.
- `waiting_records` takes an identifier only in small letters, `record_done` also in capitals. Use `Tools.identifier` in both.
- If the clock is set back by a long time, a key at its limit stays there until the wrong time plus 24 hours, or a restart. The answer names that time truly.
- For the contract, not for this package: `src/A.java,docs/a.md`, `src/A.java;docs/a.md` and `src/A.java docs/a.md` still count as one file, so a rule for `**/*.java` is missing without a word. Section 1 of `choosing.md` names only a comma before a space.
