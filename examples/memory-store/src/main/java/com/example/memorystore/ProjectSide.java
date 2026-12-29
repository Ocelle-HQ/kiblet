// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** What one project reads and proposes, during one call. */
record ProjectSide(List<Entry> entries, ProjectId asker) implements ProjectChanges {

    @Override
    public Optional<Project> project() {
        return Projects.in(entries).stream().filter(project -> project.id().equals(asker)).findFirst();
    }

    @Override
    public List<VisibleRule> rules() {
        var book = new RuleBook(entries);
        return book.rules().stream()
                .filter(rule -> rule.versions().stream().anyMatch(this::isForAsker))
                .map(rule -> visible(rule, book.wasEverInForce(rule)))
                .toList();
    }

    /** The entry names the project that called. */
    @Override
    public void propose(Instant at, Identity by, Act.Proposed proposed) {
        entries.add(new Entry(at, by, Optional.of(asker), proposed));
    }

    /** Only the versions for the asker are shown. The three facts are about the whole rule. */
    private VisibleRule visible(Rule rule, boolean everInForce) {
        var shown = rule.versions().stream().filter(this::isForAsker).map(this::visible).toList();
        var leftOut = shown.size() < rule.versions().size();
        var firstByAsker = rule.versions().stream()
                .anyMatch(version -> version.number() == 1 && isByAsker(version));
        return new VisibleRule(rule.id(), shown, leftOut, firstByAsker, everInForce);
    }

    private VisibleVersion visible(Version version) {
        return new VisibleVersion(version.id(), version.number(), version.content(), version.state(),
                isByAsker(version), version.publicPermission().isPresent());
    }

    private boolean isForAsker(Version version) {
        return switch (version.content().reach()) {
            case Reach.AllProjects all -> true;
            case Reach.OneProject one -> one.project().equals(asker);
        };
    }

    private boolean isByAsker(Version version) {
        return version.proposedFor().equals(Optional.of(asker));
    }
}
