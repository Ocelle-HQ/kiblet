// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Look;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner looks at one version before an answer. */
@RestController
class VersionAddresses {

    record Shown(VersionBody version, VersionBody inForce, List<String> differs, List<UUID> ends,
            List<VersionBody> others) {}

    record Previews(List<PreviewBody> items) {}

    @GetMapping(path = "/owner/versions/{version}", produces = MediaType.APPLICATION_JSON_VALUE)
    Shown look(OwnerDesk desk, @PathVariable String version) {
        var look = desk.look(inAddress(version));
        var projects = VersionBody.projects(desk);
        var shown = VersionBody.of(new Look.Named(look.rule(), look.version()), projects);
        var inForce = look.inForce()
                .map(old -> VersionBody.of(new Look.Named(look.rule(), old), projects)).orElse(null);
        var others = Stream.of(look.ends(), look.outdates(), look.linked()).flatMap(List::stream).distinct()
                .map(other -> VersionBody.of(other, projects)).toList();
        return new Shown(shown, inForce, inForce == null ? List.of() : shown.differsFrom(inForce),
                look.ends().stream().map(end -> end.version().id().value()).toList(), others);
    }

    @GetMapping(path = "/owner/versions/{version}/public-preview", produces = MediaType.APPLICATION_JSON_VALUE)
    Previews preview(OwnerDesk desk, @PathVariable String version) {
        return new Previews(desk.preview(inAddress(version)).stream().map(PreviewBody::of).toList());
    }

    /**
     * An identifier of anything the owner can name, such as a rule or a question, as it was sent: in the usual form,
     * in upper or lower case. Java also reads other texts as an identifier, by filling up and cutting off, so they
     * would open what they do not name.
     */
    static Optional<UUID> identifier(String sent) {
        try {
            return Optional.of(UUID.fromString(sent)).filter(read -> read.toString().equalsIgnoreCase(sent));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    static VersionId inAddress(String version) {
        return identifier(version).map(VersionId::new).orElseThrow(Problem::unknownVersion);
    }
}
