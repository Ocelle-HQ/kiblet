// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stands in for SonarQube Cloud. It starts with the answers of a passed gate with zero new issues. */
final class FakeSonar implements AutoCloseable {

    static final String TOKEN = "made-up-token";
    static final String TASK = "/api/ce/task?id=task%2F1";
    static final String GATE = "/api/qualitygates/project_status?analysisId=analysis-1";

    record Answer(int status, String body) { }

    final Map<String, Answer> answers = new ConcurrentHashMap<>(Map.of(
            TASK, new Answer(200, "{\"task\":{\"status\":\"SUCCESS\",\"analysisId\":\"analysis-1\"}}"),
            GATE, new Answer(200, gate("OK", condition("new_coverage", "OK", "91.2"), condition("new_violations", "OK", "0")))));
    final List<String> requests = new CopyOnWriteArrayList<>();
    final List<String> tokens = new CopyOnWriteArrayList<>();
    private final HttpServer server;

    FakeSonar() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestURI().toString());
            tokens.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
            var answer = answers.getOrDefault(exchange.getRequestURI().toString(), new Answer(404, "{}"));
            exchange.getResponseHeaders().add("Location", "/elsewhere");
            var body = answer.body().getBytes(StandardCharsets.UTF_8);
            // One byte too many is promised for the status 200 with an empty body, so that answer never ends.
            exchange.sendResponseHeaders(answer.status(), Math.max(1, body.length));
            exchange.getResponseBody().write(body);
            if (body.length > 0) {
                exchange.close();
            } else {
                exchange.getResponseBody().flush();
            }
        });
        server.start();
    }

    static String gate(String status, String... conditions) {
        return "{\"projectStatus\":{\"status\":\"%s\",\"conditions\":[%s]}}".formatted(status, String.join(",", conditions));
    }

    static String condition(String metric, String status, String value) {
        return "{\"status\":\"%s\",\"metricKey\":\"%s\",\"comparator\":\"GT\",\"errorThreshold\":\"0\",\"actualValue\":\"%s\"}"
                .formatted(status, metric, value);
    }

    static void writeReport(Path folder) throws IOException {
        Files.createDirectories(folder.resolve(".scannerwork"));
        Files.writeString(folder.resolve(".scannerwork/report-task.txt"),
                "projectKey=x\nserverUrl=https://elsewhere.invalid\nceTaskId=task/1\nceTaskUrl=https://elsewhere.invalid/api/ce/task?id=task/1\n");
    }

    SonarGate client() {
        return new SonarGate(URI.create("http://" + server.getAddress().getAddress().getHostAddress() + ":" + server.getAddress().getPort()),
                Duration.ofSeconds(5));
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
