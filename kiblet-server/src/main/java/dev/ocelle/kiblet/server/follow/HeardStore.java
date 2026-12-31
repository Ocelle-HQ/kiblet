// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.follow;

import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;

/** A store that tells a listener who changed something, after each change that was stored or may have been. */
public final class HeardStore implements Store {

    public enum Writer { OWNER, PROJECT, SOURCE }

    private final Store store;
    private final Consumer<Writer> listener;

    /**
     * @param listener called on the thread of the change, after the store is done with it, so it only notes something.
     *     What it throws reaches nobody.
     */
    public HeardStore(Store store, Consumer<Writer> listener) {
        this.store = store;
        this.listener = listener;
    }

    @Override
    public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
        return store.ask(asker, question);
    }

    @Override
    public <T> T ask(Owner asker, Function<OwnerView, T> question) {
        return store.ask(asker, question);
    }

    @Override
    public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
        return heard(Writer.PROJECT, change, noted -> store.change(asker, noted));
    }

    @Override
    public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
        return heard(Writer.OWNER, change, noted -> store.change(asker, noted));
    }

    @Override
    public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
        return heard(Writer.SOURCE, change, noted -> store.change(reader, noted));
    }

    /** @param store runs what it gets as a change */
    private <V, T> T heard(Writer writer, Function<V, T> change, Function<Function<V, T>, T> store) {
        var decided = new AtomicBoolean();
        T answer;
        try {
            answer = store.apply(changes -> {
                var result = change.apply(changes);
                decided.set(true);
                return result;
            });
        } catch (Throwable e) {
            // With too little memory a store can throw something else after it has stored.
            if (e instanceof StoreFailed failed ? failed.outcomeUnknown() : decided.get()) {
                tell(writer);
            }
            throw e;
        }
        tell(writer);
        return answer;
    }

    private void tell(Writer writer) {
        try {
            listener.accept(writer);
        } catch (Throwable _) {
            // The change is stored, and who made it must not be told that it failed.
        }
    }

    @Override
    public void close() {
        store.close();
    }
}
