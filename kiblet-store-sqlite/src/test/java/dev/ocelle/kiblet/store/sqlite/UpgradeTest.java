// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A database that a Kiblet without exceptions made comes over whole. That Kiblet made {@code main.sqlite} once, and
 * {@code main.txt} is what its owner could read then.
 */
class UpgradeTest {

    private static final ProjectId SHOP = new ProjectId("example-shop");

    @TempDir
    Path temp;
    private Path database;

    @BeforeEach
    void copyTheDatabase() throws IOException {
        database = temp.resolve("kiblet.db");
        try (var made = UpgradeTest.class.getResourceAsStream("/databases/main.sqlite")) {
            Files.copy(made, database);
        }
    }

    @Test
    void everythingTheOwnerCouldReadIsStillThere() throws Exception {
        assertEquals("2", LayoutTest.layoutOf(database).getFirst());
        try (var store = SqliteStore.open(database)) {
            assertEquals(expected(), store.ask(ALICE, UpgradeTest::whatTheOwnerReads));
            assertEquals(List.of(), store.ask(ALICE, OwnerView::exceptions));
            assertEquals(List.of(), store.ask(ALICE, view -> view.drift(Optional.empty(), Optional.empty(), 10)));
        }
        assertEquals("3", LayoutTest.layoutOf(database).getFirst());
    }

    @Test
    void aRequestCanBeStoredAndAnswered() throws Exception {
        var id = ExceptionRecordsTest.id(1);
        try (var store = SqliteStore.open(database)) {
            var rule = store.ask(SHOP, ProjectView::rules).getFirst().versions().getFirst().id();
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
            assertEquals(expected(), store.ask(ALICE, UpgradeTest::whatTheOwnerReads));
        }
    }

    @Test
    void aSecondStartChangesNothing() throws Exception {
        SqliteStore.open(database).close();
        var upgraded = Files.readAllBytes(database);
        SqliteStore.open(database).close();
        assertEquals(-1, Arrays.mismatch(upgraded, Files.readAllBytes(database)));
    }

    // The words of main.txt

    private static List<String> expected() throws IOException {
        try (var text = UpgradeTest.class.getResourceAsStream("/databases/main.txt")) {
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
