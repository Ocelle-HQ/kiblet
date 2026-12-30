# Research

| ID | Question | Decision | Why, and what else was looked at |
|---|---|---|---|
| R-1 | Entries of the history, or beside it? | Beside it, as the marks of records | A new `Act` breaks every switch and changes the history that apps read; `history()` holds everything in memory. Requests and answers keep who and when in their own tables, for good |
| R-2 | How does the store know what was before a project became public? | Each row keeps the last number of the history | Times can be equal or go back. The entry that made a project public has a number already |
| R-3 | How is "the same" found without reading old texts? | A digest that the core makes | Comparing texts in the store would put the rule of FR-004 into each adapter. The digest is only compared inside one project |
| R-4 | Can the light list be read in the memory of 256 MB? | Yes, to be measured (NFR-002) | 10,000 answered requests with up to 1,200 characters are about 12 MB for one call of the owner; for a project a tenth |
| R-5 | Does the light list read long texts? | Not into Java | Rows below about 4 KB are read whole from disk, longer ones not. Either way a column that is not asked for never reaches Java. The long texts stay last |
| R-6 | Does the change of the OpenAPI file break an app? | No | New addresses and schemas only. No enum of an existing answer grows. `checkOpenApiChanges` fails on breaks |
| R-7 | How do we mark further lines of a value (issue 21)? | Two spaces | Quoting rules with `> ` would make them look like text of agents, which must not be followed. Removing line ends changes the text |
| R-9 | How many requests can wait for one case? | 3 | What is wrong is free text, so new words make a new request. One at a time would hold up a second break for days; without a cap one break could fill all 20 places |
| R-8 | Class names that end in `Exception` | Not used, except for ids (`ExceptionId`) | The quality gate takes them for Java exceptions |

No dependency is added.
