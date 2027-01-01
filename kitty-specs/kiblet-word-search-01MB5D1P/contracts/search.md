# Contract: words, the port, SQLite, the tool and the address

All that is not named here stays. *Own*, *given* and *became public* are as in `ProjectDesk` and `VisibleVersion`.

## Words (`core.search`, plain Java, public)

- **`Words.in(text)`** gives the different words of a text in their order. Compatibility form (NFKD), small letters without a locale; all marks (`Mn`, `Mc`, `Me`), apostrophes (`'`, `’`) and characters that Unicode calls default-ignorable (as `TextRules` knows them, such as a zero-width joiner) gone; then composed again (NFC), so that Korean has syllables. A word is a longest run of letters and digits, with the `+` and `#` that follow it directly if no letter or digit of the same run comes after them (a run ends where the script changes); elsewhere these two separate. So `don't` is `dont`, `C++` is `c++`, `foo:bar` is two words and `-x` is `x`. In scripts without spaces (ideographs, kana, Thai, Lao, Khmer, Burmese) each pair of neighbouring letters is a word, or the letter itself if it stands alone; such a word has itself as beginning. A letter of no script of its own, such as `ー`, stays in the run that it is in. A run ends where the script changes between one with and one without spaces, and all pairs of a run count, however long it is. Another run is cut after 64 `char`s, never inside a surrogate pair; the rest is dropped. No word has a space, `_` or another ASCII character that is not named here. Every other character separates, also a line separator and an unpaired surrogate.
- **`Question.of(text)`** gives the first 50 words to ask. Each has the word and, if it can have one, its beginning: the word without one of the usual endings (`ingen`, `ing`, `en`, `es`, `ed`, `s`, `e`, `n`; the first that fits and leaves at least four characters). A word of at least four characters (code points) from which no ending is cut is its own beginning, so `node` finds `nodes`. One with a digit, `+` or `#` loses no ending. One of three or less has no beginning, except in a script without spaces (above). Words with the same beginning are one word of the question: they count once in the 50, in the score and in the shared words. *Matches*: a stored word that is the word, or starts with the beginning. A question knows which of its words are small: a short fixed list of articles, prepositions and helping verbs in Dutch and English, never `not`, `no`, `never`, `always`, `niet`, `geen`, `nooit`, `altijd`.
- **`Ranking`** gets for each asked word what was found, each with a number that grows with the order of storing, and gives the order of PD-5: `all` for the owner (every word counts, everything found; small words weigh much less if there is another), `alike` for a project (small words are asked and count only if there is no other; a single character of a script without spaces is no beginning; at least two of the counted words, or the only one if there is only one; a word that is found nowhere is counted too; at least a third of the best score of those that share enough; at most so many).

## Port

| Method | Gives |
|---|---|
| `ProjectView.alike(String question, RuleId without, int most)` | rules, most alike first, at most so many, each once. The rule `without` counts for nothing, not in the order nor in what is left out. A given version is found by its text and reason; an own version also by its search words. A rule is found by all these versions together: a word counts once for it, whichever has it. Of each rule one version comes back: the given one, or else the newest own version that is for the asker or for all, whether it has the words or not. Nothing else makes a hit, and the order rests only on these versions and on when they were stored. For equal scores rules in force come first, then those that wait, then the rest, each as the asker sees the state; then the rule of which the last stored version that was found is the later one. |
| `OwnerView.find(String question)` | the identifiers of all rules found, best first, by text, reason and search words of every version |

- `Act.Proposed` and `Version` get a last part `searchWords`, a list; both keep a constructor without it, which means none. They come back as given, in their order. `VisibleVersion` has none.
- **Adapter**: an entry is stored in the same change as what it is about. What an adapter held before must be found too. The time for a project does not grow with what others have, nor with what it proposed before it became public. Another kind of search may stand behind both methods, as long as the promises above hold: the order is not promised, that it does not depend on what is hidden is.
- `docs/adapters.md` lists the two methods and the new part, and says that `core.search` does the work for who wants it.

## SQLite, layout 5

| Table | Row | Rules |
|---|---|---|
| `version_search_word` | one for each search word: version, position, word | strict, only added to, three triggers |
| `search` | FTS5, `content=''`, `contentless_delete=1`, `detail=none`, tokenizer `ascii` with `+#_-` | a copy; the guard of the tests names it and its four shadow tables |

Index `proposal_by_seq` on `proposal (seq, rule, reach)`.

Row numbers of `search`, with `seq` the entry of the version:

| Number | Words | Stored | Removed |
|---|---|---|---|
| `3 * seq` | text, reason and search words, each as `o_w`, if a project proposed it for itself or for all projects as `a_P_w`, and if that project was public then also as `b_P_S_w`; `S` is the entry that had made it public | with the proposal | never |
| `3 * seq + 1` | text and reason as `y_R_w`; `R` is the project it is for, empty for all | with the effect `IN_FORCE` | with every later effect |
| `3 * seq + 2` | the same as `p_R_w` | with the permission for public | with every later effect |

A project P asks, for each word, `a_P_w`, `y_P_w` and `y__w` if it is private, and `b_P_S_w`, `p_P_w` and `p__w` if it is public, with the `S` of now. No bound on the number. The owner asks `o_w`. A beginning is asked as `"…" *`. What was found is joined to its rule by `proposal_by_seq`; texts are read only for what is given. An identifier of a project has no `_`, so no two names overlap.

After its rows, each act (in `Transaction.run`) and the filling (in `Layout.upgrade`, once for each version) runs `SAVEPOINT search` and `RELEASE search`, so that FTS5 writes there and not at the commit. No row number is ever inserted twice.

`readVersions` gets the query for the search words as one more argument. No path of a project passes it, so `get_rules` runs no new statement. Every path of the owner does, also both uses of `copies` and the history, which rebuilds `Act.Proposed`.

One class, `SearchIndex`, writes, asks, fills and remakes. Filling takes `S` from `project_entry` as it was at that entry. Filling goes over the versions in the order of storing, one at a time, and gives exactly the rows that the acts would have given.

## Tool `propose_rule`

- Argument `search_words`, a list, not required. Description: *About ten words in Dutch and ten in English by which people may look for it, also ones not in the text.*
- Limits, checked in the core after `links` and before `ProposalTooLong`: White space around one is cut off and doubles are left out first; then at most 40 (`TooMany`), each at most 60 code points (`TooLong`), `BadCharacter`, `Blank`; the field is `SEARCH_WORDS`. The question for the list is the search words, one on each line, then the text; a repeat asks nothing.
- After the answer of today, if there is something: a head line that says that these may look alike, that word search also finds the opposite, that the list changes nothing about the proposal, that only the first 100 characters are shown and `get_rules` gives the approved rules whole, and to tell the person the agent works for if one seems to say the same or the opposite; the warning of `Quoted.FROM_PROPOSALS`; then each as a line of `get_proposals` without its source. The list never says that they are the same.
- `ProjectDesk.proposeRule` and `proposeVersion` with a `Limit` take the search words and give `Proposed(OwnProposal own, List<OwnProposal> alike)`. A repeat asks nothing and has an empty list, so each search counts in the limit of proposals of a key.

## Address `GET /owner/search`

- Query: `words`, at most 500 characters (code points), else `bad-request`; left out or without a word: an empty page. `after` and `limit` as in the other lists. The mark `after` belongs to these words.
- 200: a page of `{rule, versions}`. `versions`: those that wait or are in force, the newest first, or else the newest one, as `Version`. Signed-in owner only, as the other lists.
- `Version` gets `searchWords`, a list of texts; and `searchWordsHiddenCharacters`, true if one of them has characters that a screen normally does not show. `hiddenCharacters` stays as it is: a new value in it would break existing users (criterion 12).
- The order is best first. If rules change between two pages, one can come twice or not at all; the file says so.
