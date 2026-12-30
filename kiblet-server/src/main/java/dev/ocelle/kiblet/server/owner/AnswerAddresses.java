// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.ocelle.kiblet.core.Look;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Preview;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner answers: each yes and no names exactly one version. Only a no can come for many at once. */
@RestController
class AnswerAddresses {

    private static final int MOST_AT_ONCE = 100;
    private static final String SHOWN_PUBLIC = "shownPublic";

    /** @param inPublic what public projects get now */
    record Answered(VersionBody version, @JsonProperty("public") List<PreviewBody> inPublic) {}

    record ToReject(List<String> versions) {}

    /** @param version as it was sent */
    record Rejection(String version, boolean rejected, Map<String, Object> problem) {}

    record Rejections(List<Rejection> items) {}

    @PutMapping(path = "/owner/versions/{version}", produces = MediaType.APPLICATION_JSON_VALUE)
    Answered write(OwnerDesk desk, @PathVariable String version, @RequestBody LongText sent) {
        // Made by the app, so a wrong form is a mistake in the request and not something that does not exist.
        var id = VersionAddresses.identifier(version).map(VersionId::new).orElseThrow(Problem::badRequest);
        var written = Written.read(sent);
        orRepeat(() -> desk.writeAndApprove(id, written.rule(), written.inForce(), written.content(),
                written.shownPublic()), refusal -> Repeats.ofWriting(desk, refusal, id, written));
        return answered(desk, id);
    }

    @PutMapping(path = "/owner/versions/{version}/approval", produces = MediaType.APPLICATION_JSON_VALUE)
    Answered approve(OwnerDesk desk, @PathVariable String version, @RequestBody(required = false) LongText sent) {
        var id = VersionAddresses.inAddress(version);
        var shownPublic = sent != null
                && StrictContent.read(sent, Set.of(SHOWN_PUBLIC), content -> content.isTrue(SHOWN_PUBLIC));
        orRepeat(() -> desk.yes(id, shownPublic), refusal -> Repeats.ofApproval(desk, refusal, id, shownPublic));
        return answered(desk, id);
    }

    @PutMapping(path = "/owner/versions/{version}/public-approval", produces = MediaType.APPLICATION_JSON_VALUE)
    Answered approveForPublic(OwnerDesk desk, @PathVariable String version,
            @RequestBody(required = false) LongText sent) {
        var id = VersionAddresses.inAddress(version);
        if (sent != null) {
            // It knows no field, so there is nothing to take from it.
            StrictContent.read(sent, Set.of(), content -> content);
        }
        orRepeat(() -> desk.allowInPublic(id), refusal -> Repeats.ofPublicApproval(desk, refusal, id));
        return answered(desk, id);
    }

    @PutMapping(path = "/owner/versions/{version}/rejection", produces = MediaType.APPLICATION_JSON_VALUE)
    VersionBody reject(OwnerDesk desk, @PathVariable String version) {
        var id = VersionAddresses.inAddress(version);
        orRepeat(() -> desk.no(id), Repeats::ofRejection);
        return body(desk, desk.look(id));
    }

    @PutMapping(path = "/owner/versions/{version}/withdrawal", produces = MediaType.APPLICATION_JSON_VALUE)
    VersionBody withdraw(OwnerDesk desk, @PathVariable String version) {
        var id = VersionAddresses.inAddress(version);
        orRepeat(() -> desk.withdraw(id), refusal -> Repeats.ofWithdrawal(desk, refusal, id));
        return body(desk, desk.look(id));
    }

    @PostMapping(path = "/owner/rejections", produces = MediaType.APPLICATION_JSON_VALUE)
    Rejections rejectMany(OwnerDesk desk, @RequestBody ToReject sent) {
        var versions = sent.versions();
        if (versions == null || versions.isEmpty() || versions.stream().anyMatch(Objects::isNull)) {
            throw Problem.badRequest();
        }
        if (versions.size() > MOST_AT_ONCE) {
            throw Problem.tooMany("versions", MOST_AT_ONCE);
        }
        var notRejected = desk.no(versions.stream().map(VersionAddresses::identifier).flatMap(Optional::stream)
                .map(VersionId::new).toList());
        return new Rejections(versions.stream().distinct().map(version -> rejection(version, notRejected)).toList());
    }

    private static Rejection rejection(String sent, Map<VersionId, Reason> notRejected) {
        var version = VersionAddresses.identifier(sent).map(VersionId::new);
        if (version.isEmpty()) {
            return new Rejection(sent, false, Problem.unknownVersion().content());
        }
        var reason = notRejected.get(version.get());
        var isRejected = reason == null || Repeats.ofRejection(reason);
        return new Rejection(sent, isRejected, isRejected ? null : Problem.of(reason).content());
    }

    /** Does it, or finds out that it is done already. A failed store goes through: then nobody knows. */
    private static void orRepeat(Runnable change, Predicate<Reason> isRepeat) {
        try {
            change.run();
        } catch (Refused refused) {
            if (!isRepeat.test(refused.reason())) {
                throw refused;
            }
        }
    }

    private static Answered answered(OwnerDesk desk, VersionId id) {
        // First, because a version that the look finds in force was in force a moment before it too.
        var preview = preview(desk, id);
        var look = desk.look(id);
        var isInPublic = look.version().state() == State.IN_FORCE && look.version().publicPermission().isPresent();
        return new Answered(body(desk, look),
                isInPublic ? preview.stream().map(PreviewBody::of).toList() : List.of());
    }

    /** The version can have ended since the yes. That is no refusal of the yes, which is stored. */
    private static List<Preview> preview(OwnerDesk desk, VersionId id) {
        try {
            return desk.preview(id);
        } catch (Refused ended) {
            return List.of();
        }
    }

    private static VersionBody body(OwnerDesk desk, Look look) {
        return VersionBody.of(new Look.Named(look.rule(), look.version()), VersionBody.projects(desk));
    }
}
