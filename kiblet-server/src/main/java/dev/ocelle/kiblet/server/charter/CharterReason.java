// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import java.util.Locale;

/** Why a charter is not up to date. The guide says what to do about each. */
public enum CharterReason {
    /** No failure: something is not yet published. No publication ends with it. */
    PENDING,

    NO_PROJECT,
    /** Kiblet cannot read its own rules, so nothing was sent. */
    OWN_STORE,
    TOKEN_FILE,

    TOKEN_REFUSED,
    MAY_NOT_READ,
    MAY_NOT_WRITE,
    REGISTRATION_OFF,

    UNREACHABLE,
    TOO_SLOW,
    VERSION_NOT_SUPPORTED,
    /** Not understood, too long, or the charter is not right after the service said that it is. */
    BAD_ANSWER,

    NAME_TAKEN,
    /** Another pack of the service needs a rule or a version that has to go. */
    HELD_BY_A_PACK,
    TOO_LARGE,
    REFUSED,

    OTHER;

    /** As the owner and the log see it. */
    public String word() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
