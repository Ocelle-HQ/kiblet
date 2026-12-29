# Contract: commands and settings

Added to the core's list. Both read the settings as the server does (arguments that begin with `--`, environment, `application.properties`), start no web server and open no rules database.

| Call | Does | Exit |
|---|---|---|
| `java -jar kiblet-server.jar make-owner` | asks for a name and twice for a password, makes the owner account | 0 only when it is on disk |
| `java -jar kiblet-server.jar new-password` | asks twice for a password, sets it, ends all sign-ins | 0 only when it is on disk |

| Setting | Default | Meaning |
|---|---|---|
| `kiblet.access-file` | the name of the database file without a final `.db`, then `-access.db`, in the same folder: `kiblet.db` gives `kiblet-access.db` | the access file. The server writes its full path into the log at each start |
| `kiblet.origins` | empty | exact origins of approving apps, for the owner's door |
| `kiblet.proxies` | empty | addresses or networks of the operator's proxies, also `127.0.0.1` for one on this computer. Behind a proxy, set it; the proxy must then replace `X-Forwarded-For` with the visitor's address. Behind a chain of proxies the first one replaces it, the others add to it, and all are named. Name no network that visitors can come from. Without it the proxy must remove `X-Forwarded-For` and `Forwarded`, or each sign-in is refused |

So `prod.db` and `test.db` in one folder never share keys. Two servers must not be given the same access file. Who gives the database another name renames the access file too, or sets it here.

A wrong entry in `kiblet.origins` or `kiblet.proxies` stops the start and names the setting and the entry.

A success prints the full path of the file; `make-owner` also the account that owns the file when it made it. A refusal prints one line on the error output, exit 1, and changes nothing; only an empty lock file can be left beside a file that is refused when it is opened:

| Case | The message says |
|---|---|
| No real terminal | that the password is asked on a terminal, and how to get one in a container |
| There is an owner account | the file, and that `new-password` sets a new password |
| `new-password` without an account | the file, and to check the settings or use `make-owner` |
| Password too short, too long, or the two differ | the rule |
| Name longer than 100 characters, or refused by the core | what is wrong with it |
| Name or password holds U+FFFD: the terminal could not read a letter, because no UTF-8 character set is set | how to set one, also for `docker exec` |
| Run under another account than the owner of the file | the file and that account |
| Newer or foreign file, or left-over files of SQLite | as the core does for the rules database |

Names in the log: without an owner account each start logs one warning with the file and the command.
