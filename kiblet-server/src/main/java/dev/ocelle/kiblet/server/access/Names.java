// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.TextRules;

/** The rule for the name of the owner, of an app and of a key. */
public final class Names {

    private static final int MAX_CHARACTERS = 100;

    private Names() {}

    /** @throws Refused with the reason */
    public static void check(String name) {
        if (name.codePointCount(0, name.length()) > MAX_CHARACTERS) {
            throw new Refused(new Reason.TooLong(Reason.Field.IDENTITY_NAME, MAX_CHARACTERS));
        }
        TextRules.check(new Identity(name, Identity.Kind.PERSON));
    }
}
