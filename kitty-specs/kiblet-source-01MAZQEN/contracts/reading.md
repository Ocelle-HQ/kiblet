# Contract: what Kiblet reads in a record

This is the precise form of FR-004 and FR-007 to FR-009. The core decides all of it from the text of the files, without git. The words "source", "record", "counts" and "question" are those of [the specification](../spec.md).

A person is asked whenever a rule below does not lead to one clear result. No rule may be made wider so that fewer questions come up, unless the examples in section 6 still hold.

## 1. Fields and sections

- The fields stand between two lines `---` at the start of the file. Only `title`, `doc_status` and `kind` are read, each as plain or quoted text on one line. Every other line is passed over. The same field twice, also with its name in quotes or with a space before the colon, or one of the three with any other form of value, is a message.
- `kind` other than `ADR`: the file is left alone. No fields, no `kind`, or `ADR` in other letters (`adr`) or with spaces or signs without width around or in it: a message, so that no file is lost without a word.
- The number is that in the title, "ADR-0012: ...". It is compared as a number, so 12 and 0012 are the same. A `draft` without a number is only watched.
- A section starts at a heading of level 2 and ends at the next heading of level 1 or 2. Only `#` makes a heading; a line of `-` or `=` under a text does not. Headings inside code blocks and comments do not count.
- "Status" and "Decision" are needed exactly once each, in any case of letters.
- A decision is a point of the one numbered list at the top level of "Decision". Its number is the one that a reader sees: the first number counts on. A bullet between two points that does not stand inside the one before ends the list. No list, more than one, one below a sub-heading, one of more than 500 points, or one whose written numbers neither count on nor are all the same: the whole section is one decision, without a number.

## 2. How a record stands

The text status is the first word of "Status". A sentence there that begins with "Superseded by", "Deprecated", "Rejected" or "Withdrawn" goes before it. "Proposed" or "Draft" with a later sentence that begins with "Accepted" is "anything else".

| `doc_status` | Accepted | Proposed | Draft | Superseded by | Deprecated, Rejected, Withdrawn | Anything else |
|---|---|---|---|---|---|---|
| `active` | counts | not accepted yet | question | question | question | question |
| `durable` | counts | question | question | question | question | question |
| `draft` | question | not accepted yet | not accepted yet | question | question | question |
| `superseded` | question | question | question | no longer counts | question | question |
| `deprecated` | question | question | question | no longer counts | no longer counts | question |

A record that is not accepted yet has no effect on others, and nothing is asked about it. What any other record says about a replacement is read, also when that record does not count itself. Section 3 says what follows.

## 3. What a record says about a replacement

First everything that every record says is collected. Then it is decided. So the order of the files has no effect.

**3.1 Sentences.** Read are the sentences of "Status". A sentence ends at a full stop, a question or exclamation mark, or the end of a paragraph or list point, not at a semicolon. Code blocks are not read. Signs that nobody sees (format characters, variation selectors, fillers) are passed over inside words too.

**3.2 Words.** A sentence is about a replacement if it has a form of *supersede* (also *supercede*), *replace*, *withdraw*, *reverse*, *revoke*, *repeal* or *obsolete*, or *deprecated* or *rejected*. "Does not supersede", "does not replace" and "does not amend or supersede" are none if only the records they name, or "it", "them" or "either", stand between them and the end of the sentence or a semicolon. *Amends*, *extends*, *refines*, *corrects* and *restores* are none: the older decision still counts, and the newer record is reported with its own text.

**3.3 Which record is named.** A record is named by its number ("ADR-12"), or by a link that leads to its file or has its number or file name. The name is **sure** if it is a plain number, or a relative link without a `#` part that leads to the file and whose text is only the record's number, title or file name.

**3.4 Which record is meant.**

1. A record other than this one directly after "superseded by", "superseded in part by", "replaced by" and so on is the newer one, and so is one joined to it by "and" or a comma. The sentence is then about **this** record.
2. With a past form (*superseded*, *replaced*, *withdrawn*, *reversed*, *revoked*, *repealed*, *obsoleted*, *obsolete*, *deprecated*, *rejected*), every other record named in the sentence is an older one. If none is named, and it does not say "by this", the sentence is about **this** record.
3. Otherwise the records named after the word are the older ones. If there are none, those before it.
4. The question is about **this** record if the sentence names a number, or a file in the folder, that is no record of the source; if it begins with "Supersedes" or "Replaces" (also after "Accepted", or as "This record supersedes", "This decision replaces" and so on) and names no record; if no other record is named before its past form, or "this record", "this decision", "this point" or "this ADR" with "is", "was" or "has been" stands before it (not if the sentence says "by this" and names no other record), and then also about the records that rule 2 finds, because "Superseded, see ADR-3" and "Superseded ADR-1" look alike; or if it writes more records than it names ("ADRs 1 and 3", "ADR-8/11", "ADR-1 and 3").

**3.5 What follows for the older record.** The first row that fits:

| The sentence | The older record |
|---|---|
| is exactly "Supersedes [record]." (also "Supercedes" or "Replaces"), the name is sure, and only such exact sentences (this row or the next) follow it in the section | no longer counts |
| is exactly "Supersedes decision 2 of [record]." or has a list of numbers, all exist there, and the rest is as above | those decisions no longer count, the others stay |
| names at least one decision number, and gives a number for every "decision" it mentions, as "decision 2 of [record]" or "[record] (decision 2)", and beside one of these also as "its decision 2" if it names one older record; all numbers exist there; and it has none of the words *all, any, but, every, except, not, only, other, rest, apart, without, unless* | a question about those decisions, the others stay |
| is anything else | a question about the whole record |

The first two rows hold only if the newer record counts as a whole: both statuses say accepted, no other record touches it, and no sentence of its own is about itself. Otherwise they make a question about the same decisions.

**3.6 What a record says about itself.** A sentence about **this** record makes a question about the whole record. In its "Decision" section, a sentence that says "superseded by [another record]" and names no other record before these words, or that begins with a past form (except *rejected*) followed by nothing, a punctuation mark, "in", "partly", "since", "by [record]" or a date, or with "superseded by", makes a question about the point it stands in (a date, "now", or "this decision", "this point", "this ADR" or "this record" with "is", "was" or "has been" may stand before the past form), or about the whole record if it stands in none. It makes no difference if the file of the named record is broken, there twice or missing. Nothing is asked if the newer record that it names replaces exactly these decisions by the first two rows.

The title, the headings of level 2 and the text above the first of them are read like "Status", but only for a past form (except *rejected*) that is about **this** record. A decision whose text begins struck out (`~~`, `<del>`, `<s>`, `<strike>`) is a question too.

**3.7 Together.** What clearly no longer counts is not asked about. Otherwise a question goes before "counts". A person's answer about one record has no effect on another.

A record keeps at most 20 reasons, over all its points. If there are more, the whole record is a question with one reason instead, which says how many there are and holds a fingerprint of all of them. So a few hostile files cannot fill the memory or the store.

**3.8 When the other record falls away.** Another record had replaced a record or decision by the first two rows, or made a question about it, and is now gone, broken or no longer accepted. Or it had replaced it and no longer says so. Then that record or decision is a question, unless another record replaces it now. It does not become a decision again by itself. The same holds if the old list is numbered anew: if the words of a decision that was replaced now stand under another number, that decision is a question. This does not hold if the statuses of the older record say themselves that it no longer counts.

## 4. What is not a change

Compared are the title, `doc_status`, the headings and the text, after this: line breaks and runs of spaces, also no-break spaces, become one space; comments, the marks of emphasis, lists and tables, and all other fields are dropped. Code blocks are compared as they are.

## 5. What stays unnoticed

These are limits, not mistakes. The documentation says them (FR-023).

- A replacement said over two sentences ("Builds on [X]. It supersedes that record."), outside "Status" of the newer record, or in other words ("no longer in force") or another language; or, in "Decision", after the name of another record ("Refines ADR-3; superseded by ADR-2").
- In "Decision", a past form after other words than those of 3.6 ("Update of 1 May: withdrawn", "Status: superseded", "is hereby repealed").
- While a file is gone and a person has said that its record still counts, a new record that says it replaces it makes a question about the new record only. The old one is judged again when its file is back.
- In "Status", "It supersedes" with a record in another form than those of 3.3 ("record 1", "ADR No. 1", "0001-r.md"), and signs written as HTML codes inside a word.
- Two statements in one sentence that a comma joins ("Superseded by ADR-3, ADR-1 withdrawn"): the second one.
- Letters of another alphabet that look like Latin ones, and text that a browser does not show because it stands in `<? ... ?>`, `<!X ...>`, `<script>` or `<style>`: it is read. Whoever may write to the branch can also leave a sentence out; so the branch is protected.
- A list that is numbered anew in the same change in which the words of the replaced decision change; or whose replaced decision leaves the text and comes back later under another number; or one of its decisions was only in question and moves to another number.
- What a record says about itself in a section other than "Status" and "Decision"; "Proposed in May, accepted in June." in one sentence, which is proposed; a replaced record that gets another number, which is new.
- A file with another ending than `.md`, also `.MD`.
- A replacement with HTML tags between its words ("superseded `<b>`by`</b>` ADR-2").
- A sentence that fits the third row of 3.5 and also touches something that it does not number. The question shows the sentence.

In return, some harmless sentences in "Status" ask a person: "We rejected XML", "The script is replaced by a task", "Superseded by: none".

## 6. Fixed examples

Each is a test. Record 1 has three numbered decisions, record 2 is the newer one, both accepted unless it says otherwise. X is a relative link to record 1 with the text "ADR-0001".

| Record 2 says in "Status", after "Accepted." | Record 1 | Record 2 |
|---|---|---|
| nothing | counts | counts |
| Supersedes X. | no longer counts | counts |
| Supersedes ADR-0001. | no longer counts | counts |
| Supersedes decision 2 of X. | 2 no longer counts | counts |
| Supersedes decisions 1 and 3 of X. | 1 and 3 no longer count | counts |
| Supersedes decision 9 of X. | question, whole | counts |
| Supersedes X in part. | question, whole | counts |
| Supersedes X. Only for new sites. | question, whole | counts |
| Supersedes X; only for sites that opt in. | question, whole | counts |
| Supersedes X except decision 2. | question, whole | counts |
| Supersedes X as set out in decision 3 below. | question, whole | counts |
| Supersedes X; its decision 3 explains why. | question, whole | counts |
| Reverses decision 1 of X and the default in its decision 2. | question about 1 and 2 | counts |
| X is superseded by this record. | question, whole | counts |
| ADR-0001 is replaced by ADR-0002. | question, whole | counts |
| Supercedes X. | no longer counts | counts |
| Supersedes a link to record 1 by web address. | question, whole | counts |
| Supersedes a link to record 1 with the text "the cache lifetime", or with a `#` part. | question, whole | counts |
| Does not supersede X. | counts | counts |
| Does not supersede X except decision 2. | question, whole | counts |
| Does not supersede ADR-0003, but supersedes X. | question, whole (3 too) | counts |
| Amends decision 1 of X. | counts | counts |
| Supersedes the previous logging decision. | counts | question, whole |
| Supersedes ADRs 1 and 3. | counts | question, whole |
| Supersedes ADR-0099. (no such record) | counts | question, whole |
| Superseded in part by ADR-0003. | counts | question, whole |
| Superseded, see ADR-0003. | counts | question, whole (3 too) |
| Supersedes X. (record 2 is "Proposed") | counts | not accepted yet |
| Supersedes X. (page status of record 2 is `superseded`) | question, whole | question, whole |
| Supersedes X. (and record 3 says "Supersedes ADR-0002.") | question, whole | no longer counts |
| Builds on X. It supersedes that record. | counts (a limit, section 5) | counts |

| Record 1 says about itself | Record 1 |
|---|---|
| Point 2 ends with "Superseded by ADR-0002 (2026-05-01)." and record 2 says nothing | question about 2 |
| The same, and record 2 says "Supersedes decision 2 of X." | 2 no longer counts, nothing is asked |
| "Decision" has no list and ends with "Superseded by ADR-0002." | question, whole |
| Point 2 is "Revoked keys are refused at once." | counts |

The three real records of DocKitty (0045, 0064, 0095) are a test of their own: decisions 1, 2 and 3 of 0045 wait, 4, 5 and 6 are offered, 0064 waits as a whole, 0095 counts.
