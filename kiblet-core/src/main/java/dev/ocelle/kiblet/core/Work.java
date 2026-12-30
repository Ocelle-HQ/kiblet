// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;

/**
 * The work that rules are asked for, as the agent sent it: kinds of work and files. {@link Applying} says what of
 * it could be used.
 */
public record Work(List<String> kinds, List<String> files) {

    public Work {
        kinds = List.copyOf(kinds);
        files = List.copyOf(files);
    }
}
