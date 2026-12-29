// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Identity;
import java.time.Instant;

/** A change for a project: it can only propose. */
public interface ProjectChanges extends ProjectView {

    void propose(Instant at, Identity by, Act.Proposed proposed);
}
