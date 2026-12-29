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
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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
            var analysis = Json.field(
                    Json.field(ask("ce/task?id=", task, token), "task", Map.class), "analysisId", String.class);
            requireZeroNewIssues(Json.field(
                    ask("qualitygates/project_status?analysisId=", analysis, token), "projectStatus", Map.class));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("SonarQube Cloud gave an unexpected answer: " + e.getMessage());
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

    private static void requireZeroNewIssues(Map<?, ?> gate) {
        if (!"OK".equals(gate.get("status"))) {
            throw new IllegalStateException("the quality gate is not OK");
        }
        List<?> conditions = Json.field(gate, "conditions", List.class);
        var newIssues = conditions.stream()
                .filter(condition -> condition instanceof Map<?, ?> map && "new_violations".equals(map.get("metricKey")))
                .toList();
        if (newIssues.isEmpty() || !newIssues.stream().allMatch(SonarGate::isZero)) {
            throw new IllegalStateException("the quality gate does not prove zero new issues");
        }
    }

    private static boolean isZero(Object condition) {
        return condition instanceof Map<?, ?> map && "OK".equals(map.get("status")) && "0".equals(map.get("actualValue"));
    }

    private Map<?, ?> ask(String question, String id, String token) {
        var client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        var request = HttpRequest.newBuilder(
                        address.resolve("/api/" + question + URLEncoder.encode(id, StandardCharsets.UTF_8)))
                .header("Authorization", "Bearer " + token)
                .build();
        // The time limit of the request itself would end with the headers, not with the body.
        var answer = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        try {
            var response = answer.get(limit.toMillis(), TimeUnit.MILLISECONDS);
            if (response.statusCode() != 200) {
                throw new IllegalStateException("SonarQube Cloud answered with status " + response.statusCode());
            }
            return Json.object(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw noAnswer(e);
        } catch (ExecutionException | TimeoutException e) {
            throw noAnswer(e);
        } finally {
            client.shutdownNow();
        }
    }

    private static IllegalStateException noAnswer(Exception e) {
        return new IllegalStateException("SonarQube Cloud gave no answer: " + e.getClass().getSimpleName());
    }
}
