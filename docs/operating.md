# Running Kiblet

This page tells you where Kiblet keeps its data, how to make a backup and bring it back, and what to do when Kiblet refuses something.

You need Java 25 and the file `kiblet-server.jar`. `./gradlew verify` builds it into `kiblet-server/build/libs/`. Run the commands on this page as the same user that runs the server: nobody else can read Kiblet's files.

Kiblet has no way yet to add rules from outside the program. You can already run it, back it up and restore it. It can also follow your decision records: see [Sources](sources.md).

## Where the data is

Without a storage adapter, all data is in one file, the database. With a [storage adapter](adapters.md), the data is elsewhere: `backup` and `restore` are for SQLite only, and a change of `kiblet.store` moves no data.

By default the database is `kiblet.db` in the folder where you start the server:

```bash
java -jar kiblet-server.jar
```

To put it somewhere else, name it at the start. The folder must exist:

```bash
mkdir -p data
java -jar kiblet-server.jar --kiblet.database=data/kiblet.db
```

The database must be on a disk of the computer that runs Kiblet. Do not put it on a network drive or in a folder that a sync program copies to other computers. There, Kiblet cannot be sure that only one server uses the file, or that a change is really stored.

One server uses a database at a time. If you mount the database, for example into a container, mount its folder, not the single file: the files beside it keep a second server out and repair the database after a crash.

**If there is no database under the name, the server makes a new, empty one, and says nothing about it.** So a start from another folder, or with a mistyped file name, can look as if all your data were gone. The same happens with a mistyped option such as `--kiblet.databse=...`: the server ignores it and uses `kiblet.db` in the current folder. Then stop the server, and check the folder you are in and what you typed. Your database is still where you left it.

Beside the database you may see other files:

- `kiblet.db.lock` keeps a second server out. Leave it there.
- `kiblet.db-journal` appears while a change is stored. After a crash it can stay. It is part of the database: never delete it, and keep it with `kiblet.db`.
- `kiblet.db.new` and `kiblet.db.new-journal` can stay after a first start or a restore that was cut off. Kiblet removes them itself.

### Move the database

1. Stop the server.
2. Move the database into a new folder, with every file whose name starts with `kiblet.db`. `kiblet.db-journal` must go with it when it is there. Do not rename the files.

```bash
mkdir moved &&
mv data/kiblet.db* moved/
```

If `mkdir` says that the folder exists, choose another name in both lines: a folder that is already there could hold a database, and `mv` would replace it.

3. Look that `kiblet.db` is now in the new folder, and start the server with the new place:

```bash
ls moved
java -jar kiblet-server.jar --kiblet.database=moved/kiblet.db
```

With a source over HTTPS there is also a folder with Kiblet's own copies, `kiblet-sources` unless you set another. It needs no backup: Kiblet fetches the copies again.

## Backup

**A plain copy of the database file is not a backup.** A copy made while the server runs can be broken, and you may not notice until you need it. Always use the `backup` command. It works while the server runs.

```bash
mkdir -p backups
java -jar kiblet-server.jar backup kiblet.db backups/kiblet-monday.kiblet.gz
```

The first name is the database, the second the new backup. When the command says `Backup made`, the backup is complete and on disk. It never overwrites a file, so give each backup a new name.

Know this about backups:

- **A backup is not encrypted.** Whoever can read the file can read all your rules, private projects included.
- Each backup carries a checksum. It finds damage, for example from a bad disk or a transfer that broke off. It does **not** find a change that someone made on purpose. Keep backups where only trusted people can write.
- The backup folder needs hard links. Many USB sticks and some network drives have none. Make the backup on a local disk, then copy the finished file there.
- A backup on the same disk as the database is lost together with it. Copy backups to another place.
- A slow backup folder can hold up changes. After about 10 seconds a change is refused as busy, and nothing of it is stored. Back up to a fast local disk and copy the file afterwards.
- A backup that was killed can leave files named `kiblet-backup-*.tmp`, `kiblet-backup-*.tmp-journal` and `kiblet-backup-*.gz.tmp`. Only you can read them. They are never in the way, and you can delete them when no backup is running.
- Before you use a newer Kiblet, make a backup with the Kiblet you have now. The newer one changes the layout of the database at its first start, and the older one cannot use it afterwards.

## Restore

A restore brings a backup back. It works only where there is no database, so it cannot overwrite one.

**A restore undoes everything after the backup.** Check this after a restore, before anyone relies on the rules:

- Rules that you withdrew or replaced are in force again. If they were allowed in public projects, they are again.
- A project that you made public is private again. It then gets all its rules and their sources, also those that you never allowed in public.
- A project that you made private is public again.
- What Kiblet noticed in your [sources](sources.md) since the backup is gone, with the answers to questions and the marks "dealt with". A restored Kiblet reports again what it had noticed after the backup.

To restore into a new folder:

```bash
mkdir -p restored
java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz restored/kiblet.db
```

The first name is the backup, the second the database to make. The command tells you the time of the last change in the restored database, or that there is none yet.

When it says `Restored`, start the server with that database:

```bash
java -jar kiblet-server.jar --kiblet.database=restored/kiblet.db
```

To restore over the database you use now:

1. Stop the server.
2. Move the old files into a new folder. Keep them until you are sure the restore is what you wanted.

```bash
mkdir old-1 &&
mv kiblet.db* old-1/
```

This moves every file whose name starts with `kiblet.db`: the database and the files that belong beside it. **Use a new folder for every restore**, or the files of an older one would be replaced. If `mkdir` says that the folder exists, nothing was moved: take the next number, `old-2`, in both lines.

3. Restore:

```bash
java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz kiblet.db
```

4. Only when the command said `Restored`: start the server and check the rules, the public permissions, and which projects are public.

A restore that is cut off leaves no database, and you can run it again. In one case it leaves the complete database and still reports a failure; the next try then says that the database is in the way. The database is ready: start the server with it.

A restore unpacks the whole database first. It needs that much free space for a while, also when the backup is then refused.

## What can be lost

- Everything after your last backup, if the disk fails or the database is damaged or deleted.
- Power cut: Kiblet asks the disk to store every change before it answers. Our tests can kill the program, but no test of ours can prove what a disk does when the power goes. Some disks report that data is stored before it is. On macOS, one step of SQLite does not ask the disk to empty its cache, so a power cut just after an answer can still undo that one change. Kiblet was not tried on macOS.
- A full disk: a change usually fails at the very end. Then Kiblet cannot tell whether it was stored, and refuses everything until you restart it. Free some space, restart the server, and look whether the change is there.

## When Kiblet refuses

A refusal names the file and says what is wrong. A command prints one line and ends with exit code 1. A server does not start, and the message is the last thing it prints. Wrong use of a command prints the three ways to call Kiblet, with exit code 2.

In the messages below, `<file>`, `<folder>` and `<number>` stand for what Kiblet prints.

### At a server start, a backup or a restore

| Kiblet says | What to do |
|---|---|
| A message about `kiblet.store`, `kiblet.adapters` or a storage adapter | See [Storage adapters](adapters.md#when-the-server-refuses). |
| A message about a setting that starts with `kiblet.source`, or `Source <name>: ...` | See [Sources](sources.md#when-the-server-does-not-start). |
| `<folder>/lock: another Kiblet uses this folder. Stop it, or set another folder with kiblet.source-copies.` | Do as it says. Two servers never share the folder for copies. |
| `<file>: another Kiblet server or a restore is using this database. Stop that server, or wait for the restore.` | Do as it says, or use another database. |
| `<file>: this is not a Kiblet database. It was left as it is.` | Check the name. If it is your database and it is broken, restore a backup. |
| `<file>: this database has layout <number>, and this Kiblet knows only up to <number>. Use a newer Kiblet.` | Use the newer Kiblet. |
| `<file>: another program switched this database to a write-ahead log, which Kiblet does not use. It was left as it is.` | Another program changed the file. Restore a backup to another place. |
| `<file>: left over from the database that was at <file>. Put that database back beside them, or move them away.` | Put the database back under its old name. If you do not have it, move these files into a new folder. |
| `<file>: Kiblet never makes such a file. It may hold changes that another program made to <file>, so keep it. Kiblet does not start beside it.` | Another program used the database. Find out which. Copy the file and the database into a new folder to keep them, and restore a backup to another place. |
| `<file>: this file has a second name, a hard link. A database needs one real name.` | Remove the other name. |
| `<file>: this is a symbolic link to nothing. A database needs one real name.` | Point the link at the database, or name the real file. |
| `<file>: this is a folder or something else that is not a file.` | Name the database file, not its folder. |
| `<file>: there is no folder <folder>. Make it first.` | Make the folder. If it is there and its name has letters with accents, set a UTF-8 character set, for example `LC_ALL=C.UTF-8`. |
| `<file>: something else made this file just now. It was left as it is.` | Another program is writing in that folder. Look at the file, then try again. |
| `<file>: this computer cannot use this file name. If it has letters with accents, set a UTF-8 character set, for example LC_ALL=C.UTF-8.` | Do as it says, or use a name with plain letters only. |

### At a backup

| Kiblet says | What to do |
|---|---|
| `<file>: there is no database here. Nothing was made.` | Check the name of the database and the folder you are in. If both are right and one of them has letters with accents, set a UTF-8 character set, for example `LC_ALL=C.UTF-8`. |
| `<file>: this database has layout <number>, and this Kiblet has layout <number>. Use the Kiblet that runs this database.` | Make the backup with that Kiblet. |
| `<file>: this file exists already. It was left as it is. Choose another name.` | Choose a new name for the backup. |
| `<file>: Kiblet or SQLite uses this name beside <file>. Choose another name for the backup.` | Choose another name, for example one that ends in `.kiblet.gz`. |
| `<folder>: the backup could not get its name here, for which Kiblet needs a hard link (...). Choose another folder.` | Back up to a local disk, then copy the file. |
| `<file>: this database is damaged. ... No backup was made.` | See below. |

**A damaged database.** First make the backup into a folder on another disk: the copy that Kiblet checks may itself have been damaged on the way. If the message stays, stop the server, and restore your newest good backup as described under "Restore", which keeps the damaged files. Then check the disk.

### At a restore

| Kiblet says | What to do |
|---|---|
| `<file>: there is no such file.` | Check the name of the backup. |
| `<file>: in the way. A backup is restored only where there is no database and none of these files. Choose another place, or move them away.` | Restore to another place, or move the named files into a new folder. See "Restore" above. |
| `<file>: this backup is damaged. ...` | Use another backup. If you copied this one, copy it again from the original. |

A restore can also say `this is not a Kiblet database` or `Use a newer Kiblet` about a backup. It also refuses a backup whose name Kiblet or SQLite uses beside the database: rename the backup.

### Anything else

Any other failure looks like `<file>: <kind of failure>: <details>`, for example `AccessDeniedException` when you may not read or write the file, or a message that the disk is full. Fix the cause, then run the command again.

`<file>: SQLException: Error opening connection`, with a long report before it, means that Kiblet could not load SQLite. It needs a temporary folder that exists and from which programs may run. To name another one: `java -Dorg.sqlite.tmpdir=<folder> -jar kiblet-server.jar`.
