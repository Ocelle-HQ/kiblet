// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.source.git.GitSources;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class KibletServer {

    private static final String PARALLELISM = "jdk.virtualThreadScheduler.parallelism";
    private static final FileOutputStream OUTPUT = new FileOutputStream(FileDescriptor.out);
    private static final byte[] NO_MEMORY = ("Java has too little memory, and a thread of the server died. Kiblet "
            + "ends, so that it can be started again.\n").getBytes(StandardCharsets.UTF_8);

    public static void main(String[] args) {
        // First of all: a logger that the JDK uses earlier would be out of reach.
        GitSources.keepKeyOutOfLogs();
        if (startsServer(args)) {
            startServer(args);
        } else {
            System.exit(Commands.ofThisComputer().run(args, System.out, System.err));
        }
    }

    private static void startServer(String[] args) {
        // Each request has a virtual thread. A password check and the wait of SQLite for a lock keep the processor of
        // such a thread, and by default there are only as many as the computer has. So here are as many as Tomcat would
        // have threads.
        if (System.getProperty(PARALLELISM) == null) {
            System.setProperty(PARALLELISM, "200");
        }
        Thread.setDefaultUncaughtExceptionHandler(KibletServer::threadDied);
        try {
            SpringApplication.run(KibletServer.class, args);
        } catch (RuntimeException e) {
            // Spring Boot has shown the message. An adapter may have left a thread, which would keep the process
            // alive. An ExitCodeGenerator does not help: with it, Spring Boot also logs a stack trace.
            System.exit(1);
        }
    }

    /**
     * Without the threads of Tomcat that take connections, the process would run on and answer nobody. Ended, it is
     * started again by systemd or Docker. A virtual thread serves one request only, and a reading of a source that
     * needs too much memory catches its own error, so it is seldom that such a source ends the process.
     */
    static void threadDied(Thread thread, Throwable e) {
        if (!(e instanceof OutOfMemoryError) || thread.isVirtual()) {
            LoggerFactory.getLogger(KibletServer.class).error("The thread {} died",
                    thread.getName().isEmpty() ? thread : thread.getName(), e);
            return;
        }
        // Neither the log nor exit, because both need memory. The databases survive a killed process.
        try {
            OUTPUT.write(NO_MEMORY);
        } catch (IOException none) {
            // Nobody can be told.
        } finally {
            Runtime.getRuntime().halt(1);
        }
    }

    /** Without an argument, or with options only. A first word is a command, also a mistyped one. */
    static boolean startsServer(String[] args) {
        return args.length == 0 || args[0].startsWith("--");
    }
}
