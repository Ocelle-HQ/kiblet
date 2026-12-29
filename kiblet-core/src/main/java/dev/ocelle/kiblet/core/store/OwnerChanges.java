// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import java.time.Instant;

/** A change for the owner: any act. */
public interface OwnerChanges extends OwnerView {

    void add(Instant at, Act act);
}
