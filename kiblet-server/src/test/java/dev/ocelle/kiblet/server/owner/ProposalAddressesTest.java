// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.ItemId;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ServerWithProjects
class ProposalAddressesTest extends WithRecords {

    private static final String PROPOSALS = "/owner/proposals";

    private static String of(ProjectId project) {
        return PROPOSALS + "?project=" + project.value();
    }

    @Test
    void everyPartOfAVersionIsThere() throws Exception {
        var project = project();
        var old = approved(content(project, "Write tests last."));
        var other = approved(content(project, "Never write tests."));
        var proposal = agent(project, "Example agent").proposeRule(new Content("Write the tests first.",
                "Mistakes show early.", Priority.P0, new Reach.OneProject(project),
                Set.of(new WorkKind("docs"), new WorkKind("code")), Set.of("src/main", "docs"),
                List.of(new Link.Replaces(old.version(), Optional.of("the order")),
                        new Link.ComesFrom("a made-up meeting"), new Link.Contradicts(other.rule()))));

        var item = items(get(of(project))).getFirst();

        assertEquals(JsonMapper.shared().readTree("""
                {"id":"%s","rule":"%s","number":1,"state":"waiting","text":"Write the tests first.",
                "reason":"Mistakes show early.","priority":"P0","allProjects":false,
                "project":{"id":"%s","name":"Example shop","public":false},"appliesToPublicProject":false,
                "kinds":["code","docs"],"paths":["docs","src/main"],"source":"a made-up meeting",
                "links":[{"kind":"replaces","rule":null,"version":"%s","part":"the order"},
                {"kind":"contradicts","rule":"%s","version":null,"part":null}],
                "proposedBy":{"name":"Example agent","agent":true},"proposedAt":"%s",
                "answer":null,"publicApproval":null,"hiddenCharacters":[],
                "searchWords":[],"searchWordsHiddenCharacters":false,"madeFrom":[]}
                """.formatted(proposal.version().value(), proposal.rule().value(), project.value(),
                old.version().value(), other.rule().value(),
                desk().look(proposal.version()).version().at())), item);
    }

    /** issue 32, criterion 1: while it waits, and after a yes. */
    @Test
    void theRecordThatAVersionWasProposedFromIsThere() throws Exception {
        var number = number();
        put(TEAM, number, "We do.");
        read(TEAM);
        var project = project();
        var agent = agent(project, "Example agent");
        var report = agent.reports().stream().filter(waits -> waits.record().number() == number).findFirst()
                .orElseThrow().id();
        var version = agent.proposeRule(content(project, "From a record."), List.of(), (_, _) -> { },
                Optional.of(report)).own().version();
        var expected = JsonMapper.shared().readTree("[{\"kind\":\"record\",\"item\":\"%s\"}]"
                .formatted(ItemId.ofRecord(TEAM, number).value()));

        assertEquals(expected, items(get(of(project))).getFirst().get("madeFrom"));
        desk().yes(version);
        assertEquals(expected, get("/owner/versions/" + version.value()).get("version").get("madeFrom"));
    }

    @Test
    void aLongTextIsNotShortened() throws Exception {
        var project = project();
        // The most that a text can have: 10,000 code points, here 20,000 characters.
        var text = "\uD83D\uDE00".repeat(10_000);
        desk().proposeRule(content(project, text));

        // Not with the client of the other tests: it breaks a character that two parts of an answer share.
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + of(project)))
                .header("Authorization", "Bearer " + signIn().text()).build();
        try (var client = HttpClient.newHttpClient()) {
            var answer = client.send(request, BodyHandlers.ofString());
            check("GET " + PROPOSALS, new Received("HTTP/1.1 " + answer.statusCode()
                    + " \r\nContent-Type: " + answer.headers().firstValue("Content-Type").orElseThrow() + "\r\n",
                    answer.body()));
            assertEquals(List.of(text), each(JsonMapper.shared().readTree(answer.body()), "text"));
        }
    }

    @Test
    void charactersThatAScreenDoesNotShowAreNamedAndAnEmojiIsNot() throws Exception {
        var hidden = project();
        desk().proposeRule(with(content(hidden, "Use\u200C tabs."), Priority.P2, Set.of("s\u200Crc")));
        var emoji = project();
        desk().proposeRule(content(emoji, "Be kind \uD83D\uDC69\u200D\uD83D\uDCBB."));

        assertEquals("[\"text\",\"paths\"]",
                items(get(of(hidden))).getFirst().get("hiddenCharacters").toString());
        assertEquals("[]", items(get(of(emoji))).getFirst().get("hiddenCharacters").toString());
    }

    @Test
    void eachFilterLeavesOutWhatDoesNotFit() throws Exception {
        var project = project();
        var mark = UUID.randomUUID().toString();
        var name = "Example agent (" + mark + ")";
        agent(project, name).proposeRule(content(project, "one", new Link.ComesFrom(mark + " meeting")));
        agent(project, name + " too").proposeRule(content(project, "longer name"));
        // A person with the name of the agent.
        kiblet.forOwner(new Identity(name, Identity.Kind.PERSON))
                .proposeRule(content(project, "person", new Link.ComesFrom("not " + mark)));
        desk().proposeRule(content(project(), "elsewhere", new Link.ComesFrom(mark + " call")));
        desk().proposeRule(content(null, "everywhere", new Link.ComesFrom(mark + " note")));

        assertEquals(Set.of("one", "longer name", "person"), Set.copyOf(each(get(of(project)), "text")));
        assertEquals(Set.of("one", "elsewhere", "everywhere"),
                Set.copyOf(each(get(PROPOSALS + "?source=" + mark), "text")));
        assertEquals(List.of("one"), each(get(PROPOSALS + "?proposedBy=" + encoded(name)), "text"));
        assertEquals(List.of("everywhere"), each(get(PROPOSALS + "?allProjects=true&source=" + mark), "text"));
        assertEquals(List.of("one"), each(get(of(project) + "&allProjects=false&source=" + mark), "text"));
    }

    @Test
    void aQueryThatIsNotAsTheFileSaysIs400() throws Exception {
        var project = project().value();
        for (var query : List.of("project=" + project + "&allProjects=true", "allProjects=1", "limit=0", "limit=101",
                "limit=ten", "limit=%2B5", "limit=%D9%A5", "after=", "after=nonsense", "after=%2A",
                "after=bm8gbnVtYmVy")) {
            assertCode(400, "bad-request", ask("GET " + PROPOSALS + "?" + query, "", bearer(signIn())));
        }
    }

    @Test
    void anUnknownProjectGivesAnEmptyPage() throws Exception {
        assertEquals("{\"items\":[],\"next\":null}", get(PROPOSALS + "?project=no-such-project").toString());
        assertEquals("{\"items\":[],\"next\":null}", get(PROPOSALS + "?project=No%20Project").toString());
    }

    @Test
    void aPageHasTwentyEntriesIfNoLimitIsSent() throws Exception {
        var project = project();
        IntStream.range(0, 21).forEach(number -> desk().proposeRule(content(project, "rule " + number)));

        var first = get(of(project));
        var second = get(of(project) + "&after=" + first.get("next").asString());

        assertEquals(20, items(first).size());
        assertEquals(1, items(second).size());
        assertTrue(second.get("next").isNull());
        assertEquals(21, items(get(of(project) + "&limit=100")).size());
    }

    @Test
    void p0ComesFirstAlsoAcrossPages() throws Exception {
        var project = project();
        desk().proposeRule(content(project, "later"));
        desk().proposeRule(with(content(project, "first"), Priority.P0, Set.of()));

        assertEquals(List.of("first", "later"),
                allPages(of(project) + "&limit=1").stream().map(item -> item.get("text").asString()).toList());
    }

    @Test
    void whatIsAnsweredOrOvertakenBetweenTwoPagesHidesNoOtherOne() throws Exception {
        var project = project();
        IntStream.range(0, 4).forEach(number -> desk().proposeRule(content(project, "rule " + number)));
        var all = items(get(of(project)));

        var first = get(of(project) + "&limit=1");
        desk().no(desk().look(version(all, 0)).version().id());
        var second = get(of(project) + "&limit=1&after=" + first.get("next").asString());
        desk().proposeVersion(desk().look(version(all, 1)).rule(), content(project, "rule 1, again"));
        var rest = get(of(project) + "&after=" + second.get("next").asString());

        assertEquals(all.get(1).get("id"), items(second).getFirst().get("id"));
        assertEquals(List.of(all.get(2).get("id"), all.get(3).get("id")),
                items(rest).stream().map(item -> item.get("id")).toList());
    }

    @Test
    void aMarkCountsOnlyForItsListAndItsFilters() throws Exception {
        var project = project();
        var rule = approved(content(project, "one"));
        desk().proposeVersion(rule.rule(), content(project, "one, again"));
        var other = approved(content(project, "two"));
        desk().proposeVersion(other.rule(), content(project, "two, again"));
        var versions = "/owner/rules/" + rule.rule().value() + "/versions";
        var proposals = get(of(project) + "&limit=1").get("next").asString();
        var rules = get("/owner/rules?project=" + project.value() + "&limit=1").get("next").asString();
        var ofOneRule = get(versions + "?limit=1").get("next").asString();

        for (var address : List.of(PROPOSALS + "?after=" + proposals,
                of(project()) + "&after=" + proposals,
                of(project) + "&source=a&after=" + proposals,
                of(project) + "&proposedBy=a&after=" + proposals,
                of(project) + "&after=" + rules,
                "/owner/rules?project=" + project.value() + "&ended=true&after=" + rules,
                "/owner/rules?allProjects=true&after=" + rules,
                "/owner/rules?project=" + project.value() + "&after=" + proposals,
                versions + "?after=" + proposals,
                "/owner/rules/" + other.rule().value() + "/versions?after=" + ofOneRule)) {
            assertCode(400, "bad-request", ask("GET " + address, "", bearer(signIn())));
        }
        // Another limit, and a filter that says what leaving it out says.
        assertEquals(1, items(get(of(project) + "&allProjects=false&limit=5&after=" + proposals)).size());
        assertEquals(1, items(get("/owner/rules?ended=false&project=" + project.value() + "&after=" + rules)).size());
        assertEquals(1, items(get("/owner/rules/" + rule.rule().value().toString().toUpperCase()
                + "/versions?after=" + ofOneRule)).size());
    }

    private static VersionId version(List<JsonNode> items, int at) {
        return new VersionId(UUID.fromString(items.get(at).get("id").asString()));
    }
}
