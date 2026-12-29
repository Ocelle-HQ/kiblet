# Quickstart: how to check this mission

1. `./gradlew verify` runs everything, the example included.
2. `./gradlew adapterKit` makes `build/adapter-kit/`.
3. Copy `examples/memory-store` and the kit to an empty folder. Build there: `<clone>/gradlew -p memory-store build -PkibletKit=<full path of the kit>`.
4. In the same folder, put the jar into a folder `adapters` and start:
   `java -jar adapter-kit/kiblet-server.jar --kiblet.adapters=adapters --kiblet.store=example-memory`
   The log says `Storage adapter in use: example-memory`. There is no rules database `kiblet.db`.
5. Leave out `--kiblet.adapters`: the start is refused and names `kiblet.store` and `example-memory`.
6. Copy the jar a second time under another name: the start is refused and names both files.
7. Remove `examples/` and run `./gradlew verify`: green.
