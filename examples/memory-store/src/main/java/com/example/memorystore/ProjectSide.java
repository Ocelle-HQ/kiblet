// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.VisibleReport;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** What one project reads, proposes and marks, during one call. */
record ProjectSide(Memory.Data data, ProjectId asker) implements ProjectChanges {

    @Override
    public Optional<Project> project() {
        return Projects.in(data.entries()).stream().filter(project -> project.id().equals(asker)).findFirst();
    }

    @Override
    public List<VisibleRule> rules() {
        var book = new RuleBook(data.entries());
        var own = Projects.proposalsOf(asker, data.entries());
        return book.rules().stream()
                .filter(rule -> rule.versions().stream().anyMatch(this::isForAsker))
                .map(rule -> visible(rule, own, book.wasEverInForce(rule)))
                .toList();
    }

    /** The entry names the project that called. */
    @Override
    public void propose(Instant at, Identity by, Act.Proposed proposed) {
        data.entries().add(new Entry(at, by, Optional.of(asker), proposed));
    }

    /**
     * The sources of other projects are left out before their records are read, so that the time of a reply does not
     * show how much others have. A database asks only for the rows of the asker.
     */
    @Override
    public List<VisibleReport> reports() {
        return data.sources().entrySet().stream()
                .filter(source -> source.getKey().project().map(asker::equals).orElse(true))
                .flatMap(source -> reports(source.getKey(), source.getValue()))
                .toList();
    }

    @Override
    public void dealtWith(Instant at, Identity by, EntryId report) {
        data.mark(report, new Mark(Optional.of(asker), by, at));
    }

    private Stream<VisibleReport> reports(SourceKey source, Records records) {
        var newest = records.newest();
        return records.reported().entrySet().stream()
                .map(reported -> new VisibleReport(source, reported.getValue(), newest.get(reported.getKey()),
                        isDealtWith(reported.getValue().id())));
    }

    /** A mark of the asker or of the owner. No other project's mark is looked at. */
    private boolean isDealtWith(EntryId report) {
        var marks = data.marks().getOrDefault(report, Map.of());
        return marks.containsKey(Optional.of(asker)) || marks.containsKey(Optional.empty());
    }

    /** Only the versions for the asker are shown. The three facts are about the whole rule. */
    private VisibleRule visible(Rule rule, Set<VersionId> own, boolean everInForce) {
        var shown = rule.versions().stream().filter(this::isForAsker)
                .map(version -> visible(version, own.contains(version.id()))).toList();
        var leftOut = shown.size() < rule.versions().size();
        var firstByAsker = rule.versions().stream()
                .anyMatch(version -> version.number() == 1 && own.contains(version.id()));
        return new VisibleRule(rule.id(), shown, leftOut, firstByAsker, everInForce);
    }

    private VisibleVersion visible(Version version, boolean isByAsker) {
        return new VisibleVersion(version.id(), version.number(), version.content(), version.state(),
                isByAsker, version.publicPermission().isPresent());
    }

    private boolean isForAsker(Version version) {
        return switch (version.content().reach()) {
            case Reach.AllProjects all -> true;
            case Reach.OneProject one -> one.project().equals(asker);
        };
    }

    @Override
    public List<ExceptionRequest> exceptions() {
        return data.exceptions().of(asker, data.entries()).map(Exceptions.KeptRequest::request).toList().reversed();
    }

    /** Only of a request that {@link #exceptions} gives. */
    @Override
    public Optional<RequestTexts> texts(ExceptionId request) {
        return data.exceptions().of(asker, data.entries()).filter(asked -> asked.request().id().equals(request))
                .map(Exceptions.KeptRequest::texts).findFirst();
    }

    @Override
    public boolean hasDrift(String digest) {
        return data.exceptions().hasDrift(asker, data.entries(), digest);
    }

    @Override
    public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
            String digest) {
        data.exceptions().ask(data.entries().size(), asker, at, by, request, about, texts, digest);
    }

    @Override
    public void drift(Instant at, Identity by, DriftReport report, String digest) {
        data.exceptions().drift(data.entries().size(), asker, at, by, report, digest);
    }
}
