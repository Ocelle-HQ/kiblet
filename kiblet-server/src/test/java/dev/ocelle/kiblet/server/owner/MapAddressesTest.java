// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.ItemId;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** From everything to one rule and its record. The numbers themselves are in {@link MapNumbersTest}. */
@ServerWithProjects
class MapAddressesTest extends WithRecords {

    private static final String MAP = "/owner/map/";
    private static final String RULES = MAP + "rules/";
    private static final String ITEMS = MAP + "items/";
    private static final String WITHOUT = MAP + "items-without-rule?allProjects=true&limit=100";

    private static Content withKinds(Content content, String... kinds) {
        return new Content(content.text(), content.reason(), content.priority(), content.reach(),
                Set.of(kinds).stream().map(WorkKind::new).collect(Collectors.toSet()), Set.of(),
                content.links());
    }

    private static String id(RuleId rule) {
        return rule.value().toString();
    }

    private static String item(int number) {
        return ItemId.ofRecord(TEAM, number).value().toString();
    }

    /** @return the number of a record that counts */
    private int recorded() {
        var number = number();
        put(TEAM, number, "We do.");
        read(TEAM);
        return number;
    }

    private RuleId from(int number, ProjectId project, String text, Link... links) {
        return proposedFrom(TEAM, number, project, content(project, text, links)).rule();
    }

    private boolean isWithoutRule(int number) throws IOException {
        return allPages(WITHOUT).stream().anyMatch(shown -> shown.get("item").asString().equals(item(number)));
    }

    /** Each address once, with what it needs. */
    private static List<String> addresses(String rule, String item) {
        var all = List.of("groups?by=project", "connections?by=kind", "rules", "rules/" + rule,
                "rules/" + rule + "/items", "rules/" + rule + "/clashes", "items-without-rule", "items/" + item,
                "items/" + item + "/rules", "items/" + item + "/hanging");
        assertEquals(operations().keySet().stream().filter(known -> known.contains(MAP)).count(), all.size());
        return all;
    }

    // Who gets an answer

    /** issue 32, criterion 9: with everything there, so that only the key decides. */
    @Test
    void anAgentsKeyGetsTheUsualRefusalAtEachAddress() throws Exception {
        var number = recorded();
        var project = project();
        var rule = id(from(number, project, "a"));
        var refusal = send("GET /unknown");

        for (var address : addresses(rule, item(number))) {
            assertEquals(200, ask("GET " + MAP + address, "", bearer(signIn())).status(), address);
            assertEquals(refusal, ask("GET " + MAP + address, "", bearer(key(project.value()))), address);
            assertEquals(refusal, ask("GET " + MAP + address, ""), address);
        }
    }

    // What is shown

    private long upToOfAll(List<String> addresses) throws IOException {
        var said = new TreeSet<String>();
        for (var address : addresses) {
            var answer = get(MAP + address);
            said.add(answer.get("isNewest") + " " + answer.get("upTo"));
        }
        assertEquals(1, said.size(), said::toString);
        assertTrue(said.first().startsWith("true "), said::toString);
        return Long.parseLong(said.first().substring("true ".length()));
    }

    @Test
    void everyAnswerSaysTheSameChangeAndANewOneMovesIt() throws Exception {
        var number = recorded();
        var project = project();
        var addresses = addresses(id(from(number, project, "a")), item(number));

        var before = upToOfAll(addresses);
        approved(content(project, "b"));

        assertTrue(upToOfAll(addresses) > before);
    }

    /** "As in {@code Version}", and "as in {@code /owner/reports}". */
    @Test
    void whatIsShortSaysTheSameAsTheWholeAnswer() throws Exception {
        var ofPublic = with(withKinds(content(publicProject(), "a\u200cb", new Link.ComesFrom("ADR-1")), "docs", "code"),
                Priority.P0, Set.of());
        for (var content : List.of(ofPublic, content(null, "b"))) {
            var proposal = desk().proposeRule(content);
            var whole = get("/owner/versions/" + proposal.version().value()).get("version");
            var shown = get(RULES + id(proposal.rule())).at("/rule/versions/0");
            for (var field : List.of("id", "number", "state", "priority", "allProjects", "project", "kinds",
                    "hiddenCharacters")) {
                assertEquals(whole.get(field), shown.get(field), field);
            }
            assertEquals(whole.get("text"), shown.get("textBeginning"));
            assertEquals(whole.get("source"), shown.get("sourceBeginning"));
            assertEquals("false false", shown.get("textIsCut") + " " + shown.get("sourceIsCut"));
        }
        var number = number();
        put(TEAM, number, "1. We do.\n2. We don't.");
        read(TEAM);
        assertEquals(listed("reports", number).getFirst().get("decisions"),
                get(ITEMS + item(number)).at("/item/record/decisions"));
    }

    /** Only the name of a project makes rules so long: 25 of them have a million characters. */
    @Test
    void aPartOfRulesAndOfClashesEndsWhenItsTextsAreTooLong() throws Exception {
        var project = new ProjectId("p-" + UUID.randomUUID());
        desk().makeProject(project, "\ud83e\uddc0".repeat(10_000), Set.of(new WorkKind("code")));
        var clashing = desk().proposeRule(content(project, "a")).rule();
        for (var number = 0; number < 25; number++) {
            var content = withKinds(content(project, "b " + number, new Link.Contradicts(clashing)), "code");
            desk().proposeVersion(approved(content).rule(), withKinds(content(project, "c " + number), "code"));
        }

        for (var list : List.of(MAP + "rules?kind=code&limit=100&project=" + project.value(),
                RULES + id(clashing) + "/clashes?limit=100")) {
            assertEquals(24, items(get(list)).size(), list);
            assertEquals(25, allPages(list).size(), list);
        }
    }

    /** issue 32, criterion 1: from the rule to its record and back. */
    @Test
    void aRuleLeadsToItsRecordAndTheRecordToTheRule() throws Exception {
        var number = number();
        put(TEAM, number, "We do.");
        var revision = read(TEAM);
        var project = project();
        var proposed = proposedFrom(TEAM, number, project,
                withKinds(content(project, "Log it.", new Link.ComesFrom("ADR-" + number)), "docs", "code"));

        var rule = get(RULES + id(proposed.rule()));
        assertEquals("""
                {"rule":"%s","isCurrent":true,"itemsUsed":1,"clashes":0,"versions":[{"id":"%s","number":1,\
                "state":"waiting","priority":"P2","allProjects":false,"project":{"id":"%s","name":"Example shop",\
                "public":false},"kinds":["code","docs"],"hiddenCharacters":[],"textBeginning":"Log it.",\
                "textIsCut":false,"sourceBeginning":"ADR-%d","sourceIsCut":false}]}"""
                .formatted(proposed.rule().value(), proposed.version().value(), project.value(), number),
                rule.get("rule").toString());
        var items = get(RULES + id(proposed.rule()) + "/items");
        assertEquals("""
                [{"kind":"record","item":"%s","rules":1,"record":{"number":%d,"source":"team","inSettings":true,\
                "title":"ADR-%d: Logs","file":"%s","link":"%s","decisions":[{"number":null,"stands":"counts",\
                "replacedBy":[],"unclear":[]}],"revision":"%s","text":null}}]"""
                .formatted(item(number), number, number, path(number), "/made-up/team " + revision + " " + path(number),
                        revision), items.get("items").toString());
        assertEquals(get("/owner/versions/" + proposed.version().value()).at("/version/madeFrom/0/item"),
                items.at("/items/0/item"));
        assertEquals(text(number, "active", "Accepted.", "We do."),
                get(ITEMS + item(number)).at("/item/record/text").asString());
        assertEquals(List.of(rule.get("rule")), items(get(ITEMS + item(number) + "/rules")));
        assertEquals(List.of(rule.get("rule")), items(get(MAP + "rules?kind=code&project=" + project.value())));
    }

    /** issue 32, criterion 3: a rule that no report was named for. */
    @Test
    void aRuleWithoutALinkShowsItsTextAsOrigin() throws Exception {
        var rule = approved(content(project(), "a", new Link.ComesFrom("A talk in the corridor"))).rule();

        var shown = get(RULES + id(rule)).get("rule");

        assertEquals(0, shown.get("itemsUsed").asInt());
        assertEquals("A talk in the corridor", shown.at("/versions/0/sourceBeginning").asString());
        assertEquals(List.of(), items(get(RULES + id(rule) + "/items")));
    }

    /** issue 32, criteria 4 and 5: groups of one project by kind, and what is between them. */
    @Test
    void rulesOfOneRecordConnectTheirGroupsAndAClashIsSeenFromBothSides() throws Exception {
        var number = recorded();
        var project = project();
        var code = proposedFrom(TEAM, number, project, withKinds(content(project, "a"), "code")).rule();
        var docs = proposedFrom(TEAM, number, project,
                withKinds(content(project, "b", new Link.Contradicts(code)), "docs")).rule();
        approved(content(project, "c"));
        var of = "&project=" + project.value();

        var groups = get(MAP + "groups?by=kind" + of);
        assertEquals("{\"inForce\":1,\"waiting\":2,\"clashes\":1,\"itemsUsed\":1,\"itemsHeld\":0,"
                + "\"itemsWithoutRule\":0}", groups.get("total").toString());
        var group = "{\"group\":{\"by\":\"kind\",\"allProjects\":null,\"project\":null,\"exists\":null,\"kind\":%s},"
                + "\"numbers\":{\"inForce\":%d,\"waiting\":%d,\"clashes\":%d,\"itemsUsed\":%d,\"itemsHeld\":null,"
                + "\"itemsWithoutRule\":null}}";
        assertEquals("[" + group.formatted("null", 1, 0, 0, 0) + "," + group.formatted("\"code\"", 0, 1, 1, 1) + ","
                + group.formatted("\"docs\"", 0, 1, 1, 1) + "]", groups.get("items").toString());
        var pairs = items(get(MAP + "connections?by=kind" + of));
        assertEquals(List.of("code docs 1 1"), pairs.stream().map(pair -> pair.at("/first/kind").asString() + " "
                + pair.at("/second/kind").asString() + " " + pair.get("itemsUsed") + " " + pair.get("clashes"))
                .toList());
        assertEquals("[\"other\"]", get(RULES + id(code) + "/clashes").at("/items").findValues("saidBy").toString());
        assertEquals("[\"this\"]", get(RULES + id(docs) + "/clashes").at("/items").findValues("saidBy").toString());
        assertEquals(get(RULES + id(docs)).get("rule"), get(RULES + id(code) + "/clashes").at("/items/0/rule"));
    }

    /** issue 32, criteria 6 and 7. */
    @Test
    void aRecordLeavesTheListWithItsRuleAndComesBackWhenThatEnds() throws Exception {
        var number = recorded();
        var project = project();
        var of = MAP + "groups?by=kind&project=" + project.value();
        assertTrue(isWithoutRule(number));

        var rejected = proposedFrom(TEAM, number, project, content(project, "a"));
        assertFalse(isWithoutRule(number));
        desk().no(rejected.version());
        assertTrue(isWithoutRule(number));
        assertEquals(List.of(), items(get(of)));

        var ended = proposedFrom(TEAM, number, project, content(project, "b"));
        desk().yes(ended.version());
        assertEquals(1, get(of).at("/total/inForce").asInt());
        assertFalse(isWithoutRule(number));
        desk().withdraw(ended.version());
        assertTrue(isWithoutRule(number));
        assertEquals(0, get(of).at("/total/inForce").asInt());
        var shown = get(RULES + id(ended.rule())).get("rule");
        assertEquals("false 0 [\"withdrawn\"]", shown.get("isCurrent") + " " + shown.get("itemsUsed") + " "
                + shown.get("versions").findValues("state"));
    }

    /** What the guide says of a repeat: its record stays in the list, although the rule is there. */
    @Test
    void aRepeatStoresNoLink() throws Exception {
        var number = recorded();
        var project = project();
        var rule = agent(project, "Example agent").proposeRule(content(project, "a")).rule();

        assertEquals(rule, from(number, project, "a"));

        assertTrue(isWithoutRule(number));
        assertEquals(List.of(), items(get(RULES + id(rule) + "/items")));
    }

    /** The whole text of a record comes from one address, and of a rule only the beginning from any. */
    @Test
    void noOtherAnswerHasAWholeText() throws Exception {
        var number = number();
        put(TEAM, number, "The end of the record.");
        read(TEAM);
        var project = project();
        var whole = "a".repeat(200) + "The end of the rule.";
        var rule = id(from(number, project, whole, new Link.ComesFrom(whole)));
        var of = "?project=" + project.value();
        var addresses = List.of("groups" + of + "&by=kind", "connections" + of + "&by=kind", "rules" + of,
                "rules/" + rule, "rules/" + rule + "/items", "rules/" + rule + "/clashes",
                "items-without-rule?limit=100", "items/" + item(number) + "/rules",
                "items/" + item(number) + "/hanging");

        for (var address : addresses) {
            assertFalse(get(MAP + address).toString().contains("The end of the "), address);
        }
        var version = get(RULES + rule).at("/rule/versions/0");
        assertEquals("a".repeat(200), version.get("textBeginning").asString());
        assertEquals("true true", version.get("textIsCut") + " " + version.get("sourceIsCut"));
        assertTrue(get(ITEMS + item(number)).toString().contains("The end of the record."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<script>alert(1)</script> [https://example.org](https://example.com)", "a\\b/c \\u0041",
        "Said 'so'; DROP TABLE item; --", "{\"a\":[1]}", "\ud83e\uddc0 \ud83d\udc69\u200d\ud83d\udcbb", "\u00e9 e\u0301",
        "\u0645\u0631\u062d\u0628\u0627 \u6f22\u5b57", "tab\there", "&amp; &lt;", "a\u200cb"})
    void everyTextComesBackAsItWas(String text) throws Exception {
        var number = number();
        var title = "ADR-" + number + ": " + text;
        // In single quotes a field is taken as it is, but for the quote.
        put(TEAM, path(number), text(number, "active", "Accepted.", text)
                .replaceFirst("title: .*", Matcher.quoteReplacement(
                        "title: '" + title.replace("'", "''") + "'")));
        read(TEAM);
        var project = project();
        var rule = from(number, project, text, new Link.ComesFrom(text));

        var version = get(RULES + id(rule)).at("/rule/versions/0");
        var record = get(ITEMS + item(number)).at("/item/record");

        assertEquals(List.of(text, text), List.of(version.get("textBeginning").asString(),
                version.get("sourceBeginning").asString()));
        assertEquals(title, record.get("title").asString());
        assertTrue(record.get("text").asString().contains("\n" + text + "\n"));
        assertEquals(title, get(RULES + id(rule) + "/items").at("/items/0/record/title").asString());
    }

    /** As the other lists: two titles do not fit. */
    @Test
    void aPartEndsWhenItsTextsAreTooLong() throws Exception {
        var numbers = List.of(number(), number());
        for (var number : numbers) {
            put(TEAM, path(number), text(number, "active", "Accepted.", "We do.")
                    .replace("Logs", "a".repeat(600_000)));
        }
        read(TEAM);
        var project = project();
        var rule = from(numbers.get(0), project, "a");
        var agent = agent(project, "Example agent");
        agent.proposeVersion(rule, content(project, "b"), List.of(), (_, _) -> {},
                Optional.of(lastReport(agent, TEAM, numbers.get(1))));
        desk().yes(desk().rule(rule).versions().getLast().id());

        var first = get(RULES + id(rule) + "/items");
        makeShort(numbers);

        assertEquals(List.of(item(numbers.get(1))), each(first, "item"));
        var next = "?after=" + first.get("next").asString();
        for (var other : List.of(id(rule) + "/clashes", UUID.randomUUID() + "/items")) {
            assertCode(400, "bad-request", ask("GET " + RULES + other + next, "", bearer(signIn())));
        }
        assertEquals(List.of(item(numbers.get(0))), each(get(RULES + id(rule) + "/items" + next), "item"));
    }

    /** The records have hardly any text but very many decisions. */
    @Test
    void aPartEndsWhenItsRecordsHaveTooManyDecisions() throws Exception {
        var decisions = IntStream.rangeClosed(1, 490).mapToObj(number -> number + ". We do.\n")
                .collect(Collectors.joining());
        var numbers = IntStream.range(0, 40).mapToObj(_ -> number()).toList();
        numbers.forEach(number -> put(TEAM, number, decisions));
        read(TEAM);

        var first = ask("GET " + WITHOUT, "", bearer(signIn())).content();
        var all = new ArrayList<>(allPages(WITHOUT));
        makeShort(numbers);

        assertTrue(first.length() < 1_100_000, () -> "the answer has " + first.length() + " characters");
        var shown = all.stream().map(item -> item.at("/record/number").asInt()).filter(numbers::contains).toList();
        assertEquals(numbers.reversed(), shown);
    }

    // What is refused

    @ParameterizedTest
    @ValueSource(strings = {"groups", "groups?by=", "groups?by=rule", "groups?by=project&project=test",
        "groups?by=project&allProjects=true", "groups?by=kind&kind=code", "groups?by=kind&noKind=true",
        "groups?by=kind&project=test&allProjects=true", "groups?by=project&kind=code&noKind=true",
        "groups?by=kind&project=Not%20One", "groups?by=project&kind=Not%20One", "groups?by=project&noKind=1",
        "groups?by=kind&allProjects=yes", "connections", "connections?by=project&project=test",
        "connections?by=kind&noKind=true", "rules?project=test&allProjects=true", "rules?kind=code&noKind=true",
        "rules?kind=code&kind=docs", "rules?limit=0", "rules?limit=101", "rules?after=x",
        "items-without-rule?project=test&allProjects=true", "items-without-rule?itemKind=rule",
        "items-without-rule?project="})
    void aWrongChoiceIsABadRequest(String address) throws Exception {
        assertCode(400, "bad-request", ask("GET " + MAP + address, "", bearer(signIn())));
    }

    @Test
    void falseIsTheSameAsLeavingItOut() throws Exception {
        var project = project();
        approved(withKinds(content(project, "a"), "code"));
        var of = MAP + "rules?project=" + project.value();

        assertEquals(1, items(get(of)).size());
        assertEquals(get(of), get(of + "&allProjects=false&noKind=false"));
    }

    @Test
    void whatNothingNamesGivesZerosAndAnEmptyList() throws Exception {
        var zeros = "{\"inForce\":0,\"waiting\":0,\"clashes\":0,\"itemsUsed\":0,\"itemsHeld\":%s,"
                + "\"itemsWithoutRule\":%<s}";
        var project = get(MAP + "groups?by=kind&project=no-such-project");
        assertEquals(zeros.formatted(0) + "[]", project.get("total").toString() + project.get("items"));
        var kind = get(MAP + "groups?by=project&kind=no-such-kind");
        assertEquals(zeros.formatted("null"), kind.get("total").toString());
        assertEquals("{\"by\":\"project\",\"allProjects\":true,\"project\":null,\"exists\":true,\"kind\":null}",
                kind.at("/items/0/group").toString());
        for (var list : List.of("rules?project=no-such-project", "rules?kind=no-such-kind",
                "connections?by=kind&project=no-such-project", "items-without-rule?project=no-such-project")) {
            assertEquals(List.of(), items(get(MAP + list)), list);
        }
    }

    @Test
    void aRuleOrAnItemThatThereIsNotIsUnknown() throws Exception {
        var number = recorded();
        var rule = id(approved(content(project(), "a")).rule());

        for (var wrong : List.of(UUID.randomUUID().toString(), "1-2-3-4-5", "x", item(number))) {
            for (var below : List.of("", "/items", "/clashes")) {
                assertCode(404, "unknown-rule", ask("GET " + RULES + wrong + below, "", bearer(signIn())));
            }
        }
        for (var wrong : List.of(UUID.randomUUID().toString(), "1-2-3-4-5", "x", rule)) {
            for (var below : List.of("", "/rules")) {
                assertCode(404, "unknown-item", ask("GET " + ITEMS + wrong + below, "", bearer(signIn())));
            }
        }
        assertEquals(List.of(), items(get(ITEMS + item(number).toUpperCase() + "/rules")));
    }

    private static String mark(JsonNode page, String place) {
        var digest = new String(Base64.getUrlDecoder().decode(page.get("next").asString()), StandardCharsets.UTF_8)
                .split(" ")[0];
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString((digest + " 0 " + place).getBytes(StandardCharsets.UTF_8));
    }

    /** Only the owner can send such a mark, but it must not be an error of Kiblet. */
    @ParameterizedTest
    @CsvSource({"groups?by=project, Not One", "groups?by=kind, Not One", "connections?by=kind, code",
        "connections?by=kind, code Not One", "rules?noKind=false, x", "items-without-rule?allProjects=true, x"})
    void aPlaceThatNoListHasIsABadRequest(String list, String place) throws Exception {
        var number = recorded();
        recorded();
        var project = project();
        for (var kinds : List.of(List.of("code", "docs"), List.of())) {
            desk().yes(proposedFrom(TEAM, number, project,
                    withKinds(content(project, "a " + kinds.size()), kinds.toArray(String[]::new))).version());
        }
        var address = MAP + list + "&limit=1";

        var wrong = mark(get(address), place);

        assertCode(400, "bad-request", ask("GET " + address + "&after=" + wrong, "", bearer(signIn())));
    }

    /** The mark is for the list with these filters alone. */
    @Test
    void aMarkBelongsToItsListAndItsChoice() throws Exception {
        var project = project();
        approved(content(project, "a"));
        approved(content(project, "b"));
        var next = "&after=" + get(MAP + "rules?limit=1&project=" + project.value()).get("next").asString();

        assertEquals(1, items(get(MAP + "rules?project=" + project.value() + next)).size());
        for (var other : List.of("rules?limit=1", "rules?noKind=true&project=" + project.value(),
                "items-without-rule?project=" + project.value(), "groups?by=kind&project=" + project.value())) {
            assertCode(400, "bad-request", ask("GET " + MAP + other + next, "", bearer(signIn())));
        }
    }
}
