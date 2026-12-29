# Contract: commands and setting

| Call | Does | Exit |
|---|---|---|
| `java -jar kiblet-server.jar` | starts the server with the database named by `kiblet.database` (default `kiblet.db`) | not 0 when the database cannot be used |
| `java -jar kiblet-server.jar backup <database> <backup>` | one complete backup, also while the server runs | 0 only when the backup is complete and on disk |
| `java -jar kiblet-server.jar restore <backup> <database>` | restores where no database exists | 0 only when the database is complete and on disk |

Wrong use prints the three lines above, exit 2. A refusal prints one line on the error output, exit 1. It names the file and what to do:

| Case | The message says |
|---|---|
| Another server or a restore uses the database | the file, and that another Kiblet server or a restore is using it |
| Newer layout | the file, its number, the highest this Kiblet knows, and that a newer Kiblet is needed |
| Not a Kiblet database | the file, and that it was left as it is |
| Another program switched the database to a write-ahead log | the file, and that it was left as it is |
| Another file takes the name while a new database is made | the file, and that it was left as it is |
| Left-over `-journal`, `-wal` or `-shm`, but no database | every file; they belong to the database that was here: put it back beside them, or move them away |
| `-wal` or `-shm` beside a database | every file; Kiblet never makes one, it may hold changes another program made, so keep it |
| Database with a second hard link, or a symbolic link to nothing | the file, and that a database needs one real name |
| `backup` finds no database | the file, and that nothing was made |
| `backup` finds an older layout | the file, both numbers, and to use the Kiblet that runs this database |
| `backup` or `restore` with a backup file named as the database or as a file that belongs beside it (upper and lower case count as the same: `.new`, `.new-journal`, `.new-wal`, `.new-shm`, `.lock`, `-journal`, `-wal`, `-shm`) | the file, and to choose another name |
| `backup` of a damaged database | the database, and which check failed; no backup is made |
| Backup target exists | the file |
| Backup folder without hard links | the folder, and to choose another one |
| Restore finds files | every file found |
| Damaged backup | the file, and which check failed |
| Any other failure of a file or of SQLite | the file and the cause |
