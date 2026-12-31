// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;

/**
 * What an agent of a project gets for some kinds of work, for the owner: with how many rules in force for this project
 * or for all projects it does not get. {@link OwnerDesk#whatAgentsGet} makes it.
 *
 * @param applying as {@link ProjectDesk#rulesFor} gives it for these kinds and no files, but without exceptions, which
 *     were not read
 * @param leftOutForKinds how many rules the project gets, but not for these kinds
 * @param leftOutAsPublic how many rules the project does not get because it is public
 */
public record AgentGets(Applying applying, int leftOutForKinds, int leftOutAsPublic) {

    public AgentGets {
        Objects.requireNonNull(applying, "applying");
    }
}
