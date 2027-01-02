// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.graph.Beside;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.time.InstantSource;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * The way into the core. A caller first says for whom it acts and gets a desk; there is no call without an asker.
 * Every refusal is a {@link Refused} with its {@link Reason}, and a refused change leaves no trace.
 */
public final class Kiblet {

    private static final RuleId NO_RULE = new RuleId(new UUID(0, 0));

    private final Store store;
    private final InstantSource clock;
    private final Supplier<UUID> ids;
    private final Records records;
    /** One overview at a time, in the order in which they came: each takes long, and all others wait for the store. */
    private final Lock overviews = new ReentrantLock(true);
    private final Beside beside;

    /**
     * Without sources.
     *
     * @param clock gives the time of each entry; it is cut to milliseconds
     * @param ids gives identifiers that were never used before and cannot be guessed. One is taken for each new
     *     version; for a new rule one is taken for the rule first. A refused proposal takes none.
     *     One is taken for each request for an exception that is stored; any other answer takes none.
     *     {@link OwnerDesk#writeAndApprove} takes one only for a new rule, also if it is then refused.
     */
    public Kiblet(Store store, InstantSource clock, Supplier<UUID> ids) {
        this(store, clock, ids, List.of());
    }

    /**
     * As the other one, with the sources that are configured now. Reports and questions of any other source are not
     * shown. An identifier is taken for each entry about a record, and one for each new question.
     *
     * @throws IllegalArgumentException if two sources have the same key
     */
    public Kiblet(Store store, InstantSource clock, Supplier<UUID> ids, Collection<Source> sources) {
        this(store, clock, ids, sources, Beside.NONE);
    }

    /**
     * As the other one, with something that can answer the overview of the owner beside the store. Nothing else asks it.
     *
     * @throws IllegalArgumentException if two sources have the same key
     */
    public Kiblet(Store store, InstantSource clock, Supplier<UUID> ids, Collection<Source> sources, Beside beside) {
        this.store = Objects.requireNonNull(store, "store");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.ids = Objects.requireNonNull(ids, "ids");
        this.records = new Records(sources);
        this.beside = Objects.requireNonNull(beside, "beside");
    }

    /**
     * The desk where the readings of a source come in.
     *
     * @throws Refused {@code UnknownSource} if the source is not configured
     */
    public ReadingDesk forSource(SourceKey source) {
        if (!records.has(source)) {
            throw new Refused(new Reason.UnknownSource(source));
        }
        return new ReadingDesk(store, clock, ids, source, other -> records.sharesAnswers(source, other));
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
        return new ProjectDesk(store, clock, ids, records, project, by);
    }

    /**
     * The desk of the owner, which can also decide.
     *
     * @throws Refused {@code NotAPerson} if the identity is an agent; then as {@link #forProject} if its name is
     *     not accepted
     */
    public OwnerDesk forOwner(Identity by) {
        return forOwner(by, () -> { });
    }

    /**
     * As the other one, for a caller who has to ask again whether this person may do it, because a change can wait
     * for the store.
     *
     * @param allowed runs first inside each change of the desk, after the wait for the store and before anything is
     *     added; not for a question. What it throws goes on unchanged, and nothing is stored. It must not call the
     *     store. It cannot see what happens later, while the change is written down.
     */
    public OwnerDesk forOwner(Identity by, Runnable allowed) {
        var owner = new Owner(by);
        TextRules.check(by);
        return new OwnerDesk(store, clock, ids, records, overviews, beside, owner,
                Objects.requireNonNull(allowed, "allowed"));
    }

    /**
     * Asks the store once, as the owner, for all projects and for a rule that does not exist, and throws away the
     * answer. Nothing is written and no entry is added to the history.
     *
     * <p>It finds a store that cannot be reached, cannot read its projects or cannot look for a rule. It does not find
     * a store that can read but not write, and it does not read the rules or the history.
     *
     * @throws StoreFailed if the store fails
     */
    public void checkStore() {
        var owner = new Owner(new Identity("Kiblet", Identity.Kind.PERSON));
        store.ask(owner, view -> List.of(view.projects(), view.rule(NO_RULE)));
    }
}
