// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.HiddenCharacters;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Look;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.WorkKind;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A version as the file calls it. The owner answers what stands here, so every part of it is here, and nothing is
 * shortened.
 */
record VersionBody(UUID id, UUID rule, int number, String state, String text, String reason, String priority,
        boolean allProjects, InProject project, boolean appliesToPublicProject, List<String> kinds,
        List<String> paths, String source, List<LinkBody> links, Proposer proposedBy, Instant proposedAt,
        Answered answer, Allowed publicApproval, List<String> hiddenCharacters,
        List<String> searchWords, boolean searchWordsHiddenCharacters, List<ItemBody> madeFrom) {

    record InProject(String id, String name, @JsonProperty("public") boolean isPublic) {}

    record Proposer(String name, boolean agent) {}

    record Answered(boolean approved, String by, Instant at) {}

    record Allowed(String by, Instant at) {}

    /** What the version was proposed from. */
    record ItemBody(String kind, UUID item) {}

    /** A link other than the source, which has a field of its own. */
    record LinkBody(String kind, UUID rule, UUID version, String part) {

        static List<LinkBody> of(List<Link> links) {
            return links.stream().flatMap(link -> switch (link) {
                case Link.ComesFrom _ -> Stream.<LinkBody>empty();
                case Link.Replaces replaces -> Stream.of(new LinkBody("replaces", null, replaces.version().value(),
                        replaces.part().orElse(null)));
                case Link.Contradicts contradicts ->
                        Stream.of(new LinkBody("contradicts", contradicts.rule().value(), null, null));
            }).toList();
        }

        static LinkBody of(Link link) {
            return of(List.of(link)).getFirst();
        }
    }

    /** The projects as they are now, for {@link #of}. Read them after the versions: no project ever goes away. */
    static Map<ProjectId, Project> projects(OwnerDesk desk) {
        return desk.projects().stream().collect(Collectors.toMap(Project::id, Function.identity()));
    }

    static VersionBody of(Look.Named named, Map<ProjectId, Project> projects) {
        var version = named.version();
        var content = version.content();
        var project = content.reach() instanceof Reach.OneProject one ? projects.get(one.project()) : null;
        return new VersionBody(version.id().value(), named.rule().value(), version.number(),
                SourceBody.code(version.state()), content.text(), content.reason(),
                content.priority().name(), project == null,
                project == null ? null
                        : new InProject(project.id().value(), project.name(), project.isPublic()),
                project == null ? projects.values().stream().anyMatch(Project::isPublic) : project.isPublic(),
                kinds(content), paths(content), source(content), LinkBody.of(content.links()),
                new Proposer(version.proposer().name(), version.proposer().kind() == Identity.Kind.AGENT),
                version.at(),
                version.answer()
                        .map(answer -> new Answered(answer.yes(), answer.by().name(), answer.at())).orElse(null),
                version.publicPermission()
                        .map(allowed -> new Allowed(allowed.by().name(), allowed.at())).orElse(null),
                names(HiddenCharacters.in(content)), version.searchWords(),
                version.searchWords().stream().anyMatch(HiddenCharacters::in),
                version.madeFrom().stream()
                        .map(item -> new ItemBody(SourceBody.code(item.kind()), item.id().value())).toList());
    }

    /**
     * A page of the list of these versions.
     *
     * @param list as in {@link Page#of}; {@link #list} writes it
     * @param all every version of the list
     * @param place where one stands in the list
     */
    static Page<VersionBody> page(OwnerDesk desk, String list, Stream<Look.Named> all,
            Function<Look.Named, Page.Place> place, String after, String limit) {
        return shown(desk, Page.of(list, all, place, VersionBody::characters, after, limit));
    }

    /** The page as the file calls it. */
    static Page<VersionBody> shown(OwnerDesk desk, Page<Look.Named> page) {
        var projects = projects(desk);
        return page.map(named -> of(named, projects));
    }

    /** The name of a list and its filters, as one text that no other list and no other filters give. */
    static String list(String name, String... filters) {
        // A filter that is left out is not the text "null".
        return name + Stream.of(filters)
                .map(filter -> filter == null ? " -" : " " + filter.length() + ":" + filter)
                .collect(Collectors.joining());
    }

    /** The version of a rule that a list gives with that one alone. */
    static Look.Named only(Rule rule) {
        return new Look.Named(rule.id(), rule.versions().getFirst());
    }

    /** Where a version stands in a list of rules: by priority, then by rule. */
    static Page.Place byPriority(Look.Named named) {
        return new Page.Place(named.version().content().priority().ordinal(), named.rule().value().toString());
    }

    static List<String> kinds(Content content) {
        return content.kinds().stream().map(WorkKind::value).sorted().toList();
    }

    static List<String> paths(Content content) {
        return content.paths().stream().sorted().toList();
    }

    static List<String> names(Set<Reason.Field> fields) {
        return fields.stream().sorted().map(SourceBody::code).toList();
    }

    /** The names of the fields of the content in which this one says something else than the other. */
    List<String> differsFrom(VersionBody other) {
        return Stream.of(Map.entry("text", text.equals(other.text)),
                Map.entry("reason", reason.equals(other.reason)),
                Map.entry("priority", priority.equals(other.priority)),
                Map.entry("allProjects", allProjects == other.allProjects),
                Map.entry("project", Objects.equals(project, other.project)),
                Map.entry("kinds", kinds.equals(other.kinds)),
                Map.entry("paths", paths.equals(other.paths)),
                Map.entry("source", Objects.equals(source, other.source)),
                Map.entry("links", links.equals(other.links)))
                .filter(same -> !same.getValue()).map(Map.Entry::getKey).toList();
    }

    static String source(Content content) {
        return content.links().stream().filter(Link.ComesFrom.class::isInstance).map(Link.ComesFrom.class::cast)
                .map(Link.ComesFrom::text).findFirst().orElse(null);
    }

    /** The texts that can be long. */
    static long characters(Look.Named named) {
        return characters(named.version().content())
                + named.version().searchWords().stream().mapToLong(String::length).sum();
    }

    static long characters(Content content) {
        var parts = content.links().stream().map(link -> switch (link) {
            case Link.ComesFrom from -> from.text();
            case Link.Replaces replaces -> replaces.part().orElse("");
            case Link.Contradicts _ -> "";
        });
        return Stream.of(Stream.of(content.text(), content.reason()), content.paths().stream(), parts)
                .flatMap(Function.identity()).mapToLong(String::length).sum();
    }
}
