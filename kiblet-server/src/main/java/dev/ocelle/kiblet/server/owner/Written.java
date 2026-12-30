// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.TextRules;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A version as the owner wrote it, checked as far as that is possible without the store.
 *
 * @param rule empty for a new rule
 * @param inForce the version in force that the owner saw
 */
record Written(Optional<RuleId> rule, Optional<VersionId> inForce, Content content, boolean shownPublic) {

    private static final String FIELD_PROJECT = "project";
    private static final String FIELD_KINDS = "kinds";
    private static final String FIELD_RULE = "rule";
    private static final Set<String> FIELDS = Set.of(FIELD_RULE, "inForce", "shownPublic", "text", "reason", "priority",
            FIELD_KINDS, "paths", "source", "links", FIELD_PROJECT, "allProjects");
    private static final Set<String> FIELDS_OF_A_LINK = Set.of("kind", FIELD_RULE, "version", "part");

    static Written read(LongText sent) {
        return StrictContent.read(sent, FIELDS, Written::of);
    }

    private static Written of(StrictContent sent) {
        var content = new Content(sent.text("text"), sent.text("reason"), priority(sent.text("priority")), reach(sent),
                kinds(sent.texts(FIELD_KINDS)), Set.copyOf(sent.texts("paths")), links(sent));
        var written = new Written(identifier(sent, FIELD_RULE).map(RuleId::new),
                identifier(sent, "inForce").map(VersionId::new), content, sent.isTrue("shownPublic"));
        TextRules.check(content);
        return written;
    }

    private static Priority priority(String sent) {
        return Stream.of(Priority.values()).filter(priority -> priority.name().equals(sent)).findFirst()
                .orElseThrow(Problem::badRequest);
    }

    /** Exactly one of the two says it. */
    private static Reach reach(StrictContent sent) {
        var isForAll = sent.isTrue("allProjects");
        if (isForAll == sent.has(FIELD_PROJECT)) {
            throw Problem.badRequest();
        }
        return isForAll ? new Reach.AllProjects() : new Reach.OneProject(project(sent.text(FIELD_PROJECT)));
    }

    private static ProjectId project(String sent) {
        try {
            return new ProjectId(sent);
        } catch (IllegalArgumentException e) {
            throw Problem.badIdentifier(FIELD_PROJECT);
        }
    }

    private static Set<WorkKind> kinds(List<String> sent) {
        try {
            return sent.stream().map(WorkKind::new).collect(Collectors.toSet());
        } catch (IllegalArgumentException e) {
            throw Problem.badIdentifier(FIELD_KINDS);
        }
    }

    private static List<Link> links(StrictContent sent) {
        return Stream.<Link>concat(sent.textOrNull("source").stream().map(Link.ComesFrom::new),
                sent.objects("links", FIELDS_OF_A_LINK).stream().map(Written::link)).toList();
    }

    private static Link link(StrictContent sent) {
        var kind = sent.text("kind");
        var rule = identifier(sent, FIELD_RULE);
        var version = identifier(sent, "version");
        var part = sent.textOrNull("part");
        if (kind.equals("replaces") && rule.isEmpty() && version.isPresent()) {
            return new Link.Replaces(new VersionId(version.get()), part);
        }
        if (kind.equals("contradicts") && rule.isPresent() && version.isEmpty() && part.isEmpty()) {
            return new Link.Contradicts(new RuleId(rule.get()));
        }
        throw Problem.badRequest();
    }

    private static Optional<UUID> identifier(StrictContent sent, String field) {
        return sent.textOrNull(field).map(text -> VersionAddresses.identifier(text)
                .orElseThrow(() -> Problem.badIdentifier(field)));
    }
}
