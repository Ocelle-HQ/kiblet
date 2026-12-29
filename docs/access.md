# Who may use Kiblet

One person, the **owner**, runs Kiblet. An app of the owner **signs in** with the owner's password. An agent gets a **key** for one project. Everybody else gets a refusal.

This page tells you how to set that up, how to reach Kiblet from another computer, and what to do when a secret leaks. [Running Kiblet](operating.md) is about the data and the backups.

## First: keep agents away from Kiblet's files

**An agent that runs under the same computer account as Kiblet can make the owner account, set a new password, or change the access file, and then approve as the owner.** That the password is asked on a terminal does not stop it.

So do one of these:

- Run Kiblet on a computer where no agent runs.
- Run Kiblet under a computer account of its own, which agents cannot use.
- Run Kiblet in a container that agents cannot reach.

An agent that may use `sudo` without a password, or that may use Docker, can get to everything on the computer. It does not count as kept away.

Only the account of Kiblet may be able to write the settings, the folder of the access file and the folder of the database.

On your own computer, an agent may also find your password in a file or a note, or use an app that you left open.

## The access file

The owner account, the sign-ins and the keys are in the **access file**. Passwords, keys and sign-ins are not in it in readable form.

- It is beside the database. Its name is the name of the database without `.db`, with `-access.db` added: `kiblet.db` gives `kiblet-access.db`. To put it elsewhere, use the setting `kiblet.access-file`.
- Its folder must exist, and Kiblet must be able to write there. Kiblet makes the file so that only its own account can read it. If you ever copy it, keep it so: `chmod 600`.
- The server writes its full path into the log at each start: `Access file in use: ...`
- It is **not** in a backup. See [Backups and copies](#backups-and-copies).

## First start

Two commands work with the owner account:

- `make-owner` asks for your name and twice for a password, and makes the account.
- `new-password` asks twice for a new password, sets it and ends all sign-ins.

Both ask on a terminal only. They do not take the password from a file, a pipe or the command line. Kiblet keeps your name in its history. A password needs at least 15 characters and at most 72 bytes; a letter with an accent counts as more than one byte.

Four things matter for both commands:

- **Run them under the account of the server.** The command that makes the access file makes it its own, and later a command under another account is refused. If you set `logging.file.name`, a command also writes the log file, and the server must still be able to write it.
- **Give them the same settings as the server**, or they work on another file. The easiest way is a file `application.properties` in the folder where the server starts, and to run the commands in that folder. Look at the path that the command prints.
- **Set a UTF-8 character set**, for example `LC_ALL=C.UTF-8`, and use a terminal that writes UTF-8 (most do). Otherwise a letter such as `ä` cannot be read. Kiblet does not notice every wrong setting, and then your password does not work in an app.
- They work while the server runs.

You need Java 25 and `kiblet-server.jar`.

### To try it on your own computer

This is for a first look. Do not use it with agents that run on the same computer: see the first part of this page.

In an empty folder, with `kiblet-server.jar` in it, make the owner account:

```bash
export LC_ALL=C.UTF-8
java -jar kiblet-server.jar make-owner
```

Then start the server:

```bash
java -jar kiblet-server.jar
```

Leave the server running and use a second terminal for [the next part](#sign-in-make-a-project-and-a-key).

### As a service on Linux

This makes an account `kiblet` that only Kiblet uses. Run it in the folder that holds `kiblet-server.jar`, as a user who may use `sudo`:

```bash
sudo useradd --system --user-group --create-home --home-dir /var/lib/kiblet --shell /usr/sbin/nologin kiblet
sudo chmod 700 /var/lib/kiblet
sudo mkdir -p /opt/kiblet
sudo cp kiblet-server.jar /opt/kiblet/
sudo chmod 644 /opt/kiblet/kiblet-server.jar
sudo -u kiblet env LC_ALL=C.UTF-8 sh -c 'cd /var/lib/kiblet && java -jar /opt/kiblet/kiblet-server.jar make-owner'
```

The data is then in `/var/lib/kiblet`. Settings go into `/var/lib/kiblet/application.properties`. To start the server with systemd, save this as `/etc/systemd/system/kiblet.service`:

```ini
[Unit]
Description=Kiblet

[Service]
User=kiblet
WorkingDirectory=/var/lib/kiblet
Environment=LC_ALL=C.UTF-8
ExecStart=/usr/bin/java -jar /opt/kiblet/kiblet-server.jar
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now kiblet
```

If Java is not at `/usr/bin/java`, write its full path in `ExecStart`. Set the password again later with the last command above and `new-password` in place of `make-owner`.

### In a container

There is no Kiblet image. This example uses a Java image, keeps the data in `/srv/kiblet` and the jar in `/opt/kiblet`, and runs the server under the user number 10001:

```bash
sudo mkdir -p /srv/kiblet /opt/kiblet
sudo chown 10001:10001 /srv/kiblet
sudo chmod 700 /srv/kiblet
sudo cp kiblet-server.jar /opt/kiblet/
sudo chmod 644 /opt/kiblet/kiblet-server.jar
docker run -d --name kiblet --restart unless-stopped --user 10001:10001 \
  -e LC_ALL=C.UTF-8 -w /data -v /srv/kiblet:/data -v /opt/kiblet:/app:ro \
  -p 127.0.0.1:8080:8080 \
  eclipse-temurin:25-jre java -jar /app/kiblet-server.jar --server.address=0.0.0.0
```

Then make the account in the running container. The `-it` gives the command its terminal:

```bash
docker exec -it -e LC_ALL=C.UTF-8 kiblet java -jar /app/kiblet-server.jar make-owner
```

- `--server.address=0.0.0.0` is needed inside a container. The `127.0.0.1:` in `-p` keeps the port on this computer. Other containers on the same Docker network can reach it too.
- A proxy on the host usually reaches a container from the address of the Docker network, not from `127.0.0.1`. Name that address in `kiblet.proxies`, and read [When agents run on the computer of the proxy](#when-agents-run-on-the-computer-of-the-proxy).
- Settings for both the server and the commands go into `/srv/kiblet/application.properties`. A setting at the end of `docker run` is not seen by `docker exec`.

## Sign in, make a project and a key

An app of the owner does these steps for you. Here they are by hand, for `bash` with `curl`. The commands read the password without showing it, so that it is not in the history of your shell, and not in the list of running programs.

**Write `127.0.0.1`, not `localhost`.** Kiblet listens only there. `localhost` can also mean `::1`, where another program can listen and get your password. And never put a password, key or sign-in into an address (URL): addresses can end up in logs.

`KIBLET` is the address of Kiblet. Behind a [proxy](#reach-kiblet-from-another-computer) it is that of the proxy, such as `https://kiblet.example`. The first line keeps `curl` from a web proxy that your computer may use: it would get the password in readable form.

```bash
export no_proxy=127.0.0.1
KIBLET=http://127.0.0.1:8080
json() { printf '%s' "$1" | sed 's/[\\"]/\\&/g'; }
auth() { printf 'Authorization: Bearer %s\n' "$1"; }
```

**1. Sign in.** Run this line alone and type your password:

```bash
IFS= read -rsp 'Password: ' PASSWORD; echo
```

Then sign in. The answer holds a sign-in, which works for 12 hours.

```bash
ANSWER=$(printf '{"password":"%s","app":"curl"}' "$(json "$PASSWORD")" |
  curl -sS -H 'Content-Type: application/json' --data-binary @- "$KIBLET/owner/sign-ins")
SIGNIN=$(printf '%s' "$ANSWER" | sed -n 's/.*"signIn":"\([^"]*\)".*/\1/p')
printf '%s\n' "$ANSWER" | sed 's/"signIn":"[^"]*"/"signIn":"(not shown)"/'
```

Look at `passwordSetAt` in the answer. It is when the password was last set, in UTC. If that was not you, see [When something leaks](#when-something-leaks).

**2. Make a project.**

```bash
curl -sS -H @<(auth "$SIGNIN") -H 'Content-Type: application/json' \
  -d '{"id":"demo","name":"Demo","kinds":["backend"]}' "$KIBLET/owner/projects"; echo
```

**3. Give a fresh proof.** To make a key, Kiblet asks for the password again. The proof lasts 10 minutes.

```bash
printf '{"password":"%s"}' "$(json "$PASSWORD")" |
  curl -sS -H @<(auth "$SIGNIN") -H 'Content-Type: application/json' --data-binary @- "$KIBLET/owner/proof"; echo
unset PASSWORD
```

**4. Make a key.** This one ends after 90 days. `date -d` needs Linux; elsewhere write the end yourself, such as `END=2030-03-31T00:00:00Z`.

```bash
END=$(date -u -d '+90 days' +%Y-%m-%dT%H:%M:%SZ)
ANSWER=$(curl -sS -H @<(auth "$SIGNIN") -H 'Content-Type: application/json' \
  -d "{\"name\":\"My agent\",\"end\":\"$END\"}" "$KIBLET/owner/projects/demo/keys")
KEY=$(printf '%s' "$ANSWER" | sed -n 's/.*"key":"\([^"]*\)".*/\1/p')
printf '%s\n' "$ANSWER" | sed 's/"key":"[^"]*"/"key":"(not shown)"/'
```

**The key is shown only once.** `printf '%s\n' "$KEY"` prints it. Put it where your agent keeps its secrets.

**5. The agent asks.** With its key, an agent reaches only the addresses of its project. Today there is one, to try the connection:

```bash
curl -sS -H @<(auth "$KEY") "$KIBLET/agents/demo"; echo
```

The answer has the `project`, the `end` of the key, and `nameInHistory`: how the history names what is done with this key. On any other address the same key gets `401` with `"code":"refused"`.

All addresses of the owner are in [`openapi/owner.yaml`](../openapi/owner.yaml).

## Sign in once with each app before agents get access

After a few wrong passwords, Kiblet makes the place they came from wait, longer each time, up to 15 minutes. The answer is then `429` with `"code":"wait"`. A place is mostly the address of a visitor; all programs that reach Kiblet directly from its own computer count as one. Visitors behind one address, such as those of one office, share one waiting time.

So a program that guesses all the time from your own address, or from very many addresses, can keep out an app that never signed in, for as long as it runs. An app that signed in before is not kept out: it sends its last sign-in as `earlier` with the password, also after that sign-in has ended. Kiblet remembers it for 90 days. So sign in once with each app now. The `curl` commands above do not send `earlier`.

If an app is kept out all the same: stop the program that guesses, or block its address, or sign in from another computer. A new password does not end a wait.

## Reach Kiblet from another computer

Kiblet listens on `127.0.0.1` only, and speaks plain HTTP. **Do not let it listen on an outside address without encryption:** your password would travel in readable form. Put a **proxy** before it that makes the encrypted connection (HTTPS).

Use one also when agents run on the same computer as Kiblet. While Kiblet is stopped, another program can take its port, and your app would send it your password. With an encrypted connection whose certificate the app checks, that does not work. Or keep the agents in a container or on another computer.

Do two things:

1. Name the proxy to Kiblet in `application.properties`. For a proxy on the same computer:

   ```properties
   kiblet.proxies=127.0.0.1
   ```

2. Let the proxy **replace** the header `X-Forwarded-For` with the address of the visitor, as below.

The reason: without the header, every visitor seems to come from the proxy, and shares its waiting time. And if the proxy only hands the header on, a visitor can write any address into it, and Kiblet believes it.

### nginx

A complete file, for example `/etc/nginx/conf.d/kiblet.conf`. Put your name and your certificate files in it.

```nginx
# Requests that one visitor address may have in progress at the same time.
limit_conn_zone $binary_remote_addr zone=kiblet:10m;

server {
    listen 443 ssl;
    server_name kiblet.example;
    ssl_certificate     /etc/nginx/kiblet.crt;
    ssl_certificate_key /etc/nginx/kiblet.key;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header X-Forwarded-For $remote_addr;
        limit_conn kiblet 20;
    }
}
```

**nginx sends no `X-Forwarded-For` of its own unless told:** it hands on what the visitor wrote. So keep the line.

### Caddy

A complete `Caddyfile`. Caddy gets a certificate for a public name by itself.

```caddyfile
kiblet.example {
	reverse_proxy 127.0.0.1:8080 {
		header_up X-Forwarded-For {remote_host}
	}
}
```

Caddy does not limit the connections of one address by itself. Do that in the firewall.

### Which addresses to name

- Name only your proxies. Whoever can reach Kiblet from a named address can invent visitor addresses, and is then not slowed down. So name no network that visitors come from.
- A network is written as `192.0.2.0/24`, and several entries have a comma between them.
- With several proxies in a row, the first one replaces the header, the others add to it, and all are named.
- Do not set `server.forward-headers-strategy`, `server.tomcat.remoteip.remote-ip-header` or `server.tomcat.remoteip.protocol-header`: Kiblet does not start with them. Nor with `server.http2.enabled`; the proxy can speak HTTP/2 to the outside.

### When agents run on the computer of the proxy

Then they can reach Kiblet's port and invent addresses. Let only the proxy reach that port, for example with a container network of their own for the proxy and Kiblet.

If you cannot do that, leave `kiblet.proxies` empty and let the proxy **remove** the headers. For nginx, in place of the `X-Forwarded-For` line:

```nginx
proxy_set_header X-Forwarded-For "";
proxy_set_header Forwarded "";
```

For Caddy, in place of the `header_up` line:

```caddyfile
header_up -X-Forwarded-For
header_up -Forwarded
```

Then all visitors behind the proxy share one waiting time, and anyone who can reach the proxy can keep out an app that never signed in.

### `proxy-setting`

A sign-in that answers `403` with `"code":"proxy-setting"` came with `X-Forwarded-For` or `Forwarded` from an address that `kiblet.proxies` does not name, or with a header that Kiblet cannot use. Name the proxy and let it send `X-Forwarded-For`, or let it remove both headers. The password was not checked.

### Too many connections

Kiblet takes as many connections at the same time as its memory allows, at most 8,192. Someone who opens that many and holds them keeps everyone else out. When the connections end, Kiblet answers again, unless its memory ran out: then the process ends, and systemd or Docker starts it again if you set it up as above. That can happen while a large [source](sources.md#limits) is read. So limit the connections of one address in the proxy or the firewall. nginx passes a request on only when it has all of it, and the file above limits how many requests of one address are in progress at once. It does not count connections that send nothing; limit those in the firewall. If you set `server.tomcat.max-connections` yourself, count 512 KB of Java's memory for each.

### A separate management port

If you set `management.server.port`, set `management.server.address=127.0.0.1` too. Without it, that port listens on every address.

## Web pages as apps

A web page in a browser may use Kiblet only if its **origin** is named: the scheme, the host and the port if it is not the usual one, without anything after it.

```properties
kiblet.origins=https://app.example
```

Several have a comma between them. This is also needed when the page comes from the same address as Kiblet, behind your proxy. Apps that are not web pages need no setting. An entry of a wrong form stops the start.

## When something leaks

Sign in first, as above. These commands work with that sign-in.

### A key

Withdraw it. It is refused from the next request on. This needs no fresh proof, so that it is quick.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/projects/demo/keys"; echo
```

Take the `id` of the key from the list:

```bash
IFS= read -rp 'Id of the key: ' ID
```

```bash
curl -sS -X DELETE -H @<(auth "$SIGNIN") "$KIBLET/owner/projects/demo/keys/$ID"
```

Then make a new key for your agent.

### A sign-in

List the sign-ins and end the one that leaked. To end all of them, set a new password.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/sign-ins"; echo
IFS= read -rp 'Id of the sign-in: ' ID
```

```bash
curl -sS -X DELETE -H @<(auth "$SIGNIN") "$KIBLET/owner/sign-ins/$ID"
```

Whoever had it could make and change projects, make a project public and withdraw keys. For 10 minutes after you gave a proof with it, they could also make keys and make a project private. Look through the projects, and the keys of each:

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/projects"; echo
```

### The password

Do this when the password leaked, when it suddenly does not work, when `passwordSetAt` shows a time that you do not know, or when your app may have sent it to a program that is not your Kiblet.

1. Set a new one, under the account of the server: `java -jar kiblet-server.jar new-password` (as a service or in a container: the commands under [First start](#first-start)). All sign-ins end. **Keys go on working.**
2. Sign in with the new password, and look through the projects and the keys of each project. Withdraw every key that you do not know.

If an agent may have got to the computer account of Kiblet, first move Kiblet or the agent, as in the first part of this page.

## Backups and copies

**A backup holds no owner account, no sign-in and no key.** Restoring one does not change the access file, so it never brings back a withdrawn key, an ended sign-in or an old password.

- On a new computer, you make the owner account and the keys again.
- After a restore into another folder, name the access file, or the server finds none. See [Restore](operating.md#restore).
- After a restore, look through the keys of each project.
- A copy of the whole folder or computer **does** hold the access file. Restoring such a copy brings back the old password and withdrawn keys. Then set a new password and withdraw those keys before others can reach Kiblet.
- Never put back an old access file.

## The log

You may set the level of the whole log to `DEBUG` or `TRACE`: Kiblet keeps passwords, keys and sign-ins out of it. **Do not set the level of single loggers of the web server or of Spring** (names that start with `org.apache` or `org.springframework`): some of them write whole requests, secrets included. At `DEBUG` the log holds the addresses of requests.
