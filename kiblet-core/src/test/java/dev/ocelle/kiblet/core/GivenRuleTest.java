// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.store.Entry;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What a project is told has no place for a person, a time, a state or a position in the history. */
class GivenRuleTest {

    @ParameterizedTest
    @ValueSource(classes = {GivenRule.class, Proposal.class})
    void aReplyToAProjectHasNoPlaceForWhatItMayNotKnow(Class<?> reply) {
        assertEquals(Set.of(), forbidden(reply));
    }

    @Test
    void theWalkReachesTheLinks() {
        assertTrue(parts(GivenRule.class).contains("Replaces.part: String"), parts(GivenRule.class).toString());
    }

    @Test
    void theWalkFindsEachOfThem() {
        record Person(List<Identity> people) {}
        record Time(Instant at) {}
        record Standing(Set<State> states) {}
        record Position(Proposal proposal, long position) {}

        assertEquals(Set.of("Person.people: Identity"), forbidden(Person.class));
        assertEquals(Set.of("Time.at: Instant"), forbidden(Time.class));
        assertEquals(Set.of("Standing.states: State"), forbidden(Standing.class));
        assertEquals(Set.of("Position.position: long"), forbidden(Position.class));
        assertTrue(forbidden(Entry.class).contains("Entry.by: Identity"));
    }

    /** The only number that a project gets is that of a version within its rule. */
    private static Set<String> forbidden(Class<?> type) {
        var forbidden = new HashSet<>(parts(type));
        forbidden.removeIf(part -> {
            var name = part.substring(part.indexOf(": ") + 2);
            var isNumber = Set.of("int", "long", "Integer", "Long").contains(name);
            return !Set.of("Identity", "State", "Instant").contains(name)
                    && (!isNumber || part.endsWith(".number: int"));
        });
        return forbidden;
    }

    /** Every part of a record, of its parts and of what these hold, as "Record.part: Type". */
    private static Set<String> parts(Class<?> type) {
        var parts = new HashSet<String>();
        walk("", type, parts);
        return parts;
    }

    private static void walk(String part, Type type, Set<String> parts) {
        if (type instanceof ParameterizedType generic) {
            for (var argument : generic.getActualTypeArguments()) {
                walk(part, argument, parts);
            }
            return;
        }
        var of = (Class<?>) type;
        if (!part.isEmpty() && !parts.add(part + ": " + of.getSimpleName())) {
            return;
        }
        if (of.isRecord()) {
            for (var component : of.getRecordComponents()) {
                walk(of.getSimpleName() + "." + component.getName(), component.getGenericType(), parts);
            }
        } else if (of.isSealed()) {
            for (var subclass : of.getPermittedSubclasses()) {
                walk(part, subclass, parts);
            }
        }
    }
}
