# Data model

## In the core

| Type | Holds | Checked at the desk (`TextRules`) |
|---|---|---|
| `Identity` | name, `PERSON` or `AGENT` | name: plain text, not blank |
| `Owner` | an `Identity` that is a person | its constructor refuses any other |
| `Project` | `ProjectId` (base), name, public or not, kinds | name, at most 50 kinds |
| `WorkKind` | text, same form as a project identifier | the constructor checks the form |
| `Reach` | sealed: `OneProject(id)`, `AllProjects` | |
| `Link` | sealed: `ComesFrom(text)`, `Replaces(versionId, optional part)`, `Contradicts(ruleId)` | text; at most one `ComesFrom`; at most 50 links |
| `Content` | text, reason, priority, reach, kinds, paths, links | FR-006; sets without order or repetition; form of paths |
| `Rule`, `Version`, `Answer`, `PublicPermission`, `State` | see [contracts/store-port.md](contracts/store-port.md) | |

Constructors check only what can never change: not null, a known kind, the form of an identifier. So a stricter text rule later never makes old history unreadable (PD-16). `RuleId` and `VersionId` are random UUIDs that come from outside the core. States: `WAITING, OUTDATED, REJECTED, IN_FORCE, REPLACED, WITHDRAWN`.

Entries, acts and effects: [contracts/store-port.md](contracts/store-port.md). Checks and replies: [contracts/rules.md](contracts/rules.md).

## In SQLite

All tables are only added to. Every table is `STRICT, WITHOUT ROWID`, except `history` and `project_entry`, whose key is `seq INTEGER PRIMARY KEY`: a hidden row number would be a way past the guard. `application_id` = `0x4B49424C` ("KIBL"), `user_version` = the layout number.

| Table | Key | Columns |
|---|---|---|
| `history` | `seq` | `at` (milliseconds), `who`, `who_kind`, `asker_project` (null: owner), `act` (`project-made`, `project-changed`, `proposed`, `approved`, `rejected`, `withdrawn`, `allowed-in-public`) |
| `project_entry` | `seq` | `project`, `name`, `is_public` |
| `project_kind` | `seq, kind` | |
| `version` | `id`; unique `rule, number` | `seq`, `text`, `reason`, `priority`, `reach_project` (null: all) |
| `version_kind`, `version_path` | `version, value` | |
| `version_link` | `version, position` | `kind`, `target_rule`, `target_version`, `text` |
| `answer` | `version` | `seq`, `is_yes` |
| `effect` | `version, seq` | `state` |
| `public_permission` | `version` | `seq` |

`version (reach_project)` and `project_entry (project)` have an index, so that a question of a project does not read the rules or projects of others.

Each table has three triggers: before update, before delete, and before insert when a row with the same primary or other unique key exists.

Every `seq` points to `history`, every `version` to `version`. In force: the newest `effect` of a version is `IN_FORCE`. For a project: `reach_project` is that project or null.

**Room for later**: new kinds of links, acts and states are new texts in existing columns. Other reaches, kinds of memory and more answers per version are new columns or tables in a later layout file; old rows keep their meaning.
