# Quickstart

```bash
java -jar kiblet-server.jar make-owner        # on a terminal: name, password twice
java -jar kiblet-server.jar
```

In a second terminal, with an app or by hand:

1. `POST /owner/sign-ins` with the password and the name of the app: gives a sign-in.
2. `POST /owner/projects` with `{"id":"demo","name":"Demo","kinds":["backend"]}`.
3. `POST /owner/proof` with the password: 10 minutes.
4. `POST /owner/projects/demo/keys` with a name and an end: gives the key once.
5. `GET /agents/demo` with the key: `project`, `nameInHistory`, `end`.
6. The same key on `/agents/other` or `/owner/projects`: 401 `refused`.

`docs/access.md` shows each step with a command to copy that does not put the password into the shell's history.
