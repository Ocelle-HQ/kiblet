// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.server.access.Secret;
import java.util.Objects;

/** A person at a terminal. */
interface Terminal {

    boolean isThere();

    String ask(String question);

    /** Does not show what is typed. */
    Secret askHidden(String question);

    /** Never standard input: a file or a pipe is no terminal. */
    static Terminal ofThisComputer() {
        var console = System.console();
        return new Terminal() {

            @Override
            public boolean isThere() {
                return console != null && console.isTerminal();
            }

            @Override
            public String ask(String question) {
                // Null when the person ends the input: the same as nothing typed.
                return Objects.requireNonNullElse(console.readLine("%s", question), "");
            }

            @Override
            public Secret askHidden(String question) {
                return new Secret(new String(
                        Objects.requireNonNullElse(console.readPassword("%s", question), new char[0])));
            }
        };
    }
}
