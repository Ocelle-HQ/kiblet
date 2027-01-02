// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.ocelle.kiblet.core.Overview;
import dev.ocelle.kiblet.core.OverviewItem;
import dev.ocelle.kiblet.core.OverviewRule;
import dev.ocelle.kiblet.core.OverviewRule.Beginning;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.Numbers;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What the overview shows, as the file calls it. */
final class MapBody {

    private static final String PROJECT = "project";
    private static final String KIND = "kind";

    private MapBody() {}

    record Groups(Counted total, List<InGroup> items, String next, long upTo, boolean isNewest) {}

    record InGroup(Group group, Counted numbers) {

        static InGroup of(MapView.Group group, Map<ProjectId, Project> projects) {
            return new InGroup(Group.of(group.key(), projects), Counted.of(group.numbers()));
        }
    }

    record Connection(Group first, Group second, int itemsUsed, int clashes) {

        static Connection of(MapView.Pair pair, Map<ProjectId, Project> projects) {
            return new Connection(Group.of(pair.key().first(), projects), Group.of(pair.key().second(), projects),
                    pair.itemsUsed(), pair.clashes());
        }
    }

    /** @param kind null for a group by project, and for "no kind" */
    record Group(String by, Boolean allProjects, String project, Boolean exists, String kind) {

        static Group of(GroupKey key, Map<ProjectId, Project> projects) {
            return switch (key) {
                case GroupKey.OfReach(Reach.AllProjects()) -> new Group(PROJECT, true, null, true, null);
                case GroupKey.OfReach(Reach.OneProject(var id)) ->
                        new Group(PROJECT, false, id.value(), projects.containsKey(id), null);
                case GroupKey.OfKind(var kind) ->
                        new Group(KIND, null, null, null, kind.map(WorkKind::value).orElse(null));
            };
        }
    }

    /** The last two are null for what is about a kind of work. */
    record Counted(int inForce, int waiting, int clashes, int itemsUsed, Integer itemsHeld,
            Integer itemsWithoutRule) {

        static Counted of(Numbers numbers) {
            return new Counted(numbers.inForce(), numbers.waiting(), numbers.clashes(), numbers.itemsUsed(),
                    numbers.held().map(Numbers.Held::items).orElse(null),
                    numbers.held().map(Numbers.Held::withoutRule).orElse(null));
        }
    }

    record OneRule(ShortRule rule, long upTo, boolean isNewest) {

        static OneRule of(Overview<OverviewRule> answer) {
            return new OneRule(ShortRule.of(answer.answer(), projects(answer)), answer.position().upTo(),
                    answer.position().isNewest());
        }
    }

    record ShortRule(UUID rule, boolean isCurrent, int itemsUsed, int clashes, List<ShortVersion> versions) {

        static ShortRule of(OverviewRule rule, Map<ProjectId, Project> projects) {
            return new ShortRule(rule.rule().value(), rule.isCurrent(), rule.itemsUsed(), rule.clashes(),
                    rule.versions().stream().map(version -> ShortVersion.of(version, projects)).toList());
        }

        /** The name of a project can be longer than all else. */
        long characters() {
            return versions.stream().flatMap(version -> Stream.concat(version.kinds().stream(), Stream.of(
                    version.textBeginning(), Objects.requireNonNullElse(version.sourceBeginning(), ""),
                    version.project() == null ? "" : version.project().name())))
                    .mapToLong(String::length).sum();
        }
    }

    record ShortVersion(UUID id, int number, String state, String priority, boolean allProjects,
            VersionBody.InProject project, List<String> kinds, List<String> hiddenCharacters, String textBeginning,
            boolean textIsCut, String sourceBeginning, boolean sourceIsCut) {

        private static ShortVersion of(OverviewRule.ShortVersion version, Map<ProjectId, Project> projects) {
            var project = version.reach() instanceof Reach.OneProject(var id) ? projects.get(id) : null;
            return new ShortVersion(version.id().value(), version.number(), SourceBody.code(version.state()),
                    version.priority().name(), project == null, project == null ? null
                            : new VersionBody.InProject(project.id().value(), project.name(), project.isPublic()),
                    version.kinds().stream().map(WorkKind::value).sorted().toList(),
                    VersionBody.names(version.hiddenCharacters()), version.text().text(), version.text().isCut(),
                    version.source().map(Beginning::text).orElse(null),
                    version.source().map(Beginning::isCut).orElse(false));
        }
    }

    record Clash(ShortRule rule, String saidBy) {

        static Clash of(OverviewRule.Clash clash, Map<ProjectId, Project> projects) {
            return new Clash(ShortRule.of(clash.other(), projects), SourceBody.code(clash.saidBy()));
        }
    }

    /** @param from null for a rule that comes from the item */
    record Hanging(@JsonUnwrapped ShortRule rule, int steps, UUID from, String by) {

        static Hanging of(OverviewRule.Hanging hanging, Map<ProjectId, Project> projects) {
            return new Hanging(ShortRule.of(hanging.rule(), projects), hanging.steps(),
                    hanging.from().map(RuleId::value).orElse(null), SourceBody.code(hanging.by()));
        }
    }

    record OneItem(ShortItem item, long upTo, boolean isNewest) {

        static OneItem of(Overview<OverviewItem> answer) {
            return new OneItem(ShortItem.of(answer.answer()), answer.position().upTo(), answer.position().isNewest());
        }
    }

    record ShortItem(String kind, UUID item, int rules, OfRecord record) {

        static ShortItem of(OverviewItem item) {
            return new ShortItem(SourceBody.code(item.item().kind()), item.item().id().value(), item.rules(),
                    OfRecord.of(item.record()));
        }
    }

    /**
     * @param link null if no source in the settings reads the place of the record
     * @param text null in a list
     */
    record OfRecord(int number, String source, boolean inSettings, String title, String file, String link,
            List<ReportAddresses.Stands> decisions, String revision, String text) {

        /** About what a decision, a record that replaced it and a reason take in the answer beside their texts. */
        private static final long DECISION = 70;
        private static final long REPLACED = 6;
        private static final long REASON = 45;

        private static OfRecord of(OverviewItem.OfRecord record) {
            return new OfRecord(record.number(), record.source(), record.inSettings(), record.title(), record.file(),
                    record.link().orElse(null), record.decisions().stream().map(ReportAddresses.Stands::of).toList(),
                    record.revision(), record.text().orElse(null));
        }

        /** Of a list, so without the text. A record can have hundreds of decisions, and nothing else of it. */
        long characters() {
            return (long) title.length() + file.length() + decisions.stream().mapToLong(OfRecord::characters).sum();
        }

        private static long characters(ReportAddresses.Stands decision) {
            return DECISION + decision.replacedBy().size() * REPLACED + decision.unclear().stream()
                    .mapToLong(why -> REASON + why.words().length()
                            + Objects.requireNonNullElse(why.sentence(), "").length()).sum();
        }
    }

    static Map<ProjectId, Project> projects(Overview<?> answer) {
        return answer.projects().stream().collect(Collectors.toMap(Project::id, Function.identity()));
    }
}
