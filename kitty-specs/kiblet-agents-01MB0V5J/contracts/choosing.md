# Contract: which rules an agent gets

This is core code, without knowledge of MCP. Every row of the tables is a test.

## 1. What an agent names

`Work(List<String> kinds, List<String> files)`, both as sent. Each list is judged as a whole:

| The list | Counts as | The answer says |
|---|---|---|
| empty or not sent | not named | nothing |
| more than 50 kinds, or 200 files | not named | the limit |
| holds a kind that is not on the project's list, also one with a wrong form | not named | which ones, and the project's list |
| holds a file that is not usable | not named | which ones, and the form of a file |
| anything else | named | nothing |

**A usable file** has 1 to 1,000 characters and at most 50 parts, no part that is empty, `.`, `..` or `...`, no character that the core refuses in a path, and none of these:

| Not in a usable file | Because |
|---|---|
| `\`, `*`, `?`, `{`, a part `...` | It means a pattern, and comparing two patterns could hide a rule. |
| `~` at its beginning, `:` or its wide form (`C:/a`, `file:a`, an address) | It is a place on a computer or elsewhere, not in the repository. That `/a` is one shows as an empty part. |
| `:`; `#`, `#L` or `#l` before a digit; `#` after a `.` in its last part; a line number in `( )` or `[ ]` at its end | It names a place in a file: `A.java:foo`, `A.java#L42`, `guide.md#limits`, `A.java(42)`, `A.java[L42]`. |
| white space, a line end, `,`, `;`, `:`, their wide forms and `、`, `\|` | It can be several files in one entry. |
| `<`, `>`, `"`, a curly double quote or a backtick anywhere; `'` or a curly one at its beginning or end; `@` at its beginning; `( )` or `[ ]` around all of it, with a `/` or `.` in it | It stands around or before a file. |
| a character that nobody sees | It can stand at the end of a name. |

A pattern for `*.java` would miss such an entry without a word, and Kiblet cannot tell it from a file with this name. So a file that really has one of these in its name (`src/a:b.java`, `src/#42`) gives a notice and every rule, never a rule less. Names that frameworks use stay usable: `app/(group)/[id]/page.tsx`, `packages/@scope/x.ts`, `(group)/page.tsx`, `C#/A.cs`. One `/` at the end is allowed and says that it is a folder.

The answer shows the first three entries that cannot be used, unknown kinds too, up to 200 characters of each, and how many there are.

## 2. Which rules

`kinds` says yes if the rule names no kind that decides against it, and `files` likewise:

- **kinds**: the agent named none; or one is equal; or the rule names one that is not on the project's list.
- **files**: the agent named none; or one matches one pattern of the rule.

| The rule names | It is given when |
|---|---|
| neither | always |
| kinds only | kinds |
| paths only | files |
| both | kinds **or** files (BD-1) |

Judged at one moment: the project's kinds and the rules come from one question to the store. The filter runs after it, outside the store's lock.

## 3. How a pattern matches a file

Both are split at `/`. The pattern can hold everything that the core accepts in a path of a rule; Kiblet never refuses or changes one because of matching. In doubt it matches.

First the pattern is looked at as written. It matches every file if it can mean something else than one path, for the same reasons and by the same signs as in section 1, also when they are in brackets. Only these differ:

- `\`, `*`, `?` and `{` are what patterns are made of.
- A comma between `{` and `}` is a choice.
- Brackets at the end, such as `[0-9]`, or around all of it are read by rules 6 and 7.

So `My Docs/**` and `@(a|b)/x.ts` give more rules, never fewer. `|` was part of rule 7 before, and then hid `lib/**` in `src/**|lib/**`. If the patterns of one rule have together more than 4,000 characters, the rule matches every file.

1. `**` as a whole part stands for any number of parts, also none. `*` inside a part stands for any characters of that part. A part that holds `**` and more counts as `**`, also if rule 6 fits it.
2. A pattern with one part matches at any depth: `*.java` is `**/*.java`.
3. A pattern that matches a folder matches everything below it.
4. A file that ends in `/`, or whose last part has no `.` after its first character, can be a folder. It also matches if something below it could: `src/api/**` matches `src/`.
5. `A` to `Z` equal `a` to `z`.
6. A part of the pattern with `?`, `[`, `]`, `{`, `}`, `(`, `)`, or a character outside ASCII matches any one part of the file, because tools read these differently, and letters like `ü` can be written in two ways.
7. This part and everything after it count as `**` if the part has `\` or `!`; or an empty choice (`{,` `,,` `,}`); or a `{` or `(` that is not closed in it, or a `}` or `)` that was not opened in it. Such a pattern can go over a `/`, or say the opposite.

| Pattern | File | Matches | Rule |
|---|---|---|---|
| `src/**` | `src/a/B.java` | yes | 1 |
| `src/**` | `src2/A.java` | no | 1 |
| `src/*.java` | `src/A.java` | yes | 1 |
| `src/*.java` | `src/a/C.java` | no | 1 |
| `docs/**/x.md` | `docs/x.md` | yes | 1 |
| `a/**/b/**/c.txt` | `a/x/b/y/z/c.txt` | yes | 1 |
| `a/**/b/**/c.txt` | `a/x/y/c.txt` | no | 1 |
| `a*b.txt` | `axxbyb.txt` | yes | 1 |
| `a*.c` | `a.c` | yes | 1 |
| `**` | `a` | yes | 1 |
| `src/**.java` | `src/a/B.java` | yes | 1 |
| `**/*.ts,**/*.tsx` | `src/a.ts` | yes | comma |
| `src/*.{ts,tsx},lib/*.js` | `lib/a.js` | yes | comma |
| `src/** lib/**` | `lib/a.c` | yes | several |
| `src/*.java`, line end, `src/*.kt` | `src/a.kt` | yes | several |
| `src/**;lib/**` | `lib/a.c` | yes | several |
| `My Docs/**` | `src/a.c` | yes | several |
| `src/api /**` | `lib/x.ts` | yes | several |
| `src/**\|lib/**` | `lib/a.c` | yes | several |
| `src/**:lib/**` | `lib/a.c` | yes | several |
| `@(a/b\|c)/x.ts` | `c/x.ts` | yes | several |
| `"src/**"` | `src/a.c` | yes | around |
| `` `src/**` `` | `src/a.c` | yes | around |
| `'src/**'` | `src/a.c` | yes | around |
| `@src/**` | `src/a.c` | yes | around |
| `file:src/**` | `src/a.c` | yes | around |
| `src/A.java#L42` | `src/A.java` | yes | place |
| `docs/guide.md#limits` | `docs/guide.md` | yes | place |
| `~/src/**` | `src/a.c` | yes | around |
| `<src/**>` | `src/a.c` | yes | around |
| `packages/@scope/**` | `packages/other/x.ts` | no | 1 |
| `app/(group)/**` | `lib/x.ts` | no | 6 |
| `app/[id]/**` | `lib/x.ts` | no | 6 |
| `src/...` | `lib/a.go` | yes | `...` |
| `src/a.../x.go` | `lib/a.go` | no | `...` |
| `{src,**}/x.ts` | `a/b/x.ts` | yes | 1 |
| `.github/**` | `.github/workflows/ci.yml` | yes | 1 |
| `*.java` | `a/b/C.java` | yes | 2 |
| `*.java` | `a/b/C.kt` | no | 2 |
| `README.md` | `docs/README.md` | yes | 2 |
| `**/*.java` | `C.java` | yes | 1 |
| `src` | `src/a/B.java` | yes | 2, 3 |
| `src/main` | `src/main/a.txt` | yes | 3 |
| `src/main` | `src/main.txt` | no | 3 |
| `src/a` | `src/ab/C.java` | no | 3 |
| `src/*` | `src/a/B.java` | yes | 3 |
| `src/api/**` | `src/` | yes | 4 |
| `src/api/**` | `src` | yes | 4 |
| `src/api/**` | `docs/` | no | 4 |
| `.github/workflows/*.yml` | `.github` | yes | 4 |
| `src/*.java` | `src/Makefile` | no | 4 |
| `Makefile` | `Makefile` | yes | 2 |
| `SRC/App.java` | `src/app.java` | yes | 5 |
| `src/*.{js,ts}` | `src/a.ts` | yes | 6 |
| `src/*.{js,ts}` | `docs/a.ts` | no | 6 |
| `app/[id]/page.tsx` | `app/[id]/page.tsx` | yes | 6 |
| `{src,lib}/**` | `lib/a.c` | yes | 6 |
| `docs/über.md` | `docs/x.md` | yes | 6 |
| `app/(tabs)/_layout.tsx` | `app/lib/y.py` | no | 6 |
| `packages/{a,b}/src/*.ts` | `docs/x.ts` | no | 6 |
| `src\main\*.java` | `src/main/A.java` | yes | 7 |
| `src\main/A.java` | `src/main/A.java` | yes | 7 |
| `!**/*.test.ts` | `a.js` | yes | 7 |
| `{a,{b}/c,d}/x.txt` | `a/x.txt` | yes | 7 |
| `{src/a,lib/b}/c.txt` | `lib/b/c.txt` | yes | 7 |
| `lib/{a/b,c}/d.txt` | `src/c/d.txt` | no | 7 |

The work for one pattern and one file grows with the product of their lengths, never faster. A pattern is given up as soon as no part of it can match any more. A test takes the worst that section 1 and the 4,000 characters allow, and one more of each (NFR-005); in `verify` it fails only above ten seconds.

Known and accepted: `*.{ts,tsx}` and `*.[ch]`, patterns with one part, match every file; and a file without a dot counts as a folder. Both give more rules, never fewer. A folder with a dot in its name, such as `conf.d`, is known as one only by a `/` at its end; the description of `files` says so.
