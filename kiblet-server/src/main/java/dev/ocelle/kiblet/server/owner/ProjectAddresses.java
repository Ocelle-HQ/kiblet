// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.TextRules;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.server.problem.Problem;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner makes and changes projects. */
@RestController
class ProjectAddresses {

    record NewProject(String id, String name, List<String> kinds) {}

    record Change(String name, List<String> kinds) {}

    record Entry(String id, String name, @JsonProperty("public") boolean isPublic, List<String> kinds) {

        private static Entry of(Project project) {
            return new Entry(project.id().value(), project.name(), project.isPublic(),
                    project.kinds().stream().map(WorkKind::value).sorted().toList());
        }
    }

    record Entries(List<Entry> items) {}

    private final AccessStore access;
    private final InstantSource clock;
    /**
     * Projects are made one after the other. A project and its keys are in two stores, and without this a second
     * request for the same identifier could withdraw keys that were made after the first one.
     */
    private final Object oneAfterTheOther = new Object();

    ProjectAddresses(AccessStore access, InstantSource clock) {
        this.access = access;
        this.clock = clock;
    }

    /** By the text of the identifier, so another spelling or a wrong form finds nothing. */
    static Optional<Project> find(OwnerDesk desk, String id) {
        return desk.projects().stream().filter(project -> project.id().value().equals(id)).findFirst();
    }

    @GetMapping(path = "/owner/projects", produces = MediaType.APPLICATION_JSON_VALUE)
    Entries projects(OwnerDesk desk) {
        return new Entries(desk.projects().stream().map(Entry::of).toList());
    }

    // With produces, an Accept that does not fit is refused before anything is made.
    @PostMapping(path = "/owner/projects", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    Entry make(OwnerDesk desk, @RequestBody NewProject sent) {
        if (sent.id() == null || sent.name() == null) {
            throw Problem.badRequest();
        }
        var kinds = kinds(sent.kinds());
        ProjectId id;
        try {
            id = new ProjectId(sent.id());
        } catch (IllegalArgumentException e) {
            throw Problem.badIdentifier("id");
        }
        var project = new Project(id, sent.name(), false, kinds);
        // Refused content must change nothing, and goes before a taken identifier, as in the core.
        TextRules.check(project);
        synchronized (oneAfterTheOther) {
            if (find(desk, id.value()).isPresent()) {
                throw new Refused(new Reason.ProjectExists(id));
            }
            // Before the project is there, so that no key of an earlier project with this identifier ever opens it.
            access.withdrawKeys(id, clock.instant().truncatedTo(ChronoUnit.MILLIS));
            desk.makeProject(id, project.name(), project.kinds());
        }
        return Entry.of(project);
    }

    @PutMapping(path = "/owner/projects/{project}", produces = MediaType.APPLICATION_JSON_VALUE)
    Entry change(OwnerDesk desk, @PathVariable String project, @RequestBody Change sent) {
        var id = inAddress(project);
        if (sent.name() == null) {
            throw Problem.badRequest();
        }
        desk.changeProject(id, sent.name(), kinds(sent.kinds()));
        return Entry.of(find(desk, project).orElseThrow());
    }

    @PutMapping("/owner/projects/{project}/public")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void makePublic(OwnerDesk desk, @PathVariable String project) {
        desk.setPublic(inAddress(project), true);
    }

    @DeleteMapping("/owner/projects/{project}/public")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void makePrivate(OwnerDesk desk, @PathVariable String project) {
        desk.setPublic(inAddress(project), false);
    }

    private static ProjectId inAddress(String project) {
        try {
            return new ProjectId(project);
        } catch (IllegalArgumentException e) {
            throw Problem.unknownProject();
        }
    }

    private static Set<WorkKind> kinds(List<String> sent) {
        if (sent == null || sent.stream().anyMatch(Objects::isNull)) {
            throw Problem.badRequest();
        }
        try {
            return sent.stream().map(WorkKind::new).collect(Collectors.toSet());
        } catch (IllegalArgumentException e) {
            throw Problem.badIdentifier("kinds");
        }
    }
}
