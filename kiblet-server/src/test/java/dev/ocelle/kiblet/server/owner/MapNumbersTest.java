// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.MapView.Clash;
import dev.ocelle.kiblet.core.map.MapView.Group;
import dev.ocelle.kiblet.core.map.MapView.Hanging;
import dev.ocelle.kiblet.core.map.MapView.ItemRow;
import dev.ocelle.kiblet.core.map.MapView.Pair;
import dev.ocelle.kiblet.core.map.MapView.RuleCounts;
import dev.ocelle.kiblet.core.map.Numbers;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import dev.ocelle.kiblet.store.tests.MadeUp;
import dev.ocelle.kiblet.store.tests.PlainCount;
import java.io.IOException;
import java.nio.file.Files;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * The numbers and the order of every list against a plain count, on a server with made-up data only. Kiblet has the
 * sources of this data but one, and one for a project that does not exist. They are not in the settings of the server,
 * which would look for them in the network.
 */
@TestPropertySource(properties = "made-up.server=map-numbers")
@Import(MapNumbersTest.Made.class)
class MapNumbersTest extends WithRules {

    private static final String MAP = "/owner/map/";
    private static final int ALL = 10_000;
    private static final MadeUp DATA = new MadeUp(MadeUp.Form.MANY_CLASHES, 20, 260, 32);
    /** The first one, for all projects, was removed. */
    private static final List<SourceKey> CONFIGURED = Stream.concat(DATA.configured().stream().skip(1),
            Stream.of(new SourceKey("later", "/made-up/later", "main", "adr", Optional.of(new ProjectId("not-yet")))))
            .toList();

    /** In place of the one of the server. */
    static class Made {

        @Bean(destroyMethod = "close")
        Store madeUpStore() throws IOException {
            var store = SqliteStore.open(Files.createTempDirectory("made-up").resolve("kiblet.db"));
            DATA.each(batch -> batch.storeIn(store));
            return store;
        }

        @Bean
        @Primary
        Kiblet madeUpKiblet(Store store) {
            return new Kiblet(store, InstantSource.system(), UUID::randomUUID,
                    CONFIGURED.stream().map(key -> new Source(key, false, Optional.empty())).toList());
        }
    }

    private Secret signIn;

    /** One sign-in for the many requests of a test. */
    @Override
    protected JsonNode get(String address) throws IOException {
        return succeeded(ask("GET " + address, "", bearer(signIn)));
    }

    @BeforeEach
    void signsIn() {
        signIn = signIn();
    }

    /** As things are now: what one test changes, the next one counts. */
    private PlainCount count() {
        var entries = new ArrayList<Past>();
        DATA.each(batch -> {
            if (batch instanceof MadeUp.Entries(var _, var source, var some)) {
                some.forEach(entry -> entries.add(new Past(source, entry, Optional.empty())));
            }
        });
        return new PlainCount(desk().history().stream().map(Entry::act).toList(), entries, CONFIGURED);
    }

    // Both as the same lines of text

    private static String said(GroupKey key) {
        var all = "{\"by\":\"%s\",\"allProjects\":%s,\"project\":%s,\"exists\":%s,\"kind\":%s}";
        return switch (key) {
            case GroupKey.OfReach(Reach.AllProjects()) -> all.formatted("project", true, null, true, null);
            case GroupKey.OfReach(Reach.OneProject(var project)) -> all.formatted("project", false,
                    "\"" + project.value() + "\"", !project.value().equals("not-yet"), null);
            case GroupKey.OfKind(var kind) -> all.formatted("kind", null, null, null,
                    kind.map(name -> "\"" + name.value() + "\"").orElse(null));
        };
    }

    private static String said(Numbers numbers) {
        return Stream.of(numbers.inForce(), numbers.waiting(), numbers.clashes(), numbers.itemsUsed(),
                numbers.held().map(Numbers.Held::items).orElse(null),
                numbers.held().map(Numbers.Held::withoutRule).orElse(null)).toList().toString();
    }

    private static String numbers(JsonNode numbers) {
        return Stream.of("inForce", "waiting", "clashes", "itemsUsed", "itemsHeld", "itemsWithoutRule")
                .map(numbers::get).toList().toString();
    }

    private static String said(Group group) {
        return said(group.key()) + " " + said(group.numbers());
    }

    private static String said(Pair pair) {
        return said(pair.key().first()) + " " + said(pair.key().second()) + " " + pair.itemsUsed() + " "
                + pair.clashes();
    }

    private static String said(RuleCounts rule) {
        return rule.rule().value() + " " + rule.itemsUsed() + " " + rule.clashes();
    }

    private static String rule(JsonNode rule) {
        return rule.get("rule").asString() + " " + rule.get("itemsUsed") + " " + rule.get("clashes");
    }

    private static String said(Clash clash) {
        return said(clash.other()) + " " + clash.saidBy().name().toLowerCase();
    }

    private static String said(ItemRow item) {
        return item.item().id().value() + " " + item.number() + " " + item.shownFrom().name() + " " + item.inSettings()
                + " " + !item.inSettings() + " " + item.rules();
    }

    private static String item(JsonNode item) {
        var record = item.get("record");
        return item.get("item").asString() + " " + record.get("number") + " " + record.get("source").asString() + " "
                + record.get("inSettings") + " " + record.get("link").isNull() + " " + item.get("rules");
    }

    private static String said(Hanging hanging) {
        return said(hanging.rule()) + " " + hanging.steps() + " "
                + hanging.from().map(from -> "\"" + from.value() + "\"").orElse("null") + " "
                + hanging.by().name().toLowerCase().replace('_', '-');
    }

    private static String hanging(JsonNode entry) {
        return rule(entry) + " " + entry.get("steps") + " " + entry.get("from") + " " + entry.get("by").asString();
    }

    private List<String> read(String address) throws IOException {
        return allPages(MAP + address).stream().map(MapNumbersTest::line).toList();
    }

    private static String inGroup(JsonNode entry) {
        return entry.get("group") + " " + numbers(entry.get("numbers"));
    }

    private static String pair(JsonNode pair) {
        return pair.get("first") + " " + pair.get("second") + " " + pair.get("itemsUsed") + " "
                + pair.get("clashes");
    }

    private static String clash(JsonNode clash) {
        return rule(clash.get("rule")) + " " + clash.get("saidBy").asString();
    }

    private static List<String> lines(List<?> expected) {
        return expected.stream().map(one -> switch (one) {
            case Group group -> said(group);
            case Pair pair -> said(pair);
            case RuleCounts rule -> said(rule);
            case Clash clash -> said(clash);
            case Hanging hanging -> said(hanging);
            case ItemRow item -> said(item);
            default -> throw new AssertionError(one);
        }).toList();
    }

    // The questions

    /** Everything, a project, "all projects", a kind, "no kind", and one of each together. */
    private static Map<String, Choice> choices() {
        var shop = Optional.<Reach>of(new Reach.OneProject(new ProjectId("project-3")));
        var all = Optional.<Reach>of(new Reach.AllProjects());
        var kind = Optional.of(new GroupKey.OfKind(Optional.of(new WorkKind("kind-4"))));
        var none = Optional.of(new GroupKey.OfKind(Optional.empty()));
        return Map.of("", Choice.EVERYTHING, "&project=project-3", new Choice(shop, Optional.empty()),
                "&allProjects=true", new Choice(all, Optional.empty()), "&kind=kind-4",
                new Choice(Optional.empty(), kind), "&noKind=true", new Choice(Optional.empty(), none),
                "&project=project-3&kind=kind-4", new Choice(shop, kind),
                "&allProjects=true&noKind=true", new Choice(all, none));
    }

    @Test
    void groupsConnectionsAndRulesOfEveryChoiceAreAsAPlainCount() throws Exception {
        var plain = count();
        var compared = 0;
        for (var choice : choices().entrySet()) {
            for (var by : By.values()) {
                if (by == By.REACH ? choice.getValue().reach().isPresent() : choice.getValue().kind().isPresent()) {
                    continue;
                }
                var query = "?limit=100&by=" + (by == By.REACH ? "project" : "kind") + choice.getKey();
                var groups = plain.groups(choice.getValue(), by, Optional.empty(), ALL);
                assertEquals(lines(groups.part()), read("groups" + query), query);
                assertEquals(said(groups.total()), numbers(get(MAP + "groups" + query).get("total")), query);
                assertEquals(lines(plain.connections(choice.getValue(), by, Optional.empty(), ALL)),
                        read("connections" + query), query);
                compared++;
            }
            assertEquals(lines(plain.rules(choice.getValue(), Optional.empty(), ALL)),
                    read("rules?limit=100" + choice.getKey()), choice::toString);
        }
        assertEquals(6, compared);
    }

    @Test
    void everyRuleAndItemIsAsAPlainCount() throws Exception {
        var plain = count();
        for (var rule : plain.rules(Choice.EVERYTHING, Optional.empty(), ALL)) {
            var address = "rules/" + rule.rule().value();
            assertEquals(said(rule), rule(get(MAP + address).get("rule")));
            assertEquals(lines(plain.itemsOf(rule.rule(), Optional.empty(), ALL)),
                    read(address + "/items?limit=100"));
            assertEquals(lines(plain.clashesOf(rule.rule(), Optional.empty(), ALL)),
                    read(address + "/clashes?limit=100"));
        }
        for (var reach : List.of("", "&project=project-3", "&allProjects=true")) {
            assertEquals(lines(plain.itemsWithoutRule(choices().get(reach).reach(), Optional.empty(), Optional.empty(),
                    ALL)), read("items-without-rule?limit=100&itemKind=record" + reach), reach);
        }
        var item = mostRules(plain);
        assertEquals(said(plain.item(item).orElseThrow()), item(get(MAP + "items/" + item.value()).get("item")));
        assertEquals(lines(plain.rulesOf(item, Optional.empty(), ALL)),
                read("items/" + item.value() + "/rules?limit=100"));
    }

    @Test
    void whatHangsOnARecordIsAsAPlainCount() throws Exception {
        var plain = count();
        var item = mostRules(plain);
        for (var withClashes : List.of(true, false)) {
            var expected = plain.hanging(item, withClashes, Optional.empty(), ALL);
            assertEquals(withClashes, expected.stream().anyMatch(hanging -> hanging.steps() > 1));
            assertEquals(lines(expected), read("items/" + item.value() + "/hanging?limit=3&clashes=" + withClashes));
        }
    }

    /** "How things are counted": what adds up, and what does not. */
    @Test
    void theNumbersOfOneLevelAddUpAsTheFileSays() throws Exception {
        var projects = get(MAP + "groups?by=project&limit=100");
        assertTrue(projects.get("next").isNull());

        for (var number : List.of("inForce", "waiting", "itemsHeld", "itemsWithoutRule")) {
            assertEquals(projects.get("total").get(number).asInt(), sum(projects, number), number);
        }
        assertNotEquals(projects.at("/total/clashes").asInt(), sum(projects, "clashes"));
        assertTrue(items(projects).stream().map(MapNumbersTest::inGroup).toList()
                .contains(said(new GroupKey.OfReach(new Reach.OneProject(new ProjectId("not-yet"))))
                        + " [0, 0, 0, 0, 0, 0]"));
        var kinds = get(MAP + "groups?by=kind&limit=100");
        assertEquals(projects.get("total"), kinds.get("total"));
        assertTrue(sum(kinds, "inForce") > kinds.at("/total/inForce").asInt());
    }

    private static int sum(JsonNode page, String number) {
        return items(page).stream().mapToInt(group -> group.get("numbers").get(number).asInt()).sum();
    }

    private static ItemId mostRules(PlainCount plain) {
        return plain.rules(Choice.EVERYTHING, Optional.empty(), ALL).stream()
                .flatMap(rule -> plain.itemsOf(rule.rule(), Optional.empty(), ALL).stream())
                .max(Comparator.comparing(ItemRow::rules)).orElseThrow().item().id();
    }

    /**
     * Each list one entry at a time. After the first one a rule is withdrawn: the newest, which is the first one in
     * several lists. What follows is exactly what the list has after that first entry now.
     */
    @Test
    void aListReadInPartsOfOneLosesAndRepeatsNothingWhenARuleEnds() throws Exception {
        var before = count();
        var all = Choice.EVERYTHING;
        var rules = before.rules(all, Optional.empty(), ALL);
        var newest = rules.getFirst().rule();
        var others = rules.subList(1, rules.size());
        var clashing = Collections.max(others, Comparator.comparing(RuleCounts::clashes)).rule();
        var used = Collections.max(others, Comparator.comparing(RuleCounts::itemsUsed)).rule();
        var item = mostRules(before);
        var none = Optional.<ItemId>empty();

        var parts = new LinkedHashMap<String, Function<PlainCount, List<?>>>();
        for (var by : By.values()) {
            // All projects are connected by clashes, so only those with one kind.
            var choice = by == By.REACH ? choices().get("&kind=kind-4") : all;
            var name = by == By.REACH ? "project&kind=kind-4" : "kind";
            var group = before.groups(choice, by, Optional.empty(), 1).part().getFirst().key();
            parts.put("groups?by=" + name, now -> now.groups(choice, by, Optional.of(group), ALL).part());
            var pair = before.connections(choice, by, Optional.empty(), 1).getFirst().key();
            parts.put("connections?by=" + name, now -> now.connections(choice, by, Optional.of(pair), ALL));
        }
        parts.put("rules?", now -> now.rules(all, Optional.of(newest), ALL));
        var ofUsed = before.itemsOf(used, none, 1).getFirst().item().id();
        parts.put("rules/" + used.value() + "/items?", now -> now.itemsOf(used, Optional.of(ofUsed), ALL));
        var clash = before.clashesOf(clashing, Optional.empty(), 1).getFirst().other().rule();
        parts.put("rules/" + clashing.value() + "/clashes?", now -> now.clashesOf(clashing, Optional.of(clash), ALL));
        // That rule gives its items back, 200 in all.
        var holder = holderOfTwo(before);
        var reach = Optional.<Reach>of(new Reach.OneProject(holder));
        var free = before.itemsWithoutRule(reach, Optional.empty(), none, 1).getFirst().item().id();
        parts.put("items-without-rule?project=" + holder.value(),
                now -> now.itemsWithoutRule(reach, Optional.empty(), Optional.of(free), ALL));
        var from = before.rulesOf(item, Optional.empty(), 1).getFirst().rule();
        parts.put("items/" + item.value() + "/rules?", now -> now.rulesOf(item, Optional.of(from), ALL));
        var hangs = before.hanging(item, true, Optional.empty(), 1).getFirst().rule().rule();
        parts.put("items/" + item.value() + "/hanging?", now -> now.hanging(item, true, Optional.of(hangs), ALL));

        var first = new HashMap<String, JsonNode>();
        for (var list : parts.keySet()) {
            first.put(list, get(MAP + list + "&limit=1"));
        }
        desk().rule(newest).versions().stream().filter(version -> version.state() == State.IN_FORCE)
                .forEach(version -> desk().withdraw(version.id()));
        var now = count();
        assertEquals(rules.size() - 1, now.rules(all, Optional.empty(), ALL).size());
        for (var list : parts.entrySet()) {
            var expected = lines(list.getValue().apply(now));
            assertFalse(expected.isEmpty(), list.getKey());
            assertEquals(expected, rest(list.getKey(), first.get(list.getKey()), expected.size()), list.getKey());
        }
    }

    /** A project with two items or more without a rule. */
    private static ProjectId holderOfTwo(PlainCount plain) {
        return IntStream.rangeClosed(1, 30).mapToObj(number -> new ProjectId("project-" + number))
                .filter(project -> plain.itemsWithoutRule(Optional.of(new Reach.OneProject(project)), Optional.empty(),
                        Optional.empty(), 2).size() == 2).findFirst().orElseThrow();
    }

    /** @param most how many parts there can be, as a mark that repeats an entry would go on for ever */
    private List<String> rest(String list, JsonNode first, int most) throws IOException {
        var rest = new ArrayList<JsonNode>();
        for (var page = first; !page.get("next").isNull() && rest.size() <= most;) {
            page = get(MAP + list + "&limit=1&after=" + page.get("next").asString());
            assertEquals(1, items(page).size(), list);
            rest.addAll(items(page));
        }
        return rest.stream().map(MapNumbersTest::line).toList();
    }

    /** With another list, another choice, another {@code by}, another rule or another item it would skip entries. */
    @Test
    void theMarkOfEachListIsRefusedByEachOther() throws Exception {
        var plain = count();
        var rules = plain.rules(Choice.EVERYTHING, Optional.empty(), ALL);
        var lists = new ArrayList<>(List.of("groups?by=project", "groups?by=kind", "groups?by=project&kind=kind-4",
                "connections?by=project", "connections?by=kind", "connections?by=project&kind=kind-4", "rules?",
                "rules?kind=kind-4", "items-without-rule?", "items-without-rule?project=" + holderOfTwo(plain).value(),
                "items-without-rule?itemKind=record"));
        rules.stream().filter(rule -> rule.itemsUsed() > 1 && rule.clashes() > 1).limit(2)
                .forEach(rule -> List.of("/items?", "/clashes?")
                        .forEach(below -> lists.add("rules/" + rule.rule().value() + below)));
        rules.stream().flatMap(rule -> plain.itemsOf(rule.rule(), Optional.empty(), ALL).stream())
                .filter(item -> item.rules() > 1).map(item -> item.item().id()).distinct().limit(2)
                .forEach(item -> lists.add("items/" + item.value() + "/rules?"));
        assertEquals(17, lists.size());

        for (var list : lists) {
            var next = "&after=" + get(MAP + list + "&limit=1").get("next").asString();
            for (var other : lists) {
                assertEquals(other.equals(list) ? 200 : 400,
                        ask("GET " + MAP + other + next, "", bearer(signIn)).status(), list + " " + other);
            }
        }
    }

    private static String line(JsonNode entry) {
        if (entry.has("group")) {
            return inGroup(entry);
        }
        if (entry.has("first")) {
            return pair(entry);
        }
        if (entry.has("saidBy")) {
            return clash(entry);
        }
        if (entry.has("steps")) {
            return hanging(entry);
        }
        if (entry.has("record")) {
            assertTrue(entry.at("/record/text").isNull(), entry::toString);
            return item(entry);
        }
        return rule(entry);
    }
}
