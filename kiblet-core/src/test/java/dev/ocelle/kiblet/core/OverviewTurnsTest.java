// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.lang.Thread.State;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** An overview takes long, and the store answers one question at a time. So only one overview waits for the store. */
@Timeout(60)
class OverviewTurnsTest {

    private final MemoryStore inner = new MemoryStore();
    private final AtomicInteger inside = new AtomicInteger();
    private final AtomicInteger together = new AtomicInteger();
    /** Runs once, in the first question of the owner, before the store answers it. */
    private Runnable first = () -> { };
    private final Kiblet kiblet = new Kiblet(counting(), () -> NOW, UUID::randomUUID);

    private Store counting() {
        return (Store) Proxy.newProxyInstance(Store.class.getClassLoader(), new Class<?>[] {Store.class},
                (_, method, arguments) -> {
                    var isOwner = arguments[0] instanceof Owner;
                    try {
                        if (isOwner) {
                            together.accumulateAndGet(inside.incrementAndGet(), Math::max);
                            var now = first;
                            first = () -> { };
                            now.run();
                        }
                        return method.invoke(inner, arguments);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    } finally {
                        if (isOwner) {
                            inside.decrementAndGet();
                        }
                    }
                });
    }

    /** A desk of its own for each, as each request has. */
    private void overview() {
        kiblet.forOwner(ALICE).mapRules(Choice.EVERYTHING, Optional.empty(), 1);
    }

    private static Thread started(Runnable call) {
        return Thread.ofPlatform().daemon().start(call);
    }

    private static void finish(Thread thread) throws InterruptedException {
        thread.join(30_000);
        assertFalse(thread.isAlive(), "it still waits");
    }

    @Test
    void aSecondOverviewWaitsOutsideTheStore() throws InterruptedException {
        var second = new Thread[1];
        first = () -> {
            second[0] = started(this::overview);
            while (together.get() < 2 && second[0].getState() != State.WAITING) {
                Thread.onSpinWait();
            }
        };

        overview();

        finish(second[0]);
        assertEquals(1, together.get());
    }

    @Test
    void anAgentAndAnotherQuestionOfTheOwnerDoNotWaitForIt() {
        new DeskFixture(inner);
        first = () -> {
            try {
                finish(started(() -> kiblet.forProject(APPLE, ROBOT).rules()));
                finish(started(() -> kiblet.forOwner(ALICE).rules()));
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        };

        overview();

        assertEquals(2, together.get());
    }

    @Test
    void afterAnErrorTheNextOneHasItsTurn() throws InterruptedException {
        first = () -> {
            throw new IllegalStateException("made up");
        };
        assertThrows(IllegalStateException.class, this::overview);

        finish(started(this::overview));
    }
}
