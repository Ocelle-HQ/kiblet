// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.List;

/**
 * The exceptions from one version of a rule that a project has, in any case. Each covers only the break that its
 * request describes.
 *
 * @param newest10 the newest first
 * @param others how many there are besides
 */
public record GivenExceptions(List<ExceptionRequest> newest10, int others) {

    private static final int SHOWN = 10;

    public GivenExceptions {
        newest10 = List.copyOf(newest10);
    }

    static GivenExceptions of(List<ExceptionRequest> all) {
        return new GivenExceptions(all.stream().limit(SHOWN).toList(), Math.max(0, all.size() - SHOWN));
    }
}
