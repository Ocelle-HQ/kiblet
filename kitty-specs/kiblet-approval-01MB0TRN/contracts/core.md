# Contract: what the core gets

Only additions to `OwnerDesk`, `Reason` and `Kiblet`. The storage port, the layout and all existing methods stay.

```java
/** Stores a version and its yes in one change: entries Proposed, Approved, and AllowedInPublic if shownPublic. */
public Proposal writeAndApprove(VersionId id, Optional<RuleId> rule, Optional<VersionId> seenInForce,
        Content content, boolean shownPublic);

/** As yes(version). With shownPublic also AllowedInPublic, in the same change. */
public void yes(VersionId version, boolean shownPublic);

/** In Kiblet: a desk that runs `allowed` first inside each of its changes. What it throws goes on unchanged, and nothing is stored. It runs after the wait for the store, before the first act; what happens later, while the change is written down, it cannot see. */
public OwnerDesk forOwner(Identity owner, Runnable allowed);

/** Rejects each version that waits, in one change. Gives the reason for each one that was not rejected. */
public Map<VersionId, Reason> no(List<VersionId> versions);

/** A version with what a yes would do. */
public Look look(VersionId version);
public record Look(RuleId rule, Version version, Optional<Version> inForce, List<Named> ends, List<Named> outdates,
        List<Named> linked) {
    public record Named(RuleId rule, Version version) {} }

/** What public projects get right after the yes and the approval for them. */
public List<Preview> preview(VersionId version);
public record Preview(Set<ProjectId> projects, GivenRule rule, List<LeftOut> leftOut) {
    public record LeftOut(Link link, boolean canAppear) {} }
```

**`look`**: `ends` are the versions in force of other rules that a yes would end, `outdates` the waiting versions of those rules. `look` and `preview` never refuse because a whole replacement is no longer possible: such a target ends nothing and is only in `linked`. Only the yes refuses.

**`writeAndApprove`** refuses in this order: text and limits; `VersionExists` if the identifier is taken; `UnknownRule`; `NotTheVersionInForce` if what is in force differs from `seenInForce` (for a new rule nothing is in force); `Unchanged` if the content equals the version in force; `OwnRule`; links, kinds and replacements as `proposeVersion`; `NeedsSeparateYes`. A version that waits, also one with the same content, does not stop it and becomes outdated. That is the difference from `proposeVersion`, which refuses the same content: an agent could otherwise block the owner with it.

**`shownPublic`**: `NeedsSeparateYes` unless every version of the rule is for the same one project and that project is public, read in the same change. So a rule for a project that is private at the yes never becomes public by one yes. `yes` with `shownPublic` refuses in the order of `yes(version)`, and `NeedsSeparateYes` last.

**`no(List)`** treats an identifier that is named twice once. It never throws for a single version.

**`preview`** asks the store once and shows the state right after the yes and the approval for public projects: this version is in force and allowed; if it waited, the version in force of its rule and the `ends` of `look` are `REPLACED`, and its `outdates` are `OUTDATED`. On the versions of this state that apply to a project it runs `ProjectDesk.Sight`, the class that makes every answer of `ProjectDesk.rules()`, as for a public project. A rule for one project is shown for that project, public or not; a rule for all projects for each public project, for a public project made later, to which only versions for all projects apply, and for each project that is private now and would get something else than a project made later if it became public. Projects with the same result share one entry. `leftOut` are the links of the version that are not given. `canAppear` is true for `contradicts`, because that rule can always get a new version, and for `replaces` if the named version applies to that project and waits or is in force in this state; otherwise it is false. It refuses `UnknownVersion`, and `NotInForce` if the version neither waits nor is in force.

**New reasons**: `VersionExists(VersionId)`, `NeedsSeparateYes()`.

For reports `sources()` of issue 5 lists them, `dealtWith(EntryId)` marks one and refuses with `UnknownReport`. From issue 8: the limit for the whole content (plan, PD-6) with its reason. Needed from issue 5 (agreed): `since` of a question and of a report, a second mark of the owner that succeeds, `answer(QuestionId, EntryId seen, boolean)` with `RecordChanged`, the `EntryId` in `sources()`, `Question.yesGives` (for a record without a file: the last report, which a yes gives agents again, if its text is not the one shown), and `QuestionAnswered` also for a question that is closed by now.

**`HiddenCharacters`** (FR-023): `public static boolean in(String text)` and `public static Set<Reason.Field> in(Content content)` with `TEXT`, `REASON`, `SOURCE`, `PART` and `PATHS`. A character of `TextRules.isDefaultIgnorable` counts, unless it belongs to an emoji: one variation selector directly after a pictograph, or within a keycap (digit, `#` or `*`, selector, U+20E3); one joiner between two pictographs, also with a selector or a skin tone before it.
Also counted: a control character other than tab, line feed and a carriage return before a line feed (the text of a record can hold one), U+2028, U+2029, U+FFF9 to U+FFFB, the blank signs U+2800, U+13441, U+13442, U+16FE4 and U+1D159, the hieroglyph controls U+13430 to U+1343F, and the 66 noncharacters. A space of another kind than U+0020 counts only directly beside another space of any kind or a tab, because one alone is ordinary, as in French or Japanese. Ordinary spaces and tabs count only at the end of a line (before a line feed, or a carriage return with one) or of the text, and only more than two, mixed ones too: two make a line break in Markdown. Inside a line they never count, also not in a row; the interface file says so.
