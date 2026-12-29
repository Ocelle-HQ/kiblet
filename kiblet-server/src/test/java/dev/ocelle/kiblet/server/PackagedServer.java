// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Starts the packaged jar as a process of its own, and never leaves one behind. */
final class PackagedServer {

    static final Path JAR = Path.of(System.getProperty("kiblet.server.jar"));
    static final Duration START_LIMIT = Duration.ofSeconds(60);
    private static final Pattern STARTED = Pattern.compile("Tomcat started on port (\\d+)");

    private final Path logs;

    /** @param logs an existing folder for the output of the processes */
    PackagedServer(Path logs) {
        this.logs = logs;
    }

    record Ended(int code, String output) {}

    interface Check {
        void run(int port) throws Exception;
    }

    /**
     * Runs the jar in a folder, hands its port to the check, and always stops it. A failure shows its output.
     * Returns the whole output.
     */
    String whileRunning(Path folder, Map<String, String> environment, List<String> arguments, Check check)
            throws Exception {
        Path output = Files.createTempFile(logs, "server", ".log");
        List<String> all = new ArrayList<>(List.of("--server.port=0"));
        all.addAll(arguments);
        Process server = start(folder, environment, output, all);
        try {
            check.run(awaitPort(server, output));
            assertFalse(read(output).contains("WARNING: "), "the Java runtime warns");
        } catch (Exception | AssertionError failure) {
            throw new AssertionError(failure.getMessage() + "\nServer output:\n" + read(output), failure);
        } finally {
            stop(server);
        }
        return read(output);
    }

    /** Runs the jar until it ends by itself. */
    Ended run(Path folder, Map<String, String> environment, String... arguments) throws Exception {
        Path output = Files.createTempFile(logs, "run", ".log");
        Process process = start(folder, environment, output, List.of(arguments));
        try {
            assertTrue(process.waitFor(START_LIMIT.toSeconds(), TimeUnit.SECONDS), "did not end: " + read(output));
            return new Ended(process.exitValue(), read(output));
        } finally {
            stop(process);
        }
    }

    private static Process start(Path folder, Map<String, String> environment, Path output, List<String> arguments)
            throws IOException {
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                // A start takes half the work this way, and the tests make many.
                "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC",
                "-jar",
                JAR.toString()));
        command.addAll(arguments);
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(folder.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile());
        builder.environment().keySet().removeIf(name -> name.startsWith("SERVER_")
                || name.startsWith("SPRING_")
                || name.startsWith("MANAGEMENT_")
                || name.startsWith("KIBLET_")
                // Options from the machine, which Java announces in the output.
                || name.endsWith("JAVA_OPTIONS")
                || name.equals("JAVA_TOOL_OPTIONS"));
        builder.environment().putAll(environment);
        return builder.start();
    }

    private static int awaitPort(Process server, Path output) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + START_LIMIT.toNanos();
        while (true) {
            // Asked before reading, so that the last lines of an ended process are not missed.
            boolean running = server.isAlive();
            Matcher started = STARTED.matcher(read(output));
            if (started.find()) {
                return Integer.parseInt(started.group(1));
            }
            assertTrue(running, "the server ended before it started");
            assertTrue(System.nanoTime() < deadline, "the server did not start within " + START_LIMIT);
            Thread.sleep(100);
        }
    }

    private static String read(Path output) throws IOException {
        return new String(Files.readAllBytes(output));
    }

    private static void stop(Process server) throws InterruptedException {
        server.destroy();
        if (!server.waitFor(10, TimeUnit.SECONDS)) {
            server.destroyForcibly().waitFor();
        }
    }
}
