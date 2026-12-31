# Research

All on the driver of Kiblet (SQLite 3.55.0), Java 25, one computer with four processors, made-up words with a natural spread.

## R-1 Form of the index

Bytes for each text, one insert (median), a question of 30 words:

| Texts | plain table | FTS5 whole words | FTS5 `trigram` |
|---|---|---|---|
| 10,000 of 240 characters | 562 B, 0.14 ms, 10 ms | 131 B, 0.05 ms, 16 ms | 843 B, 0.10 ms, 6 ms |
| 3,000 of 9,000 | 13.9 KB, 3.6 ms, 23 ms | 1.5 KB, 0.6 ms, 18 ms | 22 KB, 1.3 ms, 15 ms |
| 300 of 40,000 | 44 KB, 6.2 ms, 7 ms | 7.9 KB, 2.3 ms, 5 ms | 85 KB, 3.8 ms, 6 ms |

20 made-up rules with search words, 23 questions in Dutch and English: whole words with their beginning found the wanted rule first 21 times and among the first three 23 times, with 47 lines in all; `trigram` 22 and 23 times, with 267 lines; exact words only 17 and 19 times. **Decision**: whole words with their beginning.

## R-2 The chosen form with its audiences

`fts5(words, content='', contentless_delete=1, detail=none, tokenize="ascii tokenchars '+#_-'")`, two or three audiences for each text, each insert committed with a write-ahead log:

| Texts | fill | bytes for each | one insert: median, slowest | 1, 30, 50 words |
|---|---|---|---|---|
| 3,000 of 9,000, given to all | 5.8 s | 7.2 KB | 1.1 ms, 23 ms | 0.4, 23, 37 ms |
| 3,750 of 20,000, not Latin, 30 projects, waiting | 15 s | 10.9 KB | 3.1 ms, 33 ms | 0.1, 3, 5 ms |
| 3,750 of 40,000, the same, two names for each word | 17.5 s | 15 KB | | |
| 10,000 of 240, given to all | 0.7 s | 470 B | 0.2 ms, 4 ms | 0.1, 23, 34 ms |

- `contentless_delete` does not go with `columnsize=0`; with the default it works.
- `unicode61` splits at every letter that its table does not know. `ascii` splits only at ASCII characters that are not named.
- `"y__lijst" *` finds beginnings. A bound on `rowid` does not help there: FTS5 first reads all rows of the beginning. 50 such words with no hit took 1 ms, and 110 to 170 ms with 3,750 older rows. So what counts only since an entry has a name of its own.
- FTS5 writes its words at the commit, so a file that may not grow failed there, and Kiblet then gives the store up. `SAVEPOINT search; RELEASE search` after the rows makes it write at that place; a `SELECT` does not. A disk that is really full still failed at the commit, as on `main`.
- Inserting a row number that is there adds up the words without an error. Deleting one that is not there does nothing. A rollback and `kill -9` leave the index as the other tables.
- Deleting by number takes the words out of `fts5vocab(…, 'instance')`. `quick_check` also checks the index. The shadow tables are `search_data`, `search_idx`, `search_docsize`, `search_config`; none is strict.

## R-3 The measure for "may look alike"

18 new proposals with search words against the 20 rules, 13 of them with a rule that they repeat in other words:

| Measure | own rules (with their search words) | rules of others (text alone) |
|---|---|---|
| share of the weight at least 0.1 | 13 found, 7 others listed | 12 found, 3 others |
| at least two words | 13 found, 7 others | 12 found, 2 others |
| at least three | 13 found, 4 others | 11 found, 1 other |

**Decision**: at least two words. A share grows weaker with each search word that is sent, so it would punish who sends many. The bound of a third of the best keeps the tail out when there are many rules.
