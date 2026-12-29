// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

/** Why a file gives no record. A {@link FileAt.Why} is the fault of the same name. */
public enum FileFault {
    NO_FIELDS, BROKEN_FIELDS, SECTIONS, NO_NUMBER, UNKNOWN_DOC_STATUS,
    NOT_UTF8, TOO_LARGE, SYMBOLIC_LINK, BAD_NAME, NUMBER_TWICE
}
