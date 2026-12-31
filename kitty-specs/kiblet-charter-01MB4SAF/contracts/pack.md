# Contract: the content of a charter

A pure function of project identifier, kinds, given rules and number. The same input gives the same bytes.

**Name** of pack and activation: `kiblet-<project>` if that fits `^[a-z0-9]+(-[a-z0-9]+)*$` and has at most 63 characters, else `kiblet-` and the first 32 hex digits of SHA-256 of the identifier.

**`pack_id`**: a ULID from the first 16 bytes of SHA-256 of `kiblet-charter:<project>`.

**Archive**: `tar.gz`, each path begins with the name. All times, owners and rights in it are fixed. The files are JSON in ASCII, other characters escaped, under names that end in `.yaml`.

| File | Content |
|---|---|
| `pack.yaml` | `schema_version` 2.0, `pack_id`, `name`, `pack_version`, `parent_pack` null, `mutability_policy` `policy.yaml` |
| `policy.yaml` | `schema_version` 1, `kind_defaults` `{directive: locked}` |
| `facets.yaml` | only if there is a kind to declare: facet `kind`, for applicability, many values, one for each kind of the project that has the form of a name, sorted; title `Kind of work`, description `What kind of work is done`, and each kind is its own title |
| `directives/<id>.directive.yaml` | one for each rule |

**A rule**

- `id`: `RULE-<UUID of the rule in capitals>-<first 8 hex digits, in capitals, of SHA-256 of the project identifier>`. So the packs of two projects can share a rule.
- `title`: `<priority>: <line> (title only: read the whole rule)`; `<line>` is the first line of the text, cut after 80 code points.
- `intent`: the text that `get_rules` shows for the rule (`RuleText.shown`), then the line `To ask for an exception, use Kiblet.` This line is always the same.
- `enforcement`: `required`, for every priority.
- `applicability`: `kind` any of its kinds, sorted; only if the rule has kinds, no paths, and `facets.yaml` declares all of them.

**Version**: `<number>+k<digest>`. The digest is the first 32 hex digits of SHA-256 over all files in the order of their paths, each as path, zero byte, content, zero byte; `pack.yaml` counts with the number alone as its `pack_version`.

The next number: with no pack `1.<ms>`. Of a stored version, what stands after `+` is not read. Over Kiblet's own form `[e!]a.b` it is `[e!]a.<max(ms, b+1)>`. Over anything else it is `[e!]<first number + 1>.<ms>`: white space around it and a `v` or `V` are dropped, then comes the epoch if digits and `!` follow, then the first digits. All these numbers can be long and begin with zeros. If the service says that a number was used before, Kiblet adds 1, 10, 100, 1,000 and 10,000 to the part after the dot, one upload each; then it is `refused`. So is a stored version of more than 1,000 characters or without a number.

Nothing else is in it: no name of the project, no count, no time but that in the number, no word about rules that are left out.
