// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The server file of the adapter kit uses this adapter. */
class ServerTest {

    private static final Duration START_LIMIT = Duration.ofSeconds(60);
    private static final String IN_USE = "Storage adapter in use: example-memory";

    @TempDir
    Path folder;

    @Test
    void theServerUsesTheExample() throws Exception {
        var adapters = Files.createDirectory(folder.resolve("adapters"));
        Files.copy(Path.of(System.getProperty("example.jar")), adapters.resolve("memory-store.jar"));
        var output = folder.resolve("server.log");

        var server = start(output);
        try {
            awaitLine(server, output, IN_USE);
            assertTrue(Files.readString(output).contains("everything is gone when the server ends"), "no warning");
            assertFalse(Files.exists(folder.resolve("kiblet.db")), "a rules database was made");
        } finally {
            stop(server);
        }
    }

    private Process start(Path output) throws IOException {
        var server = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                // Faster for a server that only starts and stops.
                "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC",
                "-jar", System.getProperty("kiblet.server.jar"),
                "--server.port=0",
                "--kiblet.adapters=adapters",
                "--kiblet.store=example-memory")
                .directory(folder.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile());
        // No setting of the machine reaches the server.
        server.environment().keySet().removeIf(name -> name.startsWith("KIBLET_")
                || name.startsWith("SERVER_")
                || name.startsWith("SPRING_"));
        return server.start();
    }

    private static void awaitLine(Process server, Path output, String line) throws Exception {
        var deadline = System.nanoTime() + START_LIMIT.toNanos();
        while (true) {
            // Asked before reading, so that the last lines of an ended server are not missed.
            var running = server.isAlive();
            var text = Files.readString(output);
            if (text.contains(line)) {
                return;
            }
            assertTrue(running && System.nanoTime() < deadline, "no line '" + line + "' in:\n" + text);
            Thread.sleep(100);
        }
    }

    private static void stop(Process server) throws InterruptedException {
        server.destroy();
        if (!server.waitFor(10, TimeUnit.SECONDS)) {
            server.destroyForcibly().waitFor();
        }
    }
}
