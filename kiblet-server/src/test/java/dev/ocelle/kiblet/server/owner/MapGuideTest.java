// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.ItemId;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * issue 32, criterion 11: sends the requests of "The overview" in {@code docs/approving-app.md}, in their order. Each
 * identifier comes from an answer before it, as the guide says.
 */
@ServerWithProjects
class MapGuideTest extends WithRecords {

    private static final String REQUEST = "GET /owner/map/";
    private static final String IDENTIFIER = "[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}";

    private final List<String> requests = requests();
    private int sent;
    private String address;

    private static List<String> requests() {
        try (var lines = Files.lines(Path.of("../docs/approving-app.md"))) {
            return lines.filter(line -> line.startsWith(REQUEST)).toList();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** The next request of the guide, with this in place of its project or its identifier. */
    private JsonNode next(String from) throws IOException {
        address = requests.get(sent++).substring("GET ".length()).replaceFirst("example-api|" + IDENTIFIER, from);
        return get(address);
    }

    /** In the list of the last request. Other tests use this server too, so it can be on a later page. */
    private JsonNode only(String place, String value) throws IOException {
        return allPages(address + (address.contains("?") ? "&" : "?") + "limit=100").stream()
                .filter(entry -> entry.at(place).asString("").equals(value)).findFirst()
                .orElseThrow(() -> new AssertionError(value + " " + address));
    }

    private int inForce(String place, String group) throws IOException {
        return only(place, group).at("/numbers/inForce").asInt();
    }

    private static Content forKind(ProjectId project, String kind, String text, Link... links) {
        var content = content(project, text, links);
        return new Content(text, content.reason(), content.priority(), content.reach(), Set.of(new WorkKind(kind)),
                Set.of(), content.links());
    }

    @Test
    void theRequestsOfTheGuideLeadFromEverythingToOneRuleAndItsRecord() throws Exception {
        var number = number();
        put(TEAM, number, "We write a log line for each order.");
        var free = number();
        put(TEAM, free, "We do.");
        read(TEAM);
        var project = project();
        var name = project.value();
        var first = proposedFrom(TEAM, number, project, forKind(project, "code", "Log each order.",
                new Link.ComesFrom("ADR-" + number)));
        desk().yes(first.version());
        var second = proposedFrom(TEAM, number, project, forKind(project, "docs", "Do not write about logs.",
                new Link.Contradicts(first.rule())));

        var everything = next(name);
        assertEquals(1, inForce("/group/project", name));
        next(name);
        assertEquals(1, inForce("/group/kind", "code"));
        var between = items(next(name)).getFirst();
        assertEquals("code docs 1 1", between.at("/first/kind").asString() + " " + between.at("/second/kind").asString()
                + " " + between.get("itemsUsed") + " " + between.get("clashes"));

        var rule = items(next(name)).getFirst().get("rule").asString();
        assertEquals(first.rule().value().toString(), rule);
        assertEquals("in-force", next(rule).at("/rule/versions/0/state").asString());
        var clash = items(next(rule)).getFirst();
        assertEquals("other " + second.rule().value(),
                clash.get("saidBy").asString() + " " + clash.at("/rule/rule").asString());
        var item = items(next(rule)).getFirst().get("item").asString();
        assertTrue(next(item).at("/item/record/text").asString().contains("We write a log line for each order."));
        assertEquals(2, items(next(item)).size());
        var hanging = next(item);
        assertEquals(List.of(second.rule().value().toString(), rule), each(hanging, "rule"));
        assertEquals(List.of("comes-from", "comes-from"), each(hanging, "by"));

        var without = next(name);
        assertEquals(0, only("/item", ItemId.ofRecord(TEAM, free).value().toString()).get("rules").asInt());
        assertEquals(requests.size(), sent);

        assertEquals(everything.get("upTo"), without.get("upTo"));
        desk().no(second.version());
        sent = 0;
        assertTrue(next(name).get("upTo").asLong() > without.get("upTo").asLong());
    }
}
