// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreAdapter;
import dev.ocelle.kiblet.store.sqlite.BadFileName;
import dev.ocelle.kiblet.store.sqlite.DatabaseRefused;
import dev.ocelle.kiblet.store.sqlite.SqliteAdapter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

/**
 * Finds the storage adapters of the server and of the folder {@code kiblet.adapters}, and opens the one that
 * {@code kiblet.store} names. It opens that one or none. A mistake is an {@link AdapterRefused}, or what SQLite
 * refuses with: {@link DatabaseRefused} or {@link BadFileName}.
 *
 * <p>The jars of the folder are behind the server's class loader, so they cannot replace a class of the server.
 */
final class StoreAdapters {

    private static final String STORE = "kiblet.store";
    private static final String FOLDER = "kiblet.adapters";
    private static final String SERVICE = "META-INF/services/" + StoreAdapter.class.getName();
    private static final ClassLoader SERVER = StoreAdapters.class.getClassLoader();
    private static final Pattern NAME = Pattern.compile("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?");

    private final Function<String, Optional<String>> settings;
    private final List<Announced> announced = new ArrayList<>();
    private final List<URL> jars = new ArrayList<>();

    record Opened(String name, Store store) {}

    private record Announced(String className, String place) {
        @Override
        public String toString() {
            return className + " in " + place;
        }
    }

    private record Named(Announced from, String name, StoreAdapter adapter) {}

    private StoreAdapters(Function<String, Optional<String>> settings) {
        this.settings = name -> value(settings, name);
    }

    static Opened open(Function<String, Optional<String>> settings) {
        return new StoreAdapters(settings).open();
    }

    private Opened open() {
        var files = settings.apply(FOLDER).map(StoreAdapters::jarsIn).orElse(List.of());
        announced.add(new Announced(SqliteAdapter.class.getName(), "the server file"));
        files.forEach(this::readJar);

        // Never closed: the process ends with the store.
        var loader = new URLClassLoader("adapters", jars.toArray(URL[]::new), SERVER);
        var thread = Thread.currentThread();
        var before = thread.getContextClassLoader();
        // Libraries of an adapter look for their own parts there.
        thread.setContextClassLoader(loader);
        try {
            var chosen = choose(loader);
            return new Opened(chosen.name(), openStore(chosen));
        } finally {
            thread.setContextClassLoader(before);
        }
    }

    private static Optional<String> value(Function<String, Optional<String>> settings, String name) {
        try {
            return settings.apply(name);
        } catch (IllegalArgumentException e) {
            // Without the cause: its message holds the value, which can be a secret.
            throw new AdapterRefused("The setting " + name + " has a ${...} in its value that cannot be replaced.");
        }
    }

    private static List<Path> jarsIn(String folder) {
        // An empty path would be the working folder.
        if (folder.isEmpty()) {
            throw new AdapterRefused(FOLDER + " names no folder that can be read: ''.");
        }
        Path path;
        try {
            path = BadFileName.path(folder).toAbsolutePath();
        } catch (BadFileName e) {
            throw new AdapterRefused(FOLDER + ": " + e.getMessage(), e);
        }
        try (var files = Files.list(path)) {
            return files.filter(file -> file.toString().endsWith(".jar") && !Files.isDirectory(file)).sorted().toList();
        } catch (IOException | UncheckedIOException e) {
            throw new AdapterRefused(FOLDER + " names no folder that can be read: '" + folder + "' (" + path + ").", e);
        }
    }

    /**
     * Not with {@link java.util.ServiceLoader}: it says nothing when two jars announce one class, and its errors name
     * no jar. A class loader skips a damaged jar without a word.
     */
    private void readJar(Path jar) {
        try (var file = new JarFile(jar.toFile())) {
            var entry = file.getEntry(SERVICE);
            if (entry != null) {
                new String(file.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8).lines()
                        .map(line -> line.replaceFirst("#.*", "").strip())
                        .filter(line -> !line.isEmpty())
                        .distinct()
                        .forEach(className -> announced.add(new Announced(className, jar.toString())));
            }
            jars.add(jar.toUri().toURL());
        } catch (IOException | RuntimeException e) {
            throw new AdapterRefused(jar + " cannot be read: " + e, e);
        }
    }

    private Named choose(ClassLoader loader) {
        var all = announced.stream().map(each -> make(each, loader)).toList();
        var byName = new TreeMap<String, Named>();
        for (var each : all) {
            var other = byName.putIfAbsent(each.name(), each);
            if (other != null) {
                throw new AdapterRefused("More than one storage adapter has the name '" + each.name() + "': "
                        + other.from() + " and " + each.from() + ".");
            }
        }

        var wanted = settings.apply(STORE).orElse("sqlite");
        if (!byName.containsKey(wanted)) {
            throw new AdapterRefused(STORE + " names the storage adapter '" + wanted + "', but there is none with this "
                    + "name. There is: " + String.join(", ", byName.keySet()) + ". " + FOLDER
                    + " gives the folder with adapter jars; it is "
                    + settings.apply(FOLDER).map(folder -> "'" + folder + "'").orElse("not set") + ".");
        }
        return byName.get(wanted);
    }

    private static Named make(Announced from, ClassLoader loader) {
        StoreAdapter adapter;
        String name;
        try {
            adapter = Class.forName(from.className(), true, loader).asSubclass(StoreAdapter.class)
                    .getConstructor().newInstance();
            name = adapter.name();
        } catch (Throwable e) {
            throw new AdapterRefused("The storage adapter " + from + " cannot be used: " + reason(e), e);
        }
        if (name == null || !NAME.matcher(name).matches()) {
            throw new AdapterRefused("The storage adapter " + from + " cannot be used: its name must have 1 to 63 "
                    + "characters, only a-z, 0-9 and hyphens, with a letter or digit first and last.");
        }
        return new Named(from, name, adapter);
    }

    private Store openStore(Named chosen) {
        var refusal = "The storage adapter '" + chosen.name() + "' cannot open its store: ";
        Store store;
        try {
            store = chosen.adapter().open(settings);
        } catch (DatabaseRefused | BadFileName e) {
            throw e;
        } catch (Throwable e) {
            throw new AdapterRefused(refusal + reason(e), e);
        }
        if (store == null) {
            throw new AdapterRefused(refusal + "it gave none.");
        }
        return store;
    }

    private static String reason(Throwable thrown) {
        // These two only say that a constructor or a class failed. Their cause says why.
        if ((thrown instanceof InvocationTargetException || thrown instanceof ExceptionInInitializerError)
                && thrown.getCause() != null) {
            return reason(thrown.getCause());
        }
        return thrown instanceof AdapterRefused ? thrown.getMessage() : thrown.toString();
    }
}
