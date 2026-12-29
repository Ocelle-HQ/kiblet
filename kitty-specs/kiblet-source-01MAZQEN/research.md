# Research

Tried on 29 December 2026 on Linux with Temurin 25.0.5. "Local" is a small HTTP server on the same computer that serves a test repository.

## Git: library or program

| | JGit 8.0.0.202612020050-r | The program `git` |
|---|---|---|
| What the operator installs | nothing | git in every place where Kiblet runs, also in a container image: about 22 MB and its own libraries |
| Limits on size | bytes are counted while they arrive; also per object | none for a whole fetch, only a limit on speed or time from outside |
| The key | set by our own code on each request to the one host; JGit never sees it | through a helper program, the environment or a settings argument |
| Settings from outside | switched off in one class | system, user and repository settings and many environment variables must each be switched off |
| Options and addresses | no command line; other kinds of address must be refused by us (R-6) | the same, and in addition values that start with `-` |
| Errors | Java exceptions | text to be read, and to be cleaned of addresses |
| Tests | server and client in the same process, no network | needs git where the tests run |
| Hostile data | is read in the server's process, so each limit is ours to write | is read in a process that can be limited and stopped from outside |
| Cost | 3.5 MB and three small libraries; knows fewer new features of git | |

**Chosen: JGit.** One jar stays one jar, and size and key are under our control. Reason to change later: SSH addresses, or a host that JGit cannot talk to. Then a second adapter goes behind the same port.

| id | Question | Result |
|---|---|---|
| R-1 | Does it work with a real host? | DocKitty, last revision only, two runs: 6.2 s and 10.9 MB, 2.0 s and 10.1 MB (this one with a filter for files above 256 KiB); a second fetch into the same copy 0.6 s and 28 KB. Asking only for the newest revision: 0.2 s, once 1.0 s |
| R-2 | Does the key leak? | Wrong key, no key: "Authentication is required", the key is in no message and no trace |
| R-3 | Does the size limit stop a fetch? | Yes, and no file of it is left |
| R-4 | Does it follow a redirect? | Not with our own connection: refused before a request goes to the other host |
| R-5 | What if nothing arrives any more? | With 20 s for one read it ended after 40 s, because JGit tries once more. So one limit of our own must span all connections of a fetch |
| R-6 | Which addresses does JGit open? | Also `ext::sh -c ...`, `ssh://` and `git://`. So only HTTPS and a local folder are let through, before JGit sees the text |
| R-7 | Rewritten history, source gone, local folder | Read again as it is now; clear error, copy kept; works |
| R-8 | Killed during a fetch, 6 moments | The next fetch worked each time. Weak: most kills came before the transfer. The tests of this mission kill at known steps |
| R-9 | A small pack with a huge object | A folder object of 48 MB packed small ended a JVM of 48 MB with `OutOfMemoryError`. With JGit's limit for one object set on the pack reader the fetch was refused with a clear message. So this limit is set too |
| R-10 | JGit's own settings files | A reader of settings that holds nothing works if it also overrides saving; without that a background thread throws |
| R-11 | Can large files be filtered out by the host? | Only if it allows that. Otherwise JGit ends the whole fetch: "filter requires server to advertise that capability", for a local repository and over HTTP. The filter saved 0.8 of 10.9 MB. So no filter is used; the size of a file is read before its text |
| R-12 | What does a killed fetch leave? | With `refs/kiblet/head.lock` left behind, the next fetch ends without an error and the old revision stays. With `shallow.lock` every fetch fails. After deleting the copy both work |
| R-13 | Is a local repository only read? | JGit wrote and deleted probe files in its `objects/`, also when only reading. With the time resolution given by `NoSettings`: no write (seen with strace) |
| R-14 | Packed answers | JGit unpacks after our count: 2 MiB became 247 MiB of branch list and `OutOfMemoryError`. With `identity` asked for and everything else refused, the count is right |
| R-15 | A tree of 2.5 KB with 10^9 paths | stopped after 1,000,000 entries in about 4 s; 5,000 levels stopped at 50 |
| R-16 | Does Spring's start report show a wrong setting's value? | Yes, for an unknown name, a number left out and a wrong form, also for a plain map when `kiblet.sources` itself has a value. Not when the values are read as a map and Spring's exception is replaced by our own |
| R-17 | What ends a reading that hangs or works too long? | Tried through real fetches over HTTPS: hang at connect, no answer to the TLS greeting, slow headers, slow bodies, endless progress lines. An interrupt ended each within 10 ms if the fetch ran on a virtual thread; on a platform thread none had ended after 12 s. A pack of 16 KB with 300 deltas, each about 94 MiB unpacked, went on after the interrupt; a progress monitor whose `update` throws ended it within 0.4 s, `isCancelled` did not |
| R-18 | Does a server of plain files pass by the limits? | Yes: JGit falls back to git's old protocol, reads objects one by one without the pack reader, and took one of 120 MiB. With only the two addresses of the present protocol allowed it ends after the first answer |
| R-19 | Does the JDK log the key? | Yes: at debug, `sun.net.www.protocol.http.HttpURLConnection` writes all request headers, also with Spring Boot's log. A fixed level for `sun.net` helps until someone sets a nearer name. A filter on that logger held at every level |
| R-20 | Is memory limited? | Not fully. A pack of 1.4 KB with 12 levels of deltas, each result under the limit for one object, ended a fetch with `OutOfMemoryError` at 1 GiB. A plain chain does not do it: each level needs a second delta, so that JGit keeps the level above. JGit has no limit for that. The host itself can send such a pack, not only somebody who may write to the source. Other ways: much progress text (up to 627 MB until the time limit), and in a local source one large object, which has no limit there (a delta to a file of 600 MiB took 610 MB). Up to four sources are read at once, so it adds up. The reading fails and the next ones work; the rest of the server is at risk, but did not fail in the trial. One way is closed: a pack whose header claims more than 1,000,000 objects is refused before JGit makes room for them (214 million claimed objects took 831 MB) |

## The rules of reading

The prototype follows [contracts/reading.md](contracts/reading.md). On all 99 numbered records of DocKitty at `fc51234`: 74 clean, 3 in part, 13 as a whole with a person, 9 not accepted yet, 0 refused. All examples of the contract give the result written there. The 223 earlier states of the folder were read without a failure; only double numbers were refused, in five of them.

No YAML library: three fields of plain text are needed. A full parser brings aliases, tags and very large documents, and the core may have no library. No Markdown library for the same reason; needed are headings, one level of lists, code blocks and comments. A form that the small reader does not understand gives a message or a question, never a guess.

## Supply chain

| Library | Version | Licence | Checked |
|---|---|---|---|
| `org.eclipse.jgit:org.eclipse.jgit` | 8.0.0.202612020050-r | EDL-1.0 (BSD) | Maven Central, newest release, 27 days old; needs Java 25. No open entry at osv.dev; the three known ones are fixed in older versions |
| `com.googlecode.javaewah:JavaEWAH` | 1.2.3 | Apache-2.0 | comes with JGit; no entry |
| `commons-codec:commons-codec` | 1.19.0 or as Spring Boot's list says | Apache-2.0 | comes with JGit; no entry |
| `org.slf4j:slf4j-api` | as Spring Boot's list says | MIT | is in the server already |

None runs code when it is installed. Lock files fix the versions, as in the base. If 8.0.0 makes trouble, 7.8.1.202611041320-r passed the same trials except R-9, which was not run with it.

## Challenged

| Point | Result |
|---|---|
| A new major version of JGit | accepted: 27 days old, same trials pass, the older line is the way back |
| The library reads hostile data in the server's process | changed: size of a fetch, of one object, of one file and of all text, the walk through the tree, and time are limited (R-3, R-5, R-9, R-14, R-15, R-17, R-18). Memory is not limited fully (R-20): accepted, because only someone who may write to the source can do it, and the reading fails without storing anything. Nothing is ever written out as files, so its known faults with links do not apply |
