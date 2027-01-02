// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.ToolProvider;

/** Makes a jar from source text, so that no adapter of the tests is on the class path of the tests. */
final class AdapterJar {

    static final String SERVICE = "META-INF/services/dev.ocelle.kiblet.core.store.StoreAdapter";

    /** The body of {@code open} for a store that works. */
    static final String OPENS = "return new com.example.marked.MarkedStore(settings);";

    /**
     * An empty store. It writes to the file of the setting {@code acme.marks} when it is opened, with the value of
     * {@code acme.password}, and when it is closed.
     */
    private static final String MARKED_STORE = """
            public class MarkedStore implements Store {
                private final java.nio.file.Path marks;

                public MarkedStore(Function<String, Optional<String>> settings) {
                    marks = java.nio.file.Path.of(settings.apply("acme.marks").orElseThrow());
                    mark("opened with " + settings.apply("acme.password").orElse("no password"));
                }

                private void mark(String line) {
                    try {
                        java.nio.file.Files.writeString(marks, line + "\\n",
                                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                }

                public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
                    return question.apply(new ProjectView() {
                        public Optional<Project> project() { return Optional.empty(); }
                        public List<VisibleRule> approved() { return List.of(); }
                        public List<VisibleRule> waiting() { return List.of(); }
                        public List<VisibleRule> settled(int most) { return List.of(); }
                        public Optional<VisibleRule> closedLike(String digest) { return Optional.empty(); }
                        public Optional<VisibleRule> rule(RuleId rule) { return Optional.empty(); }
                        public Optional<VisibleRule> version(VersionId version) { return Optional.empty(); }
                        public List<VisibleRule> alike(String question, RuleId without, int most) {
                            return List.of();
                        }
                        public List<VisibleReport> reports() { return List.of(); }
                        public Optional<LastReport> report(Set<dev.ocelle.kiblet.core.source.SourceKey> among,
                                dev.ocelle.kiblet.core.source.EntryId report) {
                            return Optional.empty();
                        }
                        public Map<dev.ocelle.kiblet.core.source.SourceKey, Set<Integer>> refusedRecords() {
                            return Map.of();
                        }
                        public List<ExceptionRequest> exceptions() { return List.of(); }
                        public Optional<RequestTexts> texts(ExceptionId request) { return Optional.empty(); }
                        public boolean hasDrift(String digest) { return false; }
                    });
                }

                public <T> T ask(Owner asker, Function<OwnerView, T> question) {
                    return question.apply(new OwnerView() {
                        public List<Project> projects() { return List.of(); }
                        public List<Rule> rules() { return List.of(); }
                        public List<Rule> approved() { return List.of(); }
                        public Optional<Rule> rule(RuleId rule) { return Optional.empty(); }
                        public Optional<Rule> now(RuleId rule) { return Optional.empty(); }
                        public Optional<Rule> version(VersionId version) { return Optional.empty(); }
                        public void waiting(Consumer<Rule> each) { }
                        public List<RuleId> find(String question) { return List.of(); }
                        public Optional<Noticed> newest(dev.ocelle.kiblet.core.source.SourceKey source, int number) {
                            return Optional.empty();
                        }
                        public dev.ocelle.kiblet.core.map.MapView map(
                                List<dev.ocelle.kiblet.core.source.SourceKey> configured) {
                            return null;
                        }
                        public dev.ocelle.kiblet.core.graph.Part since(
                                List<dev.ocelle.kiblet.core.source.SourceKey> configured,
                                dev.ocelle.kiblet.core.graph.FeedPosition after, int most) {
                            return null;
                        }
                        public List<Entry> history() { return List.of(); }
                        public List<KnownSource> sources() { return List.of(); }
                        public List<ExceptionRequest> exceptions() { return List.of(); }
                        public Optional<RequestTexts> texts(ExceptionId request) { return Optional.empty(); }
                        public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
                            return List.of();
                        }
                    });
                }

                public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
                    throw new UnsupportedOperationException();
                }

                public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
                    throw new UnsupportedOperationException();
                }

                public <T> T change(dev.ocelle.kiblet.core.source.SourceKey reader, Function<SourceChanges, T> change) {
                    throw new UnsupportedOperationException();
                }

                public void close() {
                    mark("closed");
                }
            }
            """;

    private final Path work;
    private final Map<String, String> sources = new LinkedHashMap<>();
    private final Map<String, String> files = new LinkedHashMap<>();
    private final List<Path> libraries = new ArrayList<>();

    /** @param temp an existing folder, for the source text and the classes */
    AdapterJar(Path temp) throws IOException {
        work = Files.createTempDirectory(temp, "jar");
    }

    /** An announced adapter with these two bodies. */
    AdapterJar adapter(String className, String name, String open) {
        source("com.example.marked.MarkedStore", MARKED_STORE);
        source(className, """
                public class %s implements StoreAdapter {
                    public String name() { %s }
                    public Store open(Function<String, Optional<String>> settings) { %s }
                }
                """.formatted(className.substring(className.lastIndexOf('.') + 1), name, open));
        return announce(className);
    }

    /** Adds a line to the service entry. */
    AdapterJar announce(String line) {
        files.merge(SERVICE, line + "\n", String::concat);
        return this;
    }

    /** The text of a class without package and imports. */
    AdapterJar source(String className, String text) {
        sources.put(className, "package " + className.substring(0, className.lastIndexOf('.')) + ";\n"
                + "import dev.ocelle.kiblet.core.*;\nimport dev.ocelle.kiblet.core.store.*;\n"
                + "import java.util.*;\nimport java.util.function.*;\n" + text);
        return this;
    }

    AdapterJar file(String path, String text) {
        files.put(path, text);
        return this;
    }

    /** Compiles against this jar too, but does not pack it. */
    AdapterJar with(Path library) {
        libraries.add(library);
        return this;
    }

    Path writeTo(Path jar) throws IOException {
        var classes = Files.createDirectories(work.resolve("classes"));
        compile(classes);
        try (var out = new JarOutputStream(Files.newOutputStream(jar)); var compiled = Files.walk(classes)) {
            for (var file : compiled.filter(Files::isRegularFile).toList()) {
                add(out, classes.relativize(file).toString().replace(File.separatorChar, '/'), Files.readAllBytes(file));
            }
            for (var file : files.entrySet()) {
                add(out, file.getKey(), file.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return jar;
    }

    private void compile(Path classes) throws IOException {
        if (sources.isEmpty()) {
            return;
        }
        var classPath = new StringBuilder(System.getProperty("java.class.path"));
        libraries.forEach(library -> classPath.append(File.pathSeparator).append(library));
        var arguments = new ArrayList<>(List.of("-proc:none", "-cp", classPath.toString(), "-d", classes.toString()));
        for (var source : sources.entrySet()) {
            var file = work.resolve("source").resolve(source.getKey().replace('.', '/') + ".java");
            Files.createDirectories(file.getParent());
            arguments.add(Files.writeString(file, source.getValue()).toString());
        }
        var messages = new ByteArrayOutputStream();
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, messages, messages,
                arguments.toArray(String[]::new)), messages::toString);
    }

    private static void add(JarOutputStream out, String path, byte[] content) throws IOException {
        out.putNextEntry(new JarEntry(path));
        out.write(content);
        out.closeEntry();
    }
}
