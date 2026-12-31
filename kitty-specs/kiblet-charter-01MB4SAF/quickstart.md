# Quickstart: Kiblet charter

With a released charter service on the same computer (Java 25, registration on):

```
CHARTER_TOKEN=<text> java -jar spec-kitty-charter-service-0.3.0.jar --configRootLocation=<folder> \
    --server.port=8090 --charter.registration.enabled=true
```

The file for Kiblet's token has the same `<text>`. Kiblet, in `application.properties` beside the jar:

```
kiblet.charter.address=http://127.0.0.1:8090
kiblet.charter.token-file=/run/secrets/charter
kiblet.charter.projects=shop,docs
```

1. Approve a rule for `shop`. `GET /owner/charters` says `pending`, then `upToDate`.
2. `GET /api/v1/activations/kiblet-shop/context?include=body` at the charter service has the rule.
3. Stop the charter service, withdraw the rule: that works at once, and the state says `unreachable`. Start it again: the rule is gone with the next attempt, at most 10 minutes later, or at once after `POST /owner/charters/shop/attempts`.

The tests against it: `./gradlew charterTest -Pcharter=http://127.0.0.1:8090 -PcharterToken=<file>`
