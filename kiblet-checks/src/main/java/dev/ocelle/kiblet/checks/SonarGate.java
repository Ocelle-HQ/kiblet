// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Checks the quality gate of exactly the analysis that the scanner submitted.
 *
 * @param address only tests use another one, so the token is not sent elsewhere
 * @param limit the longest time for one complete answer
 */
public record SonarGate(URI address, Duration limit) {

    static final String REPORT = ".scannerwork/report-task.txt";

    public SonarGate() {
        this(URI.create("https://sonarcloud.io"), Duration.ofSeconds(30));
    }

    /** Returns only if the gate passed with zero new issues. No failure contains the token or an answer. */
    public void check(Path folder, String token) {
        // The HTTP client would repeat a token with other characters in its exception.
        if (token == null || !token.matches("[!-~]+")) {
            throw new IllegalStateException("SONAR_TOKEN is missing or has characters that a token cannot have");
        }
        var task = submittedTask(folder);
        try {
            var analysis = ask("ce/task?id=", task, token).required("task").required("analysisId").stringValue();
            requireZeroNewIssues(
                    ask("qualitygates/project_status?analysisId=", analysis, token).required("projectStatus"));
        } catch (JacksonException e) {
            throw new IllegalStateException("SonarQube Cloud gave an unexpected answer");
        }
    }

    private static String submittedTask(Path folder) {
        var report = new Properties();
        try (var reader = Files.newBufferedReader(folder.resolve(REPORT))) {
            report.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException(REPORT + " cannot be read, so no analysis was submitted");
        }
        var task = report.getProperty("ceTaskId", "");
        if (task.isEmpty()) {
            throw new IllegalStateException(REPORT + " names no task");
        }
        return task;
    }

    private static void requireZeroNewIssues(JsonNode gate) {
        if (!"OK".equals(gate.path("status").asString())) {
            throw new IllegalStateException("the quality gate is not OK");
        }
        var newIssues = gate.required("conditions").valueStream()
                .filter(condition -> "new_violations".equals(condition.path("metricKey").asString()))
                .toList();
        if (newIssues.isEmpty() || !newIssues.stream().allMatch(SonarGate::isZero)) {
            throw new IllegalStateException("the quality gate does not prove zero new issues");
        }
    }

    private static boolean isZero(JsonNode condition) {
        return "OK".equals(condition.path("status").asString()) && "0".equals(condition.path("actualValue").asString());
    }

    private JsonNode ask(String question, String id, String token) {
        var request = HttpRequest.newBuilder(
                        address.resolve("/api/" + question + URLEncoder.encode(id, StandardCharsets.UTF_8)))
                .header("Authorization", "Bearer " + token)
                .build();
        // Follows no redirect, which is the default. The limit covers the whole answer, not only its headers.
        var client = HttpClient.newHttpClient();
        try {
            var response = client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .orTimeout(limit.toMillis(), TimeUnit.MILLISECONDS).join();
            if (response.statusCode() != 200) {
                throw new IllegalStateException("SonarQube Cloud answered with status " + response.statusCode());
            }
            return JsonMapper.shared().readTree(response.body());
        } catch (CompletionException e) {
            throw new IllegalStateException("SonarQube Cloud gave no answer: " + e.getCause().getClass().getSimpleName());
        } finally {
            client.shutdownNow();
        }
    }
}
