# Contract: storage adapter

Package `dev.ocelle.kiblet.core.store`.

```java
/** One kind of storage. It is announced in META-INF/services and has a public constructor without parameters. */
public interface StoreAdapter {
    String name();
    Store open(Function<String, Optional<String>> settings);
}
```

1. The constructor and `name()` do nothing else: no file, no connection, no thread. Kiblet calls them for every adapter it finds.
2. The name has 1 to 63 characters, only `a-z`, `0-9` and hyphens, with a letter or digit first and last. It is always the same. `sqlite` is taken.
3. `open` is called once, and only for the chosen adapter. It returns a store that is ready, or throws. The message of what it throws is shown to the operator, so it holds no secret.
4. `settings` gives the value of any setting of the server by its full name, or nothing. An adapter uses names with a prefix of its own, for example `acme.url`. The server reads them from arguments, the environment (`ACME_URL`) and settings files.
5. Kiblet closes the store when it ends.

The store itself follows the storage port of the core mission. If two servers can reach the same storage, `open` refuses the second, or the port's sentences hold across both. The shared tests do not check this. The port's sentences marked *Adapter* are proven by the author's own tests.

**Jar**: the adapter's classes, and a file `META-INF/services/dev.ocelle.kiblet.core.store.StoreAdapter` with the class name on one line. Libraries that the server does not have lie beside it in the folder. `kiblet-core` and libraries of the server are not packed; the server's own are always used. In `open`, libraries that look for services through the context class loader see the folder. Later calls come on the server's threads, which do not: pass the adapter's own class loader there.
