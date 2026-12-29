// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

/** A person who acts as the owner. */
public record Owner(Identity person) {

    public Owner {
        if (person.kind() != Identity.Kind.PERSON) {
            throw new Refused(new Reason.NotAPerson());
        }
    }
}
