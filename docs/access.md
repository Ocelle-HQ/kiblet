# Who may use Kiblet

One person, the **owner**, runs Kiblet. An app of the owner **signs in** with the owner's password. An agent gets a **key** for one project. Everybody else gets a refusal. This page shows how to set that up, and what to do when a secret leaks. [Running Kiblet](operating.md) is about the data and the backups.

## Which case is yours?

| Your case | What to do | What can still go wrong |
|---|---|---|
| **You only try Kiblet**, and no agent runs on this computer | [Start it under your own account](#to-try-it-on-your-own-computer) | Every program that runs under your account can become the owner. |
| **Your own computer, and agents run on it** | [Give Kiblet an account of its own](#your-own-computer-with-agents-on-it) | An agent under your account can still find your password in a file or a note, use an app that you left open, or change the programs that you start. |
| **A server for a team** | Take a computer where no agent runs. Set up a [service](#as-a-service-on-linux) or a [container](#in-a-container), then a [proxy](#reach-kiblet-from-another-computer) | Whoever manages that computer can become the owner. |

**An agent under the same computer account as Kiblet can make the owner account, set a new password, or change the access file, and then approve as the owner.** Nothing in Kiblet can stop that. The commands ask for the password on a terminal, but an agent can open a terminal too.

Only three things help: another computer account for Kiblet, a container for the agents, or another computer. An agent that may use `sudo` without a password, or Docker, can get to everything on the computer. Then another account does not help.

Only the account of Kiblet may be able to write the settings, the folder of the access file and the folder of the database.

## First start

You need Java 25 and `kiblet-server.jar`. There is no download yet: run `./gradlew verify` in this repository, and take the file from `kiblet-server/build/libs/`.

Two commands work with the owner account, also while the server runs. `make-owner` asks for your name and twice for a password, and makes the owner account. The history shows your name. `new-password` asks twice for a new password, sets it and ends all sign-ins.

A password needs at least 15 characters and at most 72 bytes. A letter with an accent counts as more than one byte. The commands take it only from a terminal, not from a file or a pipe.

Three rules for both commands:

- **Use the account of the server.** Otherwise the server cannot use the files that the command makes.
- **Use the settings of the server.** Otherwise the command works on another file. So write settings into a file `application.properties` in the folder where the server starts, and run the commands in that folder. `make-owner` prints the path of its file before the first question. If it is wrong, stop with Ctrl+C.
- **Set a UTF-8 character set**, for example `LC_ALL=C.UTF-8`, and use a terminal that writes UTF-8 (most do). Otherwise Kiblet can read a letter such as `ä` wrongly, and then your password does not work in an app.

### To try it on your own computer

In an empty folder, with `kiblet-server.jar` in it, make the owner account:

```bash
export LC_ALL=C.UTF-8
java -jar kiblet-server.jar make-owner
```

Then start the server:

```bash
java -jar kiblet-server.jar
```

Leave it running. Use a second terminal for [the next part](#sign-in-make-a-project-and-a-key).

### As a service on Linux

This makes a computer account `kiblet` that only Kiblet uses. Run it in the folder that holds `kiblet-server.jar`:

```bash
sudo useradd --system --user-group --create-home --home-dir /var/lib/kiblet --shell /usr/sbin/nologin kiblet
sudo chmod 700 /var/lib/kiblet
sudo install -D -m 644 kiblet-server.jar /opt/kiblet/kiblet-server.jar
sudo -u kiblet env LC_ALL=C.UTF-8 sh -c 'cd /var/lib/kiblet && java -jar /opt/kiblet/kiblet-server.jar make-owner'
```

The data and the file `application.properties` belong in `/var/lib/kiblet`. Then let systemd start the server:

```bash
sudo tee /etc/systemd/system/kiblet.service <<'END'
[Unit]
Description=Kiblet
[Service]
User=kiblet
WorkingDirectory=/var/lib/kiblet
Environment=LC_ALL=C.UTF-8
ExecStart=/usr/bin/java -jar /opt/kiblet/kiblet-server.jar
Restart=on-failure
# Java ends with 143 after a normal stop.
SuccessExitStatus=143
[Install]
WantedBy=multi-user.target
END
sudo systemctl daemon-reload
sudo systemctl enable --now kiblet
```

If Java 25 is not at `/usr/bin/java`, write its full path in `ExecStart` and in the command `make-owner`. The account `kiblet` must be able to read it, so a Java in your home folder does not work. To set a new password later, use the last `sudo -u kiblet` command with `new-password` in place of `make-owner`.

### Your own computer, with agents on it

**On Linux**, first do the steps for a [service](#as-a-service-on-linux). Then an agent under your account cannot open Kiblet's files. One danger is left: **while Kiblet is stopped, another program can take its port, and your app sends it your password.** So give Kiblet a certificate, and let your app check it:

```bash
sudo -u kiblet sh -c 'cd /var/lib/kiblet && openssl req -x509 -newkey rsa:3072 -nodes -days 365 -subj /CN=kiblet -addext subjectAltName=IP:127.0.0.1 -keyout kiblet.key -out kiblet.crt'
sudo -u kiblet tee -a /var/lib/kiblet/application.properties <<'END'
server.ssl.certificate=file:kiblet.crt
server.ssl.certificate-private-key=file:kiblet.key
END
sudo install -m 644 /var/lib/kiblet/kiblet.crt /opt/kiblet/kiblet.crt
sudo systemctl restart kiblet
```

Kiblet's address is now `https://127.0.0.1:8080`. Your app must trust `/opt/kiblet/kiblet.crt`. If an app warns about the certificate, do not type your password. After 365 days, run the lines with `openssl`, `install` and `restart` again.

For a name in place of `127.0.0.1`, such as `kiblet.test`, write `DNS:kiblet.test` in place of `IP:127.0.0.1`, and put the name into `/etc/hosts`.

**On macOS and Windows** we have not tried this. The idea is the same. Make a second account without administrator rights, with a password that no agent can find. Open a shell under it: `su - kiblet` on macOS, `runas /user:kiblet cmd` on Windows. In a folder that only this account can open, do the steps of [To try it](#to-try-it-on-your-own-computer). The danger with the port is the same there.

**Or put the agents into a container**, on any system. Give it none of your own folders except the code, not the network of the computer (`--network host`), and not the Docker socket. On Linux, such an agent cannot reach `127.0.0.1` of your computer: it needs a [proxy](#reach-kiblet-from-another-computer) to use Kiblet.

### In a container

There is no Kiblet image. This example uses a Java image, keeps the data in `/srv/kiblet` and the jar in `/opt/kiblet`, and runs the server under the user number 10001:

```bash
sudo install -d -o 10001 -g 10001 -m 700 /srv/kiblet
sudo install -D -m 644 kiblet-server.jar /opt/kiblet/kiblet-server.jar
docker run -d --name kiblet --restart unless-stopped --user 10001:10001 \
  -e LC_ALL=C.UTF-8 -w /data -v /srv/kiblet:/data -v /opt/kiblet:/app:ro \
  -p 127.0.0.1:8080:8080 \
  eclipse-temurin:25-jre java -jar /app/kiblet-server.jar --server.address=0.0.0.0
```

Then make the owner account in the running container. `-it` gives the command its terminal: `docker exec -it -e LC_ALL=C.UTF-8 kiblet java -jar /app/kiblet-server.jar make-owner`

- `--server.address=0.0.0.0` is needed inside a container. The `127.0.0.1:` in `-p` keeps the port on this computer. Other containers on the same Docker network can reach it too.
- A proxy outside the container usually comes from the address of the Docker network, not from `127.0.0.1`. Name that address in `kiblet.proxies`.
- Settings for both the server and the commands go into `/srv/kiblet/application.properties`. A setting at the end of `docker run` is not seen by `docker exec`.

## Sign in, make a project and a key

An app of the owner does these steps for you. Here they are by hand, for `bash` with `curl`. The commands keep the password out of the history of your shell and out of the list of running programs.

**Write `127.0.0.1`, not `localhost`.** Kiblet listens only there. `localhost` can also mean `::1`, where another program can listen and get your password. And never put a password, key or sign-in into an address (URL): addresses can end up in logs.

**Set `no_proxy` before you use `curl`.** Otherwise `curl` may send your password to a web proxy that your computer uses.

```bash
export no_proxy=127.0.0.1
KIBLET=http://127.0.0.1:8080
# If Kiblet has a certificate of its own, remove the # from the next line:
# KIBLET=https://127.0.0.1:8080; export CURL_CA_BUNDLE=/opt/kiblet/kiblet.crt
# If Kiblet is behind a proxy, use the address of the proxy:
# KIBLET=https://kiblet.example
json() { printf '%s' "$1" | sed 's/[\\"]/\\&/g'; }
auth() { printf 'Authorization: Bearer %s\n' "$1"; }
```

**1. Sign in.** Run this line alone and type your password:

```bash
IFS= read -rsp 'Password: ' PASSWORD; echo
```

Then run this. The answer holds a sign-in, which works for 12 hours.

```bash
ANSWER=$(printf '{"password":"%s","app":"curl"}' "$(json "$PASSWORD")" |
  curl -sS -H 'Content-Type: application/json' --data-binary @- "$KIBLET/owner/sign-ins")
SIGNIN=$(printf '%s' "$ANSWER" | sed -n 's/.*"signIn":"\([^"]*\)".*/\1/p')
printf '%s\n' "$ANSWER" | sed 's/"signIn":"[^"]*"/"signIn":"(not shown)"/'
```

`passwordSetAt` in the answer says when the password was last set, in UTC. If that was not you, see [The password](#the-password).

**2. Make a project and a key.** For a key, Kiblet asks for the password again. That is a **fresh proof**, and it lasts 10 minutes. The key ends after 90 days. `date -d` needs Linux; elsewhere write the end yourself, such as `END=2030-03-31T00:00:00Z`.

```bash
curl -sS -H @<(auth "$SIGNIN") -H 'Content-Type: application/json' \
  -d '{"id":"demo","name":"Demo","kinds":["backend"]}' "$KIBLET/owner/projects"; echo
printf '{"password":"%s"}' "$(json "$PASSWORD")" |
  curl -sS -H @<(auth "$SIGNIN") -H 'Content-Type: application/json' --data-binary @- "$KIBLET/owner/proof"; echo
unset PASSWORD
END=$(date -u -d '+90 days' +%Y-%m-%dT%H:%M:%SZ)
ANSWER=$(curl -sS -H @<(auth "$SIGNIN") -H 'Content-Type: application/json' \
  -d "{\"name\":\"My agent\",\"end\":\"$END\"}" "$KIBLET/owner/projects/demo/keys")
KEY=$(printf '%s' "$ANSWER" | sed -n 's/.*"key":"\([^"]*\)".*/\1/p')
printf '%s\n' "$ANSWER" | sed 's/"key":"[^"]*"/"key":"(not shown)"/'
```

**The key is shown only once.** `printf '%s\n' "$KEY"` prints it. Put it where your agent keeps its secrets.

**3. The agent asks.** With its key, an agent reaches only the two addresses of its project. One is to try the connection:

```bash
curl -sS -H @<(auth "$KEY") "$KIBLET/agents/demo"; echo
```

The answer has the `project`, the `end` of the key, and `nameInHistory`: how the history names what is done with this key. The other one is `/agents/demo/mcp`: there the agent gets its rules, over MCP. [Connect an agent](agents.md) shows how to set it up. On any other address the same key gets `401` with `"code":"refused"`. All addresses of the owner are in [`openapi/owner.yaml`](../openapi/owner.yaml), and [Build an approving app](approving-app.md) tells how to use them.

## Approve a rule by hand

An agent gets a rule only after you approved it. An app of the owner can show you what waits. Without one, use these commands, in the shell where you [signed in](#sign-in-make-a-project-and-a-key). An answer is one long line. If you have Python, you can read it more easily: here and below, write `| python3 -m json.tool --no-ensure-ascii` in place of `; echo` in a command that reads a list or one thing.

**1. List what waits**, and take the `id` of one version (not its `rule`). When `next` is not `null`, more wait: add `&after=` and its value.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/proposals?limit=100"; echo
IFS= read -rp 'Id of the version: ' VERSION
```

**2. Prove that it is you.** Run the first line alone and type your password:

```bash
IFS= read -rsp 'Password: ' PASSWORD; echo
```

```bash
printf '{"password":"%s"}' "$(json "$PASSWORD")" |
  curl -sS -H @<(auth "$SIGNIN") -H 'Content-Type: application/json' --data-binary @- "$KIBLET/owner/proof"; echo
unset PASSWORD
```

**3. Look at the version:**

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/versions/$VERSION"; echo
```

Read all of it. `inForce` and `ends` are what your yes ends. If `hiddenCharacters` is not `[]`, or `searchWordsHiddenCharacters` is `true`, there are characters that you do not see here: do not approve it. [What must be on the screen](approving-app.md#what-must-be-on-the-screen-before-a-yes) explains every part.

**4. Approve what you saw**, within 10 minutes of the proof:

```bash
curl -sS -X PUT -H @<(auth "$SIGNIN") "$KIBLET/owner/versions/$VERSION/approval"; echo
```

It worked if the answer has `"state":"in-force"`. To say no, write `rejection` in place of `approval`. For a public project, the rule also needs [a yes for public projects](approving-app.md#public-projects).

## Find a rule by hand

You can look for rules by words, also for those that wait, were rejected or have ended. Use these commands in the shell where you [signed in](#sign-in-make-a-project-and-a-key).

```bash
IFS= read -rp 'Words: ' WORDS
curl -sS -G -H @<(auth "$SIGNIN") --data-urlencode "words=$WORDS" "$KIBLET/owner/search"; echo
```

The best hit comes first. The `state` of each version says what became of it. `"items":[]` means that nothing was found: try another word, or only one. When `next` is not `null`, there are more: add `--data-urlencode "after=…"` with its value. [Find a rule](approving-app.md#find-a-rule) says which words find what.

## Answer a request for an exception by hand

An agent can ask you to allow one break of a rule, for one piece of work at one place. Nothing is allowed until you say yes. A yes changes no rule. Use these commands in the shell where you [signed in](#sign-in-make-a-project-and-a-key).

**1. List what waits**, and take the `id` of one request. When `next` is not `null`, more wait: add `&after=` and its value.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/exceptions?state=waiting&limit=100"; echo
IFS= read -rp 'Id of the request: ' REQUEST
```

**2. Look at it:**

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/exceptions/$REQUEST"; echo
```

Read all of it. The agent wrote these texts, also the `refutation`: Kiblet checked none of them. `wrong` is the one break that your yes allows, for the `work` at the `place`. `ruleVersion` is the rule, and `others` are other requests for the same case. If `hiddenCharacters` is not `[]`, there are characters that you do not see: say no. [What must be on the screen](approving-app.md#what-must-be-on-the-screen-before-this-yes) says when else to say no.

An empty `others` does not mean that this was never asked: a `work` or `place` written another way is a new case, also after a no. So before a yes, also read all requests of the project, and look for those with the same `rule`. When `next` is not `null`, add `&after=` and its value.

```bash
IFS= read -rp 'Project: ' PROJECT
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/exceptions?project=$PROJECT&limit=100"; echo
```

**3. Say yes or no.** A yes needs a fresh proof, as in step 2 of [Approve a rule by hand](#approve-a-rule-by-hand). If the answer is `fresh-proof-needed`, do that step again. A no needs none, and taking a yes back needs none. Neither can be undone.

```bash
curl -sS -X PUT -H @<(auth "$SIGNIN") "$KIBLET/owner/exceptions/$REQUEST/approval"; echo
```

It worked if the answer has `"state":"approved"`. To say no, write `rejection` in place of `approval`. To take a yes back, write `withdrawal`.

**What agents reported as broken** is in a second list. There is nothing to answer. It comes in pages too: add `&after=` and the value of `next`.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/drift?limit=100"; echo
```

### When one key fills the list

A project can have 20 requests that wait. Then no agent of the project can ask until you answer some. One key can store at most 20 requests in 24 hours. So one key that misbehaves can fill all 20 places.

First [withdraw the key](#a-key). `askedBy` in the list names the key by its name and `id`. Then say no to each of its requests that waits (step 1 and 3 above). Then make a new key.

### A new key when a project becomes public

For the agents of a project that becomes public, reports and requests from before are not there. But the limits of a key count on: an agent with an old key can reach a limit early, and could guess that something was stored before. So before you make a project public, withdraw its keys and make new ones.

## Sign in once with each app before agents get access

After a few wrong passwords, Kiblet makes the place they came from wait, longer each time, up to 15 minutes. The answer is then `429` with `"code":"wait"`. A place is mostly the address of a visitor. Visitors behind one address, such as those of one office, share one waiting time. So do all programs on Kiblet's own computer.

So a program that guesses all the time from your address, or from very many addresses, can keep out an app that never signed in. **An app that signed in before is not kept out:** it sends its last sign-in as `earlier` with the password. Kiblet remembers a sign-in for 90 days. The `curl` commands above do not send `earlier`.

If an app is kept out all the same, stop the program that guesses, block its address, or sign in from another computer. A new password does not end a wait. A restart of Kiblet forgets all waiting times, also those of the program that guesses.

## Reach Kiblet from another computer

Kiblet listens on `127.0.0.1` only, and speaks plain HTTP. **Do not let it listen on an outside address without encryption:** your password would travel in readable form. Put a **proxy** before it that makes the encrypted connection (HTTPS). If agents run on the computer of the proxy, read [that part](#when-agents-run-on-the-computer-of-the-proxy) first.

1. Name the proxy in `application.properties`. For a proxy on the same computer: `kiblet.proxies=127.0.0.1`
2. Let the proxy **replace** the header `X-Forwarded-For` with the address of the visitor, as in the files below.

Without the header, all visitors share the waiting time of the proxy. If the proxy only hands the header on, a visitor can write any address into it, and Kiblet believes it.

**Name only your proxies, never a network that visitors come from.** Whoever can reach Kiblet from a named address can invent visitor addresses, and is then not slowed down. Several entries have a comma between them; a network is written as `192.0.2.0/24`. With several proxies in a row, name them all: the first one replaces the header, the others add to it.

**nginx.** A complete file, for example `/etc/nginx/conf.d/kiblet.conf`. Put your name and your certificate files in it.

```nginx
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

Keep the line with `X-Forwarded-For`: without it, nginx hands on what the visitor wrote.

**Caddy.** A complete `Caddyfile`. Caddy gets a certificate for a public name by itself.

```caddyfile
kiblet.example {
	reverse_proxy 127.0.0.1:8080 {
		header_up X-Forwarded-For {remote_host}
	}
}
```

**Too many connections.** Someone who opens very many connections and holds them keeps everyone else out until they end. So limit the connections of one address in the firewall. The nginx file above limits only requests, and Caddy limits nothing by itself.

**The code `proxy-setting`.** A sign-in gets `403` with this code when a proxy is not set up: `kiblet.proxies` does not name it, or Kiblet cannot use its header. Do the two steps above. The password was not checked.

### When agents run on the computer of the proxy

They can reach Kiblet's port without the proxy, and invent visitor addresses. And while Kiblet is stopped, they can take its port: then the proxy sends them your password, also with HTTPS. So let only the proxy reach that port, for example with a container network that only the proxy and Kiblet use.

If you cannot do that, leave `kiblet.proxies` empty and let the proxy **remove** the headers. This stops the invented addresses, but not a program that takes the port. In place of the line with `X-Forwarded-For`, write for nginx or for Caddy:

- nginx: `proxy_set_header X-Forwarded-For "";` and `proxy_set_header Forwarded "";`
- Caddy: `header_up -X-Forwarded-For` and `header_up -Forwarded`, each on a line of its own.

Then all visitors behind the proxy share one waiting time, and anyone who can reach the proxy can keep out an app that never signed in.

## Web pages as apps

A web page in a browser may use Kiblet only if you name its **origin** in `application.properties`, for example `kiblet.origins=https://app.example`. Other apps need no setting, except those built on a web view: they send an origin too, such as `tauri://localhost`.

Name exactly what the address bar shows at the start: the scheme, the host, and the port if there is one, with nothing after it. `http://localhost:5173` and `http://127.0.0.1:5173` are two origins. Several have a comma between them. A page behind the same proxy as Kiblet must be named too.

A page that is not named sees only a network error, such as "Failed to fetch". The log of Kiblet then has a warning with the origin to name, at most one in 10 minutes. After a change of the setting, start Kiblet again.

## When something leaks

Sign in first, as above.

### A key

Withdraw it. It is refused from the next request on. First take its `id` from the list:

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/projects/demo/keys"; echo
IFS= read -rp 'Id of the key: ' ID
```

```bash
curl -sS -X DELETE -H @<(auth "$SIGNIN") "$KIBLET/owner/projects/demo/keys/$ID"
```

It prints nothing when it worked. In the list, the key now has a time at `withdrawnAt`. Then make a new key for your agent.

**Its requests for an exception stay, and a yes to one still counts.** List the requests that wait, and say no to each whose `askedBy` has the name that the list of keys shows as `nameInHistory` of this key (step 3 of [Answer a request](#answer-a-request-for-an-exception-by-hand)). For its yeses, list all requests as in [Exceptions after a leak](#exceptions-after-a-leak), look for the same name in `askedBy` with `"state":"approved"`, and take back each one that you now doubt. A list comes in pages: when `next` is not `null`, add `&after=` and its value.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/exceptions?state=waiting&limit=100"; echo
```

### A sign-in

List the sign-ins and end the one that leaked. To end all of them, set a new password.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/sign-ins"; echo
IFS= read -rp 'Id of the sign-in: ' ID
```

```bash
curl -sS -X DELETE -H @<(auth "$SIGNIN") "$KIBLET/owner/sign-ins/$ID"
```

It prints nothing when it worked; `unknown-sign-in` means that no running sign-in has this id. **List the sign-ins again: the one that leaked must be gone.** If you ended the one that you use yourself, the list answers `refused`: sign in again.

Whoever had it could read all projects, rules, proposals and records; make and change projects and make a project public; reject proposals and withdraw rules; leave records out and mark reports as dealt with; end sign-ins and withdraw keys. They could read all requests for an exception and drift reports, say no to requests and take a yes back. For 10 minutes after you gave a proof with it, they could also make keys, make a project private, approve and write rules, approve them for public projects, treat records as accepted and say yes to requests for an exception. So look through the projects, the keys of each, [the rules](#the-rules-after-a-leak) and [the exceptions](#exceptions-after-a-leak). This lists the projects: `curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/projects"; echo`

### The password

Do this when the password leaked, when it suddenly does not work, when `passwordSetAt` shows a time that you do not know, or when your app may have sent it to a program that is not your Kiblet.

1. Set a new one with `new-password` in place of `make-owner`, in the same way as at the [first start](#first-start). All sign-ins end. **Keys go on working.**
2. Sign in with the new password, and look through the projects and the keys of each project. Withdraw every key that you do not know. Look also at which projects are public, at [the rules](#the-rules-after-a-leak) and at [the exceptions](#exceptions-after-a-leak): whoever had the password could give a proof at any time, and so do everything that is listed [above](#a-sign-in). A change that was already being written while you set the password can still have happened, at most some seconds later, for example while a backup ran.

### The rules after a leak

Look at the rules in force, at those that ended and at what waits. A list comes in pages: when `next` is not `null`, add `&after=` and its value.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/rules?limit=100"; echo
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/rules?ended=true&limit=100"; echo
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/proposals?limit=100"; echo
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/questions?limit=100"; echo
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/reports?limit=100"; echo
```

Rejected versions show among all versions of their rule. Take the `rule` from a list:

```bash
IFS= read -rp 'Rule: ' RULE
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/rules/$RULE/versions?limit=100"; echo
```

`answer` and `publicApproval` say who answered and when. The name is that of the owner account, whoever used it, so look at the time `at`. A version that was withdrawn or replaced shows only its old approval: who withdrew it, and when, cannot be seen yet. **Some things are in no list:** a rejected proposal of a rule that was never in force, answered questions and reports marked as dealt with. Such a proposal you can still [find by its words](#find-a-rule-by-hand).

What can be undone:

- A rule that should not apply: withdraw its version in force. This also ends its approval for public projects.

  ```bash
  IFS= read -rp 'Version: ' VERSION
  curl -sS -X PUT -H @<(auth "$SIGNIN") "$KIBLET/owner/versions/$VERSION/withdrawal"; echo
  ```

- A rule that was withdrawn, replaced or rejected: write its text again as a new version of the same rule, with your app ([Build an approving app](approving-app.md)).
- A rejection, an answer to a record and a mark "dealt with" cannot be undone.

If an agent may have got to the computer account of Kiblet, first move Kiblet or the agent, as in [the first part of this page](#which-case-is-yours).

### Exceptions after a leak

List all requests, not only those that wait. A list comes in pages: when `next` is not `null`, add `&after=` and its value, until `next` is `null`.

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/exceptions?limit=100"; echo
```

`answer` and `withdrawn` say who answered and when. Look at every request with `"state":"approved"` and a time `at` that you do not know, and take that yes back:

```bash
IFS= read -rp 'Id of the request: ' REQUEST
curl -sS -X PUT -H @<(auth "$SIGNIN") "$KIBLET/owner/exceptions/$REQUEST/withdrawal"; echo
```

A no and a withdrawal cannot be undone. If a request was refused that should not have been, the agent can ask again with other words.

## The access file

The owner account, the sign-ins and the keys are in the **access file**. Passwords, keys and sign-ins are not in it in readable form.

- It is beside the database: `kiblet.db` gives `kiblet-access.db`. To put it elsewhere, set `kiblet.access-file`. The folder must exist, and Kiblet must be able to write there.
- The log shows its full path at each start: `Access file in use: ...`
- Only the account of Kiblet may read it, and Kiblet makes it so. If every account of the computer can read it, the log warns at the start and shows the `chmod` command to run.

### Backups and copies

**The access file is not in a backup.** A backup holds no owner account, no sign-in and no key. So restoring one never brings back a withdrawn key, an ended sign-in or an old password.

- On a new computer, make the owner account and the keys again.
- After a restore into another folder, name the access file that you used so far, or the server finds none. See [Restore](operating.md#restore).
- A copy of the whole folder or computer **does** hold the access file. Restoring such a copy brings back the old password and withdrawn keys. Then set a new password and withdraw those keys before others can reach Kiblet.
- **Never put back an old access file.**

## Settings to be careful with

- **The log.** You may set the level of the whole log to `DEBUG` or `TRACE`: Kiblet keeps passwords, keys and sign-ins out of it. The words of a [search](#find-a-rule-by-hand) can be in it then, because they are part of the address. They can also be in the log of a proxy, at any level. **Do not set the level of single loggers** whose names start with `org.apache` or `org.springframework`: some of them write whole requests, secrets included.
- **A separate management port.** With `management.server.port`, also set `management.server.address=127.0.0.1`. Otherwise that port listens on every address.
