// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.Signed;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** What the owner reads and adds, during one call. */
record OwnerSide(Memory.Data data, Identity owner) implements OwnerChanges {

    @Override
    public List<Project> projects() {
        return Projects.in(data.entries());
    }

    @Override
    public List<Rule> rules() {
        return new RuleBook(data.entries()).rules();
    }

    @Override
    public List<Entry> history() {
        return List.copyOf(data.entries());
    }

    /** The entry names the owner who called, and no project. */
    @Override
    public void add(Instant at, Act act) {
        data.entries().add(new Entry(at, owner, Optional.empty(), act));
    }

    @Override
    public List<KnownSource> sources() {
        return data.sources().entrySet().stream()
                .map(source -> source.getValue().known(source.getKey(), data.marks()))
                .toList();
    }

    /** A mark of the owner has no project. */
    @Override
    public void dealtWith(Instant at, EntryId report) {
        data.mark(report, new Mark(Optional.empty(), owner, at));
    }

    /** The entry is added as a reading adds one, and the answer with it. */
    @Override
    public void answer(Instant at, SourceKey source, Noticed now, boolean yes) {
        var answer = new Answer(yes, owner, at);
        data.sources().put(source, data.records(source).with(at, now, Optional.of(answer)));
    }

    @Override
    public List<ExceptionRequest> exceptions() {
        return data.exceptions().all(data.entries());
    }

    @Override
    public Optional<RequestTexts> texts(ExceptionId request) {
        return data.exceptions().asked().stream().filter(asked -> asked.request().id().equals(request))
                .map(Exceptions.KeptRequest::texts).findFirst();
    }

    @Override
    public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
        return data.exceptions().drift(project, before, most);
    }

    @Override
    public void answer(Instant at, ExceptionId request, boolean yes) {
        data.exceptions().answer(request, new Answer(yes, owner, at));
    }

    @Override
    public void withdraw(Instant at, ExceptionId request) {
        data.exceptions().withdraw(request, new Signed(owner, at));
    }
}
