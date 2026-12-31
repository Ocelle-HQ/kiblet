// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Signed;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The requests for an exception with their answers and withdrawals, and the drift reports, both in the order stored. A
 * database has a table for each of the four, with an index for each project.
 */
record Exceptions(List<KeptRequest> asked, List<Drifted> drifted) {

    /**
     * A request with its long texts, which only {@code texts} gives.
     *
     * @param after how many entries the history had when it was stored
     */
    record KeptRequest(int after, ExceptionRequest request, RequestTexts texts) {}

    record Drifted(int after, StoredDrift report, String digest) {}

    Exceptions() {
        this(new ArrayList<>(), new ArrayList<>());
    }

    Exceptions copy() {
        return new Exceptions(new ArrayList<>(asked), new ArrayList<>(drifted));
    }

    // Writing

    void ask(int after, ProjectId asker, Instant at, Identity by, ExceptionId id, DriftReport about,
            RequestTexts texts, String digest) {
        asked.add(new KeptRequest(after, new ExceptionRequest(id, asker, about.version(), about.about(), about.wrong(),
                by, at, digest, Optional.empty(), Optional.empty(), false), texts));
    }

    void drift(int after, ProjectId asker, Instant at, Identity by, DriftReport report, String digest) {
        drifted.add(new Drifted(after, new StoredDrift(drifted.size() + 1L, asker, report, by, at), digest));
    }

    void answer(ExceptionId id, Answer answer) {
        var place = placeOf(id, request -> request.answer().isEmpty());
        var old = asked.get(place);
        asked.set(place, with(old, Optional.of(answer), old.request().withdrawn(), false));
    }

    void withdraw(ExceptionId id, Signed withdrawn) {
        var place = placeOf(id, request -> request.withdrawn().isEmpty());
        var old = asked.get(place);
        asked.set(place, with(old, old.request().answer(), Optional.of(withdrawn), false));
    }

    /** What is stored is never changed: a second answer to a request is a mistake of the caller. */
    private int placeOf(ExceptionId id, Predicate<ExceptionRequest> isOpen) {
        for (var place = 0; place < asked.size(); place++) {
            var request = asked.get(place).request();
            if (request.id().equals(id) && isOpen.test(request)) {
                return place;
            }
        }
        throw new IllegalArgumentException("no such request, or it has this already: " + id.value());
    }

    // Reading for a project: only its own, and only since it last became public

    Stream<KeptRequest> of(ProjectId asker, List<Entry> entries) {
        var start = becamePublic(asker, entries);
        return asked.stream().filter(one -> one.request().project().equals(asker) && one.after() >= start);
    }

    boolean hasDrift(ProjectId asker, List<Entry> entries, String digest) {
        var start = becamePublic(asker, entries);
        return drifted.stream().anyMatch(one -> one.report().project().equals(asker) && one.after() >= start
                && one.digest().equals(digest));
    }

    // Reading for the owner

    /** Every request, the newest first. Each says whether its project no longer gets it. */
    List<ExceptionRequest> all(List<Entry> entries) {
        return asked.stream()
                .map(one -> with(one, one.request().answer(), one.request().withdrawn(),
                        one.after() < becamePublic(one.request().project(), entries)).request())
                .toList().reversed();
    }

    List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
        return drifted.reversed().stream().map(Drifted::report)
                .filter(report -> project.map(report.project()::equals).orElse(true))
                .filter(report -> before.map(number -> report.number() < number).orElse(true))
                .limit(most).toList();
    }

    private static KeptRequest with(KeptRequest old, Optional<Answer> answer, Optional<Signed> withdrawn,
            boolean fromBefore) {
        var request = old.request();
        return new KeptRequest(old.after(), new ExceptionRequest(request.id(), request.project(), request.version(),
                request.about(), request.wrong(), request.by(), request.at(), request.digest(), answer, withdrawn,
                fromBefore), old.texts());
    }

    /**
     * How many entries there were with the newest one that made this private project public, also if it is private
     * again now. 0 if there is none: a project that was public from the start has nothing from before.
     */
    private static int becamePublic(ProjectId id, List<Entry> entries) {
        var isPrivate = false;
        var start = 0;
        for (var place = 0; place < entries.size(); place++) {
            var project = projectIn(entries.get(place).act()).filter(found -> found.id().equals(id));
            if (project.isPresent()) {
                if (isPrivate && project.get().isPublic()) {
                    start = place + 1;
                }
                isPrivate = !project.get().isPublic();
            }
        }
        return start;
    }

    private static Optional<Project> projectIn(Act act) {
        return switch (act) {
            case Act.ProjectMade(var project) -> Optional.of(project);
            case Act.ProjectChanged(var project) -> Optional.of(project);
            default -> Optional.empty();
        };
    }
}
