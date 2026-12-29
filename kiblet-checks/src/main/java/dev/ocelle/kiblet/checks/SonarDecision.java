// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Decides whether Sonar runs. The conditions are checked from top to bottom, and the first that fits counts. */
public final class SonarDecision {

    private static final String DEPENDABOT = "dependabot[bot]";

    public enum Result { NOTHING, NOTICE, ERROR, ANALYSE }

    public record Outcome(Result result, String reason) {
    }

    /** What GitHub gives to the step. A value that is not set is null. */
    public record Input(String eventName, String eventJson, String actor, String repository,
            String sonarEnabled, String tokenPresent) {
    }

    private SonarDecision() {
    }

    public static Outcome decide(Input input) {
        var isPullRequest = "pull_request".equals(input.eventName());
        if (!isPullRequest && !"push".equals(input.eventName())) {
            return new Outcome(Result.ERROR, "The event is neither a pull request nor a push.");
        }
        try {
            var event = JsonMapper.shared().readTree(input.eventJson() == null ? "" : input.eventJson());
            if (!event.isObject()) {
                throw new IllegalArgumentException("not a JSON object");
            }
            if (isPullRequest) {
                var pullRequest = event.required("pull_request");
                if (pullRequest.required("draft").booleanValue()) {
                    return new Outcome(Result.NOTHING, "The pull request is a draft.");
                }
                if (isUntrusted(pullRequest, input)) {
                    return new Outcome(Result.NOTICE, "This pull request comes from a fork or from Dependabot, "
                            + "so it cannot receive the token. The branch main is analysed later.");
                }
            }
        } catch (JacksonException | IllegalArgumentException e) {
            return new Outcome(Result.ERROR, "The event file or a GitHub variable cannot be used: " + e.getMessage() + ".");
        }
        if (!"true".equals(input.sonarEnabled())) {
            return new Outcome(isPullRequest ? Result.NOTICE : Result.NOTHING,
                    "Sonar is not enabled yet. The variable SONAR_ENABLED is not 'true'.");
        }
        if (!"true".equals(input.tokenPresent())) {
            return new Outcome(Result.ERROR, "SONAR_TOKEN is missing, but SONAR_ENABLED is 'true'.");
        }
        return new Outcome(Result.ANALYSE, "");
    }

    private static boolean isUntrusted(JsonNode pullRequest, Input input) {
        var actor = required("GITHUB_ACTOR", input.actor());
        var repository = required("GITHUB_REPOSITORY", input.repository());
        var author = pullRequest.required("user").required("login").stringValue();
        var headRepository = pullRequest.required("head").required("repo");
        // GitHub sends null when the head repository is deleted.
        return headRepository.isNull()
                || !repository.equals(headRepository.required("full_name").stringValue())
                || DEPENDABOT.equals(author)
                || DEPENDABOT.equals(actor);
    }

    /** Without this check a wiring mistake would look like an untrusted pull request, which is green. */
    private static String required(String name, String value) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException(name + " is not set");
        }
        return value;
    }
}
