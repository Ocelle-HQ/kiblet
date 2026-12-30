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

**A usable file** has 1 to 1,000 characters and at most 50 parts, no part that is empty, `.` or `..`, no `\`, `*`, `?` or `{`, no `~` at its beginning, no letter and colon at its beginning, no colon before a digit and no `#L` before a digit (`A.java:42`, `A.java:42-50` and `A.java#L42` name a line, and a pattern for `*.java` would miss them), no white space, line end, comma or semicolon (it can be several files in one entry, and Kiblet cannot tell; a file that has one in its name gives a notice and every rule, never a rule less), no character that nobody sees, and no character that the core refuses in a path. One `/` at its end is allowed and says that it is a folder. `*`, `?` and `{` are refused because an agent that sends them means a pattern, and comparing two patterns could hide a rule. `~/a`, `C:/a` and `/a` are places on a computer, not in the repository.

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

Rule 7 is looked at first, on the pattern as written. A pattern with a comma that is not between `{` and `}` matches every file, because some tools join patterns with commas. If the patterns of one rule have together more than 4,000 characters, the rule matches every file.

1. `**` as a whole part stands for any number of parts, also none. `*` inside a part stands for any characters of that part. A part that holds `**` and more counts as `**`, also if rule 6 fits it.
2. A pattern with one part matches at any depth: `*.java` is `**/*.java`.
3. A pattern that matches a folder matches everything below it.
4. A file that ends in `/`, or whose last part has no `.` after its first character, can be a folder. It also matches if something below it could: `src/api/**` matches `src/`.
5. `A` to `Z` equal `a` to `z`.
6. A part of the pattern with `?`, `[`, `]`, `{`, `}`, `(`, `)`, a character outside ASCII, or white space at its beginning or end matches any one part of the file, because tools read these differently, and letters like `ü` can be written in two ways.
7. This part and everything after it count as `**` if the part has `|`, `\` or `!`; or an empty choice (`{,` `,,` `,}`); or a `{` or `(` that is not closed in it, or a `}` or `)` that was not opened in it. Such a pattern can go over a `/`, or say the opposite.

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
| `**` | `a` | yes | 1 |
| `src/**.java` | `src/a/B.java` | yes | 1 |
| `**/*.ts,**/*.tsx` | `src/a.ts` | yes | comma |
| `src/*.{ts,tsx},lib/*.js` | `lib/a.js` | yes | comma |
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
| `src/api /**` | `src/api/x.ts` | yes | 6 |
| `app/(tabs)/_layout.tsx` | `app/lib/y.py` | no | 6 |
| `packages/{a,b}/src/*.ts` | `docs/x.ts` | no | 6 |
| `src\main\*.java` | `src/main/A.java` | yes | 7 |
| `src\main/A.java` | `src/main/A.java` | yes | 7 |
| `!**/*.test.ts` | `a.js` | yes | 7 |
| `@(a/b\|c)/x.ts` | `c/x.ts` | yes | 7 |
| `{a,{b}/c,d}/x.txt` | `a/x.txt` | yes | 7 |
| `{src/a,lib/b}/c.txt` | `lib/b/c.txt` | yes | 7 |
| `lib/{a/b,c}/d.txt` | `src/c/d.txt` | no | 7 |

The work for one pattern and one file grows with the product of their lengths, never faster. A pattern is given up as soon as no part of it can match any more. A test takes the worst that section 1 and the 4,000 characters allow, and one more of each (NFR-005); in `verify` it fails only above ten seconds.

Known and accepted: `*.{ts,tsx}` and `*.[ch]`, patterns with one part, match every file; and a file without a dot counts as a folder. Both give more rules, never fewer. A folder with a dot in its name, such as `conf.d`, is known as one only by a `/` at its end; the description of `files` says so.
