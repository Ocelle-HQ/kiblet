// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.graph.Beside;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.lang.Thread.State;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** An overview takes long, and the store answers one question at a time. So only one overview waits for the store. */
@Timeout(60)
class OverviewTurnsTest {

    private final MemoryStore inner = new MemoryStore();
    private final AtomicInteger inside = new AtomicInteger();
    private final AtomicInteger together = new AtomicInteger();
    /** Runs once, in the first question of the owner, before the store answers it. */
    private Runnable first = () -> { };
    /** How far the graph is behind the store; nothing if there is no graph. */
    private OptionalLong behind = OptionalLong.empty();
    private final Kiblet kiblet = new Kiblet(counting(), () -> NOW, UUID::randomUUID, List.of(), new Beside() {
        @Override
        public <A> Optional<Answer<A>> ask(Function<MapView, A> question) {
            return behind.isEmpty() ? Optional.empty() : Optional.of(inner.ask(new Owner(ALICE), view -> {
                var map = view.map(List.of());
                return new Answer<>(question.apply(map), map.position().upTo() - behind.getAsLong());
            }));
        }
    });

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

    static Stream<Function<OwnerDesk, Object>> questions() {
        var nothing = Optional.<RuleId>empty();
        var rule = DeskFixture.NO_RULE;
        var item = new ItemId(new UUID(9, 4));
        return Stream.of(
                desk -> desk.mapGroups(Choice.EVERYTHING, By.REACH, Optional.empty(), 1),
                desk -> desk.mapConnections(Choice.EVERYTHING, By.REACH, Optional.empty(), 1),
                desk -> desk.mapRules(Choice.EVERYTHING, nothing, 1),
                desk -> desk.mapRule(rule),
                desk -> desk.mapItemsOf(rule, Optional.empty(), 1),
                desk -> desk.mapClashesOf(rule, nothing, 1),
                desk -> desk.mapItemsWithoutRule(Optional.empty(), Optional.empty(), Optional.empty(), 1),
                desk -> desk.mapItem(item),
                desk -> desk.mapRulesFrom(item, nothing, 1),
                desk -> desk.mapHanging(item, true, nothing, 1));
    }

    private static boolean isWaitingOrDone(Thread thread) {
        return thread.getState() == State.WAITING || !thread.isAlive();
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

    @ParameterizedTest
    @MethodSource("questions")
    void eachQuestionOfTheOverviewTakesItsTurn(Function<OwnerDesk, Object> question) throws InterruptedException {
        var second = new Thread[1];
        first = () -> {
            second[0] = started(() -> question.apply(kiblet.forOwner(ALICE)));
            while (together.get() < 2 && !isWaitingOrDone(second[0])) {
                Thread.onSpinWait();
            }
        };

        overview();

        finish(second[0]);
        assertEquals(1, together.get());
    }

    @Test
    void whatTheGraphAnswersDoesNotWaitForAnOverviewOfTheStore() {
        first = () -> {
            behind = OptionalLong.of(0);
            try {
                finish(started(this::overview));
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        };

        overview();

        assertEquals(2, together.get());
    }

    @Test
    void anAnswerThatIsTooOldWaitsForItsTurnOutsideTheStore() throws InterruptedException {
        var second = new Thread[1];
        var insideMeanwhile = new AtomicInteger();
        first = () -> {
            behind = OptionalLong.of(1);
            second[0] = started(this::overview);
            while (!isWaitingOrDone(second[0])) {
                Thread.onSpinWait();
            }
            insideMeanwhile.set(inside.get());
        };

        overview();

        finish(second[0]);
        assertEquals(1, insideMeanwhile.get());
        assertEquals(2, together.get(), "it has looked");
    }
}
