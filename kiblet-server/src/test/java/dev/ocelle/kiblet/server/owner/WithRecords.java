// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnProposal;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.SourceView;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.io.IOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;

/**
 * For tests that need records of the sources of {@link ServerWithProjects}. What one test leaves stays for all, so each
 * takes record numbers of its own and looks only at those. No test compares a whole list.
 */
abstract class WithRecords extends WithRules {

    protected static final SourceKey TEAM = key("team", Optional.empty());
    /** The source for the project {@code test}. */
    protected static final SourceKey OWN = key("own", Optional.of(PROJECT));

    private static final AtomicInteger NUMBERS = new AtomicInteger(1000);
    private static final AtomicInteger REVISIONS = new AtomicInteger();
    /** A reading is of the whole folder, so it keeps the files of the tests before. */
    private static final Map<SourceKey, Map<String, String>> FOLDERS = new HashMap<>();

    private static SourceKey key(String name, Optional<ProjectId> project) {
        return new SourceKey(name, "/made-up/" + name, "main", "adr", project);
    }

    @BeforeEach
    void theServerHasReadTheSources() throws Exception {
        awaitTheFirstReading(kiblet);
    }

    @AfterEach
    void theSourcesFailAgain() {
        failAgain(kiblet);
    }

    /** As the server left them: other tests of the same server wait until every source shows a failure. */
    private static void failAgain(Kiblet kiblet) {
        List.of(TEAM, OWN).forEach(source -> kiblet.forSource(source).failed(Failure.NOT_REACHED));
    }

    /** The server reads each source once, in vain. A reading of a test must not come before that. */
    private static void awaitTheFirstReading(Kiblet kiblet) throws Exception {
        var desk = kiblet.forOwner(new Identity(OWNER, Identity.Kind.PERSON));
        until(() -> desk.sources().stream()
                .allMatch(source -> source.failure().isPresent() || source.revision().isPresent()),
                "the sources were not read");
    }

    protected static int number() {
        return NUMBERS.incrementAndGet();
    }

    protected static String path(int number) {
        return "adr/" + number + ".md";
    }

    protected static String text(int number, String docStatus, String status, String decision) {
        return """
                ---
                title: "ADR-%04d: Logs"
                doc_status: %s
                kind: ADR
                ---

                ## Status

                %s

                ## Decision

                %s
                """.formatted(number, docStatus, status, decision);
    }

    protected static void put(SourceKey source, String file, String text) {
        FOLDERS.computeIfAbsent(source, _ -> new TreeMap<>()).put(file, text);
    }

    /** An accepted record that counts. */
    protected static void put(SourceKey source, int number, String decision) {
        put(source, path(number), text(number, "active", "Accepted.", decision));
    }

    /** Its two statuses do not agree, so there is a question about the whole record. */
    protected static void putUnclear(SourceKey source, int number, String decision) {
        put(source, path(number), text(number, "draft", "Accepted.", decision));
    }

    protected static void remove(SourceKey source, int number) {
        FOLDERS.get(source).remove(path(number));
    }

    /**
     * For records of the source {@link #TEAM} that made a page long. Left as they are, they would be read again with
     * every later reading, and shown again for every later list.
     */
    protected void makeShort(List<Integer> numbers) {
        numbers.forEach(number -> put(TEAM, number, "We do."));
        read(TEAM);
        desk().sources().stream().flatMap(source -> source.reports().stream())
                .filter(report -> numbers.contains(report.record().number()))
                .forEach(report -> desk().dealtWith(report.id()));
    }

    /** @return the revision */
    protected String read(SourceKey source) {
        return read(kiblet, source);
    }

    private static String read(Kiblet kiblet, SourceKey source) {
        var revision = "r" + REVISIONS.incrementAndGet();
        List<FileAt> files = FOLDERS.getOrDefault(source, Map.of()).entrySet().stream()
                .<FileAt>map(file -> new FileAt.TextFile(file.getKey(), file.getValue())).toList();
        kiblet.forSource(source).read(new FolderAt(revision, files));
        return revision;
    }

    /** What an agent of its project proposes from the last report of this record. */
    protected OwnProposal proposedFrom(SourceKey source, int number, ProjectId project, Content content) {
        var agent = agent(project, "Example agent");
        return agent.proposeRule(content, List.of(), (_, _) -> {}, Optional.of(lastReport(agent, source, number)))
                .own();
    }

    protected static EntryId lastReport(ProjectDesk agent, SourceKey source, int number) {
        return agent.reports().stream().filter(report -> report.record().number() == number
                && report.record().source().equals(source.name())).findFirst().orElseThrow().id();
    }

    /** For a test that does not extend this class. */
    static SourceView.Question newQuestion(Kiblet kiblet) throws Exception {
        awaitTheFirstReading(kiblet);
        var number = number();
        putUnclear(TEAM, number, "We do.");
        read(kiblet, TEAM);
        failAgain(kiblet);
        return kiblet.forOwner(new Identity(OWNER, Identity.Kind.PERSON)).sources().stream()
                .flatMap(source -> source.questions().stream())
                .filter(question -> question.record().number() == number).findFirst().orElseThrow();
    }

    protected SourceView.Question storedQuestion(int number) {
        return desk().sources().stream().flatMap(source -> source.questions().stream())
                .filter(question -> question.record().number() == number).findFirst().orElseThrow();
    }

    /** Waits for the next millisecond, so that a time taken from now on is another one. */
    protected static void laterThan(Instant time) throws Exception {
        until(() -> Instant.now().isAfter(time.plusMillis(1)), "the time stands still");
    }

    /**
     * An identifier without the zeros at the front of its parts. A lenient reader takes it for the same one; it is the
     * same text if no part begins with a zero.
     */
    protected static String shortened(String id) {
        return Stream.of(id.split("-")).map(part -> part.replaceFirst("^0+(?=.)", ""))
                .collect(Collectors.joining("-"));
    }

    /** What a list shows after the entry of this record, as much as one page takes. */
    protected JsonNode pageAfter(String list, int number) throws IOException {
        // Each request makes the whole list anew, so few of them.
        var after = "";
        var page = get("/owner/" + list + "?limit=100");
        while (!each(page, "number").contains("" + number)) {
            after = "&after=" + page.get("next").asString();
            page = get("/owner/" + list + "?limit=100" + after);
        }
        var upTo = each(page, "number").indexOf("" + number) + 1;
        var mark = get("/owner/" + list + "?limit=" + upTo + after).get("next").asString();
        return get("/owner/" + list + "?limit=100&after=" + mark);
    }

    /** The entries of a list that are about this record, over all pages. */
    protected List<JsonNode> listed(String list, int number) throws IOException {
        return allPages("/owner/" + list + "?limit=100").stream()
                .filter(item -> item.get("number").asInt() == number).toList();
    }
}
