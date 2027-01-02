# Sources

A source is a folder with decision records on one branch of a git repository. Kiblet reads it again and again and notices when a record is new, changed or replaced. Where that is not clear, it asks a person instead of guessing. Nothing in a source ever changes a rule.

In its log you see what Kiblet noticed, as numbers. An agent sees the reports of its project over MCP: see [Connect an agent](agents.md#decision-records). An [app of the owner](approving-app.md#questions-about-records) shows the questions and the reports, and answers a question.

## Connect a repository

Put the source into a file `application.properties` in the folder where you start the server:

```properties
kiblet.sources[0].name=team
kiblet.sources[0].address=/home/kiblet/team
kiblet.sources[0].branch=main
kiblet.sources[0].folder=docs/adr
kiblet.sources[0].project=all
```

Start the server. It reads its settings only at the start, so if it runs already, stop it (Ctrl+C) and start it again. The log says what it read:

```
Source team: read revision 9f1c..., 1 reports, 0 questions
```

A report is a record that waits for an agent. A question waits for a person. Both numbers count only what is new at this reading. After that, a line comes only when something is different. Kiblet looks again 5 minutes after each reading (the setting `every`), so a new commit can take that long.

## Settings

A second source is `kiblet.sources[1]`, and so on.

| Setting | What it is | If you leave it out |
|---|---|---|
| `kiblet.sources[0].name` | A name of 1 to 63 characters: a-z, 0-9 and hyphens, with a letter or digit first and last. Each name once. | needed |
| `kiblet.sources[0].address` | `https://host/path`, or the full path of a repository on this computer. No user, key, `?` or `#` in it. | needed |
| `kiblet.sources[0].branch` | The branch to read. Kiblet reads no other branch and no pull request. | needed |
| `kiblet.sources[0].folder` | The folder in the repository, with `/`. `.` is the whole repository. | needed |
| `kiblet.sources[0].project` | The project that gets the reports, or `all`. It may not exist yet; [Who may use Kiblet](access.md#sign-in-make-a-project-and-a-key) shows how to make one. | needed |
| `kiblet.sources[0].public-projects` | `true`: public projects get the reports too. This also holds for older ones. | `false` |
| `kiblet.sources[0].key` | The key that reads the repository. Only with `https`. | no key |
| `kiblet.sources[0].key-file` | A file with the key, instead of `key`. It is read at every reading, so a new key needs no restart. | no file |
| `kiblet.sources[0].links` | The form of a link to a file, with `{revision}` and `{file}`, for example `https://git.example.org/team/blob/{revision}/{file}`. | For `github.com` its own form. Otherwise the link is address, revision and file. |
| `kiblet.sources[0].every` | The time between two readings, at least `1m`. After `TOO_MUCH` or `TOO_SLOW` it is at least one hour. Write a unit: `s`, `m`, `h` or `d`. | `5m` |
| `kiblet.source-copies` | The folder for Kiblet's copies of repositories over HTTPS. | `kiblet-sources` |
| `kiblet.source-fetch.size` | The most that one fetch may bring. | `200MB` |
| `kiblet.source-fetch.time` | The longest time of one reading. | `5m` |

Environment variables work too, for example `KIBLET_SOURCES_0_NAME`, `KIBLET_SOURCES_0_KEY_FILE` and `KIBLET_SOURCECOPIES`. Set each setting in one spelling only: `KIBLET_SOURCES_0_KEY_FILE` cannot replace a `key-file` from a file, because Kiblet sees the same setting under two spellings and does not start. The same holds for `public-projects`.

With `public-projects`, agents of public projects can see the address of the source in the link of a record, so a path on your server or the name of a host, unless you set `links`.

**A change of name, address, branch, folder or project makes a new source.** It starts empty and reports every record again. A no still holds for it in most cases, but not after a change of the project ([more](#which-sources-share-answers)). What was noticed for the old one is no longer shown. It is not counted as removed, and it comes back if you set the old values again. In the owner's [overview](approving-app.md#the-overview) a source that only gets another name keeps its records. After any other of these changes, an old record is still shown there as the origin of the rules that were made from it.

## Keys and the branch

- Use a key that can only read this one repository. Kiblet sends it to the host in your address and nowhere else, as the password of the user `x-access-token`.
- Better use `key-file` than `key`. A key on the command line can be seen by others on the computer.
- Never start the server with `-Djavax.net.debug`: Java then prints the key.
- Kiblet does not check who may read the file with the key. Let only its own account read it: `chmod 600`. A name without a full path counts from the folder where you start the server.
- **Protect the branch.** Whoever can write to it can tell Kiblet that a decision no longer counts. Kiblet cannot see whether the branch is protected.

## A record

A record is a `.md` file in the folder or below it, like this one, say `0001-logs.md`:

```markdown
---
title: "ADR-0001: Logs"
doc_status: active
kind: ADR
---

## Status

Accepted.

## Decision

1. Logs are plain text.
2. Logs are kept for 30 days.
```

- The fields stand between two lines `---` at the start. Kiblet reads `title`, `doc_status` and `kind`, each on one line. A file with another `kind` is left alone. A file without these fields, or without `kind`, gets a message.
- The number is at the start of the title, as in `ADR-0012: ...`. A draft may have none.
- There is exactly one section `## Status` and one `## Decision`.
- A decision is a point of the one numbered list in "Decision". Without such a list, the whole section is one decision. So is a list of more than 500 points, and one whose numbers neither count on (1, 2, 3) nor are all the same (1, 1, 1).
- Never number a list anew, and never take a point out. Kiblet knows a decision by its number. A list with a gap, such as 1, 3, 4, has no numbers, so a sentence that replaces "decision 3" of it makes a question about the whole record. If you number a list anew all the same, look at the older record yourself.
- Only files that end in `.md` are read, not `.MD`.

Kiblet compares the title, `doc_status`, the headings and the text. It does not report a change of line breaks, spaces, emphasis, comments, the marks of lists and tables, or other fields.

### How a record stands

`doc_status` and the first word under "Status" must agree:

| `doc_status` | Counts | Not accepted yet | No longer counts |
|---|---|---|---|
| `active` | Accepted | Proposed | |
| `durable` | Accepted | | |
| `draft` | | Proposed, Draft | |
| `superseded` | | | Superseded by |
| `deprecated` | | | Superseded by, Deprecated, Rejected, Withdrawn |

A sentence under "Status" that begins with "Superseded by", "Deprecated", "Rejected" or "Withdrawn" goes before the first word. "Proposed" or "Draft" first and a later sentence that begins with "Accepted" is a question. Every other pair is one too.

## When a record replaces another

Kiblet replaces on its own only for these two exact sentences under "Status" of the newer record:

```
Supersedes [ADR-0001](0001-logs.md).
Supersedes decision 2 of [ADR-0001](0001-logs.md).
```

The second may name several decisions: "decisions 1 and 3 of". "Supercedes" and "Replaces" work too. Name the older record by its number, such as `ADR-0001`, or by a relative link to its file without `#`, whose text is only the number, the title or the file name. **Put these sentences last in the "Status" section**, and accept the newer record in both statuses. A newer record `0002-logs.md` would have this "Status" section:

```markdown
## Status

Accepted.

Supersedes [ADR-0001](0001-logs.md).
```

## The rules that come from a record

An agent can name the report that a rule [comes from](agents.md#decision-records). Kiblet then keeps with that version of the rule which record it was. A record is known by its place (the address, branch and folder of the source, and its `project` setting) and its number.

| What happens | What the rule keeps |
|---|---|
| The file changes, or its record is approved again | the same record |
| You say no to the record | the same record. The rule stays as it is, and no agent gets text of the record by it |
| The source gets another name | the same record |
| You take the source out of the settings | the same record |
| The address, branch, folder or `project` changes | the old record. The files are new records, without a rule |
| The record gets another number | the old number. It is a new record |
| Two sources read the same place, for the same project | one record |
| You restore a backup | the same record |

## When Kiblet asks a person

- The two statuses do not agree. One exception: a record with "Superseded by" that is still `active` is not asked about if the newer record replaces it exactly. It simply no longer counts.
- A record says in other words that it replaces, withdraws, reverses, revokes, repeals or obsoletes something, or that something is superseded, deprecated or rejected.
- A record says this about itself: under "Status", in a decision, in its title, in a heading `##` or in the text above the first of them.
- A decision begins with text that is struck out.
- A record that counted is gone or cannot be read, or two files have its number.
- A record that had replaced another one is gone, broken, no longer accepted, or no longer says so. The older one does not count again by itself.
- A record has more than 20 reasons.
- You left out the same text before, here or in a source whose [answers also count here](#which-sources-share-answers), and it would count again ([more](#after-a-no)).

Some harmless sentences under "Status" ask too, for example "We rejected XML", "The script is replaced by a task" or "Superseded by: none".

The question about a missing file also shows the reasons that were still open before. One deleted file can open two questions: its own, and one about a record that says it replaces the deleted one. After a yes to a missing file, a decision that was said to wait is said to be left out only when the file is back.

After a yes, the project gets the reasons with their sentences: also a sentence of another record of the same source, and one that is no longer in the files, because Kiblet keeps a reason until it ends. That you left the text out before is not among them. If a record ever got a no, [some sentences are not shown](#after-a-no). Public projects get them too if the source is open to public projects.

While a file is gone and a person has said that its record still counts, a new record that says it replaces it makes a question about the new record only. The old one is judged again when its file is back.

### After a no

From the first no about a record, agents get of it only what counts, also in a report that waited already. This also holds for the reports about the same number in every other source [where this no counts too](#which-sources-share-answers): they, too, show only what counts, even if you refused another text there.

| What counts | What agents get |
|---|---|
| nothing | its number, how it stands, the file and the link; no title, no text and no reasons |
| some decisions of its list | also the words of those decisions, without the marks of lists, tables and emphasis, but no title and no other text |
| all of it, for example after a later yes | its title and its whole text |

In reasons, the project then no longer gets these sentences:

- In the report of another record: every sentence of the record that got the no, in this source or in one whose answers count here, also if that record counts now. The kind of the reason and the number stay.
- In its own report: its own sentences. They come back when all of the record counts and the report shows its newest text. Until then only the kind of the reason stays, and if nothing counts, no reason at all.

You still see the whole text. The file stays in the repository, and an agent that can read it there can open it. A no does not take back what an agent has read before, for example while the question about one decision waited.

**A text that you left out counts again only after a yes.** When nothing else keeps it from counting any more, for example because its status is repaired, the other record is changed or its missing file is back, Kiblet asks: "You left out this text, or a sentence in it, before." Until you answer, agents get nothing of it. The last answer holds: after a yes Kiblet does not ask about the same text again, and after a no it stays left out.

**There is one question for each record and each source,** and no way to answer several at once. If you repair 40 records that you left out, you get 40 questions. To avoid that, first [withdraw them in their files](#to-make-a-no-last).

*The same text*: a decision has no sentence that "Decision" did not have when you said no, and at least one of those that you left out. Link targets and lines of code belong to it. These do not matter:

- the order, a repeated sentence, the mark at the end of a sentence, and the number of a decision
- emphasis, strike-through, and backticks around words
- these HTML tags, with or without attributes: `abbr`, `b`, `big`, `blockquote`, `br`, `center`, `cite`, `code`, `del`, `dfn`, `div`, `em`, `font`, `h1` to `h6`, `i`, `ins`, `kbd`, `mark`, `p`, `q`, `s`, `samp`, `small`, `span`, `strike`, `strong`, `sub`, `sup`, `tt`, `u`, `var`, `wbr`
- whether a sign is written as itself, as its number (`&#38;`, `&#x26;`), or as one of these names: `&amp;`, `&apos;`, `&emsp;`, `&ensp;`, `&gt;`, `&hellip;`, `&ldquo;`, `&lsquo;`, `&lt;`, `&mdash;`, `&nbsp;`, `&ndash;`, `&quot;`, `&rdquo;`, `&rsquo;`, `&shy;`, `&thinsp;`, `&zwj;`, `&zwnj;`
- the marks of lists, tables and quotations, the box of a task, and the language name of a code block (inside a quotation, that name does matter)

Any other tag or name makes a new text, and so does a number with more than ten signs from `&` to `;`.

So a list that is numbered anew, a decision that lost a sentence, and two that were joined are still found. Two joined ones are found if both stood there at the same no. A text that counted before you refused a change of it can come back without a question.

Strike-through can turn the meaning: "We may ~~not~~ paint". So Kiblet finds a refused text with and without it, but a yes to a text with struck-out words ends only a no to exactly that form.

**To change your mind after a no,** change a word of the decision in the file. That makes a new text, and Kiblet treats it as one: it counts, or there is a new question. Kiblet itself has no way to take back an answer.

These ways stay open. The text then counts without a question:

| What happens | What you can do |
|---|---|
| A word of the text is changed, or a sentence is added to a decision. To Kiblet this is a new text. | Withdraw the record in the file, see below. |
| You said yes to a longer text with the refused one in it, and later the rest is removed. Your yes was about these sentences too. | Say no to the longer text, or withdraw the record. |
| The record gets another number. To Kiblet it is then a new record. | The same. |
| You left out the whole record, and later its list changes. What stood beside the list already is then not kept back. | Take that text out of the file, or withdraw the record. |
| Two decisions are joined that you left out at different times. | Withdraw the record in the file, see below. |
| A decision has no sentence that can be read, only a comment or a link without a text. | The same. |
| Marks of strike-through do not belong together, as in `<del></del x>not</del>` or `zebras ~~ ~~not~~`. Kiblet can then take the wrong words as struck out. So a yes to the text with struck-out words can also count for the text without them, or the other way round. | Write each mark with its partner, or withdraw the record. |
| The `project` of the source is changed, or a source with another `project` setting, such as `all`, reads the same files. A question there would tell one project something about another. | The same, before you change the setting or add the source. |
| A sentence moves out of the decisions: beside the list, or into another section. It counts as other text of the record. | The same, or take the sentence out of the file. |
| A source that is open to public projects gets another address, branch or folder. Kiblet does not know whether the old one was closed to them. | Set `public-projects` to `false` and restart, change the source, answer the questions, and open it again. If there is no question about a record that you left out, for example because it is deprecated now, withdraw it in the file. |
| Two sources in the settings read other branches or folders of one repository. They do not share answers. | Answer in both, or withdraw the record. |
| Another source, or a database from an older Kiblet, already gives agents the text. They keep it until the next commit of that source or the next start. | Restart the server, or make a commit. |
| Kiblet can no longer read the old text, because a newer version of Kiblet reads records in another way. | Withdraw the record in the file. |

#### To make a no last

To make a no to a whole record last in every case, say it in the file too: write "Withdrawn." under "Status" and set `doc_status` to `deprecated`.

A rule that an agent makes from such a text still needs the owner's yes.

### Which sources share answers

A no or a yes can also count in another source, for the record with the same number. Both need the same `project` setting. Then it depends on the settings of today:

| The other source | Its answers count in a source with `public-projects: false` | Its answers count in a source with `public-projects: true` |
|---|---|---|
| is in the settings and has the same address, branch and folder | yes | only if it has `true` too |
| is in the settings and differs in one of these | no | no |
| is no longer in the settings, and had the same address, branch and folder | yes | yes |
| is no longer in the settings, and differed in one of these | yes | no |

So a closed source that you rename or move keeps its answers, and a public project notices nothing of a source in the settings that is closed to it. This has three consequences:

- If you remove a source from the settings, its answers count from then on for the closed sources with the same `project` setting that stay, also if it was about something else.
- Two sources in the settings that read other branches or folders of one repository do not share answers.
- If you remove a closed source and an open one reads the same address, branch and folder, the answers of the closed one count there too. So a public project can notice that you left out a text. It can read that text in the files anyway.

After a no, the reports of the other source show at once only what counts there, and sentences of that record are left out of reasons. Whether the text itself still counts there, Kiblet decides only after the next commit on its branch, or after a restart of the server: not when it looks again after a few minutes and finds nothing new.

A later yes in the other source ends only the reason that the text was left out before. If you also said no here, for example because the two statuses did not agree, that no can stay until the text or the reason changes.

## What Kiblet does not notice

- A replacement said over two sentences ("Builds on ADR-1. It supersedes that record."), outside "Status" of the newer record, or in other words ("no longer in force", "Retired by ADR-2"). Kiblet knows English words only.
- What a record says about itself in any other section, such as "Status history", and "rejected" in its title or a heading.
- "Proposed in May, accepted in June." in one sentence is read as proposed: the record is only watched. Write "Accepted." first.
- A replaced record that gets another number is reported again as new.
- In "Decision", a replacement after the name of another record ("Refines ADR-3; superseded by ADR-2"), or after other words than usual ("Update of 1 May: withdrawn", "Status: superseded", "is hereby repealed").
- In "Status", "It supersedes" with a record named like "record 1", "ADR No. 1" or "0001-r.md", and signs written as HTML codes inside a word.
- The second of two statements that a comma joins ("Superseded by ADR-3, ADR-1 withdrawn").
- A replacement with HTML tags between its words.
- Letters of another alphabet that look like Latin ones can hide a word from Kiblet.
- Text that a browser does not show, in `<script>`, `<style>`, `<? ... ?>` or `<!X ...>`, is read like any other text.
- A sentence that names decisions by number and also touches something that it does not number. The question shows the sentence.

## The log

| Line | When |
|---|---|
| `Source <name>: read revision <r>, <n> reports, <m> questions` | Something new was stored. |
| `Source <name>: cannot be read: <reason>, ...` | Once, when a failure begins, and once when its reason changes. If it lasts when the server starts again, once more. |
| `Source <name>: can be read again` | Once, when it is over. |
| `Source <name>: file <path>: <what is wrong>` | Once for each new fault of a file, at most 20 such lines at one reading. |
| `Source <name>: <n> more files have a message` | After the 20 lines. |
| `Source <name>: the project <id> does not exist yet` | Once at each start. The source is read all the same. |
| `Source <name>: the result of a reading cannot be stored: ...` | The store fails. Kiblet tries again. See [Running Kiblet](operating.md). |

If the server is stopped after it has stored a result and before it has written the line, that line is missing. Nothing is lost.

While a source cannot be read, nothing that is known of it changes, and the other sources are read as usual.

| Reason | What it means |
|---|---|
| `NOT_REACHED` | The host or the repository is not there, its certificate is not trusted, or the account of Kiblet may not read the repository on this computer. |
| `REFUSED` | The host wants a key, or does not accept yours. |
| `MOVED` | The host sends Kiblet elsewhere, which it does not follow. Set the new address. |
| `NO_BRANCH`, `NO_FOLDER` | Check the branch and the folder. |
| `TOO_MUCH` | The repository or the folder is over a limit, or needs more memory than Java has, see below. Kiblet tries again after one hour, or after `every` if that is longer, and at each start. |
| `TOO_SLOW` | The reading took longer than `kiblet.source-fetch.time`. Kiblet tries again as after `TOO_MUCH`. |
| `OTHER` | Anything else. With `KeyFileNotReadable` in the line, the file of `key-file` is not there or cannot be read. |

## Limits

- Kiblet deletes nothing that it has noticed. If you do not trust a source, watch the size of the database.
- Over HTTPS, no proxy is used, not even one that is set for Java.
- Repositories with SHA-256 are not read. Another repository that is linked in is not read. A symbolic link is not followed.
- A folder may hold 2,000 `.md` files of 256 KiB each and 32 MiB together. A larger file gets a message. More files, more text, or a path over 4,096 bytes stop the whole reading.
- Over HTTPS one fetch may bring 1,000,000 objects (files, folders and commits), none larger than 100 MB. This counts for the whole repository, also outside the folder.
- A reading needs memory of Java (the heap, by default a quarter of the memory of the computer). Small folders do not matter: four with 1.6 MB each passed with 64 MB. A folder with 2,000 files and about 30 MB passed with 256 MB, also when every file had changed. Four of them at once passed the first time with 512 MB. But then nobody else was connected: with 166 agents at the same moment, one such folder filled 255 of 256 MB. Kiblet leaves half of the heap to the readings when it has a source, and the other half to connections. So leave room, and give it 1 GB for one full folder (`java -Xmx1g -jar kiblet-server.jar`) and 2 GB for four.
- With too little memory, a reading ends with `TOO_MUCH`, or it takes minutes while other requests wait. If many visitors connect at the same time, and seldom without them, the server itself can run out of memory. Then it ends with a message, and systemd or Docker starts it again if you set it up as in [Access](access.md#first-start).
- At the start and after each commit on the branch, Kiblet compares all records with what it knows, and other requests wait. With 100 records that took under a second, with a full folder in which everything had changed 20 seconds on a busy machine. There is no fixed upper limit. The worst case is that you once left out all records of a full folder, several times, and all are repaired in one commit: Kiblet then goes through all that was ever said about each. On our computer, with 256 MB for Java and 2,000 records of 15 KB, this took 13 seconds with 5 old answers for each, and 31 seconds with 20; a slower computer needs more. The time grows in a straight line with the answers, and those from other sources [that count here](#which-sources-share-answers) are added. Two starts are slow too. The first one after a source got a new name took 8 seconds, with 2,000 records that had 5 old answers each, all of which Kiblet asked about. One with eight sources that read the same folder of 500 records, with one old answer each, took 3 seconds. If you stop the server meanwhile, nothing of it is stored, and the next start does it again.
- A repository on this computer is only read: Kiblet sees what is committed. If files in it are pipes, or it is on a network folder that does not answer, its reading can hang for ever. Kiblet reads up to four sources at a time, so up to three such sources stop no other. While a source hangs or a large folder is compared, the server takes up to nine seconds to stop. `docker stop` ends it by force after ten, so on a slow computer give it more time, for example `docker stop -t 30`.
- While git packs such a repository, one reading may fail, and the next is right.

## The folder for copies

It belongs to Kiblet alone. Put it on a drive that keeps the rights of files, so that only the account of Kiblet can read the copies. One server uses it at a time. The copy of one source can grow to three times `kiblet.source-fetch.size`, so 600 MB if you leave that out, before Kiblet makes it anew. It needs no backup, and you may delete it while the server is off. The copy of a source that you remove from the settings is deleted at the next start.

## When the server does not start

A wrong setting ends the start with one message. It names the setting and what is wrong, never the value, because a key may stand in it. A source is named by its number, `kiblet.sources[0]`, or by its name, `Source team`. Fix the setting and start again.

A YAML file with a mistake ends it too: the message gives the number of the line, never its text.
