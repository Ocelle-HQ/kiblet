// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** What the owner reads and adds, during one call. */
record OwnerSide(List<Entry> entries, Identity owner) implements OwnerChanges {

    @Override
    public List<Project> projects() {
        return Projects.in(entries);
    }

    @Override
    public List<Rule> rules() {
        return new RuleBook(entries).rules();
    }

    @Override
    public List<Entry> history() {
        return List.copyOf(entries);
    }

    /** The entry names the owner who called, and no project. */
    @Override
    public void add(Instant at, Act act) {
        entries.add(new Entry(at, owner, Optional.empty(), act));
    }
}
