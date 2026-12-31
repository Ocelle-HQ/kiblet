// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.source.Cause;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/** What one version says. Kinds and paths have no order; links do. */
public record Content(String text, String reason, Priority priority, Reach reach,
        Set<WorkKind> kinds, Set<String> paths, List<Link> links) {

    public Content {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(reach, "reach");
        priority = priority == null ? Priority.P0 : priority;
        kinds = Set.copyOf(kinds);
        paths = Set.copyOf(paths);
        links = List.copyOf(links);
    }

    /**
     * Finds the same rule again: two contents with the same text, reach, kinds and paths have the same digest. White
     * space around the text and the form of its line ends do not count. Stores keep this value, so it never changes.
     * Whoever finds one by it compares the content again: other content can be made with the same digest.
     */
    public String digest() {
        var parts = new StringBuilder();
        add(parts, Stream.of(plain(text)));
        add(parts, switch (reach) {
            case Reach.AllProjects() -> Stream.of();
            case Reach.OneProject(var project) -> Stream.of(project.value());
        });
        add(parts, kinds.stream().map(WorkKind::value).sorted());
        add(parts, paths.stream().sorted());
        return Cause.fingerprint(parts.toString());
    }

    /** Without the form of line ends and the white space around it. A repeat is found by this and by the digest. */
    static String plain(String text) {
        return text.replace("\r\n", "\n").strip();
    }

    /** With their number and the length of each, so that no two rows of values give the same text. */
    private static void add(StringBuilder parts, Stream<String> values) {
        var all = values.toList();
        parts.append(all.size()).append(';');
        all.forEach(value -> parts.append(value.length()).append(':').append(value));
    }
}
