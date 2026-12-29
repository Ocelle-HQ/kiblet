// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.Store;
import java.util.List;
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
                return null;
            });

            var projects = store.ask(owner, OwnerView::projects);
            var rules = store.ask(owner, OwnerView::rules);
            var seen = store.ask(Samples.APPLE, ProjectView::rules);

            assertEquals(List.of(Samples.BANANA, Samples.APPLE), projects.stream().map(p -> p.id()).toList());
            assertEquals(List.of(Samples.rule(2), Samples.rule(1)), rules.stream().map(r -> r.id()).toList());
            assertEquals(List.of(2, 1), rules.get(1).versions().stream().map(v -> v.number()).toList());
            assertEquals(List.of(Samples.rule(2), Samples.rule(1)), seen.stream().map(r -> r.id()).toList());
            assertEquals(List.of(2, 1), seen.get(1).versions().stream().map(v -> v.number()).toList());
        }
    }
}
