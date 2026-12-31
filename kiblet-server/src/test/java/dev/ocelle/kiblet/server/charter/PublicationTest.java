// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.Work;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.charter.Publication.End;
import dev.ocelle.kiblet.server.charter.Publication.Mark;
import dev.ocelle.kiblet.server.charter.StandIn.Answer;
import dev.ocelle.kiblet.server.charter.StandIn.Fault;
import dev.ocelle.kiblet.server.charter.StandIn.Pack;
import dev.ocelle.kiblet.server.charter.StandIn.Request;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Each row of the contract {@code kitty-specs/kiblet-charter-01MB4SAF/contracts/publication.md}, and each sentence. */
@Execution(ExecutionMode.CONCURRENT)
class PublicationTest {

    private static final ProjectId SHOP = new ProjectId("shop");
    private static final String NAME = "kiblet-shop";
    private static final String OWN_ACTIVATION = "{\"schemaVersion\":2,\"packs\":[{\"packId\":\"kiblet-shop\"}]}";
    private static final String MORE = "{\"schemaVersion\":2,\"packs\":[{\"packId\":\"kiblet-shop\"},"
            + "{\"packId\":\"team\"}]}";
    private static final String FOREIGN_ACTIVATION = "{\"schemaVersion\":2,\"packs\":[{\"packId\":\"team\"}]}";
    private static final Pack FOREIGN_PACK = new Pack("01M4P01D5TWB5FKZGNNQG3943R", "7.1", "registered",
            Map.of(NAME + "/pack.yaml", "{\"by\":\"somebody else\"}"));
    private static final Pack TEAM = new Pack("01M4P01D5TWB5FKZGNNQG3943S", "1.0", "registered",
            Map.of("team/pack.yaml", "{}"));

    private static final String INFO = "GET /api/v1/info";
    private static final String GET_PACK = "GET /api/v1/packs/kiblet-shop";
    private static final String PUT_PACK = "PUT /api/v1/packs/kiblet-shop";
    private static final String GET_ACTIVATION = "GET /api/v1/activations/kiblet-shop";
    private static final String PUT_ACTIVATION = "PUT /api/v1/activations/kiblet-shop";
    private static final String ASK_UPLOAD = "GET /api/v1/pack-registrations/";

    private static final Duration LONG = Duration.ofSeconds(20);
    private static final Duration MOMENT = Duration.ofMillis(1);
    private static final CharterLimits PATIENT = new CharterLimits(LONG, LONG, LONG, MOMENT, MOMENT);
    private static final long NOW = 1_767_139_200_000L;

    @TempDir
    private Path folder;
    private Path tokenFile;
    private StandIn service = StandIn.start();
    private final MemoryStore store = new MemoryStore();
    private final Kiblet kiblet = new Kiblet(store, () -> Instant.EPOCH, UUID::randomUUID);
    private final Identity robin = new Identity("Robin Example", Identity.Kind.PERSON);
    private final OwnerDesk owner = kiblet.forOwner(robin);
    private final ProjectDesk shop = kiblet.forProject(SHOP, new Identity("kiblet", Identity.Kind.AGENT));
    private Function<ProjectId, ProjectDesk> desks = _ -> shop;
    private CharterLimits limits = PATIENT;
    private long now = NOW;
    private Optional<Mark> mark = Optional.empty();

    @BeforeEach
    void makeProject() throws IOException {
        tokenFile = Files.writeString(folder.resolve("token"), StandIn.TOKEN);
        owner.makeProject(SHOP, "Shop", Set.of(new WorkKind("docs"), new WorkKind("server")));
        service.pack("team", TEAM);
    }

    /** Whatever happened: nothing is removed, and nothing is asked but this. */
    @AfterEach
    void onlyTheKnownCallsWereMade() {
        var asked = service.requests().stream().map(PublicationTest::kind).distinct()
                .filter(call -> !List.of(INFO, GET_PACK, PUT_PACK, GET_ACTIVATION, PUT_ACTIVATION, ASK_UPLOAD)
                        .contains(call)).toList();
        service.close();
        assertEquals(List.of(), asked);
    }

    private static String kind(Request request) {
        return request.call().startsWith(ASK_UPLOAD) ? ASK_UPLOAD : request.call();
    }

    private static Predicate<Request> is(String kind) {
        return request -> kind(request).equals(kind);
    }

    /** An end without the name of a class for the log. */
    private static End end(Optional<CharterReason> failure, boolean hasWritten, Optional<Mark> mark) {
        return new End(failure, hasWritten, mark, Optional.empty());
    }

    /** As the server does it: the mark of one goes to the next. */
    private End publish() {
        var client = new CharterClient(service.address(), tokenFile, limits);
        var end = new Publication(client, limits, () -> Instant.ofEpochMilli(now), desks).of(SHOP, mark);
        mark = end.mark();
        return end;
    }

    private String reason() {
        return publish().failure().map(CharterReason::word).orElse("right");
    }

    private VersionId approve(String text) {
        return approve(text, new Reach.OneProject(SHOP));
    }

    private VersionId approve(String text, Reach reach) {
        var version = propose(text, reach);
        owner.yes(version);
        return version;
    }

    private VersionId propose(String text, Reach reach) {
        return owner.proposeRule(new Content(text, "Because.", Priority.P0, reach, Set.of(), Set.of(), List.of()))
                .version();
    }

    /** The calls that this makes, without the questions about uploads. */
    private List<String> calls(Runnable action) {
        var before = service.requests().size();
        action.run();
        return service.requests().stream().skip(before).map(PublicationTest::kind)
                .filter(call -> !call.equals(ASK_UPLOAD)).toList();
    }

    private List<String> writes(Runnable action) {
        return calls(action).stream().filter(call -> call.startsWith("PUT")).toList();
    }

    private void right(String... texts) {
        assertEquals(Set.of(texts), storedTexts());
        assertEquals(OWN_ACTIVATION, service.activations().get(NAME));
        var pack = service.packs().get(NAME);
        assertEquals("registered", pack.state());
        var rules = shop.rulesFor(new Work(List.of(), List.of()));
        var content = PackContent.of(SHOP, rules.kinds(), rules.rules(), PackVersion.numberOf(pack.version()))
                .orElseThrow();
        assertEquals(content.version(), pack.version());
        assertEquals(content.files().entrySet().stream().collect(toMap(file -> NAME + "/" + file.getKey(),
                file -> new String(file.getValue(), US_ASCII))), pack.files());
    }

    /** Of the rules in the stored pack. */
    private Set<String> storedTexts() {
        return texts(service.packs().get(NAME));
    }

    private static Set<String> texts(Pack pack) {
        var texts = new TreeSet<String>();
        pack.files().forEach((path, content) -> {
            if (path.contains("/directives/")) {
                texts.add(between(content, "\\nRule: ", "\\n"));
            }
        });
        return texts;
    }

    private void published(String text) {
        approve(text);
        assertEquals("right", reason());
    }

    private void edited() {
        var pack = service.packs().get(NAME);
        service.pack(NAME, new Pack(pack.packId(), pack.version(), "modified", Map.of(NAME + "/x", "by hand")));
    }

    // What is found and what is done

    /** Also: a project without rules in force has a charter without rules. */
    @Test
    void missingAndMissingMakesBoth() {
        assertEquals(List.of(INFO, GET_PACK, GET_ACTIVATION, PUT_PACK, GET_PACK, PUT_ACTIVATION, GET_ACTIVATION),
                calls(() -> assertEquals(end(Optional.empty(), true, Optional.empty()), publish())));
        right();
        assertEquals("1." + NOW, PackVersion.numberOf(service.packs().get(NAME).version()));
    }

    @Test
    void missingAndUnreadableMakesThePackAndReadsAgain() {
        approve("One.");
        service.activation(NAME, OWN_ACTIVATION);

        assertEquals(List.of(INFO, GET_PACK, GET_ACTIVATION, PUT_PACK, GET_PACK, GET_ACTIVATION),
                calls(() -> assertEquals("right", reason())));
        right("One.");

        service.pack(NAME, null);
        service.activation(NAME, MORE);
        assertEquals(List.of(PUT_PACK, PUT_ACTIVATION), writes(() -> assertEquals("right", reason())));
        right("One.");
    }

    @Test
    void missingAndStillUnreadableIsTaken() {
        approve("One.");
        var config = "{\"schemaVersion\":2,\"packs\":[{\"packId\":\"kiblet-shop\"},{\"packId\":\"gone\"}]}";
        service.activation(NAME, config);

        assertEquals(List.of(PUT_PACK), writes(() -> assertEquals("name-taken", reason())));
        assertEquals(Set.of("One."), storedTexts());
        assertEquals(config, service.activations().get(NAME));
    }

    @Test
    void missingAndReadableMakesThePackAndIsTaken() {
        approve("One.");
        service.activation(NAME, FOREIGN_ACTIVATION);

        assertEquals(List.of(PUT_PACK), writes(() -> assertEquals("name-taken", reason())));
        assertEquals(Set.of("One."), storedTexts());
        assertEquals(FOREIGN_ACTIVATION, service.activations().get(NAME));
    }

    @Test
    void ownPackAndMissingActivationMakesIt() {
        published("One.");
        service.activation(NAME, null);
        assertEquals(List.of(PUT_ACTIVATION), writes(() -> assertEquals("right", reason())));
        right("One.");

        service.activation(NAME, null);
        approve("Two.");
        assertEquals(List.of(PUT_PACK, PUT_ACTIVATION), writes(() -> assertEquals("right", reason())));
        right("One.", "Two.");
    }

    @Test
    void ownPackAndOwnActivationWritesOnlyWhatDiffers() {
        published("One.");
        assertEquals(List.of(INFO, GET_PACK, GET_ACTIVATION), calls(() ->
                assertEquals(end(Optional.empty(), false, Optional.empty()), publish())));

        approve("Two.");
        assertEquals(List.of(PUT_PACK), writes(() -> assertTrue(publish().hasWritten())));
        right("One.", "Two.");
    }

    @ParameterizedTest
    @ValueSource(strings = {MORE, "{\"schemaVersion\":2,\"packs\":[{\"packId\":\"kiblet-shop\",\"version\":\"1\"}]}",
            "{\"schemaVersion\":2,\"packs\":[{\"packId\":\"kiblet-shop\"}],\"deactivated\":{\"directive\":[\"R\"]}}",
            "{\"packs\":[{\"packId\":\"kiblet-shop\"}]}"})
    void anActivationThatHoldsMoreOrLessIsPutBack(String config) {
        published("One.");
        service.activation(NAME, config);
        assertEquals(List.of(PUT_ACTIVATION), writes(() -> assertTrue(publish().hasWritten())));
        right("One.");
    }

    /** Issue 24, criterion 9. */
    @Test
    void ownPackFollowsAlsoIfTheActivationIsForeign() {
        published("One.");
        service.activation(NAME, FOREIGN_ACTIVATION);
        approve("Two.");

        assertEquals(List.of(PUT_PACK), writes(() -> assertEquals("name-taken", reason())));
        assertEquals(Set.of("One.", "Two."), storedTexts());
        assertEquals(List.of(), writes(() -> assertEquals("name-taken", reason())));
        assertEquals(FOREIGN_ACTIVATION, service.activations().get(NAME));
    }

    @Test
    void ownPackAndUnreadableActivationIsReadAgainOnlyAfterAnUpload() {
        published("One.");
        service.fault(1, is(GET_ACTIVATION), Fault.answers(Answer.problem(500, "pack_unreadable")));
        assertEquals(List.of(INFO, GET_PACK, GET_ACTIVATION), calls(() -> assertEquals("name-taken", reason())));

        approve("Two.");
        service.fault(1, is(GET_ACTIVATION), Fault.answers(Answer.problem(500, "pack_unreadable")));
        assertEquals("right", reason());
        right("One.", "Two.");
    }

    /** Only 500 with exactly this code. */
    @ParameterizedTest
    @CsvSource({"500, pack_unreadable_x", "500, ''", "503, pack_unreadable"})
    void anotherFailureIsNotUnreadable(int status, String code) {
        published("One.");
        service.fault(1, is(GET_ACTIVATION), Fault.answers(Answer.problem(status, code)));
        assertEquals("bad-answer", reason());
        service.fault(1, is(GET_PACK), Fault.answers(Answer.problem(500, "pack_unreadable")));
        assertEquals("bad-answer", reason());
    }

    // The pack

    @Test
    void whatWasChangedByHandIsPutBack() {
        published("One.");
        edited();
        assertEquals(List.of(PUT_PACK), writes(() -> assertEquals("right", reason())));
        right("One.");

        var own = service.packs().get(NAME);
        service.pack(NAME, new Pack(own.packId(), "9999!4.2+k" + "0".repeat(32), "registered", own.files()));
        assertEquals(List.of(PUT_PACK), writes(() -> assertEquals("right", reason())));
        right("One.");
        assertEquals("9999!4." + NOW, PackVersion.numberOf(service.packs().get(NAME).version()));
    }

    /** Kiblet knows such a pack by nothing but its state. */
    @Test
    void aPackWithTheRightVersionThatIsNotRegisteredIsReplaced() {
        published("One.");
        var own = service.packs().get(NAME);
        service.pack(NAME, new Pack(own.packId(), own.version(), "unrecorded", own.files()));
        assertEquals(List.of(PUT_PACK), writes(() -> assertEquals("right", reason())));
        right("One.");
    }

    @Test
    void theClockThatWentBackDoesNotMatter() {
        published("One.");
        now = 5;
        published("Two.");
        right("One.", "Two.");
    }

    @Test
    void aNumberThatWasUsedIsFollowedByAHigherOne() {
        published("One.");
        service.pack(NAME, null);
        approve("Two.");

        assertEquals(List.of(PUT_PACK, PUT_PACK), writes(() -> assertEquals("right", reason())));
        right("One.", "Two.");
        assertEquals("1." + (NOW + 1), PackVersion.numberOf(service.packs().get(NAME).version()));
    }

    /** Whether the service says it at once or at the end of an upload. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void afterFiveHigherNumbersItIsRefused(boolean atOnce) {
        if (atOnce) {
            service.fault(is(PUT_PACK), Fault.answers(Answer.problem(409, "pack_version_conflict")));
        } else {
            refuses(409, "pack_version_conflict", 6);
        }

        assertEquals(end(Optional.of(CharterReason.REFUSED), false, Optional.empty()), publish());

        assertEquals(Stream.of(0, 1, 10, 100, 1_000, 10_000).map(more -> "1." + (NOW + more)).toList(),
                service.requests().stream().filter(is(PUT_PACK))
                        .map(request -> between(PackArchiveTest.unpack(request.body()).get(NAME + "/pack.yaml"),
                                "\"pack_version\":\"", "+")).toList());
    }

    private static String between(String content, String before, String after) {
        var from = content.lastIndexOf(before) + before.length();
        return content.substring(from, content.indexOf(after, from));
    }

    @Test
    void aStoredVersionWithoutANumberIsRefused() {
        service.pack(NAME, new Pack(PackContent.packId(SHOP), "new", "registered", Map.of()));
        assertEquals(List.of(), writes(() -> assertEquals("refused", reason())));
    }

    @Test
    void moreThanThirtyTwoMebibytesAreNotSent() {
        // Twelve bytes in the file for each.
        var text = "\ud83d\ude80".repeat(9_900);
        var content = new Content(text, text, Priority.P0, new Reach.OneProject(SHOP), Set.of(), Set.of(), List.of());
        // The desk of the owner would check every character.
        store.change(new Owner(robin), changes -> {
            for (var rule = 0; rule < 150; rule++) {
                var version = new VersionId(new UUID(1, rule));
                changes.add(Instant.EPOCH, new Act.Proposed(new RuleId(new UUID(2, rule)), version, 1, content,
                        Optional.empty()));
                changes.add(Instant.EPOCH, new Act.Approved(version, Set.of(), Set.of()));
            }
            return null;
        });
        assertEquals(List.of(), writes(() -> assertEquals("too-large", reason())));
    }

    // When it writes

    /** Issue 24, criteria 3 and 5. */
    @Test
    void whatTheProjectDoesNotGetLeadsToNoUpload() {
        published("One.");
        var here = new Reach.OneProject(SHOP);
        propose("Waits.", here);
        owner.no(propose("Rejected.", here));
        owner.makeProject(new ProjectId("elsewhere"), "Elsewhere", Set.of());
        approve("Of another project.", new Reach.OneProject(new ProjectId("elsewhere")));
        assertEquals(List.of(), writes(() -> assertEquals("right", reason())));

        var allowed = shop.rulesFor(new Work(List.of(), List.of())).rules().getFirst().version();
        owner.allowInPublic(allowed);
        owner.setPublic(SHOP, true);
        approve("Hidden.");
        approve("Hidden from everybody.", new Reach.AllProjects());
        assertEquals(List.of(), writes(() -> assertEquals("right", reason())));
        right("One.");
    }

    @Test
    void anExceptionLeadsToNoUpload() {
        approve("One.");
        assertEquals("right", reason());
        var version = shop.rulesFor(new Work(List.of(), List.of())).rules().getFirst().version();
        shop.askException(version, new Case("a place", "a thing"), "It breaks.",
                new RequestTexts("Because.", "Later.", Optional.empty()), _ -> { });
        owner.yes(owner.exceptions().getFirst().request().id());

        assertEquals(1, shop.rulesFor(new Work(List.of(), List.of())).exceptions().size());
        assertEquals(List.of(), writes(() -> assertEquals("right", reason())));
    }

    // What is sent

    /** Apart from the pack, only the name, the revision and the token: PD-14 in the plan of the mission. */
    @Test
    void nothingElseIsSent() {
        published("One.");
        var first = service.packs().get(NAME);
        approve("Two.");
        service.activation(NAME, MORE);
        assertEquals("right", reason());

        var gzip = "application/gzip";
        var json = "application/json";
        var sent = service.requests().stream().map(PublicationTest::shown).filter(one -> !one.startsWith(ASK_UPLOAD))
                .toList();
        assertEquals(List.of(INFO + " {} ", GET_PACK + " {} ", GET_ACTIVATION + " {} ",
                PUT_PACK + " {content-type=" + gzip + ", if-none-match=*} [One.]",
                GET_PACK + " {} ",
                PUT_ACTIVATION + " {content-type=" + json + ", if-none-match=*} " + OWN_ACTIVATION,
                GET_ACTIVATION + " {} ",
                INFO + " {} ", GET_PACK + " {} ", GET_ACTIVATION + " {} ",
                PUT_PACK + " {content-type=" + gzip + ", if-match=\"" + first.revision() + "\"} [One., Two.]",
                GET_PACK + " {} ",
                PUT_ACTIVATION + " {content-type=" + json + ", if-match=\"" + StandIn.revision(MORE) + "\"} "
                        + OWN_ACTIVATION,
                GET_ACTIVATION + " {} "), sent);
        assertEquals(Set.of("Bearer " + StandIn.TOKEN), service.requests().stream()
                .map(request -> request.headers().get("authorization")).collect(toSet()));
        assertEquals(List.of(), service.requests().stream().filter(is(ASK_UPLOAD))
                .filter(request -> !request.path().matches(".*/[0-9A-Z]{26}") || request.body().length > 0
                        || !StandInTest.ownHeaders(request).isEmpty()).toList());
    }

    private static String shown(Request request) {
        var body = request.call().equals(PUT_PACK)
                ? texts(new Pack("", "", "", PackArchiveTest.unpack(request.body()))).toString() : request.text();
        return request.call() + " " + StandInTest.ownHeaders(request) + " " + body;
    }

    // What is read each time

    @Test
    void theTokenAndTheVersionAreReadEachTime() throws Exception {
        published("One.");
        service.token("another-made-up-token");
        assertEquals("token-refused", reason());
        Files.writeString(tokenFile, "another-made-up-token\n");
        assertEquals("right", reason());

        approve("Two.");
        for (var version : List.of("0.4.0", "0.20.0")) {
            service.version(version);
            assertEquals(List.of(INFO), calls(() -> assertEquals("version-not-supported", reason())));
        }
        assertEquals(Set.of("One."), storedTexts());
        service.version("0.2.0");
        assertEquals("right", reason());
        right("One.", "Two.");
    }

    @ParameterizedTest
    @CsvSource({"0.2.0, right", "0.2.13, right", "0.3.0, right", "0.3.9, right", "0.1.9, version-not-supported",
            "0.30.1, version-not-supported", "1.2.0, version-not-supported", "10.2.0, version-not-supported",
            "0.3, version-not-supported", "0.3.0-rc1, version-not-supported", "'', bad-answer"})
    void onlyTheseVersionsAreSupported(String version, String end) {
        service.version(version);
        assertEquals(end, reason());
    }

    @Test
    void anInfoThatIsNotUnderstoodIsABadAnswer() {
        for (var body : List.of("{}", "<html>", "{\"serviceVersion\":3}", "[]")) {
            service.fault(1, is(INFO), Fault.answers(Answer.of(200, body)));
            assertEquals(List.of(INFO), calls(() -> assertEquals("bad-answer", reason())));
        }
    }

    // Answers and reasons

    /** An answer to a {@code GET}, whichever of them. */
    @ParameterizedTest
    @CsvSource({"401, '', token-refused", "403, scope_missing, may-not-read", "301, '', bad-answer",
            "500, '', bad-answer", "503, pack_source_unavailable, bad-answer", "429, '', bad-answer",
            "400, '', bad-answer", "412, '', bad-answer", "204, '', bad-answer", "413, '', too-large",
            "500, pack_dependency_out_of_range, held-by-a-pack"})
    void aFailedReadHasItsReason(int status, String code, String reason) {
        published("One.");
        approve("Two.");
        for (var call : List.of(INFO, GET_PACK, GET_ACTIVATION)) {
            service.fault(1, is(call), Fault.answers(Answer.problem(status, code)));
            assertEquals(List.of(), writes(() -> assertEquals(reason, reason(), call)));
        }
        service.fault(1, is(ASK_UPLOAD), Fault.answers(Answer.problem(status, code)));
        assertEquals(reason, reason());
        assertTrue(mark.isPresent(), "the end was not seen");
    }

    /** An answer to a {@code PUT}, or the problem of a refused upload. */
    @ParameterizedTest
    @CsvSource({"401, '', token-refused", "403, scope_missing, may-not-write",
            "503, pack_source_unavailable, registration-off", "503, pack_storage_full, bad-answer",
            "409, artifact_referenced, held-by-a-pack", "422, pack_dependency_out_of_range, held-by-a-pack",
            "413, '', too-large", "400, '', refused", "409, registration_conflict, refused",
            "422, validation_failed, refused", "500, '', bad-answer", "302, '', bad-answer", "429, '', bad-answer",
            "404, '', bad-answer", "504, registration_timed_out, bad-answer"})
    void aRefusedWriteHasItsReason(int status, String code, String reason) {
        published("One.");
        approve("Two.");

        service.fault(1, is(PUT_PACK), Fault.answers(Answer.problem(status, code)));
        var end = publish();
        assertEquals(reason, end.failure().orElseThrow().word());
        // An answer that says nothing about the upload can come from something before the service.
        assertEquals(reason.equals("bad-answer"), end.mark().isPresent());
        assertEquals(reason.equals("bad-answer"), end.hasWritten());

        mark = Optional.empty();
        refuses(status, code, 1);
        assertEquals(end(end.failure(), false, Optional.empty()), publish(), "the end of the upload was seen");
        service.heal();
        assertEquals(Set.of("One."), storedTexts());

        assertEquals("right", reason());
        service.activation(NAME, null);
        service.fault(1, is(PUT_ACTIVATION), Fault.answers(Answer.problem(status, code)));
        assertEquals(end(end.failure(), reason.equals("bad-answer"), Optional.empty()), publish());
        assertEquals("right", reason());
    }

    @Test
    void aLostAnswerToTheActivationCanHaveWritten() {
        published("One.");
        service.activation(NAME, null);
        service.fault(1, is(PUT_ACTIVATION), Fault.LOST);
        assertEquals(end(Optional.of(CharterReason.UNREACHABLE), true, Optional.empty()), publish());
        assertEquals(OWN_ACTIVATION, service.activations().get(NAME));
    }

    /** The next uploads are accepted and then refused. */
    private void refuses(int status, String code, int times) {
        refuses("{\"status\":" + status + ",\"code\":\"" + code + "\"}", times);
    }

    private void refuses(String problem, int times) {
        service.hold();
        service.fault(times, is(ASK_UPLOAD), Fault.answers(Answer.of(200, "{\"state\":\"refused\",\"problem\":"
                + problem + "}")));
    }

    @ParameterizedTest
    @CsvSource({"expanded_too_large, too-large", "too_many_entries, too-large", "path_too_long, too-large",
            "header_too_large, too-large", "unknown_field, refused"})
    void aViolationCanSayThatItIsTooLarge(String code, String reason) {
        var problem = "{\"status\":422,\"code\":\"validation_failed\",\"violations\":[{\"code\":\"other\"},{\"code\":\""
                + code + "\"}]}";
        refuses(problem, 1);
        assertEquals(reason, reason());
        service.fault(1, is(PUT_PACK), Fault.answers(Answer.of(422, problem)));
        assertEquals(reason, reason());
    }

    @Test
    void aRefusalWithoutAStatusIsNotUnderstood() {
        refuses("{}", 1);
        assertEquals("bad-answer", reason());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/", "/api/v1/pack-registrations/", "/api/v1/pack-registrations/abc",
            "/api/v1/pack-registrations/01M4P01D5TWB5FKZGNNQG3943Z/", "/x/01M4P01D5TWB5FKZGNNQG3943Z?a=b",
            "/x/01m4p01d5twb5fkzgnnqg3943z", "/x/01M4P01D5TWB5FKZGNNQG394..", "none"})
    void aLocationWithoutAnIdentifierAtItsEndIsABadAnswer(String location) {
        service.fault(1, is(PUT_PACK), call -> call.send(new Answer(202, "{}",
                location.equals("none") ? Map.of() : Map.of("Location", location))));
        assertEquals("bad-answer", reason());
        assertEquals(Optional.of(new Mark(Optional.empty())), mark);
        assertEquals(0, service.requests().stream().filter(is(ASK_UPLOAD)).count());
    }

    /** FR-012 of the specification; issue 24, criterion 10. */
    @Test
    void ofALocationOnlyTheLastPartIsUsed() {
        try (var elsewhere = StandIn.start()) {
            service.fault(is(PUT_PACK), call -> {
                var real = call.real();
                call.send(new Answer(202, real.body(), Map.of("Location",
                        elsewhere.address() + real.headers().get("Location"))));
            });
            assertEquals("right", reason());
            assertEquals(List.of(), elsewhere.requests());
        }
    }

    @Test
    void anAnswerThatIsNotUnderstoodIsABadAnswer() {
        published("One.");
        var revision = "\"revision\":\"r\"";
        for (var body : List.of("<html>", "{}", "[]", "null", "{\"packId\":\"kiblet-shop\"}",
                "{\"packId\":\"another\"," + revision + "}", "{\"packId\":\"kiblet-shop\",\"revision\":\"a\\nb\"}",
                "{\"packId\":\"kiblet-shop\",\"revision\":\"a\\\"b\"}")) {
            service.fault(1, is(GET_PACK), Fault.answers(Answer.of(200, body)));
            assertEquals("bad-answer", reason(), body);
        }
        for (var body : List.of("<html>", "{}", "{\"activationId\":\"kiblet-shop\"," + revision + "}",
                "{\"activationId\":\"kiblet-shop\"," + revision + ",\"config\":{\"packs\":\"kiblet-shop\"}}",
                "{\"activationId\":\"another\"," + revision + ",\"config\":" + OWN_ACTIVATION + "}")) {
            service.fault(1, is(GET_ACTIVATION), Fault.answers(Answer.of(200, body)));
            assertEquals("bad-answer", reason(), body);
        }
        approve("Two.");
        service.fault(1, is(ASK_UPLOAD), Fault.answers(Answer.of(200, "{\"state\":7}")));
        assertEquals("bad-answer", reason());
    }

    @Test
    void anAnswerThatIsTooLongIsABadAnswerIfNoOtherRowFits() {
        var body = "x".repeat(1024 * 1024 + 1);
        service.fault(1, is(PUT_PACK), Fault.answers(Answer.of(202, body)));
        assertEquals("bad-answer", reason());
        // The row of 401 comes first.
        service.fault(1, is(INFO), Fault.answers(Answer.of(401, body)));
        assertEquals("token-refused", reason());
    }

    @Test
    void whatIsNotRightAfterItSucceededIsABadAnswer() {
        service.lie();
        // It was seen to succeed, so there is no mark.
        assertEquals(end(Optional.of(CharterReason.BAD_ANSWER), true, Optional.empty()), publish());
        service.heal();
        published("One.");

        service.activation(NAME, MORE);
        service.fault(1, is(PUT_ACTIVATION), Fault.answers(Answer.of(200, "{}")));
        assertEquals("bad-answer", reason());

        // Somebody edited it before it was read back.
        approve("Two.");
        var reads = new int[1];
        service.fault(is(GET_PACK), call -> {
            if (++reads[0] == 2) {
                edited();
            }
            call.send(call.real());
        });
        assertEquals("bad-answer", reason());
    }

    /** The success alone does not make the name taken. */
    @Test
    void aPackThatIsNotThereAfterItSucceededIsABadAnswerAlsoIfTheActivationIsForeign() {
        service.activation(NAME, FOREIGN_ACTIVATION);
        service.lie();
        assertEquals("bad-answer", reason());
    }

    // Once more

    @Test
    void after412EverythingIsReadOnceMore() {
        published("One.");
        approve("Two.");
        var stale = Answer.of(412, "{\"status\":412}");
        service.fault(1, is(PUT_PACK), Fault.answers(stale));
        assertEquals(List.of(INFO, GET_PACK, GET_ACTIVATION, PUT_PACK, GET_PACK, GET_ACTIVATION, PUT_PACK, GET_PACK),
                calls(() -> assertEquals("right", reason())));

        approve("Three.");
        service.fault(2, is(PUT_PACK), Fault.answers(stale));
        assertEquals(List.of(PUT_PACK, PUT_PACK), writes(() -> assertEquals(
                end(Optional.of(CharterReason.REFUSED), false, Optional.empty()), publish())));

        refuses("{\"status\":412}", 2);
        assertEquals(List.of(PUT_PACK, PUT_PACK), writes(() -> assertEquals("refused", reason())));
        service.heal();

        service.activation(NAME, null);
        service.fault(2, is(PUT_ACTIVATION), Fault.answers(stale));
        assertEquals(List.of(PUT_PACK, PUT_ACTIVATION, PUT_ACTIVATION), writes(() -> assertEquals(
                end(Optional.of(CharterReason.REFUSED), true, Optional.empty()), publish())));
    }

    /** The rules are not held while something is sent, so a second look can only have the new ones. */
    @Test
    void aSecondLookAsksForTheRulesAgain() {
        approve("One.");
        service.fault(1, is(PUT_PACK), call -> {
            approve("Two.");
            call.send(Answer.of(412, "{\"status\":412}"));
        });

        assertEquals("right", reason());
        right("One.", "Two.");
    }

    @Test
    void afterAForgottenUploadEverythingIsReadOnceMore() {
        var forgotten = Fault.answers(Answer.problem(404, "registration_not_found"));
        approve("One.");
        service.fault(1, is(ASK_UPLOAD), forgotten);
        assertEquals(List.of(PUT_PACK, PUT_ACTIVATION),
                writes(() -> assertEquals(end(Optional.empty(), true, Optional.empty()), publish())));
        right("One.");

        // Now the second look finds it stored, and nothing more is written.
        approve("Two.");
        service.fault(1, is(ASK_UPLOAD), forgotten);
        assertEquals(List.of(PUT_PACK), writes(() -> assertEquals(
                end(Optional.empty(), true, Optional.empty()), publish())));

        approve("Three.");
        service.hold();
        service.fault(2, is(ASK_UPLOAD), forgotten);
        assertEquals(List.of(PUT_PACK, PUT_PACK), writes(() -> assertEquals("bad-answer", reason())));

        service.heal();
        service.fault(1, is(ASK_UPLOAD), Fault.answers(Answer.problem(404, "something_else")));
        assertEquals(1, writes(() -> assertEquals("bad-answer", reason())).size());
    }

    @Test
    void one412AndOneForgottenUploadAreNotTwoOfOneKind() {
        service.fault(1, is(PUT_PACK), Fault.answers(Answer.of(412, "{}")));
        service.fault(1, is(ASK_UPLOAD), Fault.answers(Answer.problem(404, "registration_not_found")));
        assertEquals("right", reason());
    }

    // Kiblet itself

    @Test
    void whatFailsInKibletHasItsReasonAndNothingIsAsked() {
        fails("own-store", _ -> {
            throw new StoreFailed("made up", false, null);
        });
        fails("too-large", _ -> {
            throw new OutOfMemoryError();
        });
        fails("too-large", _ -> {
            throw new StoreFailed("made up", false, new IllegalStateException(new OutOfMemoryError()));
        });
        fails("no-project", _ -> kiblet.forProject(new ProjectId("nobody"), new Identity("x", Identity.Kind.AGENT)));
        fails("other", _ -> {
            throw new IllegalStateException("made up");
        });
        assertEquals(new End(Optional.of(CharterReason.OTHER), false, Optional.empty(),
                Optional.of("IllegalStateException")), publish());

        desks = _ -> shop;
        assertEquals("right", reason());
    }

    private void fails(String reason, Function<ProjectId, ProjectDesk> with) {
        desks = with;
        assertEquals(List.of(INFO), calls(() -> assertEquals(reason, reason())));
    }

    @Test
    void withoutATokenNothingIsAsked() throws Exception {
        Files.writeString(tokenFile, "two\nlines");
        assertEquals(List.of(), calls(() -> assertEquals("token-file", reason())));
    }

    // Cut everywhere: issue 24, criterion 7

    /** What was published before, and what the next publication finds. */
    enum Story {
        FIRST(_ -> { }, 7),
        CHANGED(test -> {
            test.published("Old.");
            test.approve("New.");
        }, 5),
        REPAIR(test -> {
            test.published("Old.");
            test.edited();
            test.service.activation(NAME, MORE);
            test.approve("New.");
        }, 7),
        NO_ACTIVATION(test -> {
            test.published("Old.");
            test.service.activation(NAME, null);
        }, 5);

        private final Consumer<PublicationTest> before;
        /** What it asks, without the questions about the upload. */
        private final int calls;

        Story(Consumer<PublicationTest> before, int calls) {
            this.before = before;
            this.calls = calls;
        }
    }

    @ParameterizedTest
    @EnumSource(Story.class)
    void afterAnyCutTheRulesAreOldOrNewAndTheNextPublicationIsRight(Story story) {
        story.before.accept(this);
        var before = service.requests().size();
        assertEquals(story.calls, calls(() -> assertEquals("right", reason())).size());
        var calls = service.requests().size() - before;
        var texts = shop.rulesFor(new Work(List.of(), List.of())).rules().stream()
                .map(rule -> rule.content().text()).toArray(String[]::new);

        for (var number = 1; number <= calls; number++) {
            for (var fault : List.of(Fault.CUT, Fault.LOST)) {
                again();
                story.before.accept(this);
                var old = Optional.ofNullable(service.packs().get(NAME));
                var oldActivation = service.activations().get(NAME);
                service.faultAt(number, fault);

                assertEquals("unreachable", reason(), story + " " + number);

                var stored = Optional.ofNullable(service.packs().get(NAME));
                if (!stored.equals(old)) {
                    assertEquals(Set.of(texts), storedTexts());
                }
                var activation = service.activations().get(NAME);
                assertTrue(Objects.equals(activation, oldActivation) || activation.equals(OWN_ACTIVATION), activation);
                assertEquals("right", reason());
                right(texts);
                assertEquals(List.of(), writes(() -> assertEquals("right", reason())));
                assertEquals(Optional.empty(), mark);
            }
        }
    }

    /** The same project without rules, at a new service. */
    private void again() {
        service.close();
        service = StandIn.start();
        service.pack("team", TEAM);
        mark = Optional.empty();
        shop.rulesFor(new Work(List.of(), List.of())).rules().forEach(rule -> owner.withdraw(rule.version()));
    }

    @Test
    void anUploadThatNeverEndsIsTooSlow() {
        service.hold();
        limits = new CharterLimits(LONG, LONG, Duration.ofMillis(300), MOMENT, MOMENT);
        assertEquals(end(Optional.of(CharterReason.TOO_SLOW), true, Optional.of(new Mark(Optional.empty()))),
                publish());
        assertEquals(1, service.requests().stream().filter(is(PUT_PACK)).count());
    }

    /** It answers before it has read the body, and Java can see only that the connection ended. */
    @Test
    void anEarlyAnswerIsItsReasonOrUnreachable() {
        service.fault(1, is(PUT_PACK), new StandIn.Early(Answer.problem(503, "pack_source_unavailable")));
        assertTrue(List.of("registration-off", "unreachable").contains(reason()));
        assertEquals("right", reason());
    }

    /** The rules A are published, the upload of B is lost, the rules are A again, and then B arrives. */
    @Test
    void anUploadThatArrivesLateDoesNotWin() {
        published("A.");
        var first = service.packs().get(NAME);
        var other = approve("B.");
        service.hold();
        service.fault(1, is(PUT_PACK), Fault.LOST);
        assertEquals(end(Optional.of(CharterReason.UNREACHABLE), true,
                Optional.of(new Mark(Optional.of(first.revision())))), publish());

        owner.withdraw(other);
        service.heal();
        assertEquals(List.of(PUT_PACK), writes(() -> assertEquals("right", reason())));
        service.release();

        right("A.");
        assertNotEquals(first.version(), service.packs().get(NAME).version());
        assertEquals(List.of(), writes(() -> assertEquals("right", reason())));
    }

    /** The same, but something in front of the service says once that there is no pack. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void anUploadThatArrivesLateDoesNotWinAfterA404(boolean isNextLostToo) {
        published("A.");
        var revision = service.packs().get(NAME).revision();
        var other = approve("B.");
        service.hold();
        service.fault(1, is(PUT_PACK), Fault.LOST);
        assertEquals("unreachable", reason());

        owner.withdraw(other);
        service.heal();
        service.fault(1, is(GET_PACK), Fault.answers(Answer.of(404, "")));
        if (isNextLostToo) {
            service.fault(1, is(PUT_PACK), Fault.CUT);
            assertEquals("unreachable", reason());
            assertEquals(Optional.of(new Mark(Optional.of(revision))), mark);
        }
        assertEquals("right", reason());
        service.release();

        right("A.");
    }

    /** The mark stays over a publication that did not get as far, and goes when another state is seen. */
    @Test
    void theMarkGoesOnlyWithAnotherStateOrASuccess() {
        published("A.");
        var revision = Optional.of(service.packs().get(NAME).revision());
        mark = Optional.of(new Mark(revision));

        service.faultAt(1, Fault.CUT);
        assertEquals(Optional.of(new Mark(revision)), publish().mark());
        service.fault(1, is(PUT_PACK), Fault.answers(Answer.problem(403, "scope_missing")));
        assertEquals(Optional.of(new Mark(revision)), publish().mark());
        service.fault(1, is(PUT_PACK), Fault.CUT);
        assertEquals(Optional.of(new Mark(revision)), publish().mark());
        assertEquals(end(Optional.empty(), true, Optional.empty()), publish());

        for (var another : List.of(new Mark(revision), new Mark(Optional.empty()))) {
            mark = Optional.of(another);
            assertEquals(end(Optional.empty(), false, Optional.empty()), publish());
        }
    }

    // An interrupt

    @Test
    void anInterruptDuringACallEndsThePublication() throws Exception {
        var began = new CountDownLatch(1);
        service.fault(is(GET_PACK), call -> {
            began.countDown();
            service.hangs().handle(call);
        });
        assertEquals("other", interrupted(began));
        assertEquals(List.of(INFO, GET_PACK), service.requests().stream().map(PublicationTest::kind).toList());
    }

    /** Also: after fifty questions it waits longer. */
    @Test
    void anInterruptBetweenTwoQuestionsEndsThePublication() throws Exception {
        limits = new CharterLimits(LONG, LONG, LONG, MOMENT, LONG);
        service.hold();
        var asked = new CountDownLatch(50);
        service.fault(is(ASK_UPLOAD), call -> {
            call.send(call.real());
            asked.countDown();
        });
        assertEquals("other", interrupted(asked));
        assertEquals(50, service.requests().stream().filter(is(ASK_UPLOAD)).count());
        assertTrue(mark.isPresent());
    }

    /** The reason, if it ended at once and the thread still knows of the interrupt. */
    private String interrupted(CountDownLatch moment) throws Exception {
        var end = new CompletableFuture<String>();
        var thread = Thread.startVirtualThread(() ->
                end.complete(reason() + (Thread.currentThread().isInterrupted() ? "" : ", forgotten")));
        assertTrue(moment.await(10, TimeUnit.SECONDS));
        assertThrows(TimeoutException.class, () -> end.get(100, TimeUnit.MILLISECONDS));
        thread.interrupt();
        return end.get(5, TimeUnit.SECONDS);
    }

    // Only its own: issue 24, criterion 9

    @ParameterizedTest
    @ValueSource(strings = {"", OWN_ACTIVATION, FOREIGN_ACTIVATION})
    void aForeignPackIsNotTouched(String config) {
        approve("One.");
        service.pack(NAME, FOREIGN_PACK);
        service.activation(NAME, config.isEmpty() ? null : config);
        var packs = service.packs();
        var activations = service.activations();

        assertEquals(List.of(INFO, GET_PACK), calls(() ->
                assertEquals(end(Optional.of(CharterReason.NAME_TAKEN), false, Optional.empty()), publish())));

        assertEquals(packs, service.packs());
        assertEquals(activations, service.activations());
    }

    /** For each of the four writes: make and replace, pack and activation. */
    @ParameterizedTest
    @CsvSource({"false, false", "false, true", "true, false", "true, true"})
    void whatComesAfterTheReadIsNotWrittenOver(boolean isReplaced, boolean isActivation) {
        if (isReplaced) {
            published("One.");
            service.activation(NAME, MORE);
        }
        approve("Two.");
        service.fault(1, is(isActivation ? PUT_ACTIVATION : PUT_PACK), Fault.after(() -> {
            if (isActivation) {
                service.activation(NAME, FOREIGN_ACTIVATION);
            } else {
                service.pack(NAME, FOREIGN_PACK);
            }
        }));

        assertEquals("name-taken", reason());

        if (isActivation) {
            assertEquals(FOREIGN_ACTIVATION, service.activations().get(NAME));
            assertTrue(storedTexts().contains("Two."));
        } else {
            assertEquals(FOREIGN_PACK, service.packs().get(NAME));
            assertEquals(isReplaced ? MORE : null, service.activations().get(NAME));
        }
    }

    /** The service then looks at the identifier before the condition, so only the next publication knows. */
    @Test
    void whatComesAfterTheUploadWasAcceptedIsNotWrittenOver() {
        published("One.");
        approve("Two.");
        service.hold();
        service.fault(1, is(ASK_UPLOAD), Fault.after(() -> {
            service.pack(NAME, FOREIGN_PACK);
            service.release();
        }));
        assertEquals(end(Optional.of(CharterReason.REFUSED), false, Optional.empty()), publish());
        assertEquals("name-taken", reason());
        assertEquals(FOREIGN_PACK, service.packs().get(NAME));
    }

    /** SC-010 of the specification: a service that is down, slow or refuses the token says nothing about the name. */
    @Test
    void aServiceThatIsDownNeverMeansThatTheNameIsTaken() {
        service.pack(NAME, FOREIGN_PACK);
        service.activation(NAME, FOREIGN_ACTIVATION);
        for (var fault : List.of(Fault.CUT, Fault.LOST, Fault.answers(Answer.of(401, "")),
                Fault.answers(Answer.of(503, "")), Fault.answers(Answer.of(200, "")))) {
            for (var number = 1; number <= 2; number++) {
                service.faultAt(number, fault);
                assertNotEquals("name-taken", reason());
            }
        }
        service.pack(NAME, null);
        service.fault(is(GET_ACTIVATION), Fault.CUT);
        assertEquals("unreachable", reason());
        assertEquals(FOREIGN_ACTIVATION, service.activations().get(NAME));
    }
}
