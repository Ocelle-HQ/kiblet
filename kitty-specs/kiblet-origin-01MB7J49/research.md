# Research

All on the driver of Kiblet (SQLite 3.55.0), Java 25, `-Xmx256m`, one computer with four processors, made-up data: 2,500 current rules of ten versions, 50,000 records with three entries each, each version with one record.

## R-1 Who counts

Time for all groups and the first 101 pairs of groups:

| Data | SQL alone: numbers, slowest | SQL alone: pairs, slowest | Java, one pass over both |
|---|---|---|---|
| 30 projects, ten kinds | below 240 ms | below 240 ms | 144 ms |
| 50 kinds for each version | 783 ms | 12 to 13 s | 303 ms |
| 20 contradictions for each version, 59,373 clashes | 1,099 ms | 2.7 s | 330 ms |
| 50 kinds for each rule that no other has, 125,000 kinds | not tried | not tried | 364 ms |

The Java pass reads the versions of each rule, the newest first, with state, kinds and links (100 to 300 ms), sorts the links by record (below 30 ms), then reads the contradictions of the current versions (40 to 220 ms). It held 6 to 11 MB. A first call took up to 375 ms. Not in these numbers: the held items, the texts of a page, and a later part of the pairs. With a naive start the last part took about 900 ms for the 125,000 kinds, so PD-5 seeks the key.

- Reading the contradictions from an index by the other rule looked at those of old versions too, and took 875 ms in place of 219. **Decision**: start at the current versions; no such index.
- **Decision**: count in the core, in Java. All stores then count the same, and a graph that is added later answers the same questions in its own way.

## R-2 How a report is found today

`record_done` reads every last report of the sources of the project with its text, then picks one. With 2,000 reports of 15 KB that is 30 MB, too much for each proposal. **Decision**: an index with the source first and the identifier second, only for entries with a report. A question with the sources that the project may list finds nothing in both cases, after the same work. The query names this index.

## R-3 What makes a record last

| Candidate | Breaks when |
|---|---|
| identifier of the report or the entry | the file changes |
| number of the row of the source | the source gets another name; differs between stores |
| place and number | the place changes, which the specification calls another record |

**Decision**: a name made from place and number.
