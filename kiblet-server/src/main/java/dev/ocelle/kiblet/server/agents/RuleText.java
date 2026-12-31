// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static java.util.stream.Collectors.joining;

import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

/** A rule in words, the same wherever an agent reads it. */
public final class RuleText {

    private RuleText() {}

    /** As a rule to follow, so only for one that the project gets. Begins with an empty line. */
    public static String shown(GivenRule rule) {
        var content = rule.content();
        return Stream.of(
                Stream.of("\n" + content.priority() + " rule " + rule.rule().value() + ", version " + rule.number()
                        + " (" + rule.version().value() + ")", "Rule: " + Values.indented(content.text()),
                        "Why: " + Values.indented(content.reason())),
                Stream.of("For all projects.").filter(_ -> content.reach() instanceof Reach.AllProjects),
                Stream.of("For kinds: " + sorted(content.kinds())).filter(_ -> !content.kinds().isEmpty()),
                Stream.of("For paths: " + Values.indented(content.paths().stream().sorted().collect(joining(", "))))
                        .filter(_ -> !content.paths().isEmpty()),
                links(content.links(), Link.ComesFrom.class).map(link -> "Source: " + Values.indented(link.text())),
                links(content.links(), Link.Replaces.class).map(link -> link.part()
                        .map(part -> "Replaces a part of version " + link.version().value() + ": "
                                + Values.indented(part))
                        .orElseGet(() -> "Replaces version " + link.version().value())),
                links(content.links(), Link.Contradicts.class).map(link -> "Contradicts rule " + link.rule().value()))
                .flatMap(lines -> lines).collect(joining("\n"));
    }

    private static <T extends Link> Stream<T> links(List<Link> links, Class<T> kind) {
        return links.stream().filter(kind::isInstance).map(kind::cast);
    }

    static String sorted(Collection<WorkKind> kinds) {
        return kinds.stream().map(WorkKind::value).sorted().collect(joining(", "));
    }
}
