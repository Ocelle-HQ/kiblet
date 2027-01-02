# Storage adapters

Kiblet keeps its data in SQLite. A storage adapter keeps it somewhere else, for example in a database server. It is a Java library that you build apart from Kiblet. You put it in a folder and name it in a setting.

The first part of this page is for whoever writes an adapter. The second, [Run an adapter](#run-an-adapter), is for whoever runs the server.

## Write an adapter

You need Java 25, git, a network connection and a clone of Kiblet at the same commit as the server you run. The commands start in the folder that holds the clone, here `kiblet`. First make the adapter kit, which holds what your build needs of Kiblet:

```bash
kiblet/gradlew -p kiblet adapterKit
```

It is in `kiblet/build/adapter-kit`: Kiblet's libraries with their sources, and the server file `kiblet-server.jar`.

### The folder of your adapter

The example below is named `acme`. It takes its store from [`examples/memory-store`](../examples/memory-store), which keeps everything **in memory**: all is gone when the server ends. So it is a start to build on, not a store for real data. The copied files stay under Kiblet's licence, the [EUPL-1.2](../LICENSE): it applies when you hand out your adapter with them in it.

```bash
mkdir -p acme-store/src/main/java/com/example/memorystore
mkdir -p acme-store/src/main/resources/META-INF/services
mkdir -p acme-store/src/test/java/com/example/memorystore
cp kiblet/examples/memory-store/src/main/java/com/example/memorystore/{Memory,Records,Exceptions,RuleBook,Projects,FeedSide,MapSide,OwnerSide,ProjectSide,SourceSide,ExampleStore}.java \
  acme-store/src/main/java/com/example/memorystore/
```

`acme-store/settings.gradle`:

```groovy
rootProject.name = 'acme-store'
```

`acme-store/build.gradle`:

```groovy
plugins { id 'java' }

// The adapter kit, given with -PkibletKit=<full path>.
def kit = file(providers.gradleProperty('kibletKit').get())
// Must be the version of the Kiblet that you cloned: see version in kiblet/build.gradle.
def kibletVersion = '0.1.0-SNAPSHOT'

repositories {
    // Kiblet's libraries come from the kit and from nowhere else.
    exclusiveContent {
        forRepository { maven { url = new File(kit, 'libraries') } }
        filter { includeGroup 'dev.ocelle.kiblet' }
    }
    mavenCentral()
}

java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
    // What is tested is what is packed.
    consistentResolution { useCompileClasspathVersions() }
}

dependencies {
    // Libraries that the server has: compileOnly, without a version.
    compileOnly "dev.ocelle.kiblet:kiblet-core:$kibletVersion"
    compileOnly 'org.slf4j:slf4j-api'

    // Libraries that the server does not have: implementation, with a version.
    // implementation 'com.example:some-driver:1.2.3'

    testImplementation "dev.ocelle.kiblet:kiblet-store-tests:$kibletVersion"
    testImplementation 'org.slf4j:slf4j-api'
    testImplementation 'org.junit.jupiter:junit-jupiter'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}

tasks.withType(JavaCompile).configureEach { options.encoding = 'UTF-8' }

tasks.named('test') {
    useJUnitPlatform()
    testLogging { exceptionFormat = 'full' }
    def seed = providers.gradleProperty('seed')
    if (seed.present) {
        systemProperty 'seed', seed.get()
    }
}

// Puts the adapter and its libraries into build/adapter.
tasks.register('adapterFolder', Sync) {
    from tasks.named('jar')
    from configurations.runtimeClasspath
    into layout.buildDirectory.dir('adapter')
}
```

`acme-store/src/main/java/com/example/memorystore/AcmeAdapter.java`:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreAdapter;
import java.util.Optional;
import java.util.function.Function;
import org.slf4j.LoggerFactory;

public final class AcmeAdapter implements StoreAdapter {

    @Override
    public String name() {
        return "acme";
    }

    @Override
    public Store open(Function<String, Optional<String>> settings) {
        LoggerFactory.getLogger(AcmeAdapter.class)
                .warn("The adapter acme keeps its data in memory: everything is gone when the server ends.");
        return new ExampleStore(new Memory());
    }
}
```

`acme-store/src/main/resources/META-INF/services/dev.ocelle.kiblet.core.store.StoreAdapter` announces the class to the server:

```text
com.example.memorystore.AcmeAdapter
```

For a package of your own, change the folders, the `package` line of every copied file and test, and the line in the service file.

### The rules of an adapter

- The class is public and has a public constructor without parameters.
- The name has 1 to 63 characters, only `a-z`, `0-9` and hyphens, with a letter or digit first and last. It is always the same. `sqlite` is taken.
- The constructor and `name()` do nothing else: no file, no connection, no thread. An adapter does nothing before it is opened. Kiblet calls both for every adapter it finds, also for one that is not chosen.
- `open` is called once, and only for the chosen adapter. It returns a store that is ready, or throws. Kiblet closes the store when it ends. If a source is still read then, the process waits only a second for `close`.
- `open` and the store's `close` must come to an end, also when the network does not answer: give connections a time limit. While one of them hangs, the server does not react to a normal stop, and the operator has to kill it.

### The store

`Store` is Kiblet's storage port: the interface between Kiblet and whatever keeps the data. Its history is a list of entries. A call to `ask` reads through a view, and a call to `change` reads and adds entries. Beside the history it keeps what Kiblet has noticed in the records of its sources ([`Records`](../examples/memory-store/src/main/java/com/example/memorystore/Records.java) in the example): a `change` with the key of a source adds only that. It reads that source, and of the past of records also the sources with the same project setting. The owner and the projects add answers and marks. It also keeps the requests for an exception with their answers and withdrawals, and the drift reports ([`Exceptions`](../examples/memory-store/src/main/java/com/example/memorystore/Exceptions.java) in the example). A view for the owner shows everything, a view for a project only what that project may see. The store does not check who may do what; Kiblet does that.

The comments of `Store` and of the views and records that it names are the contract. An editor that loads your build shows them, from the source jars in the kit. Without one:

```bash
unzip -p kiblet/build/adapter-kit/libraries/dev/ocelle/kiblet/kiblet-core/*/*-sources.jar \
  'dev/ocelle/kiblet/core/store/*' 'dev/ocelle/kiblet/core/source/*' 'dev/ocelle/kiblet/core/map/*' \
  'dev/ocelle/kiblet/core/graph/*'
```

The example's `ExampleStore` shows the smallest way to keep them, apart from what memory cannot do.

### Your settings

`open` gets a function that gives the value of any setting of the server by its full name. Use a prefix of your own:

```java
var url = settings.apply("acme.url")
        .orElseThrow(() -> new IllegalStateException("acme.url is not set"));
```

The operator can give it as an argument (`--acme.url=...`), in the environment (`ACME_URL`) or in a settings file (`acme.url=...`). A password does not belong in an argument, because other users of the computer can see it in the list of processes.

**No secret in the log or in an error.** The message of what `open` throws is shown to the operator as it is. A message of a library can hold an address with a password: replace it with your own.

### The shared tests

Eight classes test a store. Extend all eight. Each asks you for `newPlace()`: a new, empty place to keep data, given as a supplier. Each `get()` opens a store at that same place, so a second one finds the data of the first. `StoreContract`, `SourceRecordsContract` and `ExceptionsContract` close the first store before it opens the next, so an `open` that refuses a second server passes. The random histories call `newPlace()` from several threads and use the places side by side, so two places share nothing.

`acme-store/src/test/java/com/example/memorystore/AcmeStoreTest.java`:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.StoreContract;
import java.util.function.Supplier;

class AcmeStoreTest extends StoreContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
```

`acme-store/src/test/java/com/example/memorystore/AcmeSourceRecordsTest.java`, for what a store keeps about sources:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.SourceRecordsContract;
import java.util.function.Supplier;

class AcmeSourceRecordsTest extends SourceRecordsContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
```

`acme-store/src/test/java/com/example/memorystore/AcmeExceptionsTest.java`, for requests for an exception and drift reports:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.ExceptionsContract;
import java.util.function.Supplier;

class AcmeExceptionsTest extends ExceptionsContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
```

`acme-store/src/test/java/com/example/memorystore/AcmeRandomHistoriesTest.java`:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.RandomHistories;
import java.util.function.Supplier;

class AcmeRandomHistoriesTest extends RandomHistories {

    @Override
    protected Supplier<Store> newPlace() {
        return () -> new ExampleStore(new Memory());
    }
}
```

`acme-store/src/test/java/com/example/memorystore/AcmeMapTest.java`, for the overview of the owner:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MapContract;
import java.util.function.Supplier;

class AcmeMapTest extends MapContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
```

`acme-store/src/test/java/com/example/memorystore/AcmeMapHistoriesTest.java`, for the same after random histories:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MapHistories;
import java.util.function.Supplier;

class AcmeMapHistoriesTest extends MapHistories {

    @Override
    protected Supplier<Store> newPlace() {
        return () -> new ExampleStore(new Memory());
    }
}
```

`acme-store/src/test/java/com/example/memorystore/AcmeFeedTest.java`, for what a graph is fed with:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.FeedContract;
import java.util.function.Supplier;

class AcmeFeedTest extends FeedContract {

    @Override
    protected Supplier<Store> newPlace() {
        var memory = new Memory();
        return () -> new ExampleStore(memory);
    }
}
```

`acme-store/src/test/java/com/example/memorystore/AcmeGraphHistoriesTest.java`, for the same after random histories. The graph in memory of the shared tests follows your store, so the test fails if the feed misses a change:

```java
package com.example.memorystore;

import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.GraphHistories;
import dev.ocelle.kiblet.store.tests.MemoryGraph;
import java.util.List;
import java.util.function.Supplier;

class AcmeGraphHistoriesTest extends GraphHistories {

    @Override
    protected Graph newGraph(List<SourceKey> configured) {
        return new MemoryGraph(configured);
    }

    @Override
    protected Supplier<Store> newStorePlace() {
        return () -> new ExampleStore(new Memory());
    }
}
```

The random histories open each place only once, so they do not find a store that forgets its data when it is opened again. `StoreContract` does. Those of `RandomHistories` do not touch sources, exceptions or drift reports; those of `MapHistories` and `GraphHistories` have records of sources. When a random history fails, it prints a seed; add `-Pseed=<number>` to repeat it.

What the port promises, and who checks it:

| The port's promise | Checked by |
|---|---|
| A change is stored as a whole when its function returns, or not at all when it throws. What the function threw reaches the caller unchanged. | shared tests |
| When `change` has returned, every later call sees the change, also after closing and opening again. | shared tests |
| Changes run one after the other, and the function of each runs exactly once. It reads the state it builds on, and also what it has added itself. It may add more than one act; each becomes one entry. | shared tests |
| Everything that one question reads is from one moment. | shared tests |
| A call from inside another call on the same thread, and a call after closing, throw `IllegalStateException`. A call from another thread is not refused for that reason. | shared tests |
| A view is what the entries so far give, as `OwnerView` describes it. The history holds every entry once, complete, in the order added. | shared tests |
| Text comes back exactly as given, except an unpaired surrogate (a broken character), and times to the millisecond. The store returns what it has stored, even if Kiblet's rules for new text would refuse it today. | shared tests |
| A project gets only versions for it or for all projects. Each question about rules gives the part that its comment in `ProjectView` names, and no other version. The facts about a rule are about the whole rule, also about versions that are not given. | shared tests |
| `settled` gives the proposals that were stored last, the last one first. `closedLike` gives a rejected proposal before one that has ended. | shared tests |
| Each question of the owner about some of the rules gives the part that its comment in `OwnerView` names. | shared tests |
| `alike` gives a project only rules that it may find, at most as many as asked for, each once, and never the one that is to be left out. Nothing hidden from it changes the list or its order. | shared tests |
| `alike` and `find` give only rules that share a word with the question, or the beginning of one. | shared tests |
| Search words come back to the owner as given, with every version and in the history. For a project they find only its own proposals. | shared tests |
| A project that becomes public starts afresh: what it proposed before does not count as its own while it is public. The order of the entries decides, not their time. | shared tests |
| What a version was proposed from comes back to the owner with it, in every state, and in the history. | shared tests |
| `report` gives the last report with this identifier of a record of a source that was named, also if someone is done with it. For every other identifier it gives some last report of these sources, the same one whatever was asked, and nothing only if they have none. | shared tests |
| `reports` gives each record with a last report that may be named, as `report` says it, also if someone is done with it. It leaves out a report that is held back. | shared tests |
| `reports` reads no text and no standings of a record that it leaves out, so that the list takes the same time whatever the size of what is held back. | **you** |
| `LastReport.mayBeNamed` is what `Offer` of the core says for the standings of the report and of the last entry of the record. It changes with every entry, also with that of an answer. | shared tests |
| `report` does the same work whether the identifier is there or not, looks only for one that is equal, and reads no text and no standings. | **you** |
| A reading stores only what is kept about its own source, and `known()` gives only that. Sources whose keys differ in any part share nothing there. | shared tests |
| `leftOutRecords` and `past` cover the sources with the same project setting as the reader that `which` accepts. `which` is never asked about a source with another setting. | shared tests |
| `leftOutRecords` gives the numbers that ever got a no in these sources, also after a later yes, each with the identifier of the last entry added for it there. | shared tests |
| `past` gives every entry of these sources about one number, one after the other in the order added, each with its source and its answer. | shared tests |
| Neither gives anything of a source with another project setting. A source for all projects and a source of a project never see each other's. Both see what this call has added. | shared tests |
| `newest` gives the last entry of a record in exactly this source. | shared tests |
| `map` gives the numbers, lists and connections that the comments of `MapView` describe, each list in its order and in parts without a gap or a double. | shared tests |
| `map` reads no texts, and holds neither all items at once nor all pairs of groups. | **you** |
| `since` gives a graph everything that changed after a position, however the parts are cut and whatever is stored in between, and never only some of the rules that one act changed. | shared tests |
| `since` reads no text, and looks at a limited number of entries of records in one part. | **you** |
| `leftOutRecords` reads no text of an entry, `past` does not hold all entries at once, and neither passes a row of a source with another project setting or of one that `which` does not accept. | **you** |
| Of each record the owner and a reading see the last entry added, the last one with a report, every answer it ever got and the marks of that report; of each source the last state. | shared tests |
| They also see the time of the entry with the report, and the time at which the question of the last entry was first asked. | shared tests |
| A project sees the last report of each record of its own sources and of those for all projects. A report is dealt with if this project or the owner marked it; no other project's mark shows. | shared tests |
| `refusedRecords` gives a project the numbers of the records in these sources that ever got a no, also without a report and after a later yes. | shared tests |
| `refusedRecords` reads no text of a record. | **you** |
| An answer is stored together with its entry. A second mark of the same asker changes nothing. | shared tests |
| Nothing kept about sources, exceptions or drift adds to the history or changes a rule. | shared tests |
| A project gets only its own requests and drift reports, and only those stored since it last became public, also if it is private again. The order decides, not the time. | shared tests |
| Requests come the newest first, each with its answer and its withdrawal, with who and when. The owner gets all, and which of them are from before. | shared tests |
| The owner gets drift reports in pages, the newest first, of all projects or of one. | shared tests |
| Every entry about a record is kept, also an older one that no view gives any more. | **you** |
| A question of a project does not read what cannot concern it, so the time that it takes does not grow with what other projects have. For requests and drift reports it reads only its own. Rows of all projects in one file can still cost a little: with SQLite we measured less than 1 ms, for a project with 1,000 requests of its own. | **you** |
| A list of requests does not read their long texts, and a page of drift reports only what it gives. | **you** |
| No question about some of the rules reads the text of a version that it does not give. `rule` and `version` take a project as long for a rule that is only for others as for one that does not exist. | **you** |
| `alike` does not read more for what is hidden from the project that asks, also not for what it proposed before it became public. So keep in an index who may find by a word, and do not leave out afterwards. | **you** |
| What a rule is found by is stored in the same change as the rule, its yes and its end. What was stored before there was a search is found too. | **you** |
| `OwnerView.waiting` hands over the waiting proposals one after the other and never holds them all. | **you** |
| Entries about records, states, answers, marks, requests, withdrawals and drift reports are kept in the same storage as the history, the one that `kiblet.store` names. | **you** |
| When `change` has returned, the change survives a killed process and a power cut. A store that cannot promise this says so. | **you** |
| If storage fails, the caller gets `StoreFailed` and nothing was stored, even if the function caught the failure and went on; every later use of the view in that call throws `StoreFailed` too. Only if the store cannot tell, `outcomeUnknown()` is true; then it refuses every later call with `StoreFailed` until it is opened again. | **you** |
| If two servers can reach the same storage, `open` refuses the second, or the port's promises hold across both. | **you** |

### Build and test

```bash
kiblet/gradlew -p acme-store build adapterFolder -PkibletKit="$PWD/kiblet/build/adapter-kit"
```

The path to the kit must be a full one: a relative path would count from the folder of the adapter. When it says `BUILD SUCCESSFUL`, the tests passed, and `acme-store/build/adapter` holds your jar and the libraries it needs.

### Libraries

- Kiblet and your adapter share libraries, and **the server's version is always used**, so versions must match. Declare those as `compileOnly`, so that they are not packed, and also as `testImplementation` if your tests run code that uses them. A copy that another library brings into your folder is not used. To see what the server has: `unzip -l kiblet/build/adapter-kit/kiblet-server.jar 'BOOT-INF/lib/*'`.
- Other libraries are `implementation` with a version, and lie beside your jar. The kit has a list of versions that wins over yours. To keep your own, end it with `!!`, as in `'com.h2database:h2:2.3.232!!'`.
- Load a JDBC driver by its class, or use its `DataSource`. `DriverManager` looks for drivers only once, at its first use, so whether it finds one in your folder depends on who used it first.
- Some libraries find their parts through the "context class loader" of the current thread. In `open` it sees your folder. Later calls come on the server's threads, where it does not: give such a library your adapter's own class loader, `getClass().getClassLoader()`.
- **Build the adapter again for another Kiblet**, with the kit of that Kiblet, and run the shared tests. The server does not check this: an old build can start and fail later.

### An adapter for a graph

A graph is a copy of the connections between rules and items. It is filled from the store and answers the overview in its place, so that the store has less to do. It is never the truth: Kiblet makes it new at each start. **Kiblet cannot load a graph adapter from outside yet.** The port and its tests are there for those that are built into Kiblet.

The port is in the package `dev.ocelle.kiblet.core.graph`, and its comments are the contract:

- `GraphAdapter.make` makes an empty graph in a folder that is there and empty. It writes nowhere else, opens no port, and never keeps the process from ending.
- `Graph.put` takes in a part as a whole, or throws. A rule or an item that comes again takes the place of what was there, with the links that start at it. Links of others that lead to it stay.
- `Graph.map` gives a `MapView` for the sources that the graph was made for. `Tally` counts for it too.

A part can name a rule or an item that only a later part has. Keep such a link, but answer as if what it leads to did not exist. `ItemLine.shownFrom` has an address, so keep it in memory and write a number in its place. One thread uses a graph.

Two classes test a graph: `GraphContract`, and `GraphHistories` for random histories. Extend both and say how to make a graph, as `AcmeGraphHistoriesTest` above does. They keep a store in memory beside it, and the graph follows that.

## Run an adapter

**A jar in the adapter folder has all rights of the server.** It can read and change whatever the server can, and its code can run even if it is not chosen. Let only the operator write to that folder.

Put the jar of the adapter and its libraries into one folder, for example `adapters/` beside the server file. The author's build made them in `acme-store/build/adapter`. In the folder that holds the clone and the build:

```bash
mkdir -p kiblet-run/adapters
cp kiblet/build/adapter-kit/kiblet-server.jar kiblet-run/
cp acme-store/build/adapter/*.jar kiblet-run/adapters/
cd kiblet-run
java -jar kiblet-server.jar --kiblet.adapters=adapters --kiblet.store=acme
```

| Setting | Meaning |
|---|---|
| `kiblet.store` | The name of the adapter, exactly. Without it: `sqlite`. |
| `kiblet.adapters` | The folder with the jars. A relative one counts from the folder where you start the server. **Without it, no jar outside the server file is loaded.** Only files that end in `.jar` directly in the folder count, and what such a jar itself names in the `Class-Path` of its manifest. |

Each can be given in every way that Spring Boot takes a setting, also as `-D` and in `SPRING_APPLICATION_JSON`. Three examples:

- as an argument, as above;
- in the environment:

```bash
KIBLET_STORE=acme KIBLET_ADAPTERS=adapters java -jar kiblet-server.jar
```

- in a settings file, for example `application.properties` in the folder where you start the server:

```properties
kiblet.store=acme
kiblet.adapters=adapters
```

The log says which adapter is in use. Look for this line:

```text
Storage adapter in use: acme
```

If the storage does not answer within 3 seconds, the server starts all the same. The log then has a `WARN` with `have not answered in 3 seconds`, and the health address says `DOWN` until the storage answers.

To upgrade an adapter, stop the server, **empty the folder first** (`rm adapters/*.jar`), then copy the new jars in. Old and new versions of a library side by side get mixed. A new Kiblet needs a new build of the adapter.

The meaning of `proposedByAsker` and `firstProposedByAsker` has changed: for a public project they are true only for what was proposed after it became public. An older adapter can still show agents what was proposed before. So change it, and run the shared tests again.

For requests for an exception and drift reports, the port has ten new methods. An adapter without them does not build, and an old build of it starts, but `get_rules` fails. Add them:

- `ProjectView.exceptions`: the requests of the project that asks, since it last became public
- `ProjectView.texts`: the long texts of one of them
- `ProjectView.hasDrift`: whether it has sent this drift report before
- `ProjectChanges.ask`: stores a request
- `ProjectChanges.drift`: stores a drift report
- `OwnerView.exceptions`: the requests of all projects
- `OwnerView.texts`: the long texts of any request
- `OwnerView.drift`: one page of drift reports
- `OwnerChanges.answer` (a new one beside the answer to a question): the yes or no to a request
- `OwnerChanges.withdraw`: takes a yes back

For rules, a question no longer gives all of them but the part that is needed. The port has eleven new methods for that:

- `ProjectView.approved`: the versions that ever had a yes; it takes the place of `rules`
- `ProjectView.waiting`: the project's own proposals that wait
- `ProjectView.settled`: its last proposals that no longer wait
- `ProjectView.closedLike`: one closed proposal of its own with this content
- `ProjectView.rule` and `ProjectView.version`: one rule or one version, by its identifier
- `OwnerView.approved`: every rule that ever had a yes
- `OwnerView.rule`, `OwnerView.now` and `OwnerView.version`: one rule whole, as it is now, or with one version
- `OwnerView.waiting`: the proposals that wait, one after the other

`VisibleRule` has `onlyForAsker` in place of `versionsLeftOut`, and `newestOfAsker` is new. `Content.digest()` gives the value for `closedLike`: store it with each proposal, and compute it for the proposals that are there already. An adapter that was built before this change starts, but its health is `DOWN`, and the calls of agents and most addresses of the owner fail. Build it again.

For the search by words, the port has two new methods and one new part:

- `ProjectView.alike`: the rules that may look alike to a text, for the project that asks
- `OwnerView.find`: the rules that a text finds, for the owner
- `searchWords`, the last part of `Act.Proposed` and of `Version`: texts that were sent beside a proposal so that people find it. Store them with the proposal, in their order, and give them back to the owner. A proposal from before has none; both records can still be made without them.

An adapter without the two methods does not build. An old build of it starts and its health stays `UP`, but every `propose_rule` fails and stores nothing, and so does every search of the owner. Build it again. An adapter that forgets `searchWords` builds, and the shared tests fail. A store that already holds rules must find those too: fill your index from the history once, when you upgrade it.

You need not write the search yourself. The package `dev.ocelle.kiblet.core.search` does it: `Words.in` gives the words of a text to store, and `Question.of` those to ask for. For `alike`, ask only the words of `Question.forAlike`: it leaves out what says little and costs much. `Ranking` puts what your store finds in order. If rules fit equally well, it asks your store once for their `Standing`: in force, waiting or closed. For a project, give what this project sees, not the real state, or the order tells it of a yes that it may not know. The example does it in `RuleBook.findable`, where it makes the words anew for each question. A database keeps them in an index. If you store what `Words.in` gives, fill your index again when a new Kiblet changes it. A search of your own is fine too, as long as it keeps the promises above. The order, and how much of what fits less is left out, are not promised.

So that agents get no text that the owner said no to, the port has one more method. An adapter without it does not build, and an old build of it starts, but `waiting_records` fails. The health address does not show that: the agent gets an error, and the log names the method. Add it:

- `ProjectView.refusedRecords`: the records that ever got a no, by source

So that Kiblet can ask again about a text that the owner said no to, a reading asks about the past, and the port has two more methods. An adapter without them does not build. An old build of it starts, but every reading of a source fails, and the log says `cannot be read: OTHER, AbstractMethodError` for the source. Add them:

- `SourceChanges.leftOutRecords`: the records that ever got a no, in the sources with the same project setting that the core accepts
- `SourceChanges.past`: every entry of these sources about one record, in the order added

The record `Past` is new. A store needs the order of the entries over all sources. The example keeps one list of them for that ([`Memory`](../examples/memory-store/src/main/java/com/example/memorystore/Memory.java)), and [`SourceSide`](../examples/memory-store/src/main/java/com/example/memorystore/SourceSide.java) shows the two methods.

So that a rule can name the record that it comes from, the port has one more method and two values. An adapter without the method does not build. An old build of it starts, but every `record_done` of an agent fails, and so does every new proposal that names a report. Nothing is stored then. Add them:

- `ProjectView.report`: the last report of a record, by its identifier, and only among the sources that the core names. It is a `LastReport`: which record it is, and whether a proposal may name it. If there is none with this identifier, give a last report of these sources that does not depend on what was asked, such as the first one. The core looks at it in the same way and then compares the identifier. Do the same work in both cases: look for the report and for the one in its place every time, and choose afterwards. Look only in those sources, never by the identifier alone, and only for one that is equal. How long the answer takes must not tell an agent that a report is there which it may not know, or that one is held back.
- `Offer.holds` in the package `dev.ocelle.kiblet.core` says whether a report may be named, from the `standings` of the last entry with a report and of the last entry of the record. Ask it when you store an entry, also that of an answer, and keep what it says with the entry. Do not read standings when you are asked for a report: they have no limit. For records from before, ask it once in your upgrade. If a new Kiblet changes the rule, make the answers anew. The example asks it each time, as it holds everything in memory.
- `ProjectView.reports` leaves out the reports that may not be named. Look first at the answer that you keep with the last entry of the record, and only then read the text and the standings of the others. An adapter that still gives them all builds, and the shared tests fail. The core leaves them out too.
- `madeFrom`, the last part of `Act.Proposed` and of `Version`: the records that a version was proposed from. Store them with the proposal, and give them back to the owner and in the history, never to a project. Their order is not promised. Both values can still be made without them, and a proposal from before has none.

An adapter that forgets `madeFrom` builds, and the shared tests fail. `ItemId.ofRecord` of the package `dev.ocelle.kiblet.core.map` gives the identifier of a record. Its form never changes, so you can store it.

For the overview of the owner, the port has two more methods. An adapter without them does not build. An old build of it starts, and only the overview fails. Add them:

- `OwnerView.newest`: the last entry of a record in one source
- `OwnerView.map`: a `MapView`, which answers eleven questions about groups, rules, items, clashes and what hangs on an item, with identifiers and numbers only. It gets the sources in the settings with each call, so do not store what depends on them.

You need not count yourself. `Tally` in the package `dev.ocelle.kiblet.core.map` does it, and knows which link counts and what a clash is. For each question, give it the versions of each rule without their texts, the contradictions of the current ones, how many items each project holds, and the items that versions name. It wants a number for each rule and each item that grows in the order of storing. [`MapSide`](../examples/memory-store/src/main/java/com/example/memorystore/MapSide.java) in the example shows it, with the rules and items that [`FeedSide`](../examples/memory-store/src/main/java/com/example/memorystore/FeedSide.java) reads. A count of your own is fine too, as long as it keeps what the comments say.

`MapView.hanging` came later than the others: every current rule that hangs on an item, with its steps, the rule that it hangs on and how the two are joined. An adapter without it does not build. An old build of it starts, and only this question fails. With `Tally`, add two things:

- Call `Tally.replacesPart` for each link `Link.Replaces` of a current version that names a part. The link names a version, and `Tally` wants the rule of that version, also if it is an old version. Leave out a link without a part: it replaces a version as a whole and connects nothing.
- Answer with `Tally.hanging`. The contradictions of the current versions must be there too, also when it is asked without clashes: the numbers of each rule still count them.

So that a graph can answer the overview beside the store, the port has one more method. An adapter without it does not build. An old build of it starts, and works as before as long as the graph is off. Add it:

- `OwnerView.since`: a `Part` with the rules and the items that changed after a position, as they stand now, and how far it goes. Kiblet asks for one part after the other until one is the newest, and then again after changes.

Keep to these rules:

- Choose yourself what the two numbers of a `FeedPosition` mean, as long as none gets smaller from one part to the next. Their sum must be the position that `map` gives at the same moment.
- A rule comes when an act has changed the state of one of its versions or added one. An item comes when its record has a new entry, in whichever source of its place. Each comes in the part that holds its last change, so skip an older one.
- A part never ends between two rules that one act changed. It can have more rules than asked for because of that, but never more items.
- A part goes further than the one before, also if it has nothing in it, such as after a change of a project.
- `Tally.withCountingLinks` says which versions of a rule lead to its items. Give the contradictions and the replacements in part only of the current versions.
- Other calls wait meanwhile. So read no text, and let a part end early if it would take long. Keep each part below 100 ms: with SQLite, we measured mostly 30 to 80 ms for 200 rules, but 130 to 160 ms for the first part of a process. When the first parts had 1, 10, 50, 100 and then 200 rules, the very first took 80 to 118 ms.

`FeedSide` in the example shows it, without the limit for entries: it has everything in memory.

The comments of all these methods say what they must do. In the example, [`ProjectSide`](../examples/memory-store/src/main/java/com/example/memorystore/ProjectSide.java) and [`OwnerSide`](../examples/memory-store/src/main/java/com/example/memorystore/OwnerSide.java) show one way for the rules, and [`Exceptions`](../examples/memory-store/src/main/java/com/example/memorystore/Exceptions.java) for the exceptions. Then run [the shared tests](#the-shared-tests), with `ExceptionsContract` among them.

### What the setting covers

`kiblet.store` covers the rules, their history, what Kiblet noticed in the records of sources with the answers and marks, requests for an exception, drift reports, and whatever else Kiblet keeps through the storage port. **A change of it moves no data:** the server then shows what is in the other storage. Your old data stays where it was.

The owner account, the sign-ins and the keys of agents are not kept through the storage port. With every adapter they are in the access file, a file of its own that is not in a backup. It is beside the file that `kiblet.database` names (by default `kiblet-access.db` in the folder where you start the server), also when an adapter does not use that database. So that folder must exist and be writable, or `kiblet.access-file` must name another place. See [Who may use Kiblet](access.md#the-access-file).

**`backup` and `restore` are for SQLite only** ([Running Kiblet](operating.md#backup)). They read neither of the two settings. With another adapter, use the backup tools of your storage. A `kiblet.db` left from before is not what the server uses.

### When the server refuses

The server does not start, ends with exit code 1, and prints the message under `Description:`. It never uses another adapter instead. In the messages, words in `<...>` stand for what Kiblet prints.

| Kiblet says | What to do |
|---|---|
| `kiblet.adapters names no folder that can be read: '<value>' (<full path>).` | Name a folder that exists and that the server may read. An empty value, shown as `''`, is refused too. |
| `kiblet.adapters: <value>: this computer cannot use this file name. ...` | Set a UTF-8 character set, for example `LC_ALL=C.UTF-8`, or use a name with plain letters only. |
| `<jar> cannot be read: <cause>` | Copy the jar again, or check who may read it. |
| `The storage adapter <class> in <jar> cannot be used: <cause>` | The adapter is broken, a library is missing, or it was built for another Kiblet. Empty the folder and copy a fresh build. If the message says what a name must look like, the adapter's author must change it. |
| `More than one storage adapter has the name '<name>': <class> in <place> and <class> in <place>.` | Keep one. Most often an old jar was left in the folder. |
| `kiblet.store names the storage adapter '<name>', but there is none with this name. There is: <names>. kiblet.adapters gives the folder with adapter jars; it is <'folder' or not set>.` | Check the spelling against the names listed. If yours is missing, set `kiblet.adapters`, or check that the jar is in that folder. |
| `The storage adapter '<name>' cannot open its store: <cause>` | The cause comes from the adapter: check its settings and its storage. `it gave none.` is a mistake of the adapter. `NoClassDefFoundError` means a missing library or an adapter built for another Kiblet. Only the message of what `open` threw is shown. `--debug` on the start also prints its causes, and that output can hold secrets. |
| `The setting <name> has a ${...} in its value that cannot be replaced.`, also after `cannot open its store:` | Kiblet reads `${...}` as the name of another setting. Set that one, or give the value without it. |

Refusals of the SQLite database are in [Running Kiblet](operating.md#when-kiblet-refuses).

**For `kiblet.store`, a mistyped setting name, or a list where one name belongs, counts as "not set".** Then SQLite is used and the server starts. So look at the log line.
