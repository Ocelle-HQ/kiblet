# Running Kiblet

This page tells you where Kiblet keeps its data, how to make a backup and bring it back, and what to do when Kiblet refuses something. [Who may use Kiblet](access.md) tells you how to sign in, give agents keys and put Kiblet behind a proxy.

You need Java 25 and the file `kiblet-server.jar`. `./gradlew verify` builds it into `kiblet-server/build/libs/`. Run the commands on this page as the same user that runs the server: nobody else can read Kiblet's files.

You can run Kiblet, sign in, make projects and keys, back it up and restore it. It can copy the approved rules of projects into [charters](charter.md). It can follow your decision records: see [Sources](sources.md). [Agents](agents.md) can ask for approved rules, propose new ones, report work that breaks a rule and ask for an exception. You approve rules [by hand](access.md#approve-a-rule-by-hand) or with [an app of the owner](approving-app.md), and you answer requests for an exception [the same way](access.md#answer-a-request-for-an-exception-by-hand).

## Where the data is

Without a storage adapter, the rules and projects are in one file, the database. With a [storage adapter](adapters.md), they are elsewhere: `backup` and `restore` are for SQLite only, and a change of `kiblet.store` moves no data.

The owner account, the sign-ins and the keys of agents are in a second file, the [access file](access.md#the-access-file), with every adapter. **It is not in a backup.**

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
- `kiblet-access.db` is the access file, unless the setting `kiblet.access-file` names another. It has files of its own beside it, such as `kiblet-access.db.lock` and `kiblet-access.db-journal`; treat them like those of the database.

**Never give two servers the same access file**, and never delete or move it while the server runs.

### Move the database

1. Stop the server.
2. Move the database and the access file into a new folder, with every file whose name starts with `kiblet.db` or `kiblet-access.db`. A `-journal` file must go with its file when it is there. Do not rename the files.

```bash
mkdir moved &&
mv data/kiblet.db* data/kiblet-access.db* moved/
```

If you have no access file yet, leave that part out. If the setting `kiblet.access-file` names it, it stays where the setting says.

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
- A backup holds **no owner account, sign-in or key**, but a copy of the whole folder or computer does. See [Backups and copies](access.md#backups-and-copies).
- Each backup carries a checksum. It finds damage, for example from a bad disk or a transfer that broke off. It does **not** find a change that someone made on purpose. Keep backups where only trusted people can write.
- The backup folder needs hard links. Many USB sticks and some network drives have none. Make the backup on a local disk, then copy the finished file there.
- A backup on the same disk as the database is lost together with it. Copy backups to another place.
- A slow backup folder can hold up changes. After about 10 seconds a change is refused as busy, and nothing of it is stored. Back up to a fast local disk and copy the file afterwards.
- A backup that was killed can leave files named `kiblet-backup-*.tmp`, `kiblet-backup-*.tmp-journal` and `kiblet-backup-*.gz.tmp`. Only you can read them. They are never in the way, and you can delete them when no backup is running.
- Before you use a newer Kiblet, make a backup with the Kiblet you have now. See [Upgrade](#upgrade).

## Upgrade

A newer Kiblet can change the layout of the database at its first start. The older one cannot use it afterwards. So keep the old `kiblet-server.jar`, and do this before the first start of the new one:

1. Look how large the database is. **Keep twice as much free disk space for the first start**, and some more for the backup. If the database is older than layout 4, or you do not know, keep three times the size of the database free.
2. Keep a copy of the jar you have now, and make a backup with it. This also works while the server runs.

```bash
mkdir -p old && cp kiblet-server.jar old/
mkdir -p backups
java -jar kiblet-server.jar backup kiblet.db backups/before-upgrade.kiblet.gz
```

3. Stop the server, put the new jar in place of the old one, and start it.

**During the upgrade Kiblet does not answer yet:** its port refuses connections. The log says `An older database is changed from layout` with both numbers. Do not stop Kiblet then. The [service](access.md#as-a-service-on-linux) and the [container](access.md#in-a-container) of our guide wait as long as it takes. If you have set a start timeout, or a health check that restarts Kiblet, give it at least a minute, and more for a large database.

The upgrade to database layout 5 makes an index of the words of all rules, with which [you find rules](approving-app.md#find-a-rule) and Kiblet finds rules that may look alike. The file gets larger: in our test by about a third with 3,000 long approved rules (about 7 KB for each), by about half with 10,000 short ones (about 850 bytes for each), and by about 4 percent with 3,750 long waiting proposals. On our computer, with `-Xmx256m`, the first start took about 27 seconds for a database of 600 MB, about 13 for one of 60 MB with 3,000 long rules, and about 6 for one of 16 MB with 10,000 short rules; a later start about 3. From layout 4, the first start needed about as much free disk as the file grew: at most about 30 MB here.

A database older than layout 4 needs more: the upgrade also keeps a second copy of what the approved and the waiting rules say. With many short rules, such a file grew by up to 2.4 times its size when we tried, from 6.1 to 20.9 MB. So keep three times its size free.

The upgrade to database layout 6 adds what the [overview](approving-app.md#the-overview) needs: one entry for each decision record that your sources ever read, so that a rule can keep which record it comes from, and for each record whether an agent may name its report. It changes nothing that was there. The file grows by about 280 bytes for each record with two reports, and about 55 more for each further report: in our test by 14 MB for 50,000 records, which is half a percent of a file of 2.9 GB with long records and rules, and 10 percent of one of 140 MB with short ones. Later, each rule or new version that an agent proposes from a record adds about 100 bytes, and so does each new report about a record.

On our computer with four processors and `-Xmx256m`, the first start with these two files answered after 6 to 7 seconds, or up to 10 when the large file was not in the memory of the system yet; a later start after about 3.5. It needed about as much free disk as the file grew, 15 MB here. Keeping free twice the size of the database, as above, is more than enough for this step.

The upgrade reads the notes that Kiblet keeps about each record, with a line for each changed heading. A database in which the notes of one record have some 50 million characters needs more than 256 MB of memory for it. The start then ends with an `OutOfMemoryError` and the database stays unchanged, at layout 5: start again with more memory, for example `-Xmx1g`. A Kiblet from before layout 6 needs as much to list the reports of such a database.

An older Kiblet refuses a database with layout 6 and changes nothing in it.

If there is too little room, the new Kiblet does not start and says that the disk is full. Nothing is lost then: make room and start it again.

To go back to the older Kiblet, restore that backup with the old jar, here `old/kiblet-server.jar`. Stop the server, and move the files of the newer database away first:

```bash
mkdir newer &&
mv kiblet.db* newer/
java -jar old/kiblet-server.jar restore backups/before-upgrade.kiblet.gz kiblet.db
```

This is also the only way back from the first Kiblet that asks again about a [text that was left out](sources.md#after-a-no), also if both have the same database layout. **Do not use an older Kiblet on this database.** With an older layout it refuses to start. With the same one it starts, but it does not know what this one notes about such a text. So its requests about records fail, or it gives agents a text again that you left out.

Then start the old jar. **Everything after the backup is lost**, as with any [restore](#restore). The access file stays as it is.

## Restore

A restore brings a backup back. It works only where there is no database, so it cannot overwrite one.

**A restore undoes everything after the backup.** Check this after a restore, before anyone relies on the rules:

- Rules that you withdrew or replaced are in force again. If they were allowed in public projects, they are again.
- A project that you made public is private again. It then gets all its rules and their sources, also those that you never allowed in public.
- A project that you made private is public again.
- A yes to an [exception](approving-app.md#requests-for-an-exception) that was taken back, or that had ended, after the backup can count again. A request that you answered after the backup waits again. Requests and drift reports stored after the backup are gone.
- What Kiblet noticed in your [sources](sources.md) since the backup is gone, with the answers to questions and the marks "dealt with". A restored Kiblet reports again what it had noticed after the backup.

**With [charters](charter.md) on, take the three `kiblet.charter` settings out before the first start after a restore.** Otherwise the charters get the restored rules within seconds: also those you had withdrawn, and, for a project that you made public after the backup and that is private again, all its rules at once. Check the rules and which projects are public, put them right, then put the settings back and restart. A project that you made after the backup is not in the restored database: it says `no-project`, and its charter keeps its old rules until you [remove it](charter.md#remove-a-charter).

A restore does not change the access file: the password, the sign-ins and the keys stay as they are now. **After a restore, look through the [keys](access.md#a-key) of each project.** Never put back an old access file.

To restore into a new folder:

```bash
mkdir -p restored
java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz restored/kiblet.db
```

The first name is the backup, the second the database to make. The command tells you the time of the last change in the restored database, or that there is none yet.

When it says `Restored`, start the server with that database:

```bash
java -jar kiblet-server.jar --kiblet.database=restored/kiblet.db --kiblet.access-file=kiblet-access.db
```

The second setting names the access file that you used so far. Without it the server looks beside the restored database, finds none, and starts with no owner account and no keys. Give the commands `make-owner` and `new-password` the same two settings.

To restore over the database you use now:

1. Stop the server.
2. Move the old files into a new folder. Keep them until you are sure the restore is what you wanted.

```bash
mkdir old-1 &&
mv kiblet.db* old-1/
```

This moves every file whose name starts with `kiblet.db`: the database and the files that belong beside it. The access file stays where it is. **Use a new folder for every restore**, or the files of an older one would be replaced. If `mkdir` says that the folder exists, nothing was moved: take the next number, `old-2`, in both lines.

3. Restore:

```bash
java -jar kiblet-server.jar restore backups/kiblet-monday.kiblet.gz kiblet.db
```

4. Only when the command said `Restored`: start the server and check the rules, the exceptions, the public permissions, and which projects are public.

A restore that is cut off leaves no database, and you can run it again. In one case it leaves the complete database and still reports a failure; the next try then says that the database is in the way. The database is ready: start the server with it.

A restore unpacks the whole database first. It needs that much free space for a while, also when the backup is then refused.

## What can be lost

- Everything after your last backup, if the disk fails or the database is damaged or deleted.
- Power cut: Kiblet asks the disk to store every change before it answers. Our tests can kill the program, but no test of ours can prove what a disk does when the power goes. Some disks report that data is stored before it is. On macOS, one step of SQLite does not ask the disk to empty its cache, so a power cut just after an answer can still undo that one change. Kiblet was not tried on macOS.
- A full disk: a change usually fails at the very end. Then Kiblet cannot tell whether it was stored, and refuses everything until you restart it. Free some space, restart the server, and look whether the change is there.

## When a project becomes public

A public project gets only rules that are allowed in public, and no source of a rule. For its agents, the proposals start afresh: they no longer see what they proposed before, and can propose it again. You keep all of it. If the project becomes private again, its agents see their old proposals again.

Look at these points before you make a project public. Its agents can still see or notice:

- The rules that are allowed in public, and the names of its kinds of work.
- Reports of [sources](sources.md) that are open to public projects. A report that was done before does not come back, and the agents are not told why.
- That a rule they had is gone, but not why.
- That one of their proposals has ended, because the rule got a newer version or a yes. They do not see what that version says, or that there was a yes.
- That a person said yes to a proposal without allowing it in public. If the project never got a version of that rule, the list still says "waiting", but the agent can no longer propose a new version of that rule.
- The number of a version. It shows that a rule had other versions.
- That only a person can write a new version of a rule. This can show that an earlier version was for another project or for all.
- That the [limits](agents.md#limits) of a key also count what it did before: proposals, drift reports and requests for an exception. At the limit for requests, and at that for proposals, the answer gives the time when the next is possible. It tells when the oldest counted one was stored, also if that was before the project became public.

So before you make a project public, withdraw its keys and make [new ones](access.md#a-new-key-when-a-project-becomes-public). Drift reports and requests from before are not there for its agents, also not if the project becomes private again. You keep them, and you can see them, but a request from before can no longer be answered or taken back.

What an agent has read before stays with it.

## Many agents at once

Kiblet answers one question to the database at a time, so agents wait for each other, also those of other projects. Normally nobody notices. An agent, or a program with its key, can also send hundreds of calls at once. So at most four calls of tools of one project run at the same time. The next ones wait for up to 10 seconds, and then get the answer that Kiblet is busy. Nothing was done then, and the agent can try again in a minute.

Other projects still wait a little. We measured on a computer with four processors:

| What one project sent at once | Longest wait of another project |
|---|---|
| 300 calls for the list of records, while 2,000 records of 15 KB waited | 7 seconds |
| 330 calls for rules, with 3,000 very long rules, while another program locked the database for 9 seconds | 14 seconds |

These times hold only while fewer programs are connected than Kiblet lets in at once. With all 341 connections of a server with 256 MB of memory busy with long texts, and the database locked, a call took up to 26 seconds.

In both cases of the table about nine of ten calls of the first project got the answer that Kiblet is busy. If several projects do this at once, the others wait longer. If a key does it without need, [withdraw it](access.md#a-key).

Hundreds of waiting calls can also make a stop of the server take a little longer than 10 seconds; we measured up to 12. Two databases that were stopped in this way were intact.

Proposals that wait, were rejected or have ended hardly make the calls of other projects slower. We filled ten projects with 125 of the longest proposals each, for all projects, in text that is not in Latin letters, once all waiting and once all rejected. A call of another project usually took at most 2 milliseconds longer than without them, and with 30 such projects at most 3 milliseconds. These are the medians of 60 calls of each kind. A single new proposal could take about 0.1 seconds.

A project pays for its own proposals. With 1,000 rejected ones, its list of proposals took 0.14 seconds, not 0.01; its other calls usually took at most 3 milliseconds longer. With 125 of the longest waiting, its list took 0.2 seconds, and up to 1.3 seconds when eight such projects asked at once.

What one project has waiting is [limited](agents.md#limits) to 5,000,000 characters, which is 125 of the longest. We filled 30 projects to this limit: a server with 256 MB of memory (`-Xmx256m`) started, answered eight calls at once from eight of these projects, and let the owner list and reject all of the proposals. Your approving app waits for long proposals: the first page of 20 of the longest took about 2 seconds with these 30 projects, and 0.7 seconds with ten. A new rule of the owner took 0.02 seconds. The limit does not count approved rules or what the owner proposes, and it is for each project, not for the whole server. A project that you make public starts again at nothing.

Thousands of long approved rules make calls slower and need memory. With 3,000 rules of 9,000 characters and `-Xmx256m`, one call for rules took 0.4 seconds, and eight at once up to 5 seconds.

A new proposal takes longer with many rules, mostly because Kiblet reads all rules that the project gets. The search for rules that may look alike adds less: about a fifth of the time with 10,000 short rules. On our computer, a short proposal with 40 search words took about 0.14 seconds with 3,000 long rules, and about 0.3 seconds with 10,000 short ones. If many rules share very many words, it adds more: with 5,000 short rules that had 50 words in common, a proposal took about 0.23 seconds, and 0.1 without the search. Your search for words took about 0.1 seconds with 30 projects of 125 long waiting proposals each.

With [charters](charter.md) on, Kiblet needs more memory while it makes one. With 3,000 rules of 9,000 characters, give it at least `-Xmx384m`; the process then used up to 669 MB of memory ([the numbers](charter.md#limits-and-memory)).

The [overview](approving-app.md#the-overview) takes longer with every version of a rule that was ever stored, also a rejected or ended one: about 11 microseconds for each on our computer, so one second at about 90,000. Agents wait while an overview is computed; Kiblet computes only one at a time, so they get their turn between two of them.

Rejected and ended proposals are kept for good, and Kiblet cannot remove them yet. They take room on the disk: one of 40,000 characters takes about 90 KB, or about 55 KB in Latin letters, and its search words come on top: with the longest, not in Latin letters, about 120 KB in all. One key can store 200 proposals in 24 hours, so less than 25 MB. While a proposal waits, it takes up to about twice that room. The file does not get smaller after the answer, but Kiblet uses the free room again.

Drift reports and requests for an exception are kept for good, too, and Kiblet cannot remove them yet. A project can have 20 requests that wait.

A key has [limits](agents.md#limits) for proposals, drift reports and requests. Kiblet counts with the clock of the computer. If a key is at its limit and you then set the clock far back, the key stays there until the time that the refusal names, or until you restart Kiblet.

## Is Kiblet well?

```bash
curl http://127.0.0.1:8080/actuator/health
```

If Kiblet has a [certificate of its own](access.md#your-own-computer-with-agents-on-it), add `--cacert /opt/kiblet/kiblet.crt` and write `https`. The answer is `{"status":"UP"}`, or `503` with `{"status":"DOWN"}`. `UP` means that the database (or the storage of your adapter) and the access file answered a short question. Kiblet asks them at most once in 10 seconds. If they take more than 3 seconds, for example while a large [source](sources.md) is compared, you get the last answer; after a minute it is `DOWN`. Right after a start there is no last answer yet: then it is `DOWN` until the first one, and the log says `have not answered in 3 seconds`. The log says why it is `DOWN`, in a line that starts with `Health is DOWN:`.

**Health does not find all damage, and it is no replacement for backups.**

The log line `The MCP library answered with the error -32601` is no fault: an agent tool asked for something that Kiblet does not offer. Some do so each time they connect, and then go on.

A request can also answer `503` with `"code":"storage-failed"`: the database or the access file failed, and the log has the cause. If it does not go away, start the server again.

## When Kiblet refuses

A refusal names the file or the setting and says what is wrong. A command prints one line and ends with exit code 1. A server does not start, and the message is the last thing it prints. Wrong use of a command prints the five ways to call Kiblet, with exit code 2.

In the messages below, `<file>`, `<folder>` and `<number>` stand for what Kiblet prints.

### At a server start, a backup or a restore

The same messages can come for the access file, some of them with `access file` in place of `database`. Look at the file name at the start.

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
| `<file>: this is not a Kiblet access file. It was left as it is.` | Check `kiblet.access-file`. It must not name the database or another file. |
| `<file>: the access file failed; ... The cause: ...` | If the cause says `malformed`, the file is damaged. Move it into a new folder, with every file whose name starts with its name, and start the server. Then [make the owner account](access.md#first-start) and the keys again. For another cause, fix that first. |
| `<file>: this file was in use for 10 seconds. ...` | Try again. If it stays, `kiblet.access-file` names the database of a running server: name another file. |

### Settings that stop a server start

| Kiblet says | What to do |
|---|---|
| `kiblet.origins: '<value>' is not the origin of a web page ...` | Write it as the message shows, see [Web pages as apps](access.md#web-pages-as-apps). |
| `kiblet.proxies: '<value>' is not the address of a proxy, ...` | Give an address or a network such as `192.0.2.0/24`. A network with `/0` is refused. |
| `The settings server.tomcat.remoteip.* and server.forward-headers-strategy cannot be used with Kiblet. ...` | Remove them and name your proxies in `kiblet.proxies`. |
| `Kiblet cannot be started with server.http2.enabled. ...` | Remove the setting. The proxy can speak HTTP/2. |
| A message about a setting that starts with `kiblet.charter` | See [Charters](charter.md#the-settings-of-kiblet). |
| `... has a ${...} in its value that cannot be replaced.` | Kiblet reads `${...}` as the name of another setting. Set that one, or give the value without it. |

### At `make-owner` and `new-password`

| Kiblet says | What to do |
|---|---|
| `The password is asked on a terminal, and there is none here. ...` | Run it in a terminal. In a container use `docker exec -it`. |
| `<file>: there is an owner account already. new-password sets a new password.` | Use `new-password`. |
| `<file>: there is no owner account here. ...` | Check the settings and the folder. If they are right, use `make-owner`. |
| `<file>: this file belongs to the account <name>. Run the command under that one.` | Run it under that account. |
| `The password needs at least 15 characters and at most 72 bytes.` | Choose such a password. |
| `The two passwords are not the same. ...` | Type the same one twice. |
| `The name is longer than 100 characters.`, `The name has a character that cannot be used: ...`, `The name has nothing in it that can be seen.` | Type another name. |
| `Not every letter that was typed could be read. ...` | Set a UTF-8 character set, for example `LC_ALL=C.UTF-8`. |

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
