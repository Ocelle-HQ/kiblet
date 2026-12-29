# Quickstart

```bash
./gradlew verify
java -jar kiblet-server/build/libs/kiblet-server.jar
curl http://127.0.0.1:8080/actuator/health
```

Proof of the gates, each on a scratch copy: use Spring in the core; remove a test until coverage is below 90 percent; remove a licence line; add a suppression; replace a pin by a tag; remove the wrapper checksum; add a dependency without updating the locks; delete `buildscript-gradle.lockfile`. Each time `./gradlew verify` must fail and name the place.
