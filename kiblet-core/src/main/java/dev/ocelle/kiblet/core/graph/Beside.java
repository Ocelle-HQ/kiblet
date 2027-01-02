// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.graph;

import dev.ocelle.kiblet.core.map.MapView;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** Asks for an answer of the overview beside the store, so that the store has less to do. */
public interface Beside {

    /** Never has an answer. */
    Beside NONE = new Beside() {
        @Override
        public <A> Optional<Answer<A>> ask(Function<MapView, A> question) {
            return Optional.empty();
        }
    };

    /**
     * Empty: ask the store. It is empty too if the question fails, and never throws for that. It waits for a stated time
     * at most, and is never called inside a call to the store.
     *
     * @param question can run on another thread, and still run when this has given up on it
     */
    <A> Optional<Answer<A>> ask(Function<MapView, A> question);

    /** {@code upTo}: that of the position of the view that answered. The caller checks that it is the newest. */
    record Answer<A>(A answer, long upTo) {
        public Answer {
            Objects.requireNonNull(answer, "answer");
        }
    }
}
