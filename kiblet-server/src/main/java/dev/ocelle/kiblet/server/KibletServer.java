// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class KibletServer {

    public static void main(String[] args) {
        if (startsServer(args)) {
            SpringApplication.run(KibletServer.class, args);
        } else {
            System.exit(Commands.run(args, System.out, System.err));
        }
    }

    /** Without an argument, or with options only. A first word is a command, also a mistyped one. */
    static boolean startsServer(String[] args) {
        return args.length == 0 || args[0].startsWith("--");
    }
}
