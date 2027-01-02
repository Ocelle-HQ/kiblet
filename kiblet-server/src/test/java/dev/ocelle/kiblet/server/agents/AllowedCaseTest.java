// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static dev.ocelle.kiblet.server.agents.ShopWithAgents.IN_SHOP;
import static dev.ocelle.kiblet.server.agents.ShopWithAgents.PLACE;
import static dev.ocelle.kiblet.server.agents.ShopWithAgents.WORK;
import static dev.ocelle.kiblet.server.agents.ShopWithAgents.rule;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Proposal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * issue 25, criterion 2: a case that a person allowed is found before the work is sent back or undone.
 * <p>
 * The agent here reads {@code get_rules} without arguments and then makes only calls that the words it got name, with
 * the arguments that they name. A test fails if a sentence no longer names them.
 */
class AllowedCaseTest {

    private static final String WRONG = "Adds the prices as floats.";
    private static final String OTHER_WORK = "the export pull request";
    private static final String OTHER_PLACE = "src/export/Csv.java, line 7";

    private final ShopWithAgents shop = new ShopWithAgents();
    private final Proposal cents = shop.approved(rule("Use whole cents.", IN_SHOP));

    private String ask(String tool, Map<String, Object> sent) {
        var answer = shop.call(shop.desk, tool, sent);
        assertTrue(!answer.isError(), answer.text());
        return answer.text();
    }

    private static String found(String pattern, String answer) {
        var matcher = Pattern.compile(pattern).matcher(answer);
        assertTrue(matcher.find(), () -> "the answer no longer says " + pattern + ":\n" + answer);
        return matcher.group(matcher.groupCount() == 0 ? 0 : 1);
    }

    /** The arguments of a drift report, as its description names them. */
    private static List<String> argumentsOfAReport() {
        try (var list = AllowedCaseTest.class.getResourceAsStream("/agents/tools.json")) {
            JsonNode tools = JsonMapper.builder().build().readTree(list);
            for (var tool : tools) {
                if (tool.get("name").asString().equals("report_drift")) {
                    return List.copyOf(tool.get("inputSchema").get("properties").propertyNames());
                }
            }
            throw new AssertionError("no report_drift");
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    /** What the agent reads first, and the version of the rule as it stands there. */
    private record Read(String behindTheRule, String version) {
    }

    private Read rules() {
        var rules = ask("get_rules", Map.of());
        return new Read(found("\nA person allowed \\d+ exceptions? from this rule\\.[^\n]*", rules),
                found("version \\d+ \\(([0-9a-f-]{36})\\)", rules));
    }

    private String report(Read read, String work, String place) {
        found("call report_drift", read.behindTheRule());
        var values = Map.of("version", read.version(), "work", work, "place", place, "wrong", WRONG);
        var sent = new HashMap<String, Object>();
        argumentsOfAReport().forEach(name -> sent.put(name, values.get(name)));
        return ask("report_drift", sent);
    }

    /** Every part of the list, and the break and case of one exception in it. */
    private void assertFinds(Map<String, Object> sent, String work, String place) {
        var arguments = new HashMap<>(sent);
        var all = new StringBuilder();
        while (true) {
            var part = ask("get_exceptions", arguments);
            all.append(part).append('\n');
            var more = Pattern.compile("more=\"([^\"]*)\"").matcher(part);
            if (!more.find()) {
                break;
            }
            arguments.put("more", more.group(1));
        }
        assertTrue(all.toString().contains(": approved.\nWork:\n> " + work + "\nPlace:\n> " + place + "\nWrong:\n> "
                + WRONG), () -> "not in " + all);
    }

    private void others(String work, String place, int count) {
        IntStream.range(0, count).forEach(number ->
                shop.allowed(cents.version(), work, place, "Another break " + number));
    }

    @Test
    void writtenTheSameWayTheReportShowsIt() {
        shop.allowed(cents.version(), WORK, PLACE, WRONG);

        var report = report(rules(), WORK, PLACE);

        found("Send the work back, unless what you found is one of the breaks below", report);
        found("\n> " + Pattern.quote(WRONG), report);
    }

    @Test
    void beyondTheNewestTenOfItsCaseTheAnswerNamesTheCall() {
        shop.allowed(cents.version(), WORK, PLACE, WRONG);
        others(WORK, PLACE, 12);

        var read = rules();
        var report = report(read, WORK, PLACE);

        found("more for this work and place\\. Unread, they allow nothing: first call get_exceptions with this "
                + "version, work and place", report);
        assertFinds(Map.of("version", read.version(), "work", WORK, "place", PLACE), WORK, PLACE);
    }

    /** With the version, and work or place: the one that is the same narrows the list. */
    private void assertFoundByTheLineForWhatIsNearby(String work, String place, Map<String, Object> narrowed) {
        var read = rules();
        var report = report(read, WORK, PLACE);

        found("nothing is allowed for exactly this work and place\\. Before you send the work back or undo it, look "
                + "at the exceptions not shown here", report);
        found("for this place or this work\\. Call get_exceptions with this version, and work or place for fewer",
                report);
        var sent = new HashMap<>(narrowed);
        sent.put("version", read.version());
        assertFinds(sent, work, place);
    }

    @Test
    void forTheSameWorkAtAnotherPlace() {
        shop.allowed(cents.version(), WORK, OTHER_PLACE, WRONG);

        assertFoundByTheLineForWhatIsNearby(WORK, OTHER_PLACE, Map.of("work", WORK));
    }

    @Test
    void forAnotherWorkAtTheSamePlaceItsIdentifierIsNamed() {
        shop.allowed(cents.version(), OTHER_WORK, PLACE, WRONG);

        var report = report(rules(), WORK, PLACE);

        found("^Read this to the end\\. ", report);
        found("Use a name below only if it is the very same work\\. get_exceptions with the identifier shows what was "
                + "allowed\\.", report);
        var request = found("Exception ([0-9a-f-]{36}) is for the work:\n> " + OTHER_WORK, report);
        assertFinds(Map.of("request", request), OTHER_WORK, PLACE);
    }

    /** Only three of them are shown, the newest first. */
    @Test
    void forAnotherWorkAtTheSamePlaceBehindThoseThatAreShown() {
        shop.allowed(cents.version(), OTHER_WORK, PLACE, WRONG);
        IntStream.range(0, 3).forEach(number -> shop.allowed(cents.version(), "Work " + number, PLACE, "A break"));

        assertFoundByTheLineForWhatIsNearby(OTHER_WORK, PLACE, Map.of("place", PLACE));
    }

    /** Neither is the same, so only the version finds it. */
    private void assertFoundByTheLineForTheOthers(String before, Read read, String report) {
        found(before, report);
        assertFinds(Map.of("version", read.version()), OTHER_WORK, OTHER_PLACE);
    }

    @Test
    void writtenAnotherWayInBoth() {
        shop.allowed(cents.version(), OTHER_WORK, OTHER_PLACE, WRONG);

        var read = rules();
        var report = report(read, WORK, PLACE);

        found("^Read this to the end\\. Send the work back", report);
        assertFoundByTheLineForTheOthers("Not shown: 1 other exception from this rule\\. If yours may be written in "
                + "another way, first call get_exceptions with this version", read, report);
    }

    @Test
    void writtenAnotherWayWhileSomethingElseIsAllowedForExactlyThisCase() {
        shop.allowed(cents.version(), OTHER_WORK, OTHER_PLACE, WRONG);
        others(WORK, PLACE, 1);

        var read = rules();
        var report = report(read, WORK, PLACE);

        found("^Read this to the end\\. ", report);
        assertFoundByTheLineForTheOthers("Not shown: 1 other exception from this rule\\. If yours may be written in "
                + "another way, first call get_exceptions with this version", read, report);
    }

    @Test
    void writtenAnotherWayWhileMoreThanTenAreAllowedForExactlyThisCase() {
        shop.allowed(cents.version(), OTHER_WORK, OTHER_PLACE, WRONG);
        others(WORK, PLACE, 12);

        var read = rules();
        var report = report(read, WORK, PLACE);

        assertFoundByTheLineForTheOthers("more for this work and place, and 1 other from this rule\\. Unread, they "
                + "allow nothing: first call get_exceptions with this version", read, report);
    }

    @Test
    void olderThanTheNewestHundredRequestsAndWrittenAnotherWay() {
        shop.allowed(cents.version(), OTHER_WORK, OTHER_PLACE, WRONG);
        IntStream.range(0, 101).forEach(number -> shop.rejected(cents.version(), WORK + number, PLACE, "No."));

        var read = rules();
        var report = report(read, WORK, PLACE);

        assertFoundByTheLineForTheOthers("first call get_exceptions with this version", read, report);
    }

    /** An agent that may not report reads what stands once in the part, and behind the rule. */
    @Test
    void anAgentThatMayOnlyReadFindsIt() {
        shop.allowed(cents.version(), OTHER_WORK, OTHER_PLACE, WRONG);

        var rules = ask("get_rules", Map.of());

        found("If you may not call it, or for an old break that was there before this work, call get_exceptions with "
                + "the version of the rule", rules);
        assertFinds(Map.of("version", rules().version()), OTHER_WORK, OTHER_PLACE);
    }

    @Test
    void anOldBreakIsLookedUpBeforeAPersonIsAskedToUndoIt() {
        shop.allowed(cents.version(), WORK, PLACE, WRONG);

        var read = rules();

        found("for an old break, get_exceptions", read.behindTheRule());
        assertFinds(Map.of("version", read.version()), WORK, PLACE);
    }
}
