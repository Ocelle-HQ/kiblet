// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.SourceFixture.TEAM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.graph.Beside;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryGraph;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** When the owner's desk takes an answer from beside the store. */
class BesideTest {

    /**
     * Everything that {@link OverviewTest} says, with a graph that has all that the store has. {@link MemoryStore}
     * refuses a call from inside another one, so the graph is never asked inside the store.
     */
    static class WithAGraph extends OverviewTest {

        private List<Source> sources = List.of(new Source(TEAM, false, Optional.empty()));
        private int answers;

        @Override
        void configure(Source... sources) {
            super.configure(sources);
            this.sources = List.of(sources);
        }

        @Override
        OwnerDesk desk() {
            return new Kiblet(source.store, () -> source.time, UUID::randomUUID, sources, new Beside() {
                @Override
                public <A> Optional<Answer<A>> ask(Function<MapView, A> question) {
                    answers++;
                    var configured = sources.stream().map(Source::key).toList();
                    var graph = new MemoryGraph(configured);
                    graph.put(source.store.ask(new Owner(ALICE),
                            view -> view.since(configured, FeedPosition.START, Integer.MAX_VALUE)));
                    return Optional.of(new Answer<>(question.apply(graph.map()), graph.map().position().upTo()));
                }
            }).forOwner(ALICE);
        }

        @AfterEach
        void theGraphWasAsked() {
            assertTrue(answers > 0);
        }
    }

    /** Knows nothing of any rule, so that its answers differ from those of the store. */
    private final class Planted implements Beside {

        private int asked;
        private boolean isReady = true;
        /** How far it is ahead of the store. */
        private int ahead;
        /** After it has answered, before the desk looks into the store. */
        private Runnable then = () -> { };

        @Override
        public <A> Optional<Answer<A>> ask(Function<MapView, A> question) {
            asked++;
            var upTo = position() + ahead;
            var graph = new MemoryGraph(List.of());
            graph.put(new Part(Set.of(), List.of(), List.of(), new FeedPosition(upTo, 0), true));
            var answer = new Answer<>(question.apply(graph.map()), upTo);
            then.run();
            return isReady ? Optional.of(answer) : Optional.empty();
        }
    }

    private final Store store = new MemoryStore();
    private final DeskFixture desks = new DeskFixture(store);
    private final RuleId rule = desks.inForce("a", IN_APPLE).rule();
    private final Planted beside = new Planted();
    private final Kiblet kiblet = new Kiblet(store, () -> NOW, UUID::randomUUID, List.of(), beside);
    private final OwnerDesk owner = kiblet.forOwner(ALICE);

    private long position() {
        return store.ask(new Owner(ALICE), view -> view.map(List.of()).position().upTo());
    }

    private Overview<List<OverviewRule>> overview() {
        return owner.mapRules(Choice.EVERYTHING, Optional.empty(), 10);
    }

    private List<RuleId> rules() {
        return overview().answer().stream().map(OverviewRule::rule).toList();
    }

    @Test
    void anAnswerFromTheNewestPositionIsUsedWithTheRestFromTheStore() {
        var overview = overview();

        assertEquals(List.of(), overview.answer());
        assertEquals(new MapView.Position(position(), true), overview.position());
        assertEquals(Set.copyOf(owner.projects()), Set.copyOf(overview.projects()));
        assertEquals(1, beside.asked);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 1})
    void anAnswerFromAnotherPositionIsNotUsed(int ahead) {
        beside.ahead = ahead;

        assertEquals(List.of(rule), rules());
    }

    @Test
    void withoutAnAnswerTheStoreIsAsked() {
        beside.isReady = false;

        assertEquals(List.of(rule), rules());
    }

    @Test
    void aChangeBetweenTheAnswerAndTheLookIsSeen() {
        beside.then = () -> desks.inForce("b", IN_APPLE);

        assertEquals(2, rules().size());
    }

    @Test
    void nothingButTheOverviewAsksIt() {
        owner.proposeRule(content("b", IN_APPLE));
        owner.rules();
        owner.projects();
        owner.sources();
        var project = kiblet.forProject(APPLE, ROBOT);
        project.proposeRule(content("c", IN_APPLE));
        project.rules();
        project.reports();

        assertEquals(0, beside.asked);
    }

    @ParameterizedTest
    @MethodSource("dev.ocelle.kiblet.core.OverviewTurnsTest#questions")
    void eachQuestionOfTheOverviewAsksItOnce(Function<OwnerDesk, Object> question) {
        question.apply(owner);

        assertEquals(1, beside.asked);
    }
}
