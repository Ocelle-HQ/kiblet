# Research

Made on 2027-01-02 in a cloud container with 4 processors, Java 25.0.5, the code of pull request 41 and the made-up data of issue 32 with 2,505 current rules, 26,000 versions, 50,000 records and 150,000 entries. The programs are not committed.

- **R-1 Data.** Databases of 398 to 484 MB in the forms `MILD`, `MANY_CLASHES`, `MANY_KINDS` and `ONE_RECORD`.
- **R-2 Filling and asking, `-Xmx256m`.** Three forms side by side (not `MANY_KINDS`): 9 to 12.7 seconds in all, of which 5 to 5.5 for the records. 27 to 43 MB on the disk with the write-ahead log. The process, without Kiblet, took 309 to 390 MB. Questions about one thing took 1 to 30 ms when warm; all 60,016 contradictions 100 to 180 ms; walking all 2,505 rules by steps 130 to 290 ms. A chain of 15 steps took 4 to 25 ms, so up to 1.6 ms for a step. Seven daemon threads.
- **R-3 Following.** 3,000 changes of one rule: 3.2 to 3.4 ms each, 49 ms at worst. The folder took 14.4 MB without the write-ahead log and up to 77 MB with it.
- **R-4 Another database.** The drafts of ten questions and seven changes gave equal answers on ArcadeDB 26.12.1 and Neo4j 2026.11.0, after three rounds of replacing. One of the ten had an empty answer on both, so it says little; IC-03 asks it again with a record that is used.
- **R-5 What the store pays.** With Python over SQLite 3.55.0 on all four forms: a whole part of 200 rules with 2,000 versions 15 to 65 ms, 13 parts in all; the changed rules after the newest position 2.4 ms from the table of effects (`MILD`); 500 entries of records with their items under 1 ms. With the store of pull request 41 in Java, `-Xmx256m`, `MANY_CLASHES`: one pass over all rules with their clashes, which `hanging` needs too, 438 ms for the first and 258 to 298 ms after it. Decision: no index, so no new layout.
- **R-6 Inside the server file.** ArcadeDB without GraalVM, packed into `kiblet-server.jar`, makes a database, answers and is deleted. All its threads are in the thread group of the thread that opened it, and an `OutOfMemoryError` thrown on that thread reached the group and not the handler that ends the server. It says that it cannot keep an interrupt from closing its files. The file grew from 47,971,372 to 75,801,084 bytes: 27.8 MB.
- **R-7 Without more libraries than that it does not run.** Leaving out the geographic ones fails with `NoClassDefFoundError` when a database is made. Only the GraalVM parts (JavaScript) can go.
- **R-8 Log.** By itself it writes `log/arcadedb.log` beside the working folder and lines to the console. With a logger set before its first use it writes neither.
- **R-9 Advisories.** None known on OSV for the engine 26.12.1, antlr4-runtime 4.13.2, gson 2.15.0, lz4-java 1.15.0, disruptor 1.2.21, lucene-core 10.6.0, jvector 4.0.2 and jts-core 1.20.0. Older engines have some. IC-03 asks for every library in the lock file, also the ones not named here.
- **R-10 Licences**, as their files at Maven Central say. All fit the EUPL-1.2. jts-core is taken under the EDL-1.0.

| Library | Licence | Licence or notice in the file |
|---|---|---|
| com.arcadedb:arcadedb-engine 26.12.1 | Apache-2.0 | none |
| org.agrona:agrona 1.20.0 | Apache-2.0 | none |
| org.antlr:antlr4-runtime 4.13.2 | BSD-3-Clause | none |
| org.apache.commons:commons-math3 3.6.1 | Apache-2.0 | both |
| com.conversantmedia:disruptor 1.2.21 | Apache-2.0 | none |
| com.google.errorprone:error_prone_annotations 2.50.0 | Apache-2.0 | none |
| com.google.code.gson:gson 2.15.0 | Apache-2.0 | none |
| org.locationtech.jts:jts-core 1.20.0 | EPL-2.0 or EDL-1.0 | none |
| io.github.jbellis:jvector 4.0.2 | Apache-2.0 | none |
| org.apache.lucene: analysis-common, core, facet, queries, queryparser, sandbox, spatial-extras, spatial3d 10.6.0 | Apache-2.0 | both |
| at.yawk.lz4:lz4-java 1.15.0 | Apache-2.0 | none |
| io.sgr:s2-geometry-library-java 1.0.0 | Apache-2.0 | none |
| org.locationtech.spatial4j:spatial4j 0.8 | Apache-2.0 | none |

  Where the file has none, IC-03 looks whether the project publishes a notice, and the guide carries the texts that the licences ask for.
- **R-11 The end of Java.** ArcadeDB adds a hook that closes open databases and waits up to 30 seconds. With a call held inside the database the process took 30,022 ms to end; with the database taken out of ArcadeDB's register before, 16 ms. That method is protected, so the adapter reaches it from a subclass of `DatabaseFactory`; a test holds it at a new version.
- **R-12 Memory of the whole server, a first look.** The server file on a database with the largest data; in the same process a throw-away filling of ArcadeDB from a copy, and one thread that asks a store on another copy for the connections by kind and the list of rules, without a pause. Largest resident size of the process, one run each:

| Data | Heap | Graph | MB |
|---|---|---|---|
| `MANY_CLASHES` | `-Xmx256m` | off | 321 |
| `MANY_CLASHES` | `-Xmx384m` | off | 310 |
| `MANY_CLASHES` | `-Xmx384m` | on | 538 |
| `MANY_KINDS` | `-Xmx384m` | on | 528 |
| `MANY_CLASHES` | `-Xmx384m`, all of it in use from the start | on | 644 |

  So 768 MB looks enough. It is not proof: no agents were connected, the filling was not ours, and nothing followed changes. T012 and T024 stay as they are.
- **Not measured yet**: memory with all connections busy, approvals while the graph fills, questions of the graph on a chain and a circle of 2,500 rules, a real lack of memory.
