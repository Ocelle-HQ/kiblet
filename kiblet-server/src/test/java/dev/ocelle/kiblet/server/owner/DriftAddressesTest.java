// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.VersionId;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** What the owner reads of drift reports. */
@ServerWithProjects
class DriftAddressesTest extends WithRules {

    private record Setup(ProjectId project, VersionId version) {}

    private Setup setup() {
        var project = project();
        return new Setup(project, approved(content(project, "Use the clock of the shop.")).version());
    }

    private void reported(Setup setup, String work, String place, String wrong) {
        agent(setup.project(), "Example agent")
                .reportDrift(setup.version(), new Case(work, place), wrong, _ -> true);
    }

    private void reported(Setup setup, String wrong) {
        reported(setup, "Fix the clock", "shop/clock", wrong);
    }

    private static String listOf(Setup setup) {
        return "/owner/drift?project=" + setup.project().value();
    }

    private static List<String> wrong(JsonNode page) {
        return each(page, "wrong");
    }

    @Test
    void aReportHasAllItsFields() throws Exception {
        var setup = setup();
        reported(setup, "Reads the clock of the computer.");

        var report = items(get(listOf(setup))).getFirst();

        assertEquals(setup.project().value(), report.get("project").asString());
        assertEquals(setup.version().value().toString(), report.get("version").asString());
        assertEquals("Fix the clock", report.get("work").asString());
        assertEquals("shop/clock", report.get("place").asString());
        assertEquals("Reads the clock of the computer.", report.get("wrong").asString());
        assertEquals("Example agent", report.at("/reportedBy/name").asString());
        assertTrue(report.at("/reportedBy/agent").asBoolean());
        assertNotNull(Instant.parse(report.get("reportedAt").asString()));
        assertTrue(report.get("hiddenCharacters").isEmpty());
    }

    @Test
    void theListIsNewestFirstInPagesForOneProject() throws Exception {
        var setup = setup();
        var other = setup();
        reported(setup, "One.");
        reported(other, "Of another project.");
        reported(setup, "Two.");
        reported(setup, "Three.");

        var first = get(listOf(setup) + "&limit=2");
        // A newer one does not move what comes after the mark.
        reported(setup, "Four.");
        var second = get(listOf(setup) + "&limit=2&after=" + first.get("next").asString());

        assertEquals(List.of("Three.", "Two."), wrong(first));
        assertEquals(List.of("One."), wrong(second));
        assertTrue(second.get("next").isNull());
        assertEquals("Four.", wrong(get("/owner/drift?limit=1")).getFirst());
        assertEquals(List.of("Four.", "Three.", "Two.", "One."), wrong(get(listOf(setup))));
        for (var none : List.of("no-such-project", "Not%20an%20identifier")) {
            assertEquals(List.of(), items(get("/owner/drift?project=" + none)));
        }
        var mark = first.get("next").asString();
        assertCode(400, "bad-request", ask("GET " + listOf(other) + "&after=" + mark, "", bearer(signIn())));
        assertCode(400, "bad-request", ask("GET /owner/drift?limit=101", "", bearer(signIn())));
    }

    /** One field at a time has a joiner between two letters. */
    @Test
    void aReportNamesExactlyTheFieldWithAHiddenCharacter() throws Exception {
        for (var field : List.of("work", "place", "wrong")) {
            var setup = setup();
            reported(setup, "work".equals(field) ? "a\u200Db" : "Fix the clock",
                    "place".equals(field) ? "a\u200Db" : "shop/clock", "wrong".equals(field) ? "a\u200Db" : "One.");

            var names = items(get(listOf(setup))).getFirst().get("hiddenCharacters");

            assertEquals(List.of(field), names.valueStream().map(JsonNode::asString).toList(), field);
        }
    }
}
