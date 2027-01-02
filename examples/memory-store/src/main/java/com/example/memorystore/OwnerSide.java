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
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.Signed;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.search.Question;
import dev.ocelle.kiblet.core.search.Ranking;
import dev.ocelle.kiblet.core.search.Standing;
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
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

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
    public List<Rule> approved() {
        return rules(version -> version.answer().filter(Answer::yes).isPresent());
    }

    @Override
    public Optional<Rule> rule(RuleId id) {
        return rules().stream().filter(rule -> rule.id().equals(id)).findFirst();
    }

    @Override
    public Optional<Rule> now(RuleId id) {
        return rule(id).map(rule -> {
            var now = rule.versions().stream().filter(version -> version.state() == State.WAITING
                    || version.state() == State.IN_FORCE).toList();
            return new Rule(id, now.isEmpty() ? List.of(rule.versions().getLast()) : now);
        });
    }

    @Override
    public Optional<Rule> version(VersionId id) {
        return rules(version -> version.id().equals(id)).stream().findFirst();
    }

    /** A database reads these a few at a time. */
    @Override
    public void waiting(Consumer<Rule> each) {
        rules(version -> version.state() == State.WAITING).forEach(each);
    }

    /** By every version, whatever became of it, also by its search words. */
    @Override
    public List<RuleId> find(String question) {
        var book = new RuleBook(data.entries());
        var versions = book.findable(version -> true, version -> true);
        return Ranking.all(Question.of(question), word -> RuleBook.having(word, versions),
                equal -> book.rules().stream().collect(Collectors.toMap(Rule::id, rule -> Standing.forOwner(
                        rule.versions().stream().map(Version::state).toList()))));
    }

    /** Each rule with the versions that are wanted. */
    private List<Rule> rules(Predicate<Version> wanted) {
        return rules().stream()
                .map(rule -> new Rule(rule.id(), rule.versions().stream().filter(wanted).toList()))
                .filter(rule -> !rule.versions().isEmpty())
                .toList();
    }

    @Override
    public Optional<Noticed> newest(SourceKey source, int number) {
        return Optional.ofNullable(data.records(source).newest().get(number));
    }

    @Override
    public MapView map(List<SourceKey> configured) {
        return new MapSide(data, configured);
    }

    @Override
    public Part since(List<SourceKey> configured, FeedPosition after, int most) {
        return FeedSide.since(data, configured, after, most);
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
        data.add(source, at, now, Optional.of(answer));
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
