// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One source for all projects with a folder that a test changes, two private projects, and the owner. Reports and
 * questions are given as short texts, such as "1 CHANGED: 1 COUNTS, 2 NO_LONGER_COUNTS by 3" and "1: whole, 2".
 * A test can configure other sources; they read the same folder. {@link #on} says which one is meant from then on.
 */
final class SourceFixture {

    static final SourceKey TEAM = key("team", Optional.empty());

    static final String THREE = "1. One.\n2. Two.\n3. Three.";

    final Store store;
    final DeskFixture desks;
    final Map<String, FileAt> files = new TreeMap<>();
    Kiblet kiblet;
    OwnerDesk owner;
    ProjectDesk apple;
    ProjectDesk banana;
    Instant time = NOW;
    int revision;
    int ids;
    private List<SourceKey> configured = List.of();
    /** One for each source, as in the server. */
    private final Map<SourceKey, ReadingDesk> readers = new HashMap<>();
    private SourceKey current = TEAM;

    SourceFixture() {
        this(new MemoryStore());
    }

    SourceFixture(Store store) {
        this.store = store;
        desks = new DeskFixture(store);
        configure(new Source(TEAM, false, Optional.empty()));
    }

    static SourceKey key(String name, Optional<ProjectId> project) {
        return new SourceKey(name, "/repos/" + name, "main", "adr", project);
    }

    /** As after a start of the server with these settings. */
    void configure(Source... sources) {
        kiblet = new Kiblet(store, () -> time, () -> new UUID(1, ++ids), List.of(sources));
        owner = kiblet.forOwner(ALICE);
        apple = kiblet.forProject(APPLE, ROBOT);
        banana = kiblet.forProject(BANANA, ROBOT);
        configured = Stream.of(sources).map(Source::key).toList();
        readers.clear();
    }

    SourceFixture on(SourceKey source) {
        current = source;
        return this;
    }

    ReadingDesk reader(SourceKey source) {
        return readers.computeIfAbsent(source, kiblet::forSource);
    }

    static String text(int number, String docStatus, String status, String decision) {
        return "---\ntitle: \"ADR-000" + number + ": Rule " + number + "\"\ndoc_status: " + docStatus
                + "\nkind: ADR\n---\n## Status\n\n" + status + "\n\n## Decision\n\n" + decision + "\n";
    }

    static String path(int number) {
        return "adr/000" + number + "-r.md";
    }

    SourceFixture put(String path, String text) {
        files.put(path, new FileAt.TextFile(path, text));
        return this;
    }

    SourceFixture put(int number, String docStatus, String status, String decision) {
        return put(path(number), text(number, docStatus, status, decision));
    }

    /** An active record. */
    SourceFixture put(int number, String status, String decision) {
        return put(number, "active", status, decision);
    }

    SourceFixture remove(int number) {
        files.remove(path(number));
        return this;
    }

    /** Reads a new revision, and then once more, also as another revision: that must change nothing. */
    ReadingDesk.Outcome read() {
        var outcome = readOnce();
        readAgain();
        return outcome;
    }

    ReadingDesk.Outcome readOnce() {
        return readOnce(current);
    }

    ReadingDesk.Outcome readOnce(SourceKey source) {
        revision++;
        return reader(source).read(folder());
    }

    FolderAt folder() {
        return new FolderAt("r" + revision, List.copyOf(files.values()));
    }

    /** With the desk that knows the source already, and then with a new one, as after a start of the server. */
    void readAgain() {
        var lists = lists();
        int before = ids;
        assertEquals(new ReadingDesk.Outcome(false, 0, 0, List.of(), false, false),
                reader(current).read(folder()));
        revision++;
        assertEquals(new ReadingDesk.Outcome(true, 0, 0, List.of(), false, false),
                kiblet.forSource(current).read(folder()));
        assertEquals(lists, lists());
        assertEquals(before, ids, "identifiers are taken only for what is stored");
    }

    private List<Object> lists() {
        var team = team();
        return List.of(team.questions(), team.reports(), team.messages(), apple.reports());
    }

    /** What the owner sees of the source that is meant. */
    SourceView team() {
        return owner.sources().get(Math.max(0, configured.indexOf(current)));
    }

    /** What waits for the project apple. */
    List<String> reports() {
        return apple.reports().stream().map(SourceFixture::says).toList();
    }

    static String says(WaitingReport report) {
        return report.record().number() + " " + report.report().kind() + ": " + decisions(report.record());
    }

    static String decisions(WaitingReport.Shown record) {
        return record.decisions().stream().map(d -> name(d.point()) + " " + d.how() + (d.replacedBy().isEmpty() ? ""
                : " by " + d.replacedBy().stream().map(String::valueOf).collect(Collectors.joining(" and "))))
                .collect(Collectors.joining(", "));
    }

    static String name(Point point) {
        return point.decision().isPresent() ? String.valueOf(point.decision().getAsInt()) : "whole";
    }

    List<String> questions() {
        return team().questions().stream().map(q -> q.record().number() + ": "
                + q.about().stream().map(SourceFixture::name).collect(Collectors.joining(", "))).toList();
    }

    SourceView.Question question(int number) {
        return team().questions().stream().filter(q -> q.record().number() == number).findFirst().orElseThrow();
    }

    /** The reasons of the question about a record, each with its point and its sentence. */
    List<String> reasons(int number) {
        return question(number).reasons().stream().map(why -> name(why.point()) + ": " + why.words()
                + why.sentence().map(sentence -> " / " + sentence).orElse("")).toList();
    }

    QuestionId answer(int number, boolean yes) {
        var question = question(number);
        var id = question.id();
        owner.answer(id, question.entry(), yes);
        readAgain();
        return id;
    }

    EntryId report(int number) {
        return apple.reports().stream().filter(r -> r.record().number() == number).findFirst().orElseThrow().id();
    }
}
