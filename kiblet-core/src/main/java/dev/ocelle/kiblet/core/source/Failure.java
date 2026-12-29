// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

/** Why a source could not be read. */
public enum Failure { NOT_REACHED, REFUSED, MOVED, NO_BRANCH, NO_FOLDER, TOO_MUCH, TOO_SLOW, OTHER }
