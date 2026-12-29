# Contract: settings, messages and log

| Setting | Meaning | Default |
|---|---|---|
| `kiblet.store` | name of the storage adapter, compared exactly | `sqlite` |
| `kiblet.adapters` | folder with adapter jars; relative to the working folder | none: nothing outside the server file is loaded |

Both are given like every setting: `--kiblet.store=<name>`, `KIBLET_STORE`, or a settings file. Only files ending in `.jar` directly in the folder count. An empty value is not "no value": it is refused.

A refused start ends with exit code 1 and this message, without a stack trace. In all rows but the last, no store is opened and no file is made for one; in the last, no other adapter is opened.

| Case | The message says |
|---|---|
| `kiblet.adapters` names no folder that can be read | the setting, its value and, for a value that is not empty, the full path it stands for |
| A jar in the folder, or the server file, cannot be read | the file, the cause |
| An announced adapter cannot be made or gives no proper name | the class, the jar, the cause |
| Two adapters with one name, or one adapter in two jars | the name, both places |
| `kiblet.store` names no adapter | the setting, the unknown name, the names that exist, and that `kiblet.adapters` gives the folder, with its value or that it is not set |
| The chosen adapter cannot open | the name of the adapter, the cause as the adapter gave it. For a refused SQLite database or a file name that this computer cannot use: the message of the core mission |

They are checked in this order. A setting with a `${...}` that cannot be replaced is refused when it is read, with the name of the setting.

Log, once per start, after the store is open: `Storage adapter in use: <name>`.

`kiblet.store` covers rules, history and whatever later goes behind the storage port. Data that a later mission keeps outside that port is not affected.

`backup` and `restore` work on SQLite files. They read neither setting and load no jar.
