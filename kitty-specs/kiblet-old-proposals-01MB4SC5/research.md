# Research

| ID | Question | Decision | Why, and what else was looked at |
|---|---|---|---|
| R-1 | How is a proposal found without reading its text? | A small table with one row for each version | In `version` the project and all that follows stands behind the texts, so reading it reads up to 40,000 characters. New columns there would stand behind them too, and the row must never change |
| R-2 | How are the approved ones found without passing the closed ones? | A table of the approved ones by project | An index over all versions for all projects would still be passed row by row, so the time of a reply would grow with closed proposals of others |
| R-2a | Where are their texts read? | In the same table, as a copy, by number | Measured with 200 approved versions and `-Xmx256m`: 4.8 ms for a quiet database, 17 to 22 ms beside the rejected or waiting texts of others when they are read from `version`; 0.6 to 0.9 ms from the copy. A larger cache of SQLite saved 1 to 3 ms |
| R-2b | And the texts of the waiting ones? | The same copy in `waiting_version` | `propose_rule` reads the own waiting ones for the room and for a repeat. Read from `version`, 60 of them made it 7 ms slower beside the long texts of others, and only 1 to 3 ms with 5 of them. A narrow index over the identifiers did not help: the time goes into reading the rows. The copy goes with the row when the version no longer waits |
| R-3 | And the waiting ones? | A table that rows leave | They cannot be found in tables that only grow without passing the closed ones. The table is a copy; the truth stays in `effect` |
| R-4 | Who writes the last two? | Triggers of the database | Code in Java would have to do it at five places. The upgrade fills them with one statement each |
| R-5 | How is a repeat found? | A digest over what `sameRule` compares, made by the core and compared again by it | Texts cannot be in an index. An exception request is found in the same way today, with the same kind of digest: the core may not use `java.security`. Two texts with the same digest can be made on purpose. That gives a project no more than another word in its proposal does: only its own closed ones are looked up, and the core compares the content |
| R-6 | Is the digest of a new version needed? | No | A new version is compared with the versions of its rule, which are loaded anyway: about 200 at most, unless the owner adds more |
| R-7 | Can `get_proposals` be cut by the store? | No, by the core | Only the core knows what a public project sees. The store gives as many more as there are own approved ones |
