// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Overview;
import dev.ocelle.kiblet.core.OverviewItem;
import dev.ocelle.kiblet.core.OverviewRule;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.MapView.PairKey;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Where the owner goes from everything to one rule and what it was made from. The next part of each list begins after
 * the key or the identifier of the last entry, which is the text of its {@link Page.Place}.
 */
@RestController
class MapAddresses {

    @GetMapping(path = "/owner/map/groups", produces = MediaType.APPLICATION_JSON_VALUE)
    MapBody.Groups groups(OwnerDesk desk, @RequestParam(required = false) String by,
            @RequestParam(required = false) String project, @RequestParam(required = false) String allProjects,
            @RequestParam(required = false) String kind, @RequestParam(required = false) String noKind,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var choice = choice(project, allProjects, kind, noKind);
        var sort = by(by, choice);
        var asked = Page.asked("map/groups " + sort + choice, after, limit);
        var answer = desk.mapGroups(choice, sort, last(asked, text -> key(sort, text)), asked.wanted());
        var projects = MapBody.projects(answer);
        var page = asked.page(answer.answer().part(), group -> place(name(group.key())), _ -> 0)
                .map(group -> MapBody.InGroup.of(group, projects));
        return new MapBody.Groups(MapBody.Counted.of(answer.answer().total()), page.items(), page.next(),
                answer.position().upTo(), answer.position().isNewest());
    }

    @GetMapping(path = "/owner/map/connections", produces = MediaType.APPLICATION_JSON_VALUE)
    MapPage<MapBody.Connection> connections(OwnerDesk desk, @RequestParam(required = false) String by,
            @RequestParam(required = false) String project, @RequestParam(required = false) String allProjects,
            @RequestParam(required = false) String kind, @RequestParam(required = false) String noKind,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var choice = choice(project, allProjects, kind, noKind);
        var sort = by(by, choice);
        var asked = Page.asked("map/connections " + sort + choice, after, limit);
        var answer = desk.mapConnections(choice, sort, last(asked, text -> pair(sort, text)), asked.wanted());
        var projects = MapBody.projects(answer);
        return MapPage.of(asked.page(answer.answer(),
                pair -> place(name(pair.key().first()) + " " + name(pair.key().second())), _ -> 0)
                .map(pair -> MapBody.Connection.of(pair, projects)), answer);
    }

    @GetMapping(path = "/owner/map/rules", produces = MediaType.APPLICATION_JSON_VALUE)
    MapPage<MapBody.ShortRule> rules(OwnerDesk desk, @RequestParam(required = false) String project,
            @RequestParam(required = false) String allProjects, @RequestParam(required = false) String kind,
            @RequestParam(required = false) String noKind, @RequestParam(required = false) String after,
            @RequestParam(required = false) String limit) {
        var choice = choice(project, allProjects, kind, noKind);
        var asked = Page.asked("map/rules " + choice, after, limit);
        return ofRules(asked, desk.mapRules(choice, lastRule(asked), asked.wanted()));
    }

    @GetMapping(path = "/owner/map/rules/{rule}", produces = MediaType.APPLICATION_JSON_VALUE)
    MapBody.OneRule rule(OwnerDesk desk, @PathVariable String rule) {
        return MapBody.OneRule.of(desk.mapRule(ruleInAddress(rule)).orElseThrow(Problem::unknownRule));
    }

    @GetMapping(path = "/owner/map/rules/{rule}/items", produces = MediaType.APPLICATION_JSON_VALUE)
    MapPage<MapBody.ShortItem> itemsOf(OwnerDesk desk, @PathVariable String rule,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var id = ruleInAddress(rule);
        var asked = Page.asked("map/items of " + id, after, limit);
        return ofItems(asked, desk.mapItemsOf(id, lastItem(asked), asked.wanted()).orElseThrow(Problem::unknownRule));
    }

    @GetMapping(path = "/owner/map/rules/{rule}/clashes", produces = MediaType.APPLICATION_JSON_VALUE)
    MapPage<MapBody.Clash> clashesOf(OwnerDesk desk, @PathVariable String rule,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var id = ruleInAddress(rule);
        var asked = Page.asked("map/clashes of " + id, after, limit);
        var answer = desk.mapClashesOf(id, lastRule(asked), asked.wanted()).orElseThrow(Problem::unknownRule);
        var projects = MapBody.projects(answer);
        return MapPage.of(asked.page(answer.answer().stream().map(clash -> MapBody.Clash.of(clash, projects)).toList(),
                clash -> place(clash.rule().rule()), clash -> clash.rule().characters()), answer);
    }

    @GetMapping(path = "/owner/map/items-without-rule", produces = MediaType.APPLICATION_JSON_VALUE)
    MapPage<MapBody.ShortItem> itemsWithoutRule(OwnerDesk desk, @RequestParam(required = false) String project,
            @RequestParam(required = false) String allProjects, @RequestParam(required = false) String itemKind,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var reach = reach(project, allProjects);
        var kind = Optional.ofNullable(itemKind).map(MapAddresses::itemKind);
        var asked = Page.asked("map/items without rule " + reach + kind, after, limit);
        return ofItems(asked, desk.mapItemsWithoutRule(reach, kind, lastItem(asked), asked.wanted()));
    }

    @GetMapping(path = "/owner/map/items/{item}", produces = MediaType.APPLICATION_JSON_VALUE)
    MapBody.OneItem item(OwnerDesk desk, @PathVariable String item) {
        return MapBody.OneItem.of(desk.mapItem(itemInAddress(item)).orElseThrow(Problem::unknownItem));
    }

    @GetMapping(path = "/owner/map/items/{item}/rules", produces = MediaType.APPLICATION_JSON_VALUE)
    MapPage<MapBody.ShortRule> rulesFrom(OwnerDesk desk, @PathVariable String item,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var id = itemInAddress(item);
        var asked = Page.asked("map/rules from " + id, after, limit);
        return ofRules(asked, desk.mapRulesFrom(id, lastRule(asked), asked.wanted()).orElseThrow(Problem::unknownItem));
    }

    @GetMapping(path = "/owner/map/items/{item}/hanging", produces = MediaType.APPLICATION_JSON_VALUE)
    MapPage<MapBody.Hanging> hanging(OwnerDesk desk, @PathVariable String item,
            @RequestParam(required = false) String clashes, @RequestParam(required = false) String after,
            @RequestParam(required = false) String limit) {
        var id = itemInAddress(item);
        var withClashes = clashes == null || ProposalAddresses.isTrue(clashes);
        var asked = Page.asked("map/hanging on " + id + " clashes " + withClashes, after, limit);
        var answer = desk.mapHanging(id, withClashes, lastRule(asked), asked.wanted())
                .orElseThrow(Problem::unknownItem);
        var projects = MapBody.projects(answer);
        return MapPage.of(asked.page(
                answer.answer().stream().map(hanging -> MapBody.Hanging.of(hanging, projects)).toList(),
                hanging -> place(hanging.rule().rule()), hanging -> hanging.rule().characters()), answer);
    }

    private static MapPage<MapBody.ShortRule> ofRules(Page.Asked asked, Overview<List<OverviewRule>> answer) {
        var projects = MapBody.projects(answer);
        return MapPage.of(asked.page(answer.answer().stream().map(rule -> MapBody.ShortRule.of(rule, projects)).toList(),
                rule -> place(rule.rule()), MapBody.ShortRule::characters), answer);
    }

    private static MapPage<MapBody.ShortItem> ofItems(Page.Asked asked, Overview<List<OverviewItem>> answer) {
        return MapPage.of(asked.page(answer.answer().stream().map(MapBody.ShortItem::of).toList(),
                item -> place(item.item()), item -> item.record().characters()), answer);
    }

    // What was sent

    private static RuleId ruleInAddress(String rule) {
        return VersionAddresses.identifier(rule).map(RuleId::new).orElseThrow(Problem::unknownRule);
    }

    private static ItemId itemInAddress(String item) {
        return VersionAddresses.identifier(item).map(ItemId::new).orElseThrow(Problem::unknownItem);
    }

    private static Choice choice(String project, String allProjects, String kind, String noKind) {
        var isNone = ProposalAddresses.isTrue(noKind);
        if (kind != null && isNone) {
            throw Problem.badRequest();
        }
        var named = Optional.ofNullable(kind).map(name -> read(name, WorkKind::new));
        return new Choice(reach(project, allProjects),
                named.isPresent() || isNone ? Optional.of(new GroupKey.OfKind(named)) : Optional.empty());
    }

    private static Optional<Reach> reach(String project, String allProjects) {
        var isForAll = ProposalAddresses.isTrue(allProjects);
        if (project != null && isForAll) {
            throw Problem.badRequest();
        }
        return isForAll ? Optional.of(new Reach.AllProjects())
                : Optional.ofNullable(project).map(id -> new Reach.OneProject(read(id, ProjectId::new)));
    }

    /** A choice that names a project has no groups by project, and one that names a kind none by kind. */
    private static By by(String by, Choice choice) {
        if ("project".equals(by) && choice.reach().isEmpty()) {
            return By.REACH;
        }
        if ("kind".equals(by) && choice.kind().isEmpty()) {
            return By.KIND;
        }
        throw Problem.badRequest();
    }

    private static ItemKind itemKind(String sent) {
        return Stream.of(ItemKind.values()).filter(kind -> SourceBody.code(kind).equals(sent)).findFirst()
                .orElseThrow(Problem::badRequest);
    }

    private static <T> T read(String sent, Function<String, T> form) {
        try {
            return form.apply(sent);
        } catch (IllegalArgumentException e) {
            throw Problem.badRequest();
        }
    }

    // Where a page begins

    /** Somebody can also make up a place. */
    private static <T> Optional<T> last(Page.Asked asked, Function<String, T> form) {
        return asked.last().map(place -> read(place.text(), form));
    }

    private static Optional<RuleId> lastRule(Page.Asked asked) {
        return last(asked, text -> new RuleId(UUID.fromString(text)));
    }

    private static Optional<ItemId> lastItem(Page.Asked asked) {
        return last(asked, text -> new ItemId(UUID.fromString(text)));
    }

    private static Page.Place place(Object key) {
        return new Page.Place(0, key.toString());
    }

    /** Empty for "all projects" and "no kind". Names have no space. */
    private static String name(GroupKey key) {
        return switch (key) {
            case GroupKey.OfReach(Reach.AllProjects()) -> "";
            case GroupKey.OfReach(Reach.OneProject(var project)) -> project.value();
            case GroupKey.OfKind(var kind) -> kind.map(WorkKind::value).orElse("");
        };
    }

    private static GroupKey key(By by, String name) {
        var isNone = name.isEmpty();
        return switch (by) {
            case REACH -> new GroupKey.OfReach(isNone ? new Reach.AllProjects()
                    : new Reach.OneProject(new ProjectId(name)));
            case KIND -> new GroupKey.OfKind(isNone ? Optional.empty() : Optional.of(new WorkKind(name)));
        };
    }

    /** Two names with a space between them. */
    private static PairKey pair(By by, String names) {
        var end = names.indexOf(' ');
        if (end < 0) {
            throw new IllegalArgumentException("no pair");
        }
        return new PairKey(key(by, names.substring(0, end)), key(by, names.substring(end + 1)));
    }
}
