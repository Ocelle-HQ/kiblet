// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class KibletServer {

    public static void main(String[] args) {
        SpringApplication.run(KibletServer.class, args);
    }
}
