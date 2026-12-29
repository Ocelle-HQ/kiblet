// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.Store;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The storage port of Kiblet in memory. It keeps what was added and builds every view from it.
 *
 * <p><strong>Everything is gone when the process ends.</strong> So it does not keep the port's promise that a change
 * survives a killed process or a power cut. An adapter for real data must keep it, and prove that with its own
 * tests.
 */
final class ExampleStore implements Store {

    private final Memory memory;
    private volatile boolean closed;

    ExampleStore(Memory memory) {
        this.memory = memory;
    }

    @Override
    public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
        return whileOpen(() -> question.apply(new ProjectSide(memory.data(), asker)));
    }

    @Override
    public <T> T ask(Owner asker, Function<OwnerView, T> question) {
        return whileOpen(() -> question.apply(new OwnerSide(memory.data(), asker.person())));
    }

    @Override
    public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
        return whileOpen(() -> onADraft(draft -> change.apply(new ProjectSide(draft, asker))));
    }

    @Override
    public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
        return whileOpen(() -> onADraft(draft -> change.apply(new OwnerSide(draft, asker.person()))));
    }

    @Override
    public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
        return whileOpen(() -> onADraft(draft -> change.apply(new SourceSide(draft, reader))));
    }

    @Override
    public void close() {
        closed = true;
    }

    private <T> T whileOpen(Supplier<T> call) {
        return memory.oneAtATime(() -> {
            if (closed) {
                throw new IllegalStateException("the store is closed");
            }
            return call.get();
        });
    }

    /** The change works on a copy. The copy is kept only if the change returns, so it is stored whole or not at all. */
    private <T> T onADraft(Function<Memory.Data, T> change) {
        var draft = memory.draft();
        var result = change.apply(draft);
        memory.keep(draft);
        return result;
    }
}
