// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.access;

import java.time.Instant;
import java.util.Objects;

/** The one account of the owner. Its text form leaves the hash of the password out. */
public record OwnerAccount(String name, String passwordHash, Instant passwordSetAt) {

    public OwnerAccount {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(passwordSetAt, "passwordSetAt");
    }

    @Override
    public String toString() {
        return "OwnerAccount[name=" + name + ", passwordSetAt=" + passwordSetAt + "]";
    }
}
