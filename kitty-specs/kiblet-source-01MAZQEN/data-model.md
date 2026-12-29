# Data model

## In the core

| Type | Holds |
|---|---|
| `SourceKey` | name, address, branch, folder, project or none (all). This is the source; a change of one part is another source |
| `Source` | a `SourceKey`, may public projects see it, form of links. From the settings, never stored |
| `Page` | file, revision, the text of the whole file. Title, `doc_status`, sections and decisions are read from the text whenever they are needed. A stored text that today's rules cannot read has its number as title and differs from every other |
| `Point` | the whole record, or the number of a decision |
| `Cause` | why a point does not simply count: a kind, the other record if there is one, the sentence if there is one |
| `Standing` | a `Point`, how it stands, its reasons, and in an entry with a report: `given`, agents have it |
| `Report` | `NEW`, `CHANGED` or `NO_LONGER_COUNTS`, and what differs: title, page status, sections by name, decisions by number, standing of decisions |
| `Noticed` | one entry about one record: page, standings, a report or none, a `QuestionId` or none |
| `FileFault` | `NO_FIELDS`, `BROKEN_FIELDS` (also no `kind`, or a field twice), `SECTIONS` ("Status" or "Decision" missing or twice), `NO_NUMBER`, `UNKNOWN_DOC_STATUS`, `NOT_UTF8`, `TOO_LARGE`, `SYMBOLIC_LINK`, `BAD_NAME`, `NUMBER_TWICE` |
| `EntryId`, `QuestionId` | random UUIDs from outside the core |

How a point stands: `COUNTS`, `NOT_ACCEPTED_YET`, `NO_LONGER_COUNTS`, `WAITS`, `LEFT_OUT`. The standings have the whole record first, then each decision. What holds for the whole record holds for each decision.

Kinds of reason: `REPLACED` (by the first two rows of contract 3.5), `HAD_REPLACED` (contract 3.8), `ASKED` (another record's sentence that is not clear), `STATUSES` (they disagree), `ITSELF` (the record's own sentence), `NO_FILE` (gone, broken, or a number that two files have), `MANY` (more than 20 reasons; its sentence gives their number and a fingerprint).

**One entry per change of a record.** A reading works out how each record stands now. One `Noticed` is added if a report is due, or if file, text, standings (without `given`) or question differ from the newest entry. Report and question are parts of the entry, so they cannot be stored without what Kiblet remembers.

**Reasons go on.** The reasons come from the files. To them come, from the newest entry:
- `REPLACED` or `HAD_REPLACED` by record N, if N does not replace the point now: `HAD_REPLACED` by N. So it stays at every later reading, also after an answer, until N replaces the point again.
- `ASKED` by record N, unless N is there and both its statuses say accepted: the same reason, unchanged.
- `MANY`, unless this reading gives a `MANY`: the same reason, unchanged, because nobody can tell any more which record it came from.

The limit of 20 holds for the sum too.

If the decision is no longer in the text, the reason goes to the whole record.

If a decision was `REPLACED` in the newest entry and its words of then now stand under another number, that one gets `HAD_REPLACED` by the same record.

**While no file gives the number**, or its file is broken: if a point counted or waited, one entry is added. It keeps the last page and all reasons, adds `NO_FILE` to the whole record, and names the question that it had before. Each point that counted or waited now waits, and the question shows `NO_FILE` and, unless the question before it has an answer, the reasons kept from it: a yes is about all of them. It also says that a yes gives agents again what was last reported, or that a yes gives them nothing, and if the kept text is another one, that this is not that text; then the question carries that last report too, with its text (`SourceView.Question.yesGives`). The question before is not answered by this and comes back with the file. As long as it stays so, a reading adds nothing, and the entry of an answer keeps all this too. When the file is back, the reading goes on from what this entry kept, without `NO_FILE`; so an answer given before still holds.

| Question | Rule |
|---|---|
| How does a point stand? | The record's own statuses say not accepted or ended: that. Else `REPLACED`: no longer counts. Else any other reason: waits, or what the answer says. Else: counts |
| Is a question open? | a point waits |
| Is it the same question? | same points, same reasons without `REPLACED`, same two statuses, same text of these points (for the whole record: of "Decision") as in the newest entry. If that one says `NO_FILE` and the file is back: as in what it kept, and the question is the one it had before. Then it keeps its `QuestionId` and its answer. Otherwise it is a new one |
| What does a yes do? | the points in question count. If there is no file: those that counted in the last report count, the others are left out. Words are not compared while there is no file, so the last report waits again with its own words, and nothing is offered that nobody was asked about. If such a yes leaves out a decision that agents were told waits, that is reported at once if the words are the same, otherwise when the file is back |
| Does a report wait for a project? | it is the last one of the record; the decisions that count now are those that counted in it (otherwise it is held); no mark of this project or the owner; its source is configured and visible |

In a record with numbered decisions, "counts", "given" and "ended" below are about the decisions only. If the list is new since the last report, what was given and what counted there holds for each of its decisions.

**Which report.** *Given* are the points that agents have by the last report. A given point has *ended* if it no longer counts, is not accepted or is left out. A given decision that is no longer in the text has ended if the whole record counts; otherwise it stands as the whole record does. If it waits after a report, the line of the whole record has `given`: in a record with a list, that means decisions given before that are no longer in the text.

| Now | Report |
|---|---|
| something counts, nothing was given | `NEW` |
| something counts, and the words, or the decisions that count, differ from the last report, or a given point has ended | `CHANGED` |
| nothing counts, something was given, and every given point has ended | `NO_LONGER_COUNTS` |
| nothing counts, and some given points have ended, others wait | `CHANGED` |
| anything else | none |

After a report, given is what counts now, and what was given before and waits now.

**State of a source.** The core gives the times. `readSince` stays while the revision is the same, `failingSince` while the source fails, whatever the reason. A state with a failure keeps revision, `readSince` and messages. A state is added when one of its parts changes.

## Two texts that the core writes and reads

A sentence in a reason is kept up to 1,000 characters. If it is longer, the cut is marked, and its length and a fingerprint of the whole follow (128 bits, `UUID.nameUUIDFromBytes`), so that a changed sentence is still another reason. Otherwise one long sentence that names many records would be stored many times.

A store keeps them as they are. The first line names the form. Words are only added and never change their meaning; every form ever used has a fixed example as a test.

`standings` of an entry (`StandingsText`):

```
standings 1
whole COUNTS
decision 1 WAITS given
  ASKED 64 Reverses decision 1 of ADR-0045 and the default in its decision 2.
decision 4 COUNTS given
differs section Context
differs decision 1
differs title
differs page-status
differs standing 4
earlier-question 5f0c...
```

A line with two spaces in front is a reason of the point above it: kind, number of the other record or `-`, sentence. The sentence is the rest of the line; in the normal form it has no line break. `earlier-question` stands only beside `NO_FILE`.

`messages` of a state: `messages 1`, then one line for each file, `TOO_LARGE docs/adr/0007-x.md`. A name has no control character, because the source port gives such a name in another form (`BAD_NAME`).

## In SQLite: layout `0002-sources.sql`

Four tables, all only added to, `STRICT`, each with the three triggers of the core's tables. `report_mark` is `WITHOUT ROWID`; the others have an `INTEGER PRIMARY KEY`, as `history` has, so SQLite gives the number and no hidden row number exists. The core's guard test is changed with them (plan, IC-05). No existing table changes.

| Table | Key | Columns |
|---|---|---|
| `source` | `seq INTEGER PRIMARY KEY`; unique over the five parts, `project` first | `project` (empty text: all), `name`, `address`, `branch`, `folder` |
| `source_state` | `seq INTEGER PRIMARY KEY` | `source` (its `seq`), `at`, `revision`, `read_since`, `failure`, `failing_since`, `messages` |
| `record_entry` | `seq INTEGER PRIMARY KEY`; unique `id` | `source`, `number`, `at`, `file`, `revision`, `text`, `standings`, `report` (null: none), `question` (null: none), `is_yes` and `answered_by` (null: made by a reading) |
| `report_mark` | `entry, project` (empty text: the owner) | `at`, `who`, `who_kind` |

Indexes: `record_entry (source, number, seq)`, the same once more for entries with a report only, `record_entry (source, seq, number, question, is_yes, answered_by, at)` for entries with a question only, `source_state (source, seq)`. A question of a project reads only sources with this project or none, and only marks of this project and the owner; so the time of a reply does not show what others have. An answer is the entry it makes: its question, `is_yes`, `answered_by` and `at`. The one who answers is always a person, so no kind is stored.

**Size.** One entry holds the text of one record, about 10 KB in DocKitty. Its 99 records with 122 later changes would be about 2 MB. A renamed source starts again and stores its records once more.

A source that changes everything at every reading can add up to 32 MiB each time. Nothing is ever deleted, so an operator who does not trust a source watches the size of the database.

**Not stored**: keys, the settings of a source beyond its key, the time of every look, and the copy of the repository. The copy lives in its own folder and can be deleted.
