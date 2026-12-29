// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import static dev.ocelle.kiblet.checks.SonarDecision.Result.ANALYSE;
import static dev.ocelle.kiblet.checks.SonarDecision.Result.ERROR;
import static dev.ocelle.kiblet.checks.SonarDecision.Result.NOTHING;
import static dev.ocelle.kiblet.checks.SonarDecision.Result.NOTICE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.checks.SonarDecision.Input;
import dev.ocelle.kiblet.checks.SonarDecision.Result;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The rows of contracts/sonar-decision.md. */
class SonarDecisionTest {

    private static final String REPOSITORY = "Ocelle-HQ/kiblet";
    private static final String OWN = "{\"full_name\": \"Ocelle-HQ/kiblet\"}";
    private static final String FORK = "{\"full_name\": \"someone/kiblet\"}";
    private static final String DELETED = "null";
    private static final String PERSON = "someone";
    private static final String DEPENDABOT = "dependabot[bot]";
    private static final String PUSH = "{\"ref\": \"refs/heads/main\"}";

    @Test
    void row1ADraftHasNothingToDo() {
        for (var head : List.of(OWN, FORK, DELETED)) {
            for (var author : List.of(PERSON, DEPENDABOT)) {
                for (var enabled : List.of("true", "")) {
                    assertOutcome(NOTHING, "draft", pullRequest(true, head, author), PERSON, enabled, "false");
                }
            }
        }
    }

    @Test
    void row2AnUntrustedPullRequestGetsANoticeWhateverIsSet() {
        for (var enabled : List.of("true", "false", "")) {
            for (var token : List.of("true", "false")) {
                assertOutcome(NOTICE, "cannot receive the token", pullRequest(false, FORK, PERSON), PERSON, enabled, token);
                assertOutcome(NOTICE, "cannot receive the token", pullRequest(false, DELETED, PERSON), PERSON, enabled, token);
                assertOutcome(NOTICE, "cannot receive the token", pullRequest(false, OWN, DEPENDABOT), DEPENDABOT, enabled, token);
            }
        }
    }

    @Test
    void row2APersonsPushToADependabotBranchIsUntrusted() {
        assertOutcome(NOTICE, "cannot receive the token", pullRequest(false, OWN, DEPENDABOT), PERSON, "true", "true");
    }

    @Test
    void row2DependabotAsActorIsUntrusted() {
        assertOutcome(NOTICE, "cannot receive the token", pullRequest(false, OWN, PERSON), DEPENDABOT, "true", "true");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "TRUE", "True", " true", "false", "1"})
    void row3APullRequestGetsANoticeWhileSonarIsNotEnabled(String enabled) {
        for (var token : List.of("true", "false")) {
            assertOutcome(NOTICE, "not enabled yet", pullRequest(false, OWN, PERSON), PERSON, enabled, token);
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "TRUE", "false"})
    void row4MainHasNothingToDoWhileSonarIsNotEnabled(String enabled) {
        assertPush(NOTHING, "not enabled yet", enabled, "true");
        assertPush(NOTHING, "not enabled yet", enabled, "false");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "false", "TRUE"})
    void row5AMissingTokenIsAnError(String token) {
        assertOutcome(ERROR, "SONAR_TOKEN is missing", pullRequest(false, OWN, PERSON), PERSON, "true", token);
        assertPush(ERROR, "SONAR_TOKEN is missing", "true", token);
    }

    @Test
    void row6EverythingElseIsAnalysed() {
        assertOutcome(ANALYSE, "", pullRequest(false, OWN, PERSON), PERSON, "true", "true");
        assertPush(ANALYSE, "", "true", "true");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "pull_request_target", "workflow_dispatch", "schedule", "PUSH"})
    void anotherEventIsAnError(String name) {
        for (var enabled : List.of("true", "")) {
            var outcome = SonarDecision.decide(new Input(name, PUSH, PERSON, REPOSITORY, enabled, "true"));
            assertEquals(ERROR, outcome.result());
            assertTrue(outcome.reason().contains("neither a pull request nor a push"), outcome.reason());
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "{", "[]", "text", "{\"a\": 1, \"a\": 2}"})
    void aBrokenEventFileIsAnError(String json) {
        for (var enabled : List.of("true", "")) {
            assertOutcome(ERROR, "event file", json, PERSON, enabled, "true");
            var push = SonarDecision.decide(new Input("push", json, PERSON, REPOSITORY, enabled, "true"));
            assertEquals(ERROR, push.result());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"pull_request\": null}",
            "{\"pull_request\": {\"head\": {\"repo\": null}, \"user\": {\"login\": \"someone\"}}}",
            "{\"pull_request\": {\"draft\": \"true\", \"head\": {\"repo\": null}, \"user\": {\"login\": \"someone\"}}}",
            "{\"pull_request\": {\"draft\": false, \"user\": {\"login\": \"someone\"}}}",
            "{\"pull_request\": {\"draft\": false, \"head\": {\"repo\": {}}, \"user\": {\"login\": \"someone\"}}}",
            "{\"pull_request\": {\"draft\": false, \"head\": {\"repo\": {\"full_name\": \"Ocelle-HQ/kiblet\"}}}}"})
    void aPullRequestEventWithoutTheNeededFieldsIsAnError(String json) {
        assertOutcome(ERROR, "event file", json, PERSON, "", "true");
    }

    @Test
    void aMissingActorOrRepositoryIsAnErrorAndNotANotice() {
        for (var missing : new String[] {null, ""}) {
            var event = pullRequest(false, OWN, PERSON);
            assertEquals(ERROR, SonarDecision.decide(
                    new Input("pull_request", event, missing, REPOSITORY, "true", "true")).result());
            assertEquals(ERROR, SonarDecision.decide(
                    new Input("pull_request", event, PERSON, missing, "true", "true")).result());
        }
    }

    @Test
    void controlCharactersInThePullRequestTextChangeNothing() {
        // The last two are line ends for YAML, and "---" after a line end would start a new document.
        for (var text : List.of("It\u0092s", "\u007f\u0085\u009f", "\uffff\ufffe", "\\u0000 \\/ \\ud83d\\ude00", "a\u2028--- b\u2029... c")) {
            var event = pullRequest(false, OWN, PERSON).replace("a title", text);
            assertOutcome(ANALYSE, "", event, PERSON, "true", "true");
            assertOutcome(NOTICE, "not enabled yet", event, PERSON, "", "true");
        }
    }

    private static String pullRequest(boolean draft, String headRepository, String author) {
        return """
                {"action":"opened","pull_request":{"title":"a title","draft":%s,
                "head":{"ref":"x","repo":%s},"user":{"login":"%s"}}}""".formatted(draft, headRepository, author);
    }

    private static void assertOutcome(Result result, String reason, String json, String actor, String enabled, String token) {
        assertOutcome(result, reason, new Input("pull_request", json, actor, REPOSITORY, enabled, token));
    }

    private static void assertPush(Result result, String reason, String enabled, String token) {
        assertOutcome(result, reason, new Input("push", PUSH, PERSON, REPOSITORY, enabled, token));
    }

    private static void assertOutcome(Result result, String reason, Input input) {
        var outcome = SonarDecision.decide(input);
        assertEquals(result, outcome.result(), input + " gave " + outcome);
        assertTrue(outcome.reason().contains(reason), outcome.reason());
    }
}
