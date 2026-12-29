// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.store.Store;
import java.time.InstantSource;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The way into the core. A caller first says for whom it acts and gets a desk; there is no call without an asker.
 * Every refusal is a {@link Refused} with its {@link Reason}, and a refused change leaves no trace.
 */
public final class Kiblet {

    private final Store store;
    private final InstantSource clock;
    private final Supplier<UUID> ids;

    /**
     * @param clock gives the time of each entry; it is cut to milliseconds
     * @param ids gives identifiers that were never used before and cannot be guessed. One is taken for each new
     *     version; for a new rule one is taken for the rule first. A refused proposal takes none.
     */
    public Kiblet(Store store, InstantSource clock, Supplier<UUID> ids) {
        this.store = Objects.requireNonNull(store, "store");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.ids = Objects.requireNonNull(ids, "ids");
    }

    /**
     * The desk of a project, which can ask and propose. Whether the project exists is checked by each call of the
     * desk, not here.
     *
     * @param by the person or agent that acts for the project
     * @throws Refused if the name of the identity is not accepted: {@code TooLong}, {@code BadCharacter} or
     *     {@code Blank}
     */
    public ProjectDesk forProject(ProjectId project, Identity by) {
        TextRules.check(by);
        return new ProjectDesk(store, clock, ids, project, by);
    }

    /**
     * The desk of the owner, which can also decide.
     *
     * @throws Refused {@code NotAPerson} if the identity is an agent; then as {@link #forProject} if its name is
     *     not accepted
     */
    public OwnerDesk forOwner(Identity by) {
        var owner = new Owner(by);
        TextRules.check(by);
        return new OwnerDesk(store, clock, ids, owner);
    }
}
