// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

/** A main class of the tests in a process of its own, with a time limit for everything that waits for it. */
final class ChildProcess implements AutoCloseable {

    record Result(int exitCode, String output) {}

    private static final long LIMIT_SECONDS = 60;

    private final Process process;
    private final LinkedBlockingQueue<String> lines = new LinkedBlockingQueue<>();
    private final StringBuffer output = new StringBuffer();
    private final Thread reader;

    private ChildProcess(Process process) {
        this.process = process;
        reader = Thread.ofPlatform().daemon().start(this::readOutput);
    }

    /** Starts the class and returns at once. The folder gets the temporary files that a killed process leaves. */
    static ChildProcess start(Path folder, Class<?> main, String... arguments) throws IOException {
        java.nio.file.Files.createDirectories(folder);
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "--enable-native-access=ALL-UNNAMED",
                "-Djava.io.tmpdir=" + folder, "-cp", System.getProperty("java.class.path"), main.getName()));
        command.addAll(List.of(arguments));
        return new ChildProcess(new ProcessBuilder(command).redirectErrorStream(true).start());
    }

    /** Runs the class to its end. */
    static Result run(Path folder, Class<?> main, String... arguments) throws IOException, InterruptedException {
        try (var child = start(folder, main, arguments)) {
            return child.end();
        }
    }

    /** Runs the test for each number from 1 to the last one, four at a time. */
    static void forEach(int last, IntConsumer test) throws InterruptedException, ExecutionException {
        try (var threads = Executors.newFixedThreadPool(4)) {
            var tests = new ArrayList<Future<?>>();
            for (var i = 1; i <= last; i++) {
                var number = i;
                tests.add(threads.submit(() -> test.accept(number)));
            }
            for (var each : tests) {
                each.get();
            }
        }
    }

    /** Waits until the child has printed this line. */
    void await(String line) throws InterruptedException {
        var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(LIMIT_SECONDS);
        String next;
        do {
            next = lines.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            if (next == null) {
                throw new AssertionError("the child did not print '" + line + "' but:\n" + output);
            }
        } while (!next.equals(line));
    }

    /** Sends one line, for a child that waits for it with {@link #waitForParent}. */
    void goOn() throws IOException {
        process.getOutputStream().write('\n');
        process.getOutputStream().flush();
    }

    /** Called in the child: prints the line and waits for {@link #goOn}. */
    static void waitForParent(String line) throws IOException {
        System.out.println(line);
        if (System.in.read() < 0) {
            throw new IOException("the parent is gone");
        }
    }

    /** Ends the child with SIGKILL. */
    void kill() {
        // Not on the process itself, which would also close its output and lose the last lines.
        process.toHandle().destroyForcibly();
    }

    /** Waits for the end of the child. */
    Result end() throws InterruptedException {
        if (!process.waitFor(LIMIT_SECONDS, TimeUnit.SECONDS)) {
            throw new AssertionError("the child did not end. It printed:\n" + output);
        }
        reader.join();
        return new Result(process.exitValue(), output.toString());
    }

    @Override
    public void close() throws InterruptedException {
        kill();
        process.waitFor();
    }

    private void readOutput() {
        try (var in = process.inputReader()) {
            in.lines().forEach(line -> {
                output.append(line).append('\n');
                lines.add(line);
            });
        } catch (IOException | java.io.UncheckedIOException e) {
            // The child was killed.
        }
    }
}
