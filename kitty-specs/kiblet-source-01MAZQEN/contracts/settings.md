# Contract: settings, messages and log

| Setting | Meaning | Default |
|---|---|---|
| `kiblet.sources[n].name` | name of the source, form of a project identifier, used once | needed |
| `.address` | `https://host[:port]/path`, or the full path of a local repository (working folder or bare). No user, key, `?` or `#` in it | needed |
| `.branch` | name of the branch | needed |
| `.folder` | folder in the repository, relative, with `/`; `.` for all | needed |
| `.project` | identifier of a project, or `all` | needed: no guess about who may see it |
| `.public-projects` | `true`: public projects get its reports | `false` |
| `.key` or `.key-file` | key for reading; at most one of them, only with HTTPS. The file is read at every reading, so a new key needs no restart; white space around the key is dropped | none |
| `.links` | form of a link, with `{revision}` and `{file}` | for `github.com` its own form; otherwise none |
| `.every` | time between two readings, at least 1 minute; after `TOO_MUCH` or `TOO_SLOW` at least one hour | `5m` |
| `kiblet.source-copies` | folder for Kiblet's own copies, used by one server only; it may be deleted while the server is off | `kiblet-sources` |
| `kiblet.source-fetch.size`, `.time` | size of one fetch, time of one whole reading | `200MB`, `5m` |

A wrong setting ends the start with exit code 1 and one message: the setting's name and what is wrong, never the value of any setting below `kiblet.sources`, because a key may stand in it. The one exception is a valid name of a source, which messages and log lines show. A settings file that cannot be read gives the number of the line, never its text. An unknown name there is wrong too.

| Log | When |
|---|---|
| `Source <name>: read revision <r>, <n> reports, <m> questions` | something was stored |
| `Source <name>: cannot be read: <reason>` / `can be read again` | once when it begins, when its reason changes, and when it ends; if it still fails after a start of the server, once more |
| `Source <name>: file <path>: <reason>` | once, when the message is new; path and reason escaped; after 20 of one reading, one line with the number of the others |
| `Source <name>: the project <id> does not exist yet` | once per start |
