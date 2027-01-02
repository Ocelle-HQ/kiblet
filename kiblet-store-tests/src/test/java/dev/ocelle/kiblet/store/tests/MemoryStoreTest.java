// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.Store;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class MemoryStoreTest extends StoreContract {

    @Override
    protected Supplier<Store> newPlace() {
        var place = new MemoryStore.Place();
        return () -> new MemoryStore(place);
    }

    /** The port promises no order, so a core that forgets to sort must fail on this store. */
    @Test
    void listsProjectsRulesAndVersionsInReverse() {
        var owner = new Owner(new Identity("Alice", Identity.Kind.PERSON));
        try (var store = new MemoryStore()) {
            store.change(owner, changes -> {
                changes.add(Samples.at(1), new Act.ProjectMade(Samples.project(Samples.APPLE, "Apple", false)));
                changes.add(Samples.at(2), new Act.ProjectMade(Samples.project(Samples.BANANA, "Banana", false)));
                var content = Samples.content("text", Samples.EVERYWHERE);
                changes.add(Samples.at(3), Samples.proposed(1, 11, 1, content));
                changes.add(Samples.at(4), Samples.proposed(1, 12, 2, content));
                changes.add(Samples.at(5), Samples.proposed(2, 21, 1, content));
                for (var version : List.of(11, 12, 21)) {
                    changes.add(Samples.at(6), Samples.approved(version));
                }
                return null;
            });

            var projects = store.ask(owner, OwnerView::projects);
            var rules = store.ask(owner, OwnerView::rules);
            var seen = store.ask(Samples.APPLE, ProjectView::approved);

            assertEquals(List.of(Samples.BANANA, Samples.APPLE), projects.stream().map(p -> p.id()).toList());
            assertEquals(List.of(Samples.rule(2), Samples.rule(1)), rules.stream().map(r -> r.id()).toList());
            assertEquals(List.of(2, 1), rules.get(1).versions().stream().map(v -> v.number()).toList());
            assertEquals(List.of(Samples.rule(2), Samples.rule(1)), seen.stream().map(r -> r.id()).toList());
            assertEquals(List.of(2, 1), seen.get(1).versions().stream().map(v -> v.number()).toList());
        }
    }

    @Test
    void listsSourcesRecordsMarksAndReportsInReverse() {
        var owner = new Owner(new Identity("Alice", Identity.Kind.PERSON));
        var first = new SourceKey("first", "a", "b", "f", Optional.empty());
        var second = new SourceKey("second", "a", "b", "f", Optional.empty());
        try (var store = new MemoryStore()) {
            for (var key : List.of(first, second)) {
                store.change(key, changes -> {
                    changes.noticed(Samples.at(1), entry(key.name() + 1, 1));
                    changes.noticed(Samples.at(1), entry(key.name() + 2, 2));
                    return null;
                });
            }
            var marked = store.ask(owner, OwnerView::sources).getFirst().records().getFirst().newest().id();
            store.change(Samples.APPLE, changes -> {
                changes.dealtWith(Samples.at(2), Samples.ROBOT, marked);
                return null;
            });
            store.change(owner, changes -> {
                changes.dealtWith(Samples.at(3), marked);
                return null;
            });

            var sources = store.ask(owner, OwnerView::sources);
            var reports = store.ask(Samples.APPLE, ProjectView::reports);

            assertEquals(List.of(second, first), sources.stream().map(KnownSource::key).toList());
            var records = sources.getFirst().records();
            assertEquals(List.of(2, 1), records.stream().map(record -> record.newest().number()).toList());
            assertEquals(List.of(Optional.empty(), Optional.of(Samples.APPLE)),
                    records.getFirst().marks().stream().map(Mark::project).toList());
            assertEquals(List.of("second2", "second1", "first2", "first1"),
                    reports.stream().map(report -> report.reported().file()).toList());
        }
    }

    @Test
    void refusesAnAnswerWithoutAQuestionAndAMarkOfAnUnknownEntry() {
        var owner = new Owner(new Identity("Alice", Identity.Kind.PERSON));
        var source = new SourceKey("first", "a", "b", "f", Optional.empty());
        var entry = entry("a", 1);
        try (var store = new MemoryStore()) {
            assertThrows(IllegalArgumentException.class, () -> store.change(owner, changes -> {
                changes.answer(Samples.at(1), source, entry, true);
                return null;
            }));
            assertThrows(IllegalArgumentException.class, () -> store.change(owner, changes -> {
                changes.dealtWith(Samples.at(1), entry.id());
                return null;
            }));
            assertThrows(IllegalArgumentException.class, () -> store.change(Samples.APPLE, changes -> {
                changes.dealtWith(Samples.at(1), Samples.ROBOT, entry.id());
                return null;
            }));
        }
    }

    private static Noticed entry(String file, int number) {
        return new Noticed(new EntryId(UUID.randomUUID()), number, file, "r", "t",
                "standings 1\nwhole COUNTS\n", Optional.of(ReportKind.NEW), Optional.empty());
    }
}
