// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Two servers with the same story for the project "shop", but for one thing that it may not see. Its agent sends both
 * the same requests, and each answer must be the same, character for character. There is no port and no key here, only
 * the tools and a store in memory.
 */
final class Twins {

    static final ProjectId SHOP = new ProjectId("shop");
    static final ProjectId OTHER = new ProjectId("other");
    static final Reach FOR_SHOP = new Reach.OneProject(SHOP);
    static final Reach FOR_OTHER = new Reach.OneProject(OTHER);
    static final Reach FOR_ALL = new Reach.AllProjects();

    /** For all projects, public ones too. With this name, two reports or one with its text fill two parts. */
    static final SourceKey OPEN = source("open-" + "x".repeat(19_000), Optional.empty());
    static final SourceKey CLOSED = source("closed", Optional.empty());
    static final SourceKey CLOSED_OF_SHOP = source("closed-of-shop", Optional.of(SHOP));
    static final SourceKey OF_OTHER = source("of-other", Optional.of(OTHER));
    /** For all, and no longer in the settings: only {@link Server#readSecretly} knows it. */
    static final SourceKey OUT_OF_SETTINGS = source("gone", Optional.empty());

    private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
    private static final Pattern MORE = Pattern.compile(" and more=\"([^\"]*)\"\\.$");
    private static final Pattern REPORT = Pattern.compile("\nReport (\\S+)\n");
    static final String FILLER = "Filler ";
    static final String STORED = "Proposed as rule ";
    static final String WAITS = "It waits for a person and does not count yet.";
    static final String ENDED = "It has ended: it no longer waits, and this project does not get it.";
    private static final String UNKNOWN_RULE = "This project has no rule ";
    static final String NO_VERSION = "This project has no such version.";
    static final String ALIKE = "These rules and proposals may look alike.";
    private static final String NO_LIST = "The list of rules that may look alike comes only with the first answer";
    static final String NO_REPORT = "This report is not there.";
    static final String NO_REQUEST = "This project has no such request.";

    /**
     * More than ten rules that the shop gets, two of which change places if a word counts for more or for less, and a
     * question that finds them all.
     */
    static final List<String> ALIKE_ONE = List.of("vlinder trompet", "walnoot perzik", "kapstok zeilboot",
            "kapstok perzik", "kapstok perzik and more", "zeilboot perzik", "zeilboot perzik and more");
    static final List<String> ALIKE_TWO = List.of("perzik lantaarn one", "perzik lantaarn two",
            "perzik lantaarn six", "perzik lantaarn ten", "perzik lantaarn red");
    static final String QUESTION = "walnoot perzik kapstok zeilboot lantaarn vlinder trompet";

    private final Server one;
    private final Server other;

    Twins(boolean isPublic, Consumer<Server> hidden, Consumer<Server> instead, Leak leak) {
        one = new Server(isPublic, hidden, leak);
        other = new Server(isPublic, instead, leak);
    }

    private static SourceKey source(String name, Optional<ProjectId> project) {
        return new SourceKey(name, "/repos/" + name, "main", "adr", project);
    }

    static Content rule(String text, Reach reach, Link... links) {
        return new Content(text, "Because.", null, reach, Set.of(), Set.of(), List.of(links));
    }

    static Link replaces(VersionId version) {
        return new Link.Replaces(version, Optional.empty());
    }

    /** A tool that also looks where it must not. Gets what the tool answered, and gives what it says instead. */
    @FunctionalInterface
    interface Leak {
        Leak NONE = (_, _, _, told) -> told;

        String said(Server server, String tool, Map<String, Object> sent, String told);
    }

    /** The two answers are not the same. Not used for anything else that goes wrong. */
    static final class Difference extends AssertionError {

        Difference(String request, String one, String other) {
            super(request + "\n--- one:\n" + one + "\n--- other:\n" + other);
        }
    }

    /** A drift report as the tool takes it. */
    static Map<String, Object> drift(VersionId version, String work) {
        return Map.of("version", version.value().toString(), "work", work, "place", "src/A.java",
                "wrong", "It breaks the rule in " + work + ".");
    }

    /** A drift report at a work and place of one's own. */
    static Map<String, Object> drift(VersionId version, String work, String place) {
        var sent = new LinkedHashMap<>(drift(version, work));
        sent.put("place", place);
        return sent;
    }

    /** A request as the tool takes it, for the same break. */
    static Map<String, Object> request(VersionId version, String work) {
        var sent = new LinkedHashMap<>(drift(version, work));
        sent.put("reason", "Needed for " + work + ".");
        sent.put("side_effects", "None.");
        return sent;
    }

    /**
     * What is hidden is made with identifiers and a clock of its own. If it took those of the visible things, these
     * would differ by that alone.
     */
    static final class Server {

        final MemoryStore store = new MemoryStore();
        final OwnerDesk owner;
        final ProjectDesk shop;
        final OwnerDesk secretly;
        final ProjectDesk other;
        /** The other project, for what the shop may see of it. */
        final ProjectDesk otherSeen;
        /** The agent of the shop, for what it did in a time that must stay hidden. */
        final ProjectDesk shopBefore;
        /** Made by a person for the shop, which gets both. */
        final Proposal first;
        final Proposal second;
        /** Proposed by the shop. */
        final Proposal own;
        /** For all projects, so that the other one gets it too. */
        final Proposal forAll;
        /** What was told of a hidden report and of a hidden request, as a tool takes it. */
        final List<Map<String, Object>> hiddenDrift = new ArrayList<>();
        final List<Map<String, Object>> hiddenRequests = new ArrayList<>();

        private final List<UUID> hiddenIds = new ArrayList<>();
        private final Map<SourceKey, Map<Integer, FileAt>> files = new LinkedHashMap<>();
        private final Kiblet hidden;
        private final List<Tools.Tool> tools;
        /** Without a wait, so that a call that is held up shows it at once. */
        private final Turns turns = new Turns(Duration.ZERO);
        private final Leak leak;
        private int lastId;
        /** For the limits only. */
        private Instant now = NOW;

        Server(boolean isPublic, Consumer<Server> story, Leak leak) {
            this.leak = leak;
            var visible = new Kiblet(store, () -> NOW, () -> new UUID(1, ++lastId),
                    configured(OPEN, CLOSED, CLOSED_OF_SHOP, OF_OTHER));
            hidden = new Kiblet(store, () -> NOW.minusSeconds(hiddenIds.size()), this::hiddenId,
                    configured(OPEN, CLOSED, CLOSED_OF_SHOP, OF_OTHER, OUT_OF_SETTINGS));
            tools = Tools.all(() -> now);
            var person = new Identity("Robin Example", Identity.Kind.PERSON);
            var agent = new Identity("key of the shop", Identity.Kind.AGENT);
            owner = visible.forOwner(person);
            shop = visible.forProject(SHOP, agent);
            secretly = hidden.forOwner(person);
            otherSeen = visible.forProject(OTHER, new Identity("another key", Identity.Kind.AGENT));
            other = hidden.forProject(OTHER, new Identity("another key", Identity.Kind.AGENT));
            shopBefore = hidden.forProject(SHOP, agent);

            owner.makeProject(SHOP, "Shop", Set.of(new WorkKind("docs"), new WorkKind("server")));
            owner.makeProject(OTHER, "Other", Set.of());
            owner.setPublic(SHOP, isPublic);
            first = release(new Content("First. " + "a".repeat(9_000), "Because.", null, FOR_SHOP,
                    Set.of(new WorkKind("docs")), Set.of("src/**"), List.of()));
            second = release(rule("Second. " + "b".repeat(9_000), FOR_SHOP));
            forAll = release(rule("For all. " + "c".repeat(9_000), FOR_ALL));
            own = shop.proposeRule(rule("Own.", FOR_SHOP));
            owner.no(shop.proposeRule(rule("Rejected.", FOR_SHOP)).version());
            put(OPEN, 1, "Accepted.", "d".repeat(1_000));
            put(OPEN, 2, "Accepted. Supersedes ADR-0001 in part.", "Short.");
            put(OPEN, 3, "Accepted.", "Short.");
            read(visible, OPEN);
            answer(owner, true);

            story.accept(this);

            put(OPEN, 4, "Accepted.", "Short.");
            read(visible, OPEN);
            release(rule("Last. " + "f".repeat(9_000), FOR_SHOP));
            // Two parts of the list: each beginning has 100 characters, and these count twice.
            IntStream.range(0, 65).forEach(number -> call(shop, "propose_rule",
                    Map.of("text", FILLER + number + "\ud83d\ude80".repeat(100), "reason", "Because.")));
        }

        private static List<Source> configured(SourceKey... keys) {
            var closed = Set.of(CLOSED, CLOSED_OF_SHOP);
            return Stream.of(keys).map(key -> new Source(key, !closed.contains(key), Optional.empty())).toList();
        }

        /** Through the desk, so it does not count for the limit of a key. */
        void reportSecretly(ProjectDesk desk, Map<String, Object> sent) {
            desk.reportDrift(version(sent), about(sent), (String) sent.get("wrong"), _ -> true);
            hiddenDrift.add(sent);
        }

        /** Through the desk, as {@link #reportSecretly}. */
        ExceptionId askSecretly(ProjectDesk desk, Map<String, Object> sent) {
            var texts = new RequestTexts((String) sent.get("reason"), (String) sent.get("side_effects"),
                    Optional.empty());
            var answer = desk.askException(version(sent), about(sent), (String) sent.get("wrong"), texts, _ -> {
                // No limit of a key.
            });
            hiddenRequests.add(sent);
            return ((AskAnswer.Waits) answer).id();
        }

        private static VersionId version(Map<String, Object> sent) {
            return new VersionId(UUID.fromString((String) sent.get("version")));
        }

        private static Case about(Map<String, Object> sent) {
            return new Case((String) sent.get("work"), (String) sent.get("place"));
        }

        private UUID hiddenId() {
            hiddenIds.add(new UUID(2, hiddenIds.size()));
            return hiddenIds.getLast();
        }

        /** Approved, and allowed in public. */
        Proposal release(Content content) {
            return release(owner.proposeRule(content));
        }

        Proposal release(Proposal proposal) {
            owner.yes(proposal.version());
            owner.allowInPublic(proposal.version());
            return proposal;
        }

        void put(SourceKey source, int number, String status, String text) {
            var path = "adr/%04d-r.md".formatted(number);
            files.computeIfAbsent(source, _ -> new TreeMap<>()).put(number, new FileAt.TextFile(path, """
                    ---
                    title: "ADR-%04d: A record"
                    doc_status: active
                    kind: ADR
                    ---
                    ## Status

                    %s

                    ## Decision

                    %s
                    """.formatted(number, status, text)));
        }

        void readSecretly(SourceKey source) {
            read(hidden, source);
        }

        private void read(Kiblet reader, SourceKey source) {
            reader.forSource(source).read(new FolderAt("r1", List.copyOf(files.get(source).values())));
        }

        /** To the only question that waits. */
        void answer(OwnerDesk by, boolean yes) {
            var questions = by.sources().stream().flatMap(source -> source.questions().stream()).toList();
            assertEquals(1, questions.size());
            by.answer(questions.getFirst().id(), questions.getFirst().entry(), yes);
        }

        /** As over the port: the limits are those that all keys use, and an agent sees whether it is an error. */
        String call(ProjectDesk desk, String name, Map<String, Object> sent) {
            var tool = tools.stream().filter(tried -> tried.name().equals(name)).findFirst().orElseThrow();
            var answer = turns.take(desk.project().id(), () -> tool.call(desk, sent));
            return answer.text() + (answer.isError() ? "\nan error" : "");
        }

        /** Takes all the room of the other project. Not one of the hidden ones: nobody sends 5 MB again. */
        void fillTheOther() {
            var act = new Act.Proposed(new RuleId(new UUID(3, 1)), new VersionId(new UUID(3, 2)), 1,
                    rule("g".repeat(5_000_000 - "Because.".length()), FOR_ALL), Optional.empty());
            store.change(OTHER, changes -> {
                changes.propose(NOW, new Identity("another key", Identity.Kind.AGENT), act);
                return null;
            });
            assertThrows(Refused.class, () -> other.proposeRule(rule("One more.", FOR_OTHER)));
        }

        /** The limits count what the work does as an hour old. */
        void anHourEarlier(Runnable work) {
            now = NOW.minus(Duration.ofHours(1));
            work.run();
            now = NOW;
        }

        /** As many calls as may run at once, and none of them ends. */
        void keepBusy(ProjectId project) {
            assertTrue(turns.placesOf(project).tryAcquire(Turns.MOST));
        }

        boolean isBusy(ProjectId project) {
            return turns.placesOf(project).availablePermits() == 0;
        }

        String ask(String tool, Map<String, Object> sent) {
            return leak.said(this, tool, sent, call(shop, tool, sent));
        }

        private Stream<Content> hiddenContents() {
            return owner.rules().stream().flatMap(rule -> rule.versions().stream())
                    .filter(version -> hiddenIds.contains(version.id().value())).map(Version::content)
                    .filter(content -> !content.text().startsWith(FILLER));
        }
    }

    /** @param expected a part of the answer, so that two equal failures do not pass */
    String same(String expected, String tool, Map<String, Object> sent) {
        return same(expected, tool, sent, sent);
    }

    /** One server gets a report with the proposal, and the other none. */
    String sameWithAReport(String expected, EntryId report, Map<String, Object> sent) {
        return same(expected, "propose_rule", with(sent, report.value().toString()), sent);
    }

    private static Map<String, Object> with(Map<String, Object> sent, String report) {
        var with = new LinkedHashMap<>(sent);
        with.put("report", report);
        return with;
    }

    private String same(String expected, String tool, Map<String, Object> sent, Map<String, Object> toTheOther) {
        var answer = one.ask(tool, sent);
        var second = other.ask(tool, toTheOther);
        if (!answer.equals(second)) {
            throw new Difference(tool + " " + sent, answer, second);
        }
        assertTrue(answer.contains(expected), () -> tool + " " + sent + " should say: " + expected + "\n" + answer);
        return answer;
    }

    /** At least two parts, for which both get the value that one of them gave. */
    String parts(String expected, String tool, Map<String, Object> sent) {
        var all = new StringBuilder();
        var arguments = new LinkedHashMap<>(sent);
        for (var part = same(expected, tool, arguments);; part = same(" of ", tool, arguments)) {
            all.append(part).append('\n');
            var more = MORE.matcher(part);
            if (!more.find()) {
                assertTrue(arguments.containsKey("more"), () -> "only one part: " + all);
                return all.toString();
            }
            arguments.put("more", more.group(1));
        }
    }

    /** What happens after the story, on each server. */
    void then(Consumer<Server> onOne, Consumer<Server> onOther) {
        onOne.accept(one);
        onOther.accept(other);
    }

    /** At least two parts of the rules. */
    void allRules() {
        parts("approved rules apply.", "get_rules", Map.of());
    }

    /**
     * The shop tells, letter by letter, what a hidden report and a hidden request told, and sends every hidden
     * identifier to the three tools of drift and exceptions. The first are enough, as for
     * {@link #repeatWhatIsHidden}.
     *
     * @param reported what the shop is told about such a report
     * @param asked what it is told about such a request
     */
    void repeatDriftAndRequests(String reported, String asked) {
        for (var sent : Stream.of(one, other).flatMap(server -> server.hiddenDrift.stream()).distinct().toList()) {
            same(reported, "report_drift", sent);
        }
        for (var sent : Stream.of(one, other).flatMap(server -> server.hiddenRequests.stream()).distinct().toList()) {
            same(asked, "request_exception", sent);
        }
        for (var id : Stream.of(one, other).flatMap(server -> server.hiddenIds.stream().limit(30)).distinct().toList()) {
            var version = new VersionId(id);
            same(NO_VERSION, "report_drift", drift(version, "a hidden identifier"));
            same(NO_VERSION, "request_exception", request(version, "a hidden identifier"));
            same(NO_REQUEST, "get_exceptions", Map.of("request", id.toString()));
        }
    }

    /** @param ownAgain what the answer says when the shop sends its proposal again */
    void assertTheSame(String ownAgain) {
        look();
        repeatWhatIsHidden();
        same(ownAgain, "propose_rule", Map.of("text", "Own.", "reason", "Because."));
        same(ownAgain.equals(STORED) ? UNKNOWN_RULE : ownAgain, "propose_rule",
                Map.of("text", "Own.", "reason", "Because.", "new_version_of", one.own.rule().value().toString()));
        if (ownAgain.equals(ENDED)) {
            same("Nothing was stored. ", "propose_rule", Map.of("text", "New.", "reason", "Because.", "replaces",
                    List.of(one.own.version().value().toString())));
        }
        for (var number = 1; number <= 6; number++) {
            same(number <= 5 ? STORED : "can store 5 new versions of one rule in 24 hours.", "propose_rule",
                    Map.of("text", "Version " + number, "reason", "Because.", "new_version_of",
                            one.first.rule().value().toString()));
        }
        lookAtProposals();
        finishReports();
    }

    /** The other limit takes longer to reach. */
    void assertTheSameUntilTheLimit() {
        var answer = STORED;
        for (var number = 0; answer.startsWith(STORED); number++) {
            answer = same("", "propose_rule", Map.of("text", "Until the limit " + number, "reason", "Because."));
        }
        assertTrue(answer.contains("can store 200 proposals in 24 hours."), answer);
    }

    /** issue 28, criteria 4 and 5: what may look alike, with search words and without. Sent again, there is no list. */
    void lookAlike(String name) {
        for (var isNew : List.of(true, false)) {
            var expected = isNew ? STORED : NO_LIST;
            for (var text : List.of(QUESTION, "kapstok zeilboot", "walnoot lantaarn")) {
                var sent = Map.<String, Object>of("text", text + " " + name, "reason", "Because.");
                assertEquals(isNew, same(expected, "propose_rule", sent).contains(ALIKE), text);
            }
            var sent = Map.<String, Object>of("text", "Found by its words " + name, "reason", "Because.",
                    "search_words", List.of(QUESTION.split(" ")));
            assertEquals(isNew, same(expected, "propose_rule", sent).contains("\n> vlinder trompet"));
        }
    }

    /** What a charter is made from, for the shop and for the other project. */
    void sameCharters() {
        for (var desk : List.<Function<Server, ProjectDesk>>of(server -> server.shop, server -> server.otherSeen)) {
            assertEquals(desk.apply(other).rules(), desk.apply(one).rules());
            assertEquals(desk.apply(other).project().kinds(), desk.apply(one).project().kinds());
        }
    }

    void look() {
        parts("approved rules apply.", "get_rules", Map.of());
        parts("approved rules apply.", "get_rules", Map.of("kinds", List.of("server"), "files", List.of("src/A.java")));
        same("approved rules apply.", "get_rules", Map.of("kinds", List.of("server"), "files", List.of("docs/a.md")));
        parts("not in the list above", "get_rules", Map.of("kinds", List.of("payroll")));
        same("does not have all of these kinds", "propose_rule",
                Map.of("text", "New.", "reason", "Because.", "kinds", List.of("payroll")));
        lookAtProposals();
        var reports = REPORT.matcher(parts("reports wait for this project.", "waiting_records", Map.of())).results()
                .map(found -> found.group(1)).toList();
        assertTrue(reports.contains(one.shop.reports().getFirst().id().value().toString()), reports::toString);
        var texts = reports.stream().map(report ->
                parts("This record is new.", "waiting_records", Map.of("report", report))).toList();
        assertTrue(texts.getFirst().contains("counts, although this was not clear:"), texts::getFirst);
    }

    /** All but the first, each twice. */
    private void finishReports() {
        one.shop.reports().stream().skip(1).map(report -> Map.<String, Object>of("report",
                report.id().value().toString())).forEach(sent -> {
                    same("Done.", "record_done", sent);
                    same("Done.", "record_done", sent);
                });
        same("1 report waits for this project.", "waiting_records", Map.of());
    }

    /** All parts of the list. */
    String lookAtProposals() {
        return parts(" were proposed for this project", "get_proposals", Map.of());
    }

    /**
     * With the identifiers of both servers, which are made up for the one that does not have them. The first are
     * enough: only another project at its limit makes more.
     */
    private void repeatWhatIsHidden() {
        var ids = Stream.of(one, other).flatMap(server -> server.hiddenIds.stream().limit(30)).distinct()
                .map(UUID::toString).toList();
        for (var id : ids) {
            same(NO_REPORT, "waiting_records", Map.of("report", id));
            same(NO_REPORT, "record_done", Map.of("report", id));
            same(NO_REPORT, "propose_rule", Map.of("text", "New.", "reason", "Because.", "report", id));
            same(NO_REPORT, "propose_rule", Map.of("text", "New.", "reason", "Because.", "report", id,
                    "new_version_of", one.first.rule().value().toString()));
            same(UNKNOWN_RULE + id, "propose_rule",
                    Map.of("text", "New.", "reason", "Because.", "new_version_of", id));
            same(UNKNOWN_RULE + id, "propose_rule",
                    Map.of("text", "New.", "reason", "Because.", "contradicts", List.of(id)));
            same("This project has no version " + id, "propose_rule",
                    Map.of("text", "New.", "reason", "Because.", "replaces", List.of(id)));
        }
        for (var content : Stream.of(one, other).flatMap(Server::hiddenContents).distinct().toList()) {
            var sent = Map.<String, Object>of("text", content.text(), "reason", content.reason(), "for_all_projects",
                    content.reach().equals(FOR_ALL));
            for (var id : ids) {
                var version = new LinkedHashMap<>(sent);
                version.put("for_all_projects", false);
                version.put("new_version_of", id);
                same(UNKNOWN_RULE + id, "propose_rule", version);
            }
            same(STORED, "propose_rule", sent);
        }
        repeatDriftAndRequests("The report is stored.", " waits for a person.");
    }

    /** The first lines of both answers, without identifiers. For what a named exception lets differ. */
    List<String> firstLines(String tool, Function<Server, Map<String, Object>> sent) {
        return Stream.of(one, other).map(server -> server.ask(tool, sent.apply(server)).lines().findFirst()
                .orElseThrow().replaceAll("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}", "ID")).toList();
    }
}
