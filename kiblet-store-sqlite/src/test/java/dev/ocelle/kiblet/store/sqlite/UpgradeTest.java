// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.search.Words;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import dev.ocelle.kiblet.store.tests.Parts;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A database that an older Kiblet made comes over whole: {@code main.sqlite} from one without exceptions, and
 * {@code layout-3.sqlite} from one without the tables about proposals, {@code layout-4.sqlite} from one without the
 * index of the words, and {@code layout-5.sqlite} from one without what rules are made from. The text file beside each
 * is what the owner could read then.
 */
class UpgradeTest {

    private static final ProjectId SHOP = new ProjectId("example-shop");
    private static final ProjectId DESK = new ProjectId("example-desk");
    private static final SourceKey OF_THE_SHOP = repository("shop", Optional.of(SHOP));

    @TempDir
    Path temp;
    private Path database;

    private void copy(String name) throws IOException {
        database = temp.resolve("kiblet.db");
        try (var made = UpgradeTest.class.getResourceAsStream("/databases/" + name + ".sqlite")) {
            Files.copy(made, database);
        }
    }

    @ParameterizedTest
    @CsvSource({"main, 2, 0", "layout-3, 3, 1", "layout-4, 4, 0", "layout-5, 5, 0"})
    void everythingTheOwnerCouldReadIsStillThere(String name, String layout, int drift) throws Exception {
        copy(name);
        assertEquals(layout, LayoutTest.layoutOf(database).getFirst());
        try (var store = SqliteStore.open(database)) {
            assertEquals(expected(name), store.ask(ALICE, UpgradeTest::whatTheOwnerReads));
            assertEquals(drift,
                    store.ask(ALICE, view -> view.drift(Optional.empty(), Optional.empty(), 10)).size());
        }
        assertEquals("6", LayoutTest.layoutOf(database).getFirst());
    }

    @ParameterizedTest
    @ValueSource(strings = {"main", "layout-3", "layout-4", "layout-5"})
    void everyQuestionAboutSomeOfTheRulesGivesItsPart(String name) throws Exception {
        copy(name);
        try (var store = SqliteStore.open(database)) {
            var parts = store.ask(ALICE, view -> new Parts(view.rules(), view.history()));
            store.ask(ALICE, view -> {
                parts.assertOwner(view);
                return null;
            });
            for (var project : List.of(SHOP, DESK)) {
                store.ask(project, view -> {
                    parts.assertProject(project, view);
                    return null;
                });
            }
        }
        ProposalsTest.assertFits(database);
    }

    /** issue 28, criterion 9: what was stored before there was a search is found as if it had always been there. */
    @ParameterizedTest
    @ValueSource(strings = {"main", "layout-3", "layout-4", "layout-5"})
    void theRulesAreFoundByTheirWords(String name) throws Exception {
        copy(name);
        try (var store = SqliteStore.open(database)) {
            assertFound(store);
        }
        SearchIndexTest.assertAsMadeAgain(database);
    }

    /** Each rule by each word of each version, and for each project what the same history gives in memory. */
    private static void assertFound(SqliteStore store) {
        var texts = new ArrayList<String>();
        var rules = store.ask(ALICE, OwnerView::rules);
        for (var rule : rules) {
            for (var version : rule.versions()) {
                texts.add(version.content().text() + "\n" + version.content().reason());
                for (var word : Words.in(texts.getLast())) {
                    assertTrue(store.ask(ALICE, view -> view.find(word)).contains(rule.id()), word);
                }
            }
        }
        texts.add(String.join("\n", texts));
        try (var inMemory = new MemoryStore()) {
            store.ask(ALICE, OwnerView::history).forEach(entry -> SearchTwins.add(inMemory, entry));
            assertNotEquals(List.of(), inMemory.ask(SHOP, view -> view.alike(texts.getLast(), SearchTwins.NO_RULE, 9)));
            assertNotEquals(List.of(), inMemory.ask(DESK, view -> view.alike(texts.getLast(), SearchTwins.NO_RULE, 9)));
            for (var without : List.of(SearchTwins.NO_RULE, rules.getFirst().id())) {
                SearchTwins.assertFindTheSame(inMemory, store, List.of(SHOP, DESK), texts, without);
            }
        }
    }

    /** The shop had proposed it before it became public, and it has no permission. The desk is private. */
    @Test
    void whatAProjectProposedBeforeItBecamePublicIsNotFoundAfterTheUpgrade() throws Exception {
        copy("layout-4");
        try (var store = SqliteStore.open(database)) {
            var question = "Invoices are never changed.";
            assertEquals(List.of(), store.ask(SHOP, view -> view.alike(question, SearchTwins.NO_RULE, 10)));
            assertEquals(1, store.ask(DESK, view -> view.alike(question, SearchTwins.NO_RULE, 10)).size());
            assertEquals(1, store.ask(SHOP, view -> view.alike("a week for refunds", SearchTwins.NO_RULE, 10)).size());
        }
    }

    /** issue 28, criterion 9. */
    @Test
    void aBackupOfAnUpgradedDatabaseCanBeRestoredAndSearched() throws Exception {
        copy("layout-4");
        SqliteStore.open(database).close();
        Backup.make(database, temp.resolve("backup.gz"));
        var restored = temp.resolve("restored.db");
        Restore.from(temp.resolve("backup.gz"), restored);
        assertEquals(BackupTest.everyRow(database), BackupTest.everyRow(restored));
        try (var store = SqliteStore.open(restored)) {
            assertFound(store);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 5})
    void theOlderKibletRefusesAnUpgradedDatabaseAndChangesNothing(int layout) throws Exception {
        copy("layout-" + layout);
        SqliteStore.open(database).close();
        var upgraded = Files.readAllBytes(database);
        var olderLayout = layout == 4 ? LayoutTest.withoutSearch() : LayoutTest.withoutOrigin();
        var refused = assertThrows(DatabaseRefused.class, () -> LayoutTest.open(database, olderLayout));
        assertTrue(refused.getMessage().contains("this Kiblet knows only up to " + layout), refused.getMessage());
        assertEquals(-1, Arrays.mismatch(upgraded, Files.readAllBytes(database)));
    }

    /**
     * issue 32, criterion 8: in the order of the first entries. The shop's source has another name today, two sources
     * read the handbook for all, and one reads it for the desk.
     */
    @Test
    void eachRecordIsOneItem() throws Exception {
        copy("layout-5");
        SqliteStore.open(database).close();
        var handbook = repository("handbook", Optional.empty());
        var ofTheDesk = repository("handbook", Optional.of(DESK));
        var expected = new ArrayList<ItemId>();
        for (var number : List.of(1, 2)) {
            expected.add(ItemId.ofRecord(OF_THE_SHOP, number));
        }
        for (var number : List.of(3, 1, 2, 4)) {
            expected.add(ItemId.ofRecord(handbook, number));
        }
        expected.add(ItemId.ofRecord(ofTheDesk, 1));
        expected.add(ItemId.ofRecord(OF_THE_SHOP, 3));
        assertEquals(expected.stream().map(id -> id.value().toString()).toList(),
                ItemsTest.items(database).stream().map(line -> line.split(" ")[0]).toList());
    }

    private static SourceKey repository(String name, Optional<ProjectId> project) {
        return new SourceKey("any name", "https://example.org/" + name + ".git", "main", "docs/adr", project);
    }

    /** issue 32, criterion 8: the last report of a record that was there before. */
    @Test
    void aProposalCanComeFromARecordOfBefore() throws Exception {
        copy("layout-5");
        try (var store = SqliteStore.open(database)) {
            var reports = store.ask(SHOP, ProjectView::reports);
            var report = reports.stream().filter(known -> known.source().name().equals("shop-decisions")
                    && known.reported().number() == 2).findFirst().orElseThrow();
            var item = new Item(ItemKind.RECORD, ItemId.ofRecord(OF_THE_SHOP, 2));
            store.change(SHOP, changes -> {
                var found = changes.report(Set.of(report.source()), report.reported().id());
                assertEquals(Optional.of(new LastReport(report.source(), 2, report.reported().id(), true)), found);
                var without = HistoryGuardTest.proposed(70, 71, 1);
                changes.propose(Instant.EPOCH, ALICE.person(), new Act.Proposed(without.rule(), without.version(), 1,
                        without.content(), Optional.empty(), List.of(), List.of(item)));
                return null;
            });
            var rules = store.ask(ALICE, OwnerView::rules);
            assertEquals(List.of(List.of(item)), rules.stream().flatMap(rule -> rule.versions().stream())
                    .map(Version::madeFrom).filter(madeFrom -> !madeFrom.isEmpty()).toList());
        }
    }

    /** issue 32, criterion 8: what the upgrade keeps is what the core says for each of them. */
    @Test
    void whetherAReportOfBeforeMayBeNamedIsWhatTheCoreSays() throws Exception {
        copy("layout-5");
        try (var store = SqliteStore.open(database)) {
            var said = new HashSet<Boolean>();
            for (var source : store.ask(ALICE, OwnerView::sources)) {
                for (var record : source.records()) {
                    record.reported().ifPresent(reported -> {
                        var holds = Offer.holds(reported.standings(), record.newest().standings());
                        said.add(holds);
                        assertEquals(Optional.of(new LastReport(source.key(), reported.number(), reported.id(), holds)),
                                store.ask(SHOP, view -> view.report(Set.of(source.key()), reported.id())));
                    });
                }
            }
            assertEquals(Set.of(true, false), said);
        }
    }

    /** With other white space than the proposal that the older Kiblet stored and its owner rejected. */
    @Test
    void aRepeatOfWhatWasRejectedThenIsFoundByItsDigest() throws Exception {
        copy("layout-3");
        try (var store = SqliteStore.open(database)) {
            var rejected = store.ask(ALICE, OwnerView::rules).stream().flatMap(rule -> rule.versions().stream())
                    .filter(version -> version.content().text().startsWith("Say \"no\"")).findFirst().orElseThrow();
            assertEquals(State.REJECTED, rejected.state());
            var old = rejected.content();
            var again = new Content("\n" + old.text().replace("\n", "\r\n") + "  ", "another reason", Priority.P2,
                    old.reach(), old.kinds(), old.paths(), List.of());
            assertEquals(List.of(rejected.id()), store.ask(SHOP, view -> view.closedLike(again.digest())).stream()
                    .flatMap(rule -> rule.versions().stream()).map(VisibleVersion::id).toList());
        }
    }

    @Test
    void aRequestCanBeStoredAndAnswered() throws Exception {
        copy("main");
        var id = ExceptionRecordsTest.id(1);
        try (var store = SqliteStore.open(database)) {
            assertEquals(List.of(), store.ask(ALICE, OwnerView::exceptions));
            var rule = store.ask(SHOP, ProjectView::approved).getFirst().versions().getFirst().id();
            store.change(SHOP, changes -> {
                changes.ask(Instant.ofEpochMilli(1), new Identity("Robot", Identity.Kind.AGENT), id,
                        new DriftReport(rule, new Case("#7", "docs"), "wrong"),
                        new RequestTexts("reason", "side effects", Optional.empty()), "digest");
                return null;
            });
            store.change(ALICE, changes -> {
                changes.answer(Instant.ofEpochMilli(2), id, true);
                return null;
            });
        }
        try (var store = SqliteStore.open(database)) {
            var requests = store.ask(SHOP, ProjectView::exceptions);
            assertEquals(List.of(id), requests.stream().map(ExceptionRequest::id).toList());
            assertEquals(Optional.of(new Answer(true, ALICE.person(), Instant.ofEpochMilli(2))),
                    requests.getFirst().answer());
            assertEquals(expected("main"), store.ask(ALICE, UpgradeTest::whatTheOwnerReads).stream()
                    .takeWhile(line -> !line.startsWith("exception ")).toList());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"main", "layout-3", "layout-4", "layout-5"})
    void aSecondStartChangesNothing(String name) throws Exception {
        copy(name);
        SqliteStore.open(database).close();
        var upgraded = Files.readAllBytes(database);
        SqliteStore.open(database).close();
        assertEquals(-1, Arrays.mismatch(upgraded, Files.readAllBytes(database)));
    }

    /** While it changes a large database, a server answers nobody. Then the log must say why, and only then. */
    @Test
    void theLogSaysOnceThatAnOlderDatabaseIsChanged() throws Exception {
        copy("layout-4");
        assertEquals(List.of("An older database is changed from layout 4 to layout 6. This can take minutes. Do not "
                + "stop Kiblet; it answers when this is done."), loggedAtTheStart(database));
        assertEquals(List.of(), loggedAtTheStart(database), "a second start");
        assertEquals(List.of(), loggedAtTheStart(temp.resolve("new.db")), "a new database");
    }

    private static List<String> loggedAtTheStart(Path database) {
        var logged = new ArrayList<String>();
        var handler = new Handler() {
            @Override
            public void publish(LogRecord line) {
                logged.add(line.getMessage());
            }

            @Override
            public void flush() {
                // Nothing waits.
            }

            @Override
            public void close() {
                // Nothing is open.
            }
        };
        var logger = Logger.getLogger(Layout.class.getPackageName());
        logger.addHandler(handler);
        try {
            SqliteStore.open(database).close();
        } finally {
            logger.removeHandler(handler);
        }
        return logged;
    }

    // The words of the text files

    private static List<String> expected(String name) throws IOException {
        try (var text = UpgradeTest.class.getResourceAsStream("/databases/" + name + ".txt")) {
            return new String(text.readAllBytes(), StandardCharsets.UTF_8).lines().skip(1).toList();
        }
    }

    private static List<String> whatTheOwnerReads(OwnerView view) {
        var lines = new ArrayList<String>();
        view.projects().stream().sorted(Comparator.comparing(project -> project.id().value()))
                .map(UpgradeTest::line).forEach(lines::add);
        view.rules().stream().flatMap(rule -> rule.versions().stream().map(version -> lines(rule, version)))
                .sorted(Comparator.comparing(List::getFirst)).forEach(lines::addAll);
        view.sources().stream().flatMap(UpgradeTest::reports).forEach(lines::add);
        view.exceptions().stream().sorted(Comparator.comparing(request -> request.id().value())).flatMap(
                request -> lines(request, view.texts(request.id()).orElseThrow()).stream()).forEach(lines::add);
        return lines;
    }

    private static String line(Project project) {
        return "project " + project.id().value() + ": " + project.name() + ", "
                + (project.isPublic() ? "public" : "private") + ", " + kinds(project.kinds());
    }

    private static List<String> lines(Rule rule, Version version) {
        var content = version.content();
        var project = content.reach() instanceof Reach.OneProject(var one) ? "project " + one.value() : "all projects";
        var source = content.links().stream()
                .map(link -> link instanceof Link.ComesFrom(var text) ? shown(text) : link.toString())
                .collect(Collectors.joining(" "));
        return List.of("version " + version.id().value() + " of rule " + rule.id().value() + ", number "
                        + version.number() + ": " + lower(version.state()),
                "  for " + project + ", " + content.priority() + ", kinds " + kinds(content.kinds()) + ", paths "
                        + words(content.paths()),
                "  text: " + shown(content.text()),
                "  reason: " + shown(content.reason()),
                "  source: " + (source.isEmpty() ? "none" : source),
                "  proposed by " + version.proposer().name() + " at " + version.at(),
                "  answer: " + version.answer().map(answer -> (answer.yes() ? "yes" : "no") + " by "
                        + answer.by().name() + " at " + answer.at()).orElse("none"),
                "  for the public: " + version.publicPermission().map(given -> given.by().name() + " at " + given.at())
                        .orElse("none"));
    }

    private static List<String> lines(ExceptionRequest request, RequestTexts texts) {
        return List.of("exception " + request.id().value() + " of project " + request.project().value()
                        + " from version " + request.version().value(),
                "  about: " + request.about().work() + ", " + request.about().place() + ", " + request.wrong(),
                "  reason: " + shown(texts.reason()) + ", side effects: " + shown(texts.sideEffects())
                        + ", refutation: " + texts.refutation().map(UpgradeTest::shown).orElse("none"),
                "  asked by " + request.by().name() + " at " + request.at(),
                "  answer: " + request.answer().map(answer -> (answer.yes() ? "yes" : "no") + " by "
                        + answer.by().name() + " at " + answer.at()).orElse("none"));
    }

    private static Stream<String> reports(KnownSource source) {
        return source.records().stream().sorted(Comparator.comparing(known -> known.newest().number()))
                .flatMap(known -> known.reported().stream().flatMap(entry -> Stream.of(
                        "report " + entry.id().value() + ": " + lower(entry.report().orElseThrow()) + ", "
                                + source.key().name() + " " + entry.number() + ", " + entry.file() + " at "
                                + entry.revision() + ", since " + known.reportedAt().orElseThrow(),
                        "  text: " + shown(entry.text()))));
    }

    private static String kinds(Collection<WorkKind> kinds) {
        return words(kinds.stream().map(WorkKind::value).toList());
    }

    private static String words(Collection<String> words) {
        return words.isEmpty() ? "none" : words.stream().sorted().collect(Collectors.joining(" "));
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static String shown(String text) {
        return text.replace("\n", "\\n");
    }
}
