// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What public projects get of a version right after a yes to it and the approval for public projects.
 *
 * @param projects who gets exactly this. Empty if only a public project that is made later would get it. A private
 *     project is named with what it would get if it became public: always if the rule is for it alone, and for a rule
 *     for all projects if that is something else than what one made later gets.
 * @param rule as {@link ProjectDesk#rules} gives it to them
 * @param leftOut the links of the version that they do not get
 */
public record Preview(Set<ProjectId> projects, GivenRule rule, List<LeftOut> leftOut) {

    /**
     * @param canAppear true if the link can appear without another yes to the version that has it, once what it
     *     names is in force there and approved for public projects
     */
    public record LeftOut(Link link, boolean canAppear) {
        public LeftOut {
            Objects.requireNonNull(link, "link");
        }
    }

    /** What a public project gets depends only on its being public; which versions apply to it is chosen here. */
    private static final Project PUBLIC = new Project(new ProjectId("public"), "", true, Set.of());

    public Preview {
        projects = Set.copyOf(projects);
        Objects.requireNonNull(rule, "rule");
        leftOut = List.copyOf(leftOut);
    }

    static List<Preview> of(List<Project> projects, List<Rule> rules, VersionId id) {
        var look = Look.of(rules, id);
        if (look.version().state() != State.WAITING && look.version().state() != State.IN_FORCE) {
            throw new Refused(new Reason.NotInForce(id));
        }
        var after = afterTheYes(rules, look);
        return switch (look.version().content().reach()) {
            case Reach.OneProject one -> {
                var preview = preview(after, look.version(), Optional.of(one.project()));
                yield List.of(new Preview(Set.of(one.project()), preview.rule(), preview.leftOut()));
            }
            case Reach.AllProjects _ -> forAll(projects, after, look.version());
        };
    }

    private static List<Preview> forAll(List<Project> projects, List<VisibleRule> after, Version version) {
        var madeLater = preview(after, version, Optional.empty());
        var same = new LinkedHashMap<Preview, Set<ProjectId>>();
        for (var project : projects.stream().sorted(Comparator.comparing(each -> each.id().value())).toList()) {
            var preview = preview(after, version, Optional.of(project.id()));
            if (project.isPublic() || !preview.equals(madeLater)) {
                same.computeIfAbsent(preview, _ -> new HashSet<>()).add(project.id());
            }
        }
        same.putIfAbsent(madeLater, Set.of());
        return same.entrySet().stream()
                .map(entry -> new Preview(entry.getValue(), entry.getKey().rule(), entry.getKey().leftOut())).toList();
    }

    /**
     * The rules with this version in force and approved for public projects. The facts about whole rules are left
     * false: they decide what a project may name, not what it gets.
     */
    private static List<VisibleRule> afterTheYes(List<Rule> rules, Look look) {
        var id = look.version().id();
        var replaced = Stream.concat(look.inForce().stream(), look.ends().stream().map(Look.Named::version))
                .map(Version::id).collect(Collectors.toSet());
        var outdated = look.outdates().stream().map(old -> old.version().id()).collect(Collectors.toSet());
        return rules.stream().map(rule -> new VisibleRule(rule.id(), rule.versions().stream().map(version -> {
            var isThis = version.id().equals(id);
            var state = version.state();
            if (isThis) {
                state = State.IN_FORCE;
            } else if (replaced.contains(version.id())) {
                state = State.REPLACED;
            } else if (outdated.contains(version.id())) {
                state = State.OUTDATED;
            }
            return new VisibleVersion(version.id(), version.number(), version.content(), state, false,
                    isThis || version.publicPermission().isPresent());
        }).toList(), false, false, false, Optional.empty())).toList();
    }

    /** @param project empty for a public project that is made later */
    private static Preview preview(List<VisibleRule> after, Version version, Optional<ProjectId> project) {
        var visible = after.stream().map(rule -> new VisibleRule(rule.id(), rule.versions().stream()
                .filter(other -> applies(other.content().reach(), project)).toList(), false, false, false,
                Optional.empty())).toList();
        var given = new Sight(PUBLIC, visible).given().stream()
                .filter(rule -> rule.version().equals(version.id())).findFirst().orElseThrow();
        var leftOut = version.content().links().stream().filter(link -> !given.content().links().contains(link))
                .map(link -> new LeftOut(link, canAppear(visible, link))).toList();
        return new Preview(Set.of(), given, leftOut);
    }

    private static boolean applies(Reach reach, Optional<ProjectId> project) {
        return switch (reach) {
            case Reach.OneProject one -> project.equals(Optional.of(one.project()));
            case Reach.AllProjects _ -> true;
        };
    }

    private static boolean canAppear(List<VisibleRule> visible, Link link) {
        return switch (link) {
            case Link.ComesFrom _ -> false;
            // The rule can always get a new version, also one that applies here.
            case Link.Contradicts _ -> true;
            case Link.Replaces replaces -> visible.stream().flatMap(rule -> rule.versions().stream())
                    .anyMatch(old -> old.id().equals(replaces.version())
                            && (old.state() == State.WAITING || old.state() == State.IN_FORCE));
        };
    }
}
