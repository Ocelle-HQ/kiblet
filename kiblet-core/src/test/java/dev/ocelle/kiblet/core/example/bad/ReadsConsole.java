// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.example.bad;

import java.util.Scanner;

/** Bad example for the architecture test: console access through an allowed package. */
public class ReadsConsole {

    public String next(Scanner console) {
        return console.next();
    }
}
