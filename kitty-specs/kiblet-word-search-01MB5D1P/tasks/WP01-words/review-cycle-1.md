---
affected_files: []
cycle_number: 1
mission_slug: kiblet-word-search-01MB5D1P
reproduction_command:
reviewed_at: '2026-12-31T07:30:35Z'
reviewer_agent: reviewer-renata (agent)
wp_id: WP01
---

# Review of WP01, round 1: changes requested

## Must change

**Issue 1: `Words.in` takes time that grows with the square of the length for some texts that a rule may have.**
`String.toLowerCase` looks at everything around a capital sigma to choose between `σ` and `ς`, and skips signs such as `.` and `'` on its way. Measured alone on this computer, for `"Σ."` repeated: 10,000 characters 1.0 s, 20,000 4.0 s, 40,000 15.9 s; nearly all of it is `toLowerCase`. `"Σ'"` is the same. `TextRules` accepts 10,000 characters of either as one text. So one proposal of a project would hold the store for seconds, and again for each question and in the upgrade. FR-009 wants a text of any length, NFR-001 at most 100 ms more.
Fix: small letters one code point at a time (`Character.toLowerCase(int)`), with `ς` as `σ`, so that `ΟΔΟΣ` and `οδος` stay one word. `İ` is already `I` and a mark by then. Tried on a copy: 40,000 characters take 5 ms or less, and of the present tests only the line `ΟΔΟΣ οδος` changes: it then expects `οδοσ`.
Add a test with 40,000 characters of this kind that fails on the present code, for example with a wide time limit.

**Issue 2: two halves of a surrogate pair with something left out between them become a letter.**
`"\uD835\u0301\uDC00"` gives the word `𝐀`, whose own word is `a`; `"\uD801\u0301\uDC00"` gives a capital. The contract says that an unpaired surrogate separates, and T001 that each word is its own only word. In 1.5 million random texts 719 words broke this. The doors refuse such a text, so it does no harm today.
Fix: make a surrogate a separator before the marks are left out. With both fixes the same 1.5 million texts give no such word. Add the case to `whatNobodySeesDoesNotSplitAWordAndWhatIsBrokenDoes`.

**Issue 3: no test holds the weight of PD-5.**
With `1 / n` in place of `1 / (1 + ln n)` all tests stay green. Add one that tells them apart. Example: the best has two words that only it has (score 2); another shares two words that four rules have: 0.84 with the logarithm, above a third of 2, but 0.5 with `1 / n`.

## Small, while you are there

- `words.containsKey` in `Question.of` can go without a red test. It matters only when a word after the fiftieth joins a small one, such as `worden`, 49 others, `words`. Add that case or drop the condition.
- `Ranking`: if two things have an equal score and an equal number, their order follows the maps. Rules cannot have that, because no two versions share a number. Say in the comment that no two things share a number, for issue 29.

## No change asked

- 40,000 combining marks in turn (`U+0301 U+0323`) take 0.4 s in `Normalizer`; 10,000 take 0.03 s.
- The recorded interpretations are accepted.
