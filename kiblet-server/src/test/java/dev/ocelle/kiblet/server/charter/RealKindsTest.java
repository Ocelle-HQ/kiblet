// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.server.agents.AskedRules;
import dev.ocelle.kiblet.server.charter.CharterServiceContract.Got;
import dev.ocelle.kiblet.server.charter.Publication.End;
import dev.ocelle.kiblet.server.charter.Publication.Mark;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.InstantSource;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * An agent that reads a charter from the released service gets every rule that {@code get_rules} gives for the same
 * kinds of work: SC-003 of the specification {@code kitty-specs/kiblet-charter-01MB4SAF/spec.md}. The stand-in does
 * not answer agents, so this runs only with {@code ./gradlew charterTest}.
 */
@Tag("charter")
class RealKindsTest {

    private static final String ASK_IN_KIBLET = "\nTo ask for an exception, use Kiblet.";
    private static final String NASTY = "Quote \" ' \\ : # - [x] {y} & * ! | > %\n---\n...\nkey: value\n- item\r\n"
            + "\ttab \u00fc \u6f22 \ud83d\ude80 ${HOME} {{x}} <b>\n# heading";

    private final String mark = "zz-test-" + UUID.randomUUID().toString().substring(0, 8);
    private final ProjectId shop = new ProjectId(mark + "-shop");
    private final ProjectId office = new ProjectId(mark + "-office");
    private final String both = mark + "-both";
    private final Kiblet kiblet = new Kiblet(new MemoryStore(), InstantSource.system(), UUID::randomUUID);
    private final OwnerDesk owner = kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON));

    private ProjectDesk desk(ProjectId project) {
        return kiblet.forProject(project, new Identity("kiblet", Identity.Kind.AGENT));
    }

    /** Each form of rule, and one that both projects share. */
    @BeforeEach
    void makeRules() {
        owner.makeProject(shop, "Shop", kinds("docs", "server", "a--b"));
        owner.makeProject(office, "Office", kinds("docs"));
        var inShop = new Reach.OneProject(shop);
        approve("No kind.", inShop, Set.of(), Set.of());
        approve(NASTY, inShop, Set.of(), Set.of());
        approve("Docs.", inShop, kinds("docs"), Set.of());
        approve("Server.", inShop, kinds("server"), Set.of());
        approve("Docs and server.", inShop, kinds("docs", "server"), Set.of());
        approve("Paths.", inShop, Set.of(), Set.of("src/**"));
        approve("Docs and paths.", inShop, kinds("docs"), Set.of("src/**"));
        approve("Two hyphens.", inShop, kinds("a--b"), Set.of());
        approve("Two hyphens and docs.", inShop, kinds("a--b", "docs"), Set.of());
        approve("A kind of nobody.", new Reach.AllProjects(), kinds("elsewhere"), Set.of());
        approve("Shared, for docs.", new Reach.AllProjects(), kinds("docs"), Set.of());
    }

    private void approve(String text, Reach reach, Set<WorkKind> kinds, Set<String> paths) {
        owner.yes(owner.proposeRule(new Content(text, "Because.", Priority.P2, reach, kinds, paths, List.of()))
                .version());
    }

    /** An end without the name of a class for the log. */
    private static End end(Optional<CharterReason> failure, boolean hasWritten, Optional<Mark> mark) {
        return new End(failure, hasWritten, mark, Optional.empty());
    }

    private static Set<WorkKind> kinds(String... kinds) {
        return Stream.of(kinds).map(WorkKind::new).collect(toSet());
    }

    @AfterEach
    void removeWhatWasMade() throws Exception {
        for (var name : List.of(both, PackContent.name(shop), PackContent.name(office))) {
            ask("DELETE", "/api/v1/activations/" + name, "", "If-Match", "*");
        }
        for (var project : List.of(shop, office)) {
            ask("DELETE", "/api/v1/packs/" + PackContent.name(project), "", "If-Match", "*");
        }
    }

    private static Got ask(String method, String path, String body, String... headers) throws Exception {
        return CharterServiceContract.ask(RealCharterTest.ADDRESS, RealCharterTest.readToken(), method, path,
                body.getBytes(), "application/json", headers);
    }

    private void publish(ProjectId project) {
        var client = new CharterClient(RealCharterTest.ADDRESS, RealCharterTest.TOKEN_FILE, CharterLimits.REAL);
        var publication = new Publication(client, CharterLimits.REAL, InstantSource.system(), this::desk);
        assertEquals(end(Optional.empty(), true, Optional.empty()),
                publication.of(project, Optional.empty()));
        assertEquals(end(Optional.empty(), false, Optional.empty()),
                publication.of(project, Optional.empty()));
    }

    /** With the whole texts, as the guide says. */
    private static Got read(String activation, Collection<String> kinds) throws Exception {
        return ask("GET", "/api/v1/activations/" + activation + "/context?include=body"
                + kinds.stream().map(kind -> "&env=" + kind).collect(joining()), "");
    }

    /** The text of each rule, and whether it fits. */
    private static Map<String, String> rules(Got read) {
        assertEquals(200, read.status(), read::toString);
        return read.body().path("artifacts").valueStream().collect(toMap(
                rule -> rule.path("body").path("directive").path("intent").stringValue("") + " "
                        + packOf(rule), RealKindsTest::outcome));
    }

    private static String packOf(JsonNode rule) {
        return rule.path("packId").stringValue("");
    }

    private static String outcome(JsonNode rule) {
        return rule.path("applicability").path("outcome").stringValue("always");
    }

    private List<String> given(ProjectId project, Collection<String> kinds) {
        return AskedRules.of(desk(project), kinds).stream()
                .map(rule -> rule + ASK_IN_KIBLET + " " + PackContent.name(project)).toList();
    }

    @Test
    void everyRuleThatKibletGivesComesWithItsWholeTextAndFits() throws Exception {
        publish(shop);
        var all = Set.copyOf(given(shop, List.of()));
        assertEquals(11, all.size());

        for (var kinds : List.of(List.<String>of(), List.of("docs"), List.of("server"), List.of("docs", "server"))) {
            var read = rules(read(PackContent.name(shop), kinds.stream().map(kind -> "kind:" + kind).toList()));
            assertEquals(all, read.keySet(), "each comes, also one that does not fit");
            var fitting = read.keySet().stream().filter(rule -> !read.get(rule).equals("inapplicable"))
                    .collect(toSet());
            var given = given(shop, kinds);
            assertTrue(fitting.containsAll(given), () -> kinds + ": " + read);
            assertEquals(kinds.size() == 1, fitting.size() < all.size(), () -> kinds + ": the condition counts");
        }
    }

    @Test
    void aKindThatIsNotDeclaredIsRefusedAndWithoutKindsEveryRuleComes() throws Exception {
        publish(shop);
        for (var kind : List.of("a--b", "elsewhere", "unknown")) {
            var refused = read(PackContent.name(shop), List.of("kind:" + kind));
            assertTrue(refused.status() == 400 || refused.status() == 422, refused::toString);
        }
        assertEquals(Set.copyOf(given(shop, List.of())), rules(read(PackContent.name(shop), List.of())).keySet());
    }

    /** Issue 24, criterion 4. */
    @Test
    void oneActivationNamesThePacksOfTwoProjectsThatShareARule() throws Exception {
        publish(shop);
        publish(office);
        var packs = Stream.of(shop, office).map(PackContent::name).toList();
        assertEquals(201, ask("PUT", "/api/v1/activations/" + both, "{\"schemaVersion\":2,\"packs\":["
                + packs.stream().map(pack -> "{\"packId\":\"" + pack + "\"}").collect(joining(",")) + "]}").status());

        var read = rules(read(both, packs.stream().map(pack -> pack + "::kind:docs").toList()));

        assertEquals(Stream.of(shop, office).flatMap(project -> given(project, List.of()).stream()).collect(toSet()),
                read.keySet());
        for (var project : List.of(shop, office)) {
            assertTrue(given(project, List.of("docs")).stream().noneMatch(rule ->
                    read.get(rule).equals("inapplicable")), read::toString);
        }
        assertEquals(2, read.keySet().stream().filter(rule -> rule.contains("Rule: Shared, for docs.")).count());
    }
}
