// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NO_VERSION;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.source.EntryId;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The last question of the caller, inside every change of the owner's desk. */
class AllowedTest {

    private static final VersionId MINE = new VersionId(new UUID(8, 1));
    private static final RuntimeException NO_LONGER = new IllegalArgumentException("no longer allowed");

    final SourceFixture source = new SourceFixture();
    private final Proposal inForce = source.desks.inForce("a", IN_APPLE);
    private final Proposal waiting = source.owner.proposeRule(content("b", IN_APPLE));
    private final ExceptionId asked = ExceptionFixture.ask(source.apple, inForce, ExceptionFixture.CASE_1, "a");
    private final ExceptionId allowed =
            ExceptionFixture.allowed(source.desks, inForce, ExceptionFixture.CASE_1, "b");

    AllowedTest() {
        source.put(1, "Accepted.", "We do.").put(2, "draft", "Accepted.", "We do.").readOnce();
    }

    /** Every method that changes something, with a call that is accepted. */
    Map<String, Consumer<OwnerDesk>> changes() {
        var version = waiting.version();
        var question = source.question(2);
        var report = source.report(1);
        var calls = new TreeMap<String, Consumer<OwnerDesk>>();
        calls.put("makeProject(ProjectId,String,Set)",
                desk -> desk.makeProject(new ProjectId("cherry"), "Cherry", Set.of()));
        calls.put("changeProject(ProjectId,String,Set)", desk -> desk.changeProject(APPLE, "Red", Set.of()));
        calls.put("setPublic(ProjectId,boolean)", desk -> desk.setPublic(APPLE, true));
        calls.put("proposeRule(Content)", desk -> desk.proposeRule(content("c", IN_APPLE)));
        calls.put("proposeVersion(RuleId,Content)",
                desk -> desk.proposeVersion(inForce.rule(), content("c", IN_APPLE)));
        calls.put("writeAndApprove(VersionId,Optional,Optional,Content,boolean)", desk -> desk.writeAndApprove(
                MINE, Optional.empty(), Optional.empty(), content("c", IN_APPLE), false));
        calls.put("yes(VersionId)", desk -> desk.yes(version));
        calls.put("yes(VersionId,boolean)", desk -> desk.yes(version, false));
        calls.put("no(VersionId)", desk -> desk.no(version));
        calls.put("no(List)", desk -> desk.no(List.of(version)));
        calls.put("withdraw(VersionId)", desk -> desk.withdraw(inForce.version()));
        calls.put("allowInPublic(VersionId)", desk -> desk.allowInPublic(inForce.version()));
        calls.put("dealtWith(EntryId)", desk -> desk.dealtWith(report));
        calls.put("answer(QuestionId,EntryId,boolean)", desk -> desk.answer(question.id(), question.entry(), true));
        calls.put("yes(ExceptionId)", desk -> desk.yes(asked));
        calls.put("no(ExceptionId)", desk -> desk.no(asked));
        calls.put("withdraw(ExceptionId)", desk -> desk.withdraw(allowed));
        return calls;
    }

    Map<String, Consumer<OwnerDesk>> questions() {
        var known = new TreeMap<String, Consumer<OwnerDesk>>(Map.of(
                "exceptions()", OwnerDesk::exceptions,
                "exceptionsWithRules()", OwnerDesk::exceptionsWithRules,
                "exception(ExceptionId)", desk -> desk.exception(asked),
                "drift(Optional,Optional,int)", desk -> desk.drift(Optional.empty(), Optional.empty(), 1)));
        known.putAll(Map.of("projects()", OwnerDesk::projects, "rulesInForce()", OwnerDesk::rulesInForce,
                "waitingProposals()", OwnerDesk::waitingProposals, "rules()", OwnerDesk::rules,
                "rule(RuleId)", desk -> desk.rule(inForce.rule()), "history()", OwnerDesk::history,
                "sources()", OwnerDesk::sources, "look(VersionId)", desk -> desk.look(waiting.version()),
                "preview(VersionId)", desk -> desk.preview(waiting.version())));
        known.put("search(String,long,int)", desk -> desk.search("a", 0, 1));
        known.put("whatAgentsGet(ProjectId,List)", desk -> desk.whatAgentsGet(APPLE, List.of()));
        known.put("endedRules()", OwnerDesk::endedRules);
        known.put("waitingProposals(Predicate,Comparator,int)", desk ->
                desk.waitingProposals(_ -> true, Comparator.comparing(rule -> rule.id().value()), 1));
        overview(known);
        return known;
    }

    private void overview(Map<String, Consumer<OwnerDesk>> known) {
        var record = ItemId.ofRecord(SourceFixture.TEAM, 1);
        known.put("mapGroups(Choice,By,Optional,int)",
                desk -> desk.mapGroups(Choice.EVERYTHING, By.REACH, Optional.empty(), 1));
        known.put("mapConnections(Choice,By,Optional,int)",
                desk -> desk.mapConnections(Choice.EVERYTHING, By.KIND, Optional.empty(), 1));
        known.put("mapRules(Choice,Optional,int)", desk -> desk.mapRules(Choice.EVERYTHING, Optional.empty(), 1));
        known.put("mapRule(RuleId)", desk -> desk.mapRule(inForce.rule()));
        known.put("mapItemsOf(RuleId,Optional,int)", desk -> desk.mapItemsOf(inForce.rule(), Optional.empty(), 1));
        known.put("mapClashesOf(RuleId,Optional,int)", desk -> desk.mapClashesOf(inForce.rule(), Optional.empty(), 1));
        known.put("mapItemsWithoutRule(Optional,Optional,Optional,int)",
                desk -> desk.mapItemsWithoutRule(Optional.empty(), Optional.empty(), Optional.empty(), 1));
        known.put("mapItem(ItemId)", desk -> desk.mapItem(record));
        known.put("mapRulesFrom(ItemId,Optional,int)", desk -> desk.mapRulesFrom(record, Optional.empty(), 1));
        known.put("mapHanging(ItemId,boolean,Optional,int)",
                desk -> desk.mapHanging(record, true, Optional.empty(), 1));
    }

    private static Set<String> methods() {
        return Arrays.stream(OwnerDesk.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers())).map(AllowedTest::signature)
                .collect(Collectors.toSet());
    }

    private static String signature(Method method) {
        return method.getName() + Arrays.stream(method.getParameterTypes()).map(Class::getSimpleName)
                .collect(Collectors.joining(",", "(", ")"));
    }

    private static Set<String> changing() {
        return new AllowedTest().changes().keySet();
    }

    private List<Object> stored() {
        return List.of(source.owner.projects(), source.owner.history(), source.owner.sources(),
                source.owner.exceptions());
    }

    /** A new method is in neither list, so this is red until somebody has decided. */
    @Test
    void everyMethodOfTheDeskIsAChangeOrAQuestion() {
        var known = new HashSet<>(changes().keySet());
        known.addAll(questions().keySet());

        assertEquals(methods(), known);
    }

    @ParameterizedTest
    @MethodSource("changing")
    void whatIsNoLongerAllowedChangesNothing(String method) {
        var change = changes().get(method);
        var before = stored();
        var refusing = source.kiblet.forOwner(ALICE, () -> {
            throw NO_LONGER;
        });

        assertSame(NO_LONGER, assertThrows(RuntimeException.class, () -> change.accept(refusing)));

        assertEquals(before, stored());
    }

    /** Inside: a store refuses a call from inside another call on the same thread. */
    @ParameterizedTest
    @MethodSource("changing")
    void theQuestionIsAskedOnceInsideTheChange(String method) {
        var change = changes().get(method);
        var before = stored();
        var asked = new AtomicInteger();
        var allowing = source.kiblet.forOwner(ALICE, () -> {
            assertThrows(IllegalStateException.class, source.owner::projects, "asked outside the change");
            asked.incrementAndGet();
        });

        change.accept(allowing);

        assertEquals(1, asked.get());
        assertNotEquals(before, stored());
    }

    @Test
    void readingNeedsNoLastQuestion() {
        var desk = source.kiblet.forOwner(ALICE, () -> {
            throw NO_LONGER;
        });

        questions().forEach((method, question) -> assertDoesNotThrow(() -> question.accept(desk), method));
    }

    /** So somebody who is no longer allowed learns nothing from the refusal of the core. */
    @Test
    void theQuestionComesBeforeTheRefusalsOfTheChange() {
        var question = source.question(2);
        var unknown = new EntryId(new UUID(9, 3));
        var nobodys = new ExceptionId(new UUID(9, 3));
        var desk = source.kiblet.forOwner(ALICE, () -> {
            throw NO_LONGER;
        });

        for (Runnable call : List.<Runnable>of(() -> desk.yes(NO_VERSION), () -> desk.no(List.of(NO_VERSION)),
                () -> desk.proposeVersion(inForce.rule(), content("a", IN_APPLE)), () -> desk.withdraw(NO_VERSION),
                () -> desk.dealtWith(unknown), () -> desk.answer(question.id(), unknown, true),
                () -> desk.yes(nobodys), () -> desk.no(nobodys), () -> desk.withdraw(nobodys))) {
            assertSame(NO_LONGER, assertThrows(RuntimeException.class, call::run));
        }
    }
}
