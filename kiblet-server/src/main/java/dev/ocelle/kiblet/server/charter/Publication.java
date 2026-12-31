// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import dev.ocelle.kiblet.core.Applying;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.Work;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.charter.CharterClient.Answer;
import dev.ocelle.kiblet.server.charter.CharterClient.Calls;
import dev.ocelle.kiblet.server.charter.CharterClient.Failed;
import java.time.InstantSource;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

/**
 * Makes the charter of one project right, or ends with one reason. What it does for what it finds, and which answer
 * gives which reason, is in the contract {@code kitty-specs/kiblet-charter-01MB4SAF/contracts/publication.md}.
 */
final class Publication {

    private static final String PACKS = "/api/v1/packs/";
    private static final String ACTIVATIONS = "/api/v1/activations/";
    private static final String REGISTRATIONS = "/api/v1/pack-registrations/";
    private static final String CODE = "code";

    private static final Pattern SUPPORTED = Pattern.compile("0\\.[23]\\.\\d+");
    private static final Pattern IDENTIFIER = Pattern.compile("[0-9A-HJKMNP-TV-Z]{26}");
    /** What can stand in quotes in a header. */
    private static final Pattern REVISION = Pattern.compile("[!#-~]+");
    private static final Set<String> HELD = Set.of("artifact_referenced", "pack_dependency_out_of_range");
    private static final Set<String> TOO_LARGE = Set.of("expanded_too_large", "too_many_entries", "path_too_long",
            "header_too_large");
    /** So many questions about an upload come often; the others seldom. */
    private static final int OFTEN = 50;
    private static final JsonMapper JSON = JsonMapper.shared();

    private final CharterClient client;
    private final CharterLimits limits;
    private final InstantSource clock;
    private final Function<ProjectId, ProjectDesk> desks;

    Publication(CharterClient client, CharterLimits limits, InstantSource clock,
            Function<ProjectId, ProjectDesk> desks) {
        this.client = client;
        this.limits = limits;
        this.clock = clock;
        this.desks = desks;
    }

    /**
     * An upload whose end was not seen. It can still take effect while the stored pack is the one that it replaces.
     *
     * @param revision of that pack, or empty if there was none
     */
    record Mark(Optional<String> revision) {}

    /**
     * @param failure empty if the charter is right
     * @param hasWritten also if an end was not seen
     * @param mark for the next publication of this project
     * @param thrown for the log only: the name of the class of what ended it as {@code OTHER}
     */
    record End(Optional<CharterReason> failure, boolean hasWritten, Optional<Mark> mark, Optional<String> thrown) {}

    /**
     * Throws nothing, because the next one has to come.
     *
     * @param mark from the end of the last publication of this project
     */
    End of(ProjectId project, Optional<Mark> mark) {
        var run = new Run(project, mark);
        return new End(run.failure(), run.hasWritten, run.mark, run.thrown);
    }

    private record StoredPack(String packId, String version, String revision, boolean isRegistered) {}

    /** @param config {@code MissingNode} if the service cannot read it */
    private record StoredActivation(String revision, JsonNode config) {

        private static final StoredActivation UNREADABLE = new StoredActivation("", MissingNode.getInstance());

        boolean names(String pack) {
            return config.path("packs").valueStream()
                    .anyMatch(one -> one.path("packId").stringValue("").equals(pack));
        }
    }

    /** No record, because nobody compares archives. */
    private static final class Packed {

        private final String version;
        private final byte[] archive;

        Packed(String version, byte[] archive) {
            this.version = version;
            this.archive = archive;
        }
    }

    /** @param answer to an upload of this version */
    private record Sent(String version, Answer answer) {}

    private final class Run {

        private final ProjectId project;
        private final String name;
        private final JsonNode wanted;
        private Optional<Mark> mark;
        private boolean hasWritten;
        private Optional<String> thrown = Optional.empty();
        private Calls calls;
        /** Null from the packing of an upload on: many long rules would fill the memory while Kiblet waits. */
        private Applying rules;

        Run(ProjectId project, Optional<Mark> mark) {
            this.project = project;
            this.mark = mark;
            name = PackContent.name(project);
            var config = JSON.createObjectNode().put("schemaVersion", 2);
            config.putArray("packs").addObject().put("packId", name);
            wanted = config;
        }

        Optional<CharterReason> failure() {
            try (var opened = client.begin()) {
                calls = opened;
                checkVersion();
                rules = ask();
                makeRight();
                return Optional.empty();
            } catch (Failed e) {
                return Optional.of(e.reason);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return other(e);
            } catch (Refused _) {
                return Optional.of(CharterReason.NO_PROJECT);
            } catch (Throwable e) {
                if (CharterClient.isOutOfMemory(e)) {
                    return Optional.of(CharterReason.TOO_LARGE);
                }
                return e instanceof StoreFailed ? Optional.of(CharterReason.OWN_STORE) : other(e);
            }
        }

        private Applying ask() {
            return desks.apply(project).rulesFor(new Work(List.of(), List.of()));
        }

        /** Not its text, which can hold anything. */
        private Optional<CharterReason> other(Throwable e) {
            thrown = Optional.of(e.getClass().getSimpleName());
            return Optional.of(CharterReason.OTHER);
        }

        private void checkVersion() throws Failed, InterruptedException {
            var answer = calls.get("/api/v1/info");
            var version = answer.body().path("serviceVersion").stringValue("");
            if (answer.status() != 200) {
                throw judged(false, answer.status(), answer.body());
            } else if (version.isEmpty()) {
                throw new Failed(CharterReason.BAD_ANSWER);
            } else if (!SUPPORTED.matcher(version).matches()) {
                throw new Failed(CharterReason.VERSION_NOT_SUPPORTED);
            }
        }

        /** Once more if somebody wrote in between, and once more if the service forgot an upload. */
        private void makeRight() throws Failed, InterruptedException {
            var looked = EnumSet.noneOf(CharterReason.class);
            while (true) {
                try {
                    makeRightOnce();
                    return;
                } catch (Failed e) {
                    if (!e.isWorthAnotherLook || !looked.add(e.reason)) {
                        throw e;
                    }
                }
            }
        }

        private void makeRightOnce() throws Failed, InterruptedException {
            var pack = pack();
            if (pack.isPresent() && !isOwn(pack.get())) {
                throw new Failed(CharterReason.NAME_TAKEN);
            }
            var activation = activation();

            if (pack.isEmpty() || !isRight(pack.get())) {
                // Read back at once, so that no activation is written for a pack that is not there.
                var version = Optional.of(upload(pack));
                check(pack().filter(StoredPack::isRegistered).map(StoredPack::version).equals(version));
                if (activation.equals(Optional.of(StoredActivation.UNREADABLE))) {
                    activation = activation();
                }
            }
            if (activation.isPresent() && !activation.get().names(name)) {
                throw new Failed(CharterReason.NAME_TAKEN);
            }
            if (!isWanted(activation)) {
                write(activation);
                check(isWanted(activation()));
            }
        }

        private void check(boolean isRight) throws Failed {
            if (!isRight) {
                throw new Failed(CharterReason.BAD_ANSWER);
            }
        }

        // The pack

        private Optional<StoredPack> pack() throws Failed, InterruptedException {
            var answer = calls.get(PACKS + name);
            Optional<StoredPack> pack = Optional.empty();
            if (answer.status() != 404) {
                var revision = revision(answer, "packId");
                var body = answer.body();
                pack = Optional.of(new StoredPack(body.path("descriptorPackId").stringValue(""),
                        body.path("version").stringValue(""), revision,
                        body.path("registrationState").stringValue("").equals("registered")));
            }
            // Something in front of the service can answer 404 too, so that is no other state.
            if (pack.isPresent() && !mark.map(Mark::revision).equals(Optional.of(pack.map(StoredPack::revision)))) {
                mark = Optional.empty();
            }
            return pack;
        }

        private boolean isOwn(StoredPack pack) {
            return pack.packId().equals(PackContent.packId(project));
        }

        private boolean isRight(StoredPack pack) {
            return pack.isRegistered() && mark.isEmpty() && content(PackVersion.numberOf(pack.version()))
                    .map(PackContent::version).equals(Optional.of(pack.version()));
        }

        private Optional<PackContent> content(String number) {
            if (rules == null) {
                rules = ask();
            }
            return PackContent.of(project, rules.kinds(), rules.rules(), number);
        }

        /** @return the version that is stored now */
        private String upload(Optional<StoredPack> old) throws Failed, InterruptedException {
            var now = clock.millis();
            var first = (old.isEmpty() ? Optional.of(PackVersion.first(now))
                    : PackVersion.next(old.get().version(), now))
                    .orElseThrow(() -> new Failed(CharterReason.REFUSED));
            for (var number : Stream.concat(Stream.of(first), PackVersion.higher(first).stream()).toList()) {
                var stored = stored(number, old.map(StoredPack::revision));
                if (stored.isPresent()) {
                    return stored.get();
                }
            }
            throw new Failed(CharterReason.REFUSED);
        }

        /** Lets go of the rules before it makes the archive. */
        private Packed packed(String number) throws Failed {
            var content = content(number).orElseThrow(() -> new Failed(CharterReason.TOO_LARGE));
            rules = null;
            return new Packed(content.version(), PackArchive.of(name, content.files()));
        }

        /** Only the archive is held while it is sent, and nothing of it afterwards. */
        private Sent send(String number, Optional<String> old) throws Failed, InterruptedException {
            var packed = packed(number);
            // Until its end is seen. An older mark stays: it fits this pack, or a 404 hides the pack that it names.
            mark = mark.or(() -> Optional.of(new Mark(old)));
            hasWritten = true;
            return new Sent(packed.version, calls.put(PACKS + name, "application/gzip", packed.archive, old));
        }

        /** @return the version that is stored now, or empty if the number was used before */
        private Optional<String> stored(String number, Optional<String> old) throws Failed, InterruptedException {
            var markBefore = mark;
            var hadWritten = hasWritten;
            var sent = send(number, old);
            var answer = sent.answer();
            var status = answer.status();
            var problem = answer.body();
            if (status == 202) {
                var end = end(answer);
                if (end.isEmpty()) {
                    mark = Optional.empty();
                    return Optional.of(sent.version());
                }
                problem = end.get();
                status = problem.path("status").intValue(0);
            }
            var isUsed = problem.path(CODE).stringValue("").equals("pack_version_conflict");
            var failure = judged(true, status, problem);
            // Behind an answer that says nothing, such as that of a proxy, the upload can still go on.
            if (answer.status() == 202 || isUsed || failure.reason != CharterReason.BAD_ANSWER) {
                mark = markBefore;
                hasWritten = hadWritten;
            }
            if (isUsed) {
                return Optional.empty();
            }
            throw failure;
        }

        /** @return the problem of a refused upload, or empty if it succeeded */
        private Optional<JsonNode> end(Answer accepted) throws Failed, InterruptedException {
            // Only this part, because an answer names no address.
            var id = accepted.location().map(all -> all.substring(all.lastIndexOf('/') + 1))
                    .filter(last -> IDENTIFIER.matcher(last).matches())
                    .orElseThrow(() -> new Failed(CharterReason.BAD_ANSWER));
            for (var asked = 0;; asked++) {
                calls.pause(asked < OFTEN ? limits.often() : limits.seldom());
                var answer = calls.get(REGISTRATIONS + id);
                var body = answer.body();
                if (answer.status() == 404 && body.path(CODE).stringValue("").equals("registration_not_found")) {
                    throw new Failed(CharterReason.BAD_ANSWER, true);
                } else if (answer.status() != 200) {
                    throw judged(false, answer.status(), body);
                }
                switch (body.path("state").stringValue("")) {
                    case "succeeded" -> {
                        return Optional.empty();
                    }
                    case "refused" -> {
                        return Optional.of(body.path("problem"));
                    }
                    case "" -> throw new Failed(CharterReason.BAD_ANSWER);
                    default -> {
                        // It is not finished.
                    }
                }
            }
        }

        // The activation

        private Optional<StoredActivation> activation() throws Failed, InterruptedException {
            var answer = calls.get(ACTIVATIONS + name);
            if (answer.status() == 404) {
                return Optional.empty();
            }
            if (answer.status() == 500 && answer.body().path(CODE).stringValue("").equals("pack_unreadable")) {
                return Optional.of(StoredActivation.UNREADABLE);
            }
            var revision = revision(answer, "activationId");
            var config = answer.body().path("config");
            if (!config.path("packs").isArray()) {
                throw new Failed(CharterReason.BAD_ANSWER);
            }
            return Optional.of(new StoredActivation(revision, config));
        }

        private boolean isWanted(Optional<StoredActivation> activation) {
            return activation.map(StoredActivation::config).equals(Optional.of(wanted));
        }

        private void write(Optional<StoredActivation> old) throws Failed, InterruptedException {
            var hadWritten = hasWritten;
            hasWritten = true;
            var answer = calls.put(ACTIVATIONS + name, "application/json", JSON.writeValueAsBytes(wanted),
                    old.map(StoredActivation::revision));
            if (answer.status() != 200 && answer.status() != 201) {
                var failure = judged(true, answer.status(), answer.body());
                hasWritten = hadWritten || failure.reason == CharterReason.BAD_ANSWER;
                throw failure;
            }
        }

        // Answers

        /** Of an answer that is what was asked for. */
        private String revision(Answer answer, String nameField) throws Failed {
            if (answer.status() != 200) {
                throw judged(false, answer.status(), answer.body());
            }
            var revision = answer.body().path("revision").stringValue("");
            if (!answer.body().path(nameField).stringValue("").equals(name)
                    || !REVISION.matcher(revision).matches()) {
                throw new Failed(CharterReason.BAD_ANSWER);
            }
            return revision;
        }

        private static Failed judged(boolean isPut, int status, JsonNode problem) {
            var code = problem.path(CODE).stringValue("");
            if (status == 401) {
                return new Failed(CharterReason.TOKEN_REFUSED);
            } else if (status == 403) {
                return new Failed(isPut ? CharterReason.MAY_NOT_WRITE : CharterReason.MAY_NOT_READ);
            } else if (isPut && status == 412) {
                return new Failed(CharterReason.REFUSED, true);
            } else if (isPut && status == 503 && code.equals("pack_source_unavailable")) {
                return new Failed(CharterReason.REGISTRATION_OFF);
            } else if (HELD.contains(code)) {
                return new Failed(CharterReason.HELD_BY_A_PACK);
            } else if (status == 413 || problem.path("violations").valueStream()
                    .anyMatch(one -> TOO_LARGE.contains(one.path(CODE).stringValue("")))) {
                return new Failed(CharterReason.TOO_LARGE);
            }
            return new Failed(isPut && (status == 400 || status == 409 || status == 422) ? CharterReason.REFUSED
                    : CharterReason.BAD_ANSWER);
        }
    }
}
