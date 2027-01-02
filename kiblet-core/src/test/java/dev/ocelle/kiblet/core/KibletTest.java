// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.kinds;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.Reason.Field;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class KibletTest {

    private final DeskFixture desks = new DeskFixture();

    @Test
    void anAgentGetsNoDeskOfTheOwner() {
        assertEquals(new Reason.NotAPerson(), refusal(() -> kiblet().forOwner(ROBOT)));
    }

    @Test
    void theKindOfTheIdentityIsCheckedBeforeItsName() {
        assertEquals(new Reason.NotAPerson(),
                refusal(() -> kiblet().forOwner(new Identity(" ", Identity.Kind.AGENT))));
        assertEquals(new Reason.Blank(Field.IDENTITY_NAME),
                refusal(() -> kiblet().forOwner(new Identity(" ", Identity.Kind.PERSON))));
    }

    /** Otherwise the first change would fail, long after the mistake. */
    @Test
    void aDeskNeedsItsLastQuestion() {
        var kiblet = kiblet();

        assertThrows(NullPointerException.class, () -> kiblet.forOwner(ALICE, null));
    }

    @Test
    void anEntryHasTheTimeInMillisecondsTheIdentityAndTheAsker() {
        var byProject = desks.apple.proposeRule(content("a", IN_APPLE));
        var byOwner = desks.owner.proposeRule(content("b", IN_APPLE));

        assertEquals(List.of(
                new Entry(NOW, ROBOT, Optional.of(APPLE), new Act.Proposed(byProject.rule(), byProject.version(), 1,
                        content("a", IN_APPLE), Optional.empty())),
                new Entry(NOW, ALICE, Optional.empty(), new Act.Proposed(byOwner.rule(), byOwner.version(), 1,
                        content("b", IN_APPLE), Optional.empty()))),
                desks.owner.history().subList(2, 4));
    }

    @Test
    void bothDesksSortRulesByTheTextOfTheIdentifier() {
        // As numbers with a sign, the one that starts with f would come first.
        var low = UUID.fromString("11111111-1111-4111-8111-111111111111");
        var high = UUID.fromString("ffffffff-ffff-4fff-bfff-ffffffffffff");
        var ids = List.of(low, new UUID(0, 1), high, new UUID(0, 2)).iterator();
        var kiblet = new Kiblet(new MemoryStore(), () -> NOW, ids::next);
        var owner = kiblet.forOwner(ALICE);
        owner.makeProject(APPLE, "Apple", Set.of());
        owner.yes(owner.proposeRule(content("a", IN_APPLE)).version());
        owner.yes(owner.proposeRule(content("b", IN_APPLE)).version());
        var sorted = List.of(new RuleId(low), new RuleId(high));

        assertEquals(sorted, owner.rules().stream().map(Rule::id).toList());
        assertEquals(sorted, owner.rulesInForce().stream().map(Rule::id).toList());
        assertEquals(sorted, kiblet.forProject(APPLE, ROBOT).rules().stream().map(GivenRule::rule).toList());
    }

    @Test
    void checkingTheStoreWritesNothing() {
        var store = new MemoryStore();
        var fixture = new DeskFixture(store);
        var before = fixture.owner.history();

        new Kiblet(store, () -> NOW, UUID::randomUUID).checkStore();

        assertEquals(before, fixture.owner.history());
    }

    @ParameterizedTest
    @ValueSource(strings = {"projects", "rule"})
    void aStoreThatFailsToReadProjectsOrARuleFailsTheCheck(String broken) {
        var failure = new StoreFailed("cannot read " + broken, false, null);
        var kiblet = new Kiblet(failing(broken, failure), () -> NOW, UUID::randomUUID);

        assertSame(failure, assertThrows(StoreFailed.class, kiblet::checkStore));
    }

    /** A store whose owner view cannot read its projects or a rule. */
    private static Store failing(String broken, StoreFailed failure) {
        var view = new OwnerView() {
            @Override
            public List<Project> projects() {
                return read("projects");
            }

            @Override
            public List<Rule> rules() {
                throw new AssertionError("the check must not read all rules");
            }

            @Override
            public List<Rule> approved() {
                return List.of();
            }

            @Override
            public Optional<Rule> rule(RuleId rule) {
                return this.<Rule>read("rule").stream().findFirst();
            }

            @Override
            public Optional<Rule> now(RuleId rule) {
                return Optional.empty();
            }

            @Override
            public Optional<Rule> version(VersionId version) {
                return Optional.empty();
            }

            @Override
            public void waiting(Consumer<Rule> each) {
                // Nothing waits.
            }

            @Override
            public List<RuleId> find(String question) {
                return List.of();
            }

            @Override
            public List<KnownSource> sources() {
                return List.of();
            }

            @Override
            public Optional<Noticed> newest(SourceKey source, int number) {
                return Optional.empty();
            }

            @Override
            public MapView map(List<SourceKey> configured) {
                return null;
            }

            @Override
            public Part since(List<SourceKey> configured, FeedPosition after, int most) {
                return null;
            }

            @Override
            public List<Entry> history() {
                return List.of();
            }

            @Override
            public List<ExceptionRequest> exceptions() {
                return List.of();
            }

            @Override
            public Optional<RequestTexts> texts(ExceptionId request) {
                return Optional.empty();
            }

            @Override
            public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
                return List.of();
            }

            private <T> List<T> read(String list) {
                if (list.equals(broken)) {
                    throw failure;
                }
                return List.of();
            }
        };
        return new Store() {
            @Override
            public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
                throw new AssertionError("the check must ask as the owner");
            }

            @Override
            public <T> T ask(Owner asker, Function<OwnerView, T> question) {
                return question.apply(view);
            }

            @Override
            public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
                throw new AssertionError("the check must not change");
            }

            @Override
            public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
                throw new AssertionError("the check must not change");
            }

            @Override
            public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
                throw new AssertionError("the check must not change");
            }

            @Override
            public void close() {}
        };
    }

    /** Each text that a caller can hand over, with a character nobody can see at position 2. */
    static Stream<Arguments> hiddenCharacters() {
        var hidden = "a\u200B";
        var contents = List.of(
                Arguments.of(Field.TEXT, content(hidden, IN_APPLE)),
                Arguments.of(Field.REASON,
                        new Content("a", hidden, Priority.P0, IN_APPLE, Set.of(), Set.of(), List.of())),
                Arguments.of(Field.PATHS,
                        new Content("a", "b", Priority.P0, IN_APPLE, Set.of(), Set.of(hidden), List.of())),
                Arguments.of(Field.SOURCE, content("a", IN_APPLE, new Link.ComesFrom(hidden))),
                Arguments.of(Field.PART, content("a", IN_APPLE,
                        new Link.Replaces(DeskFixture.NO_VERSION, Optional.of(hidden)))));
        var calls = contents.stream().flatMap(row -> {
            var field = (Field) row.get()[0];
            var content = (Content) row.get()[1];
            return Stream.of(
                    row(field, "new rule by the project", (desks, rule) -> desks.apple.proposeRule(content)),
                    row(field, "new version by the project",
                            (desks, rule) -> desks.apple.proposeVersion(rule, content)),
                    row(field, "new rule by the owner", (desks, rule) -> desks.owner.proposeRule(content)),
                    row(field, "new version by the owner",
                            (desks, rule) -> desks.owner.proposeVersion(rule, content)));
        });
        var sent = List.of("a", hidden);
        return Stream.concat(calls, Stream.of(
                row(Field.SEARCH_WORDS, "new rule by the project", (desks, rule) ->
                        desks.apple.proposeRule(content("a", IN_APPLE), sent, (_, _) -> { })),
                row(Field.SEARCH_WORDS, "new version by the project", (desks, rule) ->
                        desks.apple.proposeVersion(rule, content("a", IN_APPLE), sent, (_, _) -> { })),
                row(Field.PROJECT_NAME, "project made",
                        (desks, rule) -> desks.owner.makeProject(new ProjectId("cherry"), hidden, Set.of())),
                row(Field.PROJECT_NAME, "project changed",
                        (desks, rule) -> desks.owner.changeProject(APPLE, hidden, kinds("build"))),
                row(Field.IDENTITY_NAME, "desk of a project",
                        (desks, rule) -> kiblet().forProject(APPLE, new Identity(hidden, Identity.Kind.AGENT))),
                row(Field.IDENTITY_NAME, "desk of the owner",
                        (desks, rule) -> kiblet().forOwner(new Identity(hidden, Identity.Kind.PERSON)))));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("hiddenCharacters")
    void refusesACharacterThatNobodyCanSee(Field field, String where, Call call) {
        var rule = desks.apple.proposeRule(content("fine", IN_APPLE)).rule();

        desks.assertRefused(new Reason.BadCharacter(field, 2, 0x200B), () -> call.make(desks, rule));
    }

    interface Call {
        void make(DeskFixture desks, RuleId rule);
    }

    private static Arguments row(Field field, String where, Call call) {
        return Arguments.of(field, where, call);
    }

    private static Kiblet kiblet() {
        return new Kiblet(new MemoryStore(), () -> NOW, UUID::randomUUID);
    }

    private static Reason refusal(Runnable call) {
        return assertThrows(Refused.class, call::run).reason();
    }
}
