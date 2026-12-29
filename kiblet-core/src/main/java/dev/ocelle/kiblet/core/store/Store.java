// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import java.util.function.Function;

/**
 * The storage port. "Shared" sentences are tested by the shared store tests, "adapter" ones by each
 * adapter's own tests. The store does not check who may do what; that is the core's work. The asker and, for
 * the owner, the identity of an entry come from the call, so an entry cannot name someone else.
 *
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

    @Override
    void close();
}
