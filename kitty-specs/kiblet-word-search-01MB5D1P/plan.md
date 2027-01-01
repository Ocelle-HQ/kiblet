# Implementation Plan: Kiblet word search: find rules by words, and show rules that may look alike

**Branch**: `feat/kiblet-word-search` | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-word-search-01MB5D1P/spec.md`

**Basis**: `main` at `c6a1f40`. Work happens on `feat/kiblet-word-search` and goes into `main` by one pull request.

## Summary

The core turns a text into words and ranks what a store found by them. A store finds rules by one word at a time, only among what the asker may see. SQLite does it with one full-text table in which every word carries the name of the one it is for, so no question touches the words of another. `propose_rule` takes search words and lists what may look alike; the owner gets one new address.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new; FTS5 is in the SQLite driver 3.55.0.0
**Storage**: SQLite, one new layout file `0005-search.sql`; the storage port grows ([contracts/search.md](contracts/search.md))
**Testing**: JUnit, shared store tests, random histories, twins, a killed process, a database made by `main`
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: NFR-001 to NFR-003
**Constraints**: 256 MB; `verify` grows by at most 30 seconds
**Scale/Scope**: one owner, 30 full projects, some thousand rules

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts | the list is advice in marked lines; `get_rules` is not touched | pass |
| Core free of Spring, storage, I/O | PD-1 is plain Java | pass |
| Projects apart, nothing revealed | PD-3, PD-4, PD-5 | pass |
| Test first, one shared suite for a port, 90 percent, CI budget | PD-10 | pass |
| Public repository | made-up rules only | pass |

## Decisions

- **PD-1 Words and ranking are in the core**, in a package `core.search`: `Words` (a text gives its words), `Question` (a text gives at most 50 words to ask, each with how it may match) and `Ranking` (what was found gives an order). Every store uses them, so all find the same. Another kind of search ignores them: the port takes the plain text. They take texts, not rules, so issue 29 can use them.
- **PD-2 Whole words with their beginning, not `trigram`** (R-1). A trigram index is 11 to 15 times as large for long rules, finds no word of two letters, and lists six times as many wrong rules. What it can and this cannot, `kop` in `standaardkop`, is out of scope.
- **PD-3 The audience is part of the word.** A word is stored as `o_word` for the owner, `a_<project>_word` for the project that proposed it and, if it was public then, also `b_<project>_<since>_word` with the entry that had made it public, `y_<project>_word` or `y__word` for private projects that are given it, `p_<project>_word` or `p__word` for public ones. A question of a project asks only for its own names. No score of FTS5 is used: it counts over all rows.
- **PD-4 Three rows for a version**, with numbers that follow from its entry: what the owner and the proposing project find (stored with the proposal, never removed), what private projects find (from the yes until it is no longer in force), what public projects find (from the permission until then). Whether a project is public, and since when, only decides which names it asks for. So nothing has to be rewritten when it changes. The rows change in the transaction of the act.
- **PD-5 The measure.** A word weighs `1 / (1 + ln n)`, with `n` the number of rules in which the asker finds it. A rule scores the sum over the words found in any of its versions that the asker can find; each word once. For an agent a rule is listed if it shares two of the counted words, or the only one if the question has one (words that are found nowhere count too), and scores at least a third of the best of those that share enough words; the rule of the proposal itself is left out before all of this, because it would set the best score and count in every `n`; small words ("the", "een", never "not", "no", "niet", "geen") count only if there is no other. Equal scores: rules in force first, then those that wait, then the rest, each as the asker sees the state; then what was stored last. All of it comes from what the asker may see. In the owner's search small words weigh much less if there is another word.
- **PD-6 Search words** are a list beside the content, in `Act.Proposed` and in `Version`, not in `Content`: so digest, comparison, room and what an agent gets stay as they are. `VisibleVersion` has none. SQLite keeps them in a guarded table of their own.
- **PD-7 `propose_rule`** gets one argument, `search_words`, and its answer a last part with the list. The desk gives both in one record, read in the transaction of the proposal, after storing. The question is the search words, one on each line, then the text; a repeat asks nothing. The desk joins what the store gives with `approved()` before it takes the state, as for `get_proposals`.
- **PD-8 The owner** gets `GET /owner/search?words=&after=&limit=`. An item is `{rule, versions}` with bodies of `Version`. The port gives all rule identifiers, best first; only the rules of the page are read. The place of a page is the position in the list. The size of a page counts the search words, and all versions of a hit.
- **PD-9 The upgrade** is one transaction, as layout 4: the file makes the tables, one step in Java fills the index, one version at a time. FTS5 keeps new words in memory until the end of the transaction; every act and each part of the upgrade makes it write them before that (contract), so the index fails where the other tables fail. A disk that is really full can still fail at the commit, as `docs/operating.md` says. The same step makes a thrown-away index again. No command for it.
- **PD-11 Measurements** are one run by hand with a program that is not committed. `main` makes data A and B; each run has a fresh copy. On `main` nothing sends search words. After each proposal of the full project the owner says no, outside the timing. The time of `verify` is that of CI, this pull request against `main`.
- **PD-10 Tests.**
  - *Core*: words (accents, apostrophes, `C++`, scripts without spaces, broken surrogates), endings, the cap of 50 with the search words first, ranking; 200 made-up rules with at least 20 questions (SC-003).
  - *Shared*: right rule among the first ten; what each state change does to what each kind of project finds; search words of others; hidden yes; old own proposals of a project that became public; two stores that differ only in what is hidden. `Parts` asks both new questions at the end of a random history and for the texts of the step. It checks what every kind of search must keep: each hit is a rule and a version that the asker may see, each once, never the one left out, at most so many. Exact lists, with their order, are compared only between the two stores of this repository, at each step of a random history. `BrokenStores` shows that the tests can fail: a store that gives a hidden rule, one that counts over all rules, one that finds by search words of others, one that keeps an entry after a replacement, a withdrawal or the end of a permission, one that forgets that the project became public, one in which a hidden yes changes a place, one that counts hidden rules in `n`, one that takes the best score from a hidden hit, one that cuts before it leaves out what is hidden, one that finds by the source. The fixture has more than ten rules that may be seen, two whose order turns on `n`, and one just above a third of the best, so that each of these moves something. Words that stand only in a source or in the part of a link find nothing for a project. A shared story goes private, public, private, public, with words of each time. A long proposal with 20 search words still lists a rule that shares five words. The search words come back from every method of `OwnerView` that gives a version.
  - *SQLite*: after a random history the words in the index are those of an index made again; killed in a proposal, a yes and the upgrade; a full disk in an act with words, after which the store still answers, and in the upgrade; a question of a public project takes as long with 3,000 proposals from before it became public as without (the test records the words that the store binds and sums their rows in `fts5vocab(…, 'row')`; the same with `a_P_w` and a bound on the number must fail); a database of `main`; a restored backup; the guard names the five tables of the index, and a normal table in their place fails.
  - *Server*: twins with hidden words, a permission that comes and goes, a project that becomes public; every special text through both doors; the opposite is never called the same; the limit of `ToolListTest` as it is. The line of a hidden yes is compared with `get_proposals`.

## Existing tests that change

| Test | Change | Why its guarantee stays |
|---|---|---|
| `HistoryGuardTest` | names the tables of the index, one act more | all other tables are still checked; a test plants a normal table |
| `LayoutTest`, `UpgradeTest` | layout 5 | the old databases stay, one of layout 4 is added |
| `ProposalsCrashTest` | upgrades to layout 4 only | the same assertions; layout 5 has its own |
| `AllowedTest` | one method of `OwnerDesk` that only reads | the list stays complete |
| `StoreContract`, `Parts`, `RandomHistories`, `Model`, `BrokenStores` | new questions, search words in some steps | nothing is taken out |
| tests that implement the views or call `proposeRule` with a limit | new methods, the new record | the same assertions |
| `agents/tools.json` | the new argument | the limit stays; the reviewer reads the text |
| `CoreArchitectureTest` | allows `java.text.Normalizer` and its `Form`, nothing else of `java.text` | the bad examples stay refused |
| `ValuesTest`, `KibletTest` | `SEARCH_WORDS` after `LINKS`; a hidden character in a search word | the lists stay complete |
| `OldProposalsTest` | `alike` joins the questions that it watches | it still shows what each call reads |
| `AdapterJar` | its source text implements the new methods; the compiler does not say so | the same assertions |
| `Twins`, `TwinsTest` | pairs for the list | the old pairs stay |

## Risks

| Risk | Answer |
|---|---|
| A row of the index is forgotten at an act | compared with an index made again, after each random history |
| A letter that SQLite does not know splits a word, so that its rest has no audience | the tokenizer `ascii` splits only at ASCII characters, and the core gives none of those |
| FTS5 now and then merges its parts, so one proposal takes longer (33 ms at most in the probe) | as on `main`, a reply can take longer if others stored much; the comment of `ProjectDesk` says so |
| A question of 50 words over 3,000 long rules | 37 ms in the probe, below 10 percent of the call |

## Implementation Concern Map

- **IC-01 Words**: `core.search` and its tests, plain Java. Depends on nothing. Nothing uses it yet.
- **IC-02 Storage**: search words in the act and the version, port, both stores and the example, shared tests, layout 5, `docs/adapters.md`. Depends on IC-01. No door uses it yet.
- **IC-03 Core and server**: limits of search words, both desks, `propose_rule`, the owner's address, OpenAPI, twins, `docs/agents.md`, `docs/approving-app.md`. Depends on IC-02.
- **IC-04 Numbers**: measured before and after, `docs/operating.md`, also its sentences that are no longer true. Depends on IC-03.
