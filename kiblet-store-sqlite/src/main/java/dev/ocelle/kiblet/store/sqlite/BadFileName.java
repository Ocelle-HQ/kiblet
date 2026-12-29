// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** A file name that this computer cannot use. The message is finished, for the operator. */
public final class BadFileName extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private BadFileName(InvalidPathException cause) {
        super(cause.getInput() + ": this computer cannot use this file name. If it has letters with accents, set a "
                + "UTF-8 character set, for example LC_ALL=C.UTF-8.", cause);
    }

    /** Like {@link Path#of}. */
    public static Path path(String name) {
        try {
            return Path.of(name);
        } catch (InvalidPathException e) {
            throw new BadFileName(e);
        }
    }
}
