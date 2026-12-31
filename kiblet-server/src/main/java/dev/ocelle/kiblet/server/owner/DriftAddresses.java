// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.StoredDrift;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner reads what agents reported as broken. There is nothing to answer. */
@RestController
class DriftAddresses {

    /** A report as the file calls it. */
    record Reported(String project, UUID version, String work, String place, String wrong,
            VersionBody.Proposer reportedBy, Instant reportedAt, List<String> hiddenCharacters) {

        static Reported of(StoredDrift stored) {
            var report = stored.report();
            var about = report.about();
            var by = stored.by();
            return new Reported(stored.project().value(), report.version().value(), about.work(), about.place(),
                    report.wrong(), new VersionBody.Proposer(by.name(), by.kind() == Identity.Kind.AGENT),
                    stored.at(), ExceptionBody.named(Stream.of(Map.entry("work", about.work()),
                            Map.entry("place", about.place()), Map.entry("wrong", report.wrong()))));
        }

        private static long characters(StoredDrift stored) {
            var report = stored.report();
            return (long) report.about().work().length() + report.about().place().length() + report.wrong().length();
        }
    }

    @GetMapping(path = "/owner/drift", produces = MediaType.APPLICATION_JSON_VALUE)
    Page<Reported> drift(OwnerDesk desk, @RequestParam(required = false) String project,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var wanted = desk.projects().stream().map(Project::id).filter(id -> id.value().equals(project)).findFirst();
        // A project that there is not has no reports, and is not the same as no project.
        var isUnknown = project != null && wanted.isEmpty();
        return Page.newestFirst(VersionBody.list("drift", project),
                        (below, most) -> isUnknown ? List.<StoredDrift>of() : desk.drift(wanted, below, most),
                        StoredDrift::number, Reported::characters, after, limit)
                .map(Reported::of);
    }
}
