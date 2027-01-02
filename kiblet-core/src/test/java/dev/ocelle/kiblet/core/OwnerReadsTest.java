// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.lang.ref.WeakReference;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** FR-007 of {@code kitty-specs/kiblet-old-proposals-01MB4SC5/spec.md}: no call of the owner loads every rule. */
class OwnerReadsTest {

    private static final Comparator<Rule> BY_ID = Comparator.comparing(rule -> rule.id().value());

    private static Kiblet withoutTheWhole(Store store) {
        return without(Set.of("rules", "history"), store);
    }

    private static Kiblet without(Set<String> questions, Store store) {
        var watched = WatchedStore.of(store, (question, _) -> {
            if (questions.contains(question)) {
                throw new AssertionError("it reads too much: " + question);
            }
        });
        return new Kiblet(watched, () -> NOW, UUID::randomUUID,
                List.of(new Source(SourceFixture.TEAM, false, Optional.empty())));
    }

    static Stream<String> methods() {
        var known = new AllowedTest();
        return Stream.concat(known.changes().keySet().stream(), known.questions().keySet().stream())
                .filter(method -> !Set.of("rules()", "history()").contains(method));
    }

    @ParameterizedTest
    @MethodSource("methods")
    void noMethodButTheTwoReadsAllRules(String method) {
        var known = new AllowedTest();
        var calls = known.changes();
        calls.putAll(known.questions());

        assertDoesNotThrow(() -> calls.get(method)
                .accept(withoutTheWhole(known.source.store).forOwner(ALICE)));
    }

    @Test
    void aPreviewDoesNotReadTheOtherApprovedRules() {
        var store = new MemoryStore();
        var desks = new DeskFixture(store);
        var waits = desks.owner.proposeRule(content("waits", IN_APPLE)).version();

        assertDoesNotThrow(() -> without(Set.of("approved"), store).forOwner(ALICE).preview(waits));
    }

    /** NFR-003 of {@code kitty-specs/kiblet-origin-01MB7J49/spec.md}: a text for each entry of the part, and no other. */
    @Test
    void theOverviewReadsOnlyTheTextsOfItsPart() {
        var source = new SourceFixture();
        for (var number = 1; number < 6; number++) {
            source.put(number, "Accepted.", "We do.");
            source.desks.inForce("rule " + number, IN_APPLE);
        }
        source.read();
        var asked = new ArrayList<String>();
        var owner = new Kiblet(WatchedStore.of(source.store, (question, _) -> asked.add(question)), () -> NOW,
                UUID::randomUUID, List.of(new Source(SourceFixture.TEAM, false, Optional.empty()))).forOwner(ALICE);

        assertEquals(3, owner.mapRules(Choice.EVERYTHING, Optional.empty(), 3).answer().size());
        assertEquals(List.of("map", "now", "now", "now", "projects"), asked);
        asked.clear();
        assertEquals(2, owner.mapItemsWithoutRule(Optional.empty(), Optional.empty(), Optional.empty(), 2).answer()
                .size());
        assertEquals(List.of("map", "newest", "newest", "projects"), asked);
    }

    @Test
    void theCheckOfTheStoreReadsNoRules() {
        var store = new MemoryStore();
        new DeskFixture(store);

        assertDoesNotThrow(withoutTheWhole(store)::checkStore);
    }

    @Test
    void theFirstWaitingProposalsAreThoseThatAreWantedInTheOrderThatIsAskedFor() {
        var desks = new DeskFixture();
        var waiting = IntStream.range(0, 9).mapToObj(number -> desks.owner.proposeRule(
                content("rule " + number, number % 2 == 0 ? IN_APPLE : EVERYWHERE))).toList();
        desks.owner.no(waiting.get(8).version());
        desks.inForce("in force", IN_APPLE);

        var first = desks.owner.waitingProposals(
                rule -> rule.versions().getFirst().content().reach().equals(IN_APPLE), BY_ID.reversed(), 3);

        assertEquals(Stream.of(6, 4, 2).map(waiting::get)
                .map(proposal -> new Rule(proposal.rule(), List.of(desks.version(proposal)))).toList(), first);
        assertEquals(List.of(), desks.owner.waitingProposals(_ -> true, BY_ID, 0));
        assertEquals(8, desks.owner.waitingProposals(_ -> true, BY_ID, 9).size());
    }

    @Test
    void theRulesThatEndedShowTheVersionThatWasInForceLast() {
        var desks = new DeskFixture();
        desks.inForce("in force", IN_APPLE);
        desks.owner.proposeRule(content("waits", IN_APPLE));
        desks.owner.no(desks.owner.proposeRule(content("rejected", IN_APPLE)).version());
        var first = desks.inForce("first", IN_APPLE);
        var second = desks.inForce(first, "second", IN_APPLE);
        desks.owner.withdraw(second.version());
        desks.owner.no(desks.owner.proposeVersion(first.rule(), content("third", IN_APPLE)).version());
        var again = desks.inForce("again", IN_APPLE);
        desks.inForce(again, "in force again", IN_APPLE);

        assertEquals(List.of(new Rule(first.rule(), List.of(desks.version(second)))), desks.owner.endedRules());
    }

    /** What a store gives is garbage at once, unless the answer has it. */
    @Test
    void theFirstWaitingProposalsAreAllThatIsKept() {
        var given = new ArrayList<WeakReference<Rule>>();
        var kept = new ArrayList<Long>();
        var store = WatchedStore.of(new MemoryStore(), (question, arguments) -> {
            if (question.equals("waiting")) {
                for (var number = 0; number < 1_000; number++) {
                    var rule = waiting(number * 7 % 1_000);
                    given.add(new WeakReference<>(rule));
                    WatchedStore.give(arguments[0], rule);
                }
                System.gc();
                kept.add(given.stream().filter(rule -> rule.get() != null).count());
            }
        });

        var first = new Kiblet(store, () -> NOW, UUID::randomUUID).forOwner(ALICE)
                .waitingProposals(_ -> true, BY_ID, 21);

        assertEquals(IntStream.range(0, 21).mapToObj(number -> new RuleId(new UUID(0, number))).toList(),
                first.stream().map(Rule::id).toList());
        // The loop can still hold the last one.
        assertTrue(kept.getFirst() <= 22, () -> kept + " are kept");
    }

    private static Rule waiting(int number) {
        return new Rule(new RuleId(new UUID(0, number)), List.of(new Version(new VersionId(new UUID(1, number)), 1,
                content("rule " + number, IN_APPLE), ALICE, Instant.EPOCH, Optional.empty(), State.WAITING,
                Optional.empty(), Optional.empty())));
    }
}
