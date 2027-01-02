# Build an approving app

Kiblet keeps the rules that coding agents must follow. **Agents** propose rules. One person, the **owner**, says yes or no. Your app is where the owner reads and answers. A screen that hides something makes the owner approve what they did not see.

You need two documents: [`openapi/owner.yaml`](../openapi/owner.yaml), which describes every address, and this one. A **rule** has numbered **versions**. The text of a version never changes. A version that waits for an answer is a **proposal**. A version that the owner said yes to is **approved**.

## The way for one proposal

The requests and answers below are from a real run, with made-up names. Secrets are cut short, and `…` stands for fields that are left out. Requests with content have `Content-Type: application/json`. All requests but the sign-in have `Authorization: Bearer <signIn>`.

**1. Sign in.** The secret works for 12 hours. Keep it safe, and keep it after its end: send it as `earlier` at the next sign-in.

```text
POST /owner/sign-ins
{"password":"made-up owner password","app":"Example approval app"}

201 {"id":"1d8e57b8-3f8f-4cd2-a6c6-a7acc405a2c2","signIn":"kiblet_signin_LI-0…",
     "end":"2026-12-30T18:55:01.676Z","passwordSetAt":"2026-12-30T06:50:06.851Z"}
```

**If your app is a web page or is built on a web view,** its requests have an `Origin` header. Then each gets 401 `refused`, also with the right password or sign-in, until the setting `kiblet.origins` of the server names that origin, for example `kiblet.origins=tauri://localhost` ([more](access.md#web-pages-as-apps)). Or send the requests from the native side of your app, without that header. A page opened from `file://` has the origin `null`, which cannot be named: it never works.

**2. List what waits.** The `priority` only orders: P0 comes before P2, also for agents. When `next` is not `null`, send it as `after` for the following page.

```text
GET /owner/proposals?project=example-api

200 {"items":[{"id":"c7617e4e-4d44-4125-947b-fac227988181",
     "rule":"c3036c00-93e3-4436-be0f-7a213970ce96","number":1,"state":"waiting",
     "text":"Return times in UTC.",…}],"next":null}
```

**3. Look at one.** Read it right before you show it: what a yes does can change.

```text
GET /owner/versions/c7617e4e-4d44-4125-947b-fac227988181

200 {"version":{"id":"c7617e4e-4d44-4125-947b-fac227988181",
       "rule":"c3036c00-93e3-4436-be0f-7a213970ce96","number":1,"state":"waiting",
       "text":"Return times in UTC.","reason":"Local times are ambiguous.","priority":"P2",
       "allProjects":false,"project":{"id":"example-api","name":"Example API","public":false},
       "appliesToPublicProject":false,"kinds":["code"],"paths":["src"],
       "source":"docs/style.md, line 12","links":[],
       "proposedBy":{"name":"Example agent (8ca9bec5-9b11-4693-922b-39a481a55167)","agent":true},
       "proposedAt":"2026-12-30T06:55:02.015Z","answer":null,"publicApproval":null,
       "hiddenCharacters":[],"searchWords":[],"searchWordsHiddenCharacters":false,"madeFrom":[]},
     "inForce":null,"differs":[],"ends":[],"others":[]}
```

**4. Say yes.** A yes needs a **fresh proof**: the owner types the password again, and that holds for 10 minutes. Remember the `end` of the proof: Kiblet does not tell you later whether one still counts. If you do not know it, or it has passed, ask for the password first. Never send the yes to find out, because it can approve before the second look. After the owner's click and the proof, **read step 3 again** and compare it with the screen: `version.state`, the project and whether it is public, `inForce`, `ends` and `others`. If one changed, show it again and ask again. Something can still change between this reading and the yes: a proposal that an agent makes just then in a rule that the yes ends is ended unseen. Send the yes with the identifier that is on the screen, no other. If the proof has ended all the same, you get this; then begin again with the password:

```text
PUT /owner/versions/c7617e4e-4d44-4125-947b-fac227988181/approval

403 {"type":"about:blank","title":"Forbidden","status":403,"code":"fresh-proof-needed"}
```

```text
POST /owner/proof
{"password":"made-up owner password"}

200 {"end":"2026-12-30T07:05:02.077Z"}
```

```text
PUT /owner/versions/c7617e4e-4d44-4125-947b-fac227988181/approval

200 {"version":{…,"state":"in-force",…,
     "answer":{"approved":true,"by":"Robin Example","at":"2026-12-30T06:55:02.388Z"},…},"public":[]}
```

A no is `PUT /owner/versions/{version}/rejection`; it needs no proof and cannot be undone. `POST /owner/rejections` with `{"versions":[…]}` rejects up to 100. Read the `rejected` and `problem` of each item, because one that fails does not stop the others. `PUT …/withdrawal` takes a version out of force.

## What must be on the screen before a yes

1. **What the yes ends**: `inForce` (the version of this rule that applies now) and each version in `ends` (versions of other rules). Find their text in `others`. `differs` names the fields that change. The yes also ends the proposals that wait in a rule that it replaces as a whole: they are in `others`, with `state` `waiting`, not in `ends`.
2. **The complete `text`** and `reason`, nothing shortened, and all `paths`, `kinds` and `priority`. `kinds` (of work) and `paths` (files) say when agents get the rule: one that names neither is always given, one that names both when the kinds **or** the files fit, and in doubt an agent gets it. A rule for all projects can name kinds that a project does not have. That project then gets it for **all** work, so compare `kinds` with those of each project (`GET /owner/projects`) and warn. A path can be a pattern such as `src/**`. One that is not clear, for example with a space, a colon or a comma outside `{ }` in it, fits every file ([more](agents.md#which-rules-an-agent-gets)).
3. **The project**, or that the rule is for all projects, and **who proposed it** (`proposedBy`; `agent: true` is an agent).
4. **`source` and `links`.** A link `replaces` or `contradicts`; with a `part`, only that part is meant and the other version stays. A replacement can name fewer `paths` or `kinds` than the rule it replaces, and nothing warns: show old and new side by side. A `replaces` link without `part` whose version in `others` is not `in-force` makes the yes fail with `not-in-force` (unless an approved version of this rule replaced that one before), and `ends` does not show it.
5. **`hiddenCharacters`.** It names the fields with characters that a screen normally does not show. An agent can hide data in them, and the yes would cover it. Warn, and show each one as a visible mark:
   - control characters (Unicode class Cc, not tab, LF or CR LF), U+2028, U+2029 and U+FFF9 to U+FFFB
   - the blank signs U+2800, U+13441, U+13442, U+16FE4 and U+1D159, and the hieroglyph controls U+13430 to U+1343F
   - the 66 noncharacters: U+FDD0 to U+FDEF and the last two code points of each plane, such as U+FFFE and U+FFFF
   - an unusual space (class Zs) next to a space or tab, and more than two spaces or tabs at the end of a line or of the text
   - characters with the property `Default_Ignorable_Code_Point`, such as joiners, direction marks and tag characters, except where they only belong to an emoji

   **An empty `hiddenCharacters` does not mean that a text is harmless.** It does not name the following, so mark them yourself:
   - such characters in names of projects or of who proposed, in titles in lists, in anything of a report (its `text` too), and in the `sentence` of a reason
   - long rows of spaces and tabs inside a line, and many empty lines in a row: show their number, so that nothing hides below them
   - a single unusual space, and a line end in `source` or in a path: agents see these fields as they are, so what follows a line end there can look like a rule of its own
   - right-to-left letters, which can change the order of what stands beside them: also keep the text direction of each field apart from the others
   - words that mix scripts, such as an English word with a Cyrillic letter, and private-use or unassigned characters
6. **`searchWords`**, all of them, and apart from the rule. An agent sent these words so that you find the rule by them. They are no part of the rule, and no agent gets them. But an agent can write anything there. `searchWordsHiddenCharacters` is `true` if one has characters that a screen normally does not show: warn, as at 5.
7. **That the project is public** (`project.public`, `appliesToPublicProject`), or, before a yes for public projects, the preview (below).

## Show text as text

Everything that an agent or a record wrote is data. Show it literally: never as HTML or Markdown, never as a clickable link made from the text. `<script>` and `[https://example.org](https://example.com)` come back exactly as they were written, and must look exactly like that. A `source` is a claim of whoever proposed the rule; Kiblet does not check it. Show it as text, with the host of any address in it clearly to be seen. Open only `https` addresses, and only after a click by the owner.

## Change a proposal, or write a rule

`PUT /owner/versions/{version}` stores a version that the owner wrote and approves it. Your app makes `{version}`: a new random UUID for each thing the owner saves. It needs a fresh proof. Send every field (see *Write* in the file). For a change send the `rule` of the proposal and, as `inForce`, the version in force that the owner saw (`null` if none). For a new rule both are `null`. If the text has a `replaces` link without `part`, the save also ends that version, and what waits in its rule: look at both first and show them. Kiblet compares only `inForce` with what the owner saw.

```text
PUT /owner/versions/457fbc97-c393-4cb4-9a8f-17a5244f0a75
{"rule":"c3036c00-93e3-4436-be0f-7a213970ce96","inForce":"c7617e4e-4d44-4125-947b-fac227988181",
 "text":"Return times in UTC, ending in Z.","reason":"Readers see the zone.","priority":"P2",
 "kinds":["code"],"paths":["src"],"source":"docs/style.md, line 12","links":[],"project":"example-api"}

200 {"version":{…,"number":3,"state":"in-force",…},"public":[]}
```

Here an agent had proposed version 2 while the owner wrote. It did not stop the save. It became `outdated`, and a late yes or no to it gets:

```text
409 {…,"code":"not-newest","newest":"457fbc97-c393-4cb4-9a8f-17a5244f0a75"}
```

One version, all its texts together, has at most 40,000 characters (UTF-16 units). More is 422 `proposal-too-long` with `limit`. In a text of a rule Kiblet refuses (`bad-character`) control characters but tab and line end, U+2028, U+2029, U+FFF9 to U+FFFB, half of a surrogate pair, the hieroglyph controls and the noncharacters named above, and default ignorable characters but U+200C, U+200D, U+FE0E and U+FE0F. It also refuses more than two of these four in a row, also with white space or blank signs between them. An unknown field in this request or in a yes to a version is 400, and nothing is stored. A yes does not check the kinds again.

A version that the owner writes has no search words. Those of older versions still find the rule.

## Find a rule

`GET /owner/search?words=…` finds rules by words, in every state: by the text, the reason and the search words of every version that a rule ever had. One word is enough, and the best hit comes first. Small words such as `de` or `is` count for little beside another word. If rules fit equally well, those in force come first, then those that wait, then the rest. Send at most 500 characters. In `words`, send a `+` as `%2B`, because a bare one is a space, and a `#` as `%23`: `C%2B%2B` asks for `C++`.

```text
GET /owner/search?words=zone

200 {"items":[{"rule":"c3036c00-93e3-4436-be0f-7a213970ce96",
     "versions":[{"id":"457fbc97-c393-4cb4-9a8f-17a5244f0a75","number":3,"state":"in-force",…}]}],"next":null}
```

What a word finds:

- Capitals and accents play no part: `geimporteerde` finds `geïmporteerde`.
- A word of four letters or more also finds longer words that begin with it: `lijst` finds `lijsten`. Usual endings are cut off first, if at least four letters are left. So `lijsten` finds `lijst`, and `tests` finds `test`.
- **A word of three letters or less finds only itself**, and a plural of it does not find it: `bug` does not find `bugs`, and `bugs` does not find `bug`. The same goes for `key` and `keys`. Search for both.
- A plural that changes inside is not found either: `boom` and `bomen`.
- Typing mistakes are not corrected.
- `+` and `#` count only at the end of a word: `c++` and `c#` are words, `read+write` is two words, and `28` finds `#28`.
- In scripts without spaces, such as Chinese, Japanese or Thai, two signs side by side find every place where they stand like that. A single sign finds only the places where another sign follows it, or where it stands alone. It does not find a place where it is the last of several.

**If nothing is found**, `items` is empty. Say that no rule has these words, and not that there is no such rule. Suggest another word, a single word, or the plural.

Each hit is one rule with the versions that wait or are in force, or else the newest one. **Show the `state` of each**: a rejected or withdrawn rule is found too. The word can stand in an older version, so it need not be in what you show. If rules change while the owner goes from page to page, a rule can come twice or be missing: then start again.

## Overtaken, and other refusals

Never answer again by yourself with a newer identifier. Show the newer thing and let the owner decide.

| You get | What happened | What to do |
|---|---|---|
| 409 `not-newest` | there is a newer version | show `newest` with its `state`: it can be rejected or withdrawn |
| 409 `rule-withdrawn`, `rule-replaced` | the rule ended meanwhile | say so |
| 409 `not-the-version-in-force` | `inForce` is out of date | show the one named now |
| 409 `not-in-force` | the version to be replaced has ended | offer a no, or write without that link |
| 409 `already-answered` | it has an answer that is not what you asked for | show `answer`; after a yes with `shownPublic` and `approved: true`, it was approved without: use `/public-approval` |
| 409 `question-answered` | the record has the other answer | show `yes`, `by`, `at` |
| 409 `needs-separate-yes` | `shownPublic` does not fit the rule | see *Public projects* |
| 409 `version-exists` | your identifier is taken, or the version is stored without the approval for public projects that you sent | read it; then `/public-approval` or a new identifier |
| 422 `reach-not-covered` | the replaced `version` is for other projects | change the project, or drop the link |
| 422 `unchanged` | the text equals the version in force | nothing to save |
| 422 `own-rule` | a link names its own rule | drop the link |
| 409 `record-changed`, or 404 `unknown-question` | the record changed or was answered | read the list again |
| 404 `unknown-report` | a newer report or a question took its place | read the list again |

A yes can make another waiting proposal impossible: one that replaces a version as a whole gets `not-in-force` once that version has ended, by another replacement or by a new version of its rule. Agents can also outdate a waiting version again and again. The way out is to write and approve the text yourself, as above.

## Requests for an exception

An agent can ask you to allow **one break** of a rule, for one piece of **work** at one **place** in its project. It says what would be **wrong** (against the rule), the **reason**, the **side effects**, and, if a second agent tried to prove the reason false, what it found (the **refutation**). Nothing is allowed until the owner says yes.

```text
GET /owner/exceptions?state=waiting

200 {"items":[{"id":"e9eee710-c79a-45c4-90eb-6fe751c71d6e","state":"waiting","project":"demo",
     "rule":"07d649b5-203b-4252-bed2-e02a325d2c01","version":"e4ffaea1-a1d5-4da5-9b8e-3638ba64216e",
     "work":"Fix the clock","place":"shop/clock","wrong":"Read the clock of the computer in one test.",
     "askedBy":{"name":"Example agent (bdb4b32c-6568-42b5-a3bb-ed6c5004030f)","agent":true},"askedAt":"2026-12-30T17:43:15.422Z",
     "answer":null,"withdrawn":null,"hiddenCharacters":[]}],"next":null}
```

`GET /owner/exceptions/{exception}` gives the same and the long texts, the rule and the other requests:

```text
200 {"id":"e9eee710-c79a-45c4-90eb-6fe751c71d6e","state":"waiting",…,
     "reason":"The test needs a time that moves.","sideEffects":"The test takes one second longer.",
     "refutation":null,
     "ruleVersion":{"id":"e4ffaea1-a1d5-4da5-9b8e-3638ba64216e",…,"text":"Use the clock of the shop.",…},
     "others":[],"othersMore":0}
```

A yes needs a fresh proof, like the yes to a rule: `PUT /owner/exceptions/{exception}/approval`. A no is `…/rejection` and needs no proof. `…/withdrawal` takes a yes back. Each takes no content, or `{}`, and answers with the request as it stands now. A no and a withdrawal cannot be undone. There is no way to answer several requests at once.

```text
PUT /owner/exceptions/e9eee710-c79a-45c4-90eb-6fe751c71d6e/approval

200 {"id":"e9eee710-c79a-45c4-90eb-6fe751c71d6e","state":"approved",…,
     "answer":{"approved":true,"by":"Robin Example","at":"2026-12-30T17:43:33.683Z"},…}
```

### What must be on the screen before this yes

1. **`wrong`, `work` and `place`**, complete. They say what the yes covers.
2. **`reason`, `sideEffects` and `refutation`**, complete. `refutation` `null` means that nobody tried: say that. Do not show it as an empty text. The agent that asks wrote all of these, also the `refutation` and any word of an earlier yes. Kiblet checked none of it.
3. **The rule**: `ruleVersion` with its `text`, `reason` and `priority`, and the project and whether it is public. For a rule for all projects `ruleVersion.project` is `null`: take the name of the request's `project`, and whether it is public, from `GET /owner/projects`.
4. **Who asked** (`askedBy`) and `state`: only a `waiting` request can be answered.
5. **`others`**, each with its `wrong` and `state`, and `othersMore`. They are up to 5 requests of this project for the same rule, work and place, the approved first, then the newest. Some can be from before the project became public.

   **An empty `others` does not mean that this was never asked.** Only a `work` and `place` written the same way are found. Written another way (a slash at the end, `./` before a file, a letter that only looks the same), it is a new case, also after a no. So before a yes, also show the other requests of the project for this `rule`: read `GET /owner/exceptions?project=…` with all its pages, and take those with the same `rule`.
6. **`hiddenCharacters`**, as [for a rule](#what-must-be-on-the-screen-before-a-yes). It can name `work`, `place`, `wrong`, `reason`, `sideEffects` and `refutation`; `ruleVersion` and each of `others` have a `hiddenCharacters` of their own. The other marks of that part apply too. Show all these texts literally, never as HTML, Markdown or a link.

After the owner's click and the proof, read the request again, and show it again if something changed.

### What a yes covers

The one break in `wrong`, of this version of the rule, for this `work` at this `place` in this project. Spaces around `work` and `place`, and the number of spaces between words in `work`, do not count. Any other change does. The rule stays as it is. The yes also stays when the work changes later. It ends (`state` `ended`) when the version no longer counts, for example after a new version, or when the project becomes public.

Kiblet cannot check what an agent then does. So **say no** to:

- a `work` name that could fit other work, such as `fix` or `cleanup`;
- a `place` that is wider than needed, such as a whole folder for one file;
- a `wrong` text that could mean more than one break.

The owner cannot change a request. After a no, the agent can ask again with narrower words.

| You get | What happened | What to do |
|---|---|---|
| 409 `exception-answered` | it has another answer | show `yes`, `by`, `at` and `withdrawn` |
| 409 `exception-ended` | it allows nothing any more | say so |
| 409 `exception-not-approved` | there is no yes to take back | read it again |
| 404 `unknown-exception-request` | there is no such request | read the list again |

A repeat of the same answer succeeds, also after a withdrawal or after the request ended: look at `state`.

### Drift reports

`GET /owner/drift` lists the breaks that agents reported, the newest first, also those for which an agent asked for an exception. There is nothing to answer. For the text of the rule, read `GET /owner/versions/{version}`. Each report has `project`, `version`, `work`, `place`, `wrong`, `reportedBy`, `reportedAt` and `hiddenCharacters`.

## The overview

With the addresses under `/owner/map` your app can show where the rules came from, one level at a time: everything, one project, one kind of work, one rule, its record. Each answer is small. Lists come in pages, with `next` and `after` as in step 2. The way down needs no fresh proof.

**1. Everything.** Draw one circle for each entry, as large as its `inForce`. Show `waiting` beside it and not as more rules: a rule can count in both. `total` is for the whole picture.

```text
GET /owner/map/groups?by=project

200 {"total":{"inForce":1,"waiting":1,"clashes":1,"itemsUsed":1,"itemsHeld":2,"itemsWithoutRule":1},
     "items":[
       {"group":{"by":"project","allProjects":true,"project":null,"exists":true,"kind":null},
        "numbers":{"inForce":0,"waiting":0,"clashes":0,"itemsUsed":0,"itemsHeld":2,"itemsWithoutRule":1}},
       {"group":{"by":"project","allProjects":false,"project":"example-api","exists":true,"kind":null},
        "numbers":{"inForce":1,"waiting":1,"clashes":1,"itemsUsed":1,"itemsHeld":0,"itemsWithoutRule":0}}],
     "next":null,"upTo":8,"isNewest":true}
```

An **item** is something that a rule can be made from. Today that is always a record of a decision. `exists` is `false` for a project that the settings of a source name but that nobody made yet. Not all numbers add up, and [the file](../openapi/owner.yaml) says why under "How things are counted". Show `total` as it comes, and do not add the numbers yourself.

**2. One project.** The same by kind of work. Use `allProjects=true` in place of `project` for the rules for all projects. An entry whose `kind` is `null` stands for the rules that name no kind, so they hold for all work.

```text
GET /owner/map/groups?by=kind&project=example-api
```

For the lines between the circles, ask for the pairs that share items or clash. `itemsUsed` is how many items led to rules in both. Ask with `by=project` for the lines of the first picture.

```text
GET /owner/map/connections?by=kind&project=example-api

200 {"items":[{"first":{…,"kind":"code"},"second":{…,"kind":"docs"},"itemsUsed":1,"clashes":1}],
     "next":null,"upTo":8,"isNewest":true}
```

**3. One kind of work.** Its rules, newest first. For those without a kind, send `noKind=true` in place of `kind`.

```text
GET /owner/map/rules?project=example-api&kind=code

200 {"items":[{"rule":"2a2dc204-de93-46f4-aa1b-75826c1c671d","isCurrent":true,"itemsUsed":1,"clashes":1,
       "versions":[{"id":"1859eb8b-4a45-4293-837c-7c8b2ceb1f2c","number":1,"state":"in-force",…,
         "textBeginning":"Log each order.","textIsCut":false,"sourceBeginning":"ADR-1001","sourceIsCut":false}]}],
     "next":null,"upTo":8,"isNewest":true}
```

**4. One rule.** Where it counts, which rules it clashes with, and what it was made from. `saidBy` is `this` if the rule in the address says that they contradict each other, `other` if the rule in the entry says it, or `both`.

```text
GET /owner/map/rules/2a2dc204-de93-46f4-aa1b-75826c1c671d
```

```text
GET /owner/map/rules/2a2dc204-de93-46f4-aa1b-75826c1c671d/clashes
```

```text
GET /owner/map/rules/2a2dc204-de93-46f4-aa1b-75826c1c671d/items

200 {"items":[{"kind":"record","item":"5aba4533-e2df-3aad-aa1f-bcf0e8b9781b","rules":2,
       "record":{"number":1001,"source":"team","inSettings":true,"title":"ADR-1001: Logs",…,"text":null}}],
     "next":null,"upTo":8,"isNewest":true}
```

`textBeginning` and `sourceBeginning` have at most 200 characters. If `textIsCut` or `sourceIsCut` is `true`, show that something follows. **Never let the owner say yes here**: a yes needs everything of step 3 of [the way for one proposal](#the-way-for-one-proposal). If a current rule has no items, its `source` is all that Kiblet knows of its origin. Kiblet makes no link from that text. A rule that has ended has no items here in any case: `madeFrom` of its versions (`GET /owner/rules/{rule}/versions`) names them. It shows only its newest version, which can be a rejected one and not the one that was in force.

**5. The record.** Only this answer has its whole `text`. The second request lists all rules that come from it.

```text
GET /owner/map/items/5aba4533-e2df-3aad-aa1f-bcf0e8b9781b
```

```text
GET /owner/map/items/5aba4533-e2df-3aad-aa1f-bcf0e8b9781b/rules
```

If `inSettings` is `false`, no source in the settings reads this record any more, so say that it is shown as it was last read. A decision that `waits` has a question only if `GET /owner/questions` lists one; otherwise it can stay so for good.

Ignore an item whose `kind` you do not know: later there can be others, and their `record` is `null`. A title, a file name and the text of a record can have hidden characters, and nothing warns: [show text as text](#show-text-as-text), and mark them yourself.

**Everything that hangs on it.** If the record changes, which rules should the owner look at? This list also has the rules that the record led to only by way of others: a rule that replaces a part of one that hangs on the record, and one that clashes with such a rule.

```text
GET /owner/map/items/5aba4533-e2df-3aad-aa1f-bcf0e8b9781b/hanging

200 {"items":[
       {"rule":"77f0…","isCurrent":true,…,"steps":2,"from":"2a2dc204-de93-46f4-aa1b-75826c1c671d","by":"replaces-part"},
       {"rule":"2a2dc204-de93-46f4-aa1b-75826c1c671d","isCurrent":true,…,"steps":1,"from":null,"by":"comes-from"}],
     "next":null,"upTo":8,"isNewest":true}
```

To explain an entry, follow `from`: "replaces a part of *Log each order*, which comes from ADR-1001". Each rule in `from` is in the same list, maybe on another page, and has one step less. The newest rule is first, whatever its `steps`, so read all pages before you draw the ways.

`by` is `comes-from`, `replaces-part` or `clash`, and the last two are about the rule in `from`, not about the record. If both join the two rules, it is `replaces-part`. So this list does not name every clash; `GET /owner/map/rules/{rule}/clashes` has all of one rule.

To show it without clashes, ask with `?clashes=false`. **Do not just leave out the entries with `by` `clash`**: a rule that hangs on one of them would stay, with a way that leads through nothing. And a rule that is reached sooner by a clash would be gone, although it may also be reached without one in more steps.

**Items without a rule.** What Kiblet holds that led to no current rule, newest first. Add `project=…` or `allProjects=true` for the sources of one project, or of those for all.

```text
GET /owner/map/items-without-rule
```

An item leaves this list when an agent names it in a proposal, and comes back if that proposal is rejected or its rule ends. **If an agent proposes again what Kiblet already has, no link is stored, so the record stays in this list although its rule is there.** Write "no rule names this record", and not "this record has no rule".

**When to read again.** `upTo` grows with each stored change. If `isNewest` is `false`, the newest changes are not in the answer yet: read again soon. Read the small first answer now and then: if its `upTo` is the same as before, all that you have still holds. If it is greater, read again what is on the screen. If it is smaller, the database came from a backup: throw everything away and read again. Do that too after a restart of the server with other settings, which `upTo` does not show. If pages of one list have a different `upTo`, something changed in between: no entry comes twice, but read the list again if its numbers must fit together.

## Sending again

If a reply is lost, send the same request again, with the same identifier and content. A request in the table *Sent again* of the file then succeeds if what it asks for is stored, and adds nothing. Other requests are not like that: a second one for a key makes a second key. So a success says that the answer is stored, not that the version is still in force: look at `version.state`. The table *Sent again* in the file says what counts as the same.

**After 503** `storage-failed` the change may be stored all the same. For a version, read it first (`GET /owner/versions/{version}`); for a report, read the list; then decide. For a question, send the same answer again: it succeeds, or says `question-answered` if the other answer counts. **After 429** wait for `retryAfterSeconds`. **After 401** sign in again.

## Charters

If the person who runs Kiblet set up [charters](charter.md), the app can show how they stand. All need the sign-in and no fresh proof. [`openapi/owner.yaml`](../openapi/owner.yaml) describes them.

```text
GET /owner/charters

200 {"on":true,"items":[{"project":"demo","charter":"kiblet-demo","upToDate":false,
     "reason":"unreachable","since":"2027-01-15T08:00:00.123Z","atLeast":false}]}
```

With `on` `false` there is nothing to show. Show a `reason` that you do not know as it is, and `since` with "at least" if `atLeast` is `true`. [The reasons](charter.md#why-a-charter-is-not-up-to-date) say what the owner can do.

`POST /owner/charters/{project}/attempts` asks for a new attempt and answers 202 at once. For a project that has no charter, or with charters off, it answers 404 `unknown-charter`.

`GET /owner/projects/{project}/agent-rules?kind=code` gives the rules that an agent of the project gets with these kinds and no files, how many are left out because of the kind (`leftOut.forKinds`), and how many because the project is public (`leftOut.asPublic`). It works with charters off too. Its list comes in pages with `after` and `next`.

## Public projects

A public project never gets the text of a source, and may get fewer links. `GET /owner/versions/{version}/public-preview` shows what it gets:

```text
200 {"items":[{"projects":["example-site"],"rule":{"text":"Write public pages in plain English.",…},
     "sourceLeftOut":true,"leftOut":[]}]}
```

Send `{"shownPublic":true}` with a yes only if the screen said that the rule is for one project and that this project is public. Kiblet cannot check that. The table under *shownPublic* in the file says what follows. Without it, a rule of a public project is approved, but no public project gets it, and for its agents the proposal still waits: `public` is empty while `appliesToPublicProject` is `true`. Show that.

409 `needs-separate-yes` can come although the screen was right, when an earlier version of the rule was for all projects. Then send the yes without `shownPublic`, show the preview and send `/public-approval`.

A text that the owner writes has no preview before it is saved. Before a save with `shownPublic: true`, show the text, say that the project is public and gets all of it but the source and perhaps some links. To show the preview first, save without `shownPublic`.

For a version in force, `PUT /owner/versions/{version}/public-approval` (fresh proof, no content) approves it for public projects. Show the preview first. A link in `leftOut` with `canAppear: true` can appear later without another yes.

## Questions about records

A **record** is a decision text from a git repository. Where Kiblet cannot tell whether it counts, it asks. It also asks before a text counts that the owner left out before, in this source or in one [whose answers also count here](sources.md#which-sources-share-answers). `GET /owner/questions` lists them, `GET /owner/questions/{question}` adds the text:

```text
200 {"id":"3a833363-d448-4f0c-8063-51530f518273","source":"team","number":5,"title":"ADR-0005: Caches",
     …,"decisions":[],"reasons":[{"decision":null,
     "words":"The page status and the text of \"Status\" do not agree.","sentence":null}],…,
     "seen":"64f3d02d-7dcd-4bbe-8f0b-87da761d9232","text":"---\ntitle: …","earlierText":null,
     "hiddenCharacters":[]}
```

Answer with `{"seen":"…"}`, the `seen` of the text on the screen, at `…/accepted` (treat it as decided; fresh proof) or `…/left-out`. Both answer 204. No rule is made. **Leaving out hides the text from agents:** those that had a report of this record before get one more, that it no longer counts, without its title and text. If other decisions of the record still count, they get the words of only those ([more](sources.md#after-a-no)). The link and the file stay in the report, and an agent that can read the repository can open them. An agent that read the text before your no still knows it. Say so beside the button. The answer can also count in [other sources](sources.md#which-sources-share-answers), but whether the text counts there changes only after the next commit or a restart of the server, not when Kiblet looks again after a few minutes. Its reports about this record show at once only what counts there. If the same text would count again later, there is a new question with its own `id`: one for each record and source. No address answers several at once.

Before a yes:

- Show the `text` literally, and the `title`. The `text` is the whole file, with its head (`---`). Mark characters that cannot be seen or that change the direction of text (`hiddenCharacters`).
- With `earlierText`, a yes is about that text and not `text`, so it must be on the screen. If you once left something of this record out, here or in a source whose answers also count here, agents get of it only what counts.
- Show the `reasons` beside the question, each `sentence` as quoted text. `decisions` not empty means that the answer is about those only.
- Say what a yes does. For a whole record it offers everything in it, and agents get it together with these reasons, but [without some sentences](sources.md#after-a-no) if you ever left something out. For a text that was left out before, a yes ends that no. If the file of the record is gone, a yes gives agents only what they had by the last report, which can be nothing: the `words` say so. A project that has dealt with that report is not told again.
- `link` is not always a URL; it can be address, revision and file. Show it as text.

The address is the answer: a yes cannot be narrowed by a field, and an unknown field there is ignored. A whole record in question can include a replaced decision; the question does not say so, and agents get it as one that no longer counts. After a yes, a later change of only other text of the record brings no new question: agents get the new text, marked as changed. If you once left something of the record out and not every decision counts, they get only the words of those that do. A change of only comments, spaces, emphasis or other fields at the top of the file gets no mark ([what Kiblet compares](sources.md#a-record)).

## Reports and sources

`GET /owner/reports` lists what agents have not dealt with yet. A decision of a report has `unclear`: the reasons of the question, with the `record` that each `sentence` is from. It is filled only when the decision counts because the owner said yes to an unclear record, otherwise empty. It is also empty after a yes to a text that was only left out before: that is no reason for agents. Show them, each `sentence` as quoted text. `PUT /owner/reports/{report}/dealt-with` (204) ends the wait for all projects. `GET /owner/sources` shows whether a repository can be read.

**There is no list yet** of rejected proposals of a rule that was never in force, of answered questions, or of reports marked as dealt with. If your app should show them, note the ids and answers yourself. [The search](#find-a-rule) finds such a rejected proposal by its words.

## What Kiblet keeps

Kiblet stores who answered and when (`answer`, `publicApproval`). The answer is not signed, so it is no proof against someone who can change the files of the server. There is no backup over the web. The person who runs Kiblet makes one with a command on the server: `java -jar kiblet-server.jar backup kiblet.db <new file>` (for SQLite only, see [Running Kiblet](operating.md#backup)).
