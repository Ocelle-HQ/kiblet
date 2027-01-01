// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.function.Function;

/**
 * The storage port. "Shared" sentences are tested by the shared store tests, "adapter" ones by each
 * adapter's own tests. The store does not check who may do what; that is the core's work. The asker and, for
 * the owner, the identity of an entry come from the call, so an entry cannot name someone else.
 *
 * <p>A source is a repository whose records Kiblet reads. What is kept about sources is beside the history:
 * {@link SourceChanges} writes it, {@link ProjectView#reports()} and {@link OwnerView#sources()} read it, and
 * {@link ProjectChanges#dealtWith}, {@link OwnerChanges#dealtWith} and {@link OwnerChanges#answer} add marks and
 * answers. All sentences below hold for it too; its text comes back and its times are kept as {@link OwnerView}
 * says.
 *
 * <p>The same holds for requests for an exception, with their answers and withdrawals, and for drift reports: they are
 * beside the history, {@link ProjectChanges} and {@link OwnerChanges} add them, and none is ever changed or removed.
 *
 * <p>Adapter: entries about records, states, answers, marks, requests, withdrawals and drift reports are kept in the same
 * storage as the history.
 *
 * <p>Shared: nothing that a reading, a mark, an answer, a request, a withdrawal or a drift report stores adds to
 * {@link OwnerView#history()} or changes what {@code rules()} gives.
 * <p>Shared: a change is stored as a whole when its function returns, or not at all when it throws. What the
 * function threw reaches the caller unchanged.
 * <p>Shared: when {@code change} has returned, every later call sees the change, also after closing and opening
 * again.
 * <p>Adapter: when {@code change} has returned, the change survives a killed process and a power cut. A store
 * that cannot promise this, because it keeps data only in memory or on some system, says so.
 * <p>Shared: changes run one after the other, and the function of each runs exactly once. It reads the state it
 * builds on, and also what it has added itself. It may add more than one act; each becomes one entry.
 * <p>Shared: everything that one question reads is from one moment.
 * <p>Shared: a call from inside another call on the same thread, and a call after closing, throw
 * {@link IllegalStateException}. A call from another thread is not refused for that reason.
 * <p>For callers: a view may be used only while its function runs, and only on the thread that runs it. A store
 * may refuse anything else, and the shared tests do not ask what it does then.
 * <p>Adapter: if storage fails, the caller gets {@link StoreFailed} and nothing was stored, even if the function
 * caught the failure and went on; every later use of the view in that call throws {@code StoreFailed} too. Only
 * if the store cannot tell, {@link StoreFailed#outcomeUnknown()} is true; then it refuses every later call with
 * {@code StoreFailed} until it is opened again.
 */
public interface Store extends AutoCloseable {

    <T> T ask(ProjectId asker, Function<ProjectView, T> question);

    <T> T ask(Owner asker, Function<OwnerView, T> question);

    <T> T change(ProjectId asker, Function<ProjectChanges, T> change);

    <T> T change(Owner asker, Function<OwnerChanges, T> change);

    /**
     * A reading of one source: a change like the two above, which adds only what is kept about that source. It sees
     * that, and of the sources that share their answers with it what {@link SourceChanges} says of the past of records.
     * A source needs no making first: its key is all there is, and it is another source if any part of it differs.
     */
    <T> T change(SourceKey reader, Function<SourceChanges, T> change);

    @Override
    void close();
}
