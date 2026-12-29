// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.source.git.GitSources;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class KibletServer {

    public static void main(String[] args) {
        // First of all: a logger that the JDK uses earlier would be out of reach.
        GitSources.keepKeyOutOfLogs();
        if (startsServer(args)) {
            startServer(args);
        } else {
            System.exit(Commands.run(args, System.out, System.err));
        }
    }

    private static void startServer(String[] args) {
        try {
            SpringApplication.run(KibletServer.class, args);
        } catch (RuntimeException e) {
            // Spring Boot has shown the message. An adapter may have left a thread, which would keep the process
            // alive. An ExitCodeGenerator does not help: with it, Spring Boot also logs a stack trace.
            System.exit(1);
        }
    }

    /** Without an argument, or with options only. A first word is a command, also a mistyped one. */
    static boolean startsServer(String[] args) {
        return args.length == 0 || args[0].startsWith("--");
    }
}
