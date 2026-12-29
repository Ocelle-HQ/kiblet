// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreAdapter;
import dev.ocelle.kiblet.store.sqlite.BadFileName;
import dev.ocelle.kiblet.store.sqlite.DatabaseRefused;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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

    /** Whoever closes the store closes {@code jars} after it. */
    record Opened(String name, Store store, URLClassLoader jars) {}

    private record Announced(String className, String place) {
        @Override
        public String toString() {
            return className + " in " + place;
        }
    }

    private record Named(String name, StoreAdapter adapter) {}

    private StoreAdapters(Function<String, Optional<String>> settings) {
        this.settings = name -> value(settings, name);
    }

    static Opened open(Function<String, Optional<String>> settings) {
        return new StoreAdapters(settings).open();
    }

    private Opened open() {
        var files = settings.apply(FOLDER).map(StoreAdapters::jarsIn).orElse(List.of());
        readServer();
        files.forEach(this::readJar);

        var loader = new URLClassLoader("adapters", jars.toArray(URL[]::new), SERVER);
        var thread = Thread.currentThread();
        var before = thread.getContextClassLoader();
        // Libraries of an adapter look for their own parts there.
        thread.setContextClassLoader(loader);
        try {
            var chosen = choose(loader);
            return new Opened(chosen.name(), openStore(chosen), loader);
        } catch (RuntimeException refused) {
            close(loader, refused);
            throw refused;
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

    // Not with ServiceLoader: it says nothing when two jars announce one class, and its errors name no jar.
    private void readServer() {
        try {
            for (var file : Collections.list(SERVER.getResources(SERVICE))) {
                var connection = file.openConnection();
                connection.setUseCaches(false);
                read(connection.getInputStream(), "the server file");
            }
        } catch (IOException e) {
            throw new AdapterRefused("The server file cannot be read: " + e, e);
        }
    }

    /** Opened here, because a class loader skips a damaged jar without a word. */
    private void readJar(Path jar) {
        try (var file = new JarFile(jar.toFile())) {
            var entry = file.getEntry(SERVICE);
            if (entry != null) {
                read(file.getInputStream(entry), jar.toString());
            }
            jars.add(jar.toUri().toURL());
        } catch (IOException | RuntimeException e) {
            throw new AdapterRefused(jar + " cannot be read: " + e, e);
        }
    }

    private void read(InputStream announcements, String place) throws IOException {
        try (announcements) {
            new String(announcements.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(line -> line.replaceFirst("#.*", "").strip())
                    .filter(line -> !line.isEmpty())
                    .distinct()
                    .forEach(className -> announced.add(new Announced(className, place)));
        }
    }

    private Named choose(ClassLoader loader) {
        var byClass = new HashMap<String, Named>();
        var places = new TreeMap<String, List<Announced>>();
        for (var each : announced) {
            var named = byClass.computeIfAbsent(each.className(), className -> make(each, loader));
            places.computeIfAbsent(named.name(), name -> new ArrayList<>()).add(each);
        }
        places.forEach((name, same) -> {
            if (same.size() > 1) {
                throw new AdapterRefused("More than one storage adapter has the name '" + name + "': "
                        + same.stream().map(Announced::toString).collect(Collectors.joining(" and ")) + ".");
            }
        });

        var wanted = settings.apply(STORE).orElse("sqlite");
        if (!places.containsKey(wanted)) {
            throw new AdapterRefused(STORE + " names the storage adapter '" + wanted + "', but there is none with this "
                    + "name. There is: " + String.join(", ", places.keySet()) + ". " + FOLDER
                    + " gives the folder with adapter jars; it is "
                    + settings.apply(FOLDER).map(folder -> "'" + folder + "'").orElse("not set") + ".");
        }
        return byClass.get(places.get(wanted).getFirst().className());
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
        return new Named(name, adapter);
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

    private static void close(URLClassLoader loader, RuntimeException refused) {
        try {
            loader.close();
        } catch (IOException e) {
            refused.addSuppressed(e);
        }
    }
}
