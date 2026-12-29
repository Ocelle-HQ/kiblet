// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.server.access.Asker;
import dev.ocelle.kiblet.server.access.Doors;
import dev.ocelle.kiblet.server.access.Names;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import java.time.Instant;
import java.time.InstantSource;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner makes, lists and withdraws the keys of agents. */
@RestController
class KeyAddresses {

    /** The first time that no answer can say, because its year has five digits. */
    private static final Instant TOO_LATE = Instant.parse("+10000-01-01T00:00:00Z");

    record NewKey(String name, String end) {}

    /** It holds neither the key nor its fingerprint. */
    record Entry(UUID id, String name, String nameInHistory, String project, Instant begin, Instant end,
            Instant withdrawnAt) {

        private static Entry of(AgentKey key) {
            return new Entry(key.id(), key.name(), Asker.nameInHistory(key), key.project().value(), key.begin(),
                    key.end(), key.withdrawnAt().orElse(null));
        }
    }

    record Entries(List<Entry> items) {}

    /** The fields of {@link Entry} and the key, which no other answer has. */
    record Made(UUID id, String name, String nameInHistory, String project, Instant begin, Instant end,
            Instant withdrawnAt, Secret key) {}

    private final AccessStore access;
    private final InstantSource clock;

    KeyAddresses(AccessStore access, InstantSource clock) {
        this.access = access;
        this.clock = clock;
    }

    @GetMapping(path = "/owner/projects/{project}/keys", produces = MediaType.APPLICATION_JSON_VALUE)
    Entries keys(OwnerDesk desk, @PathVariable String project) {
        var id = existing(desk, project).orElseThrow(Problem::unknownProject);
        return new Entries(access.keys(id).stream()
                .sorted(Comparator.comparing(AgentKey::begin).reversed()
                        .thenComparing(key -> key.id().toString()))
                .map(Entry::of).toList());
    }

    @PostMapping(path = "/owner/projects/{project}/keys", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    Made make(Asker.Owner asker, OwnerDesk desk, @PathVariable String project, @RequestBody NewKey sent) {
        if (sent.name() == null || sent.end() == null) {
            throw Problem.badRequest();
        }
        var end = time(sent.end());
        Names.check(sent.name());
        var id = existing(desk, project).orElseThrow(Problem::unknownProject);
        // Only now: the store can be held for a while, and the sign-in can end meanwhile.
        var begin = now();
        if (!end.isAfter(begin)) {
            throw Problem.endNotLater("end");
        }
        var secret = Secrets.newKey();
        var key = new AgentKey(UUID.randomUUID(), Secrets.fingerprint(secret), id, sent.name(), begin, end,
                Optional.empty());
        if (!access.addKey(key, asker.signIn().id(), begin.minus(Doors.PROOF_COUNTS))) {
            throw new AccessDeniedException("the sign-in or its proof ended before the key was stored");
        }
        var entry = Entry.of(key);
        return new Made(entry.id(), entry.name(), entry.nameInHistory(), entry.project(), entry.begin(), entry.end(),
                entry.withdrawnAt(), secret);
    }

    /** Quick, so without a fresh proof. A second time changes nothing. */
    @DeleteMapping("/owner/projects/{project}/keys/{key}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(OwnerDesk desk, @PathVariable String project, @PathVariable String key) {
        var id = existing(desk, project).orElseThrow(Problem::unknownKey);
        // By the text of the identifier: another spelling is none of them.
        var found = access.keys(id).stream().map(AgentKey::id).filter(one -> one.toString().equals(key)).findFirst()
                .orElseThrow(Problem::unknownKey);
        access.withdrawKey(id, found, now());
    }

    private static Optional<ProjectId> existing(OwnerDesk desk, String project) {
        return ProjectAddresses.find(desk, project).map(Project::id);
    }

    /** As exact as the store keeps it. */
    private static Instant time(String text) {
        try {
            var time = OffsetDateTime.parse(text).toInstant();
            if (time.isBefore(TOO_LATE)) {
                return time.truncatedTo(ChronoUnit.MILLIS);
            }
        } catch (DateTimeParseException e) {
            // The same answer as for a year that is too late.
        }
        throw Problem.badRequest();
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }
}
