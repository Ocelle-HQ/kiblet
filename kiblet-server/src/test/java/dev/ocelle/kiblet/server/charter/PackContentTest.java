// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PackContentTest {

    private static final ProjectId SHOP = new ProjectId("shop");
    private static final Reach IN_SHOP = new Reach.OneProject(SHOP);

    private static Set<WorkKind> kinds(String... kinds) {
        return Stream.of(kinds).map(WorkKind::new).collect(toSet());
    }

    private static GivenRule rule(int id, Content content) {
        return new GivenRule(new RuleId(new UUID(0xAB, id)), new VersionId(new UUID(0xCD, id)), 3, content);
    }

    private static GivenRule rule(String text, Set<WorkKind> kinds, Set<String> paths) {
        return rule(1, new Content(text, "Because.", Priority.P0, IN_SHOP, kinds, paths, List.of()));
    }

    private static PackContent pack(Set<WorkKind> kinds, GivenRule... rules) {
        return PackContent.of(SHOP, kinds, List.of(rules), "1.5").orElseThrow();
    }

    private static String text(PackContent pack, String path) {
        return new String(pack.files().get(path), US_ASCII);
    }

    private static JsonNode onlyRule(PackContent pack) {
        var paths = pack.files().keySet().stream().filter(path -> path.startsWith("directives/")).toList();
        assertEquals(1, paths.size());
        return JsonMapper.shared().readTree(text(pack, paths.getFirst()));
    }

    // Names

    @ParameterizedTest
    @CsvSource({
            "shop, kiblet-shop, 278E4K4X6BAVZ8S2AKRW03WW9G",
            "docs, kiblet-docs, 6R7HCDSTM6DJ9J5VVTNBWDSCJY",
            "a--b, kiblet-90827a2e56361a8fd77208d8b32b17de, 6587SFZT19H12MH32C166Q63T0",
            // 57 characters
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa, kiblet-f13b2d724659eb3bf47f2dd6af1accc8, "
                    + "5CX28DPTR07XS7VVGAAVFNQA55"})
    void theNameAndTheMarkComeFromTheIdentifierAlone(String project, String name, String packId) {
        var pack = PackContent.of(new ProjectId(project), Set.of(), List.of(), "1.5").orElseThrow();
        assertEquals(name, pack.name());
        assertEquals(name, PackContent.name(new ProjectId(project)));
        assertEquals(packId, PackContent.packId(new ProjectId(project)));
        assertTrue(text(pack, "pack.yaml").contains("\"" + packId + "\"") && text(pack, "pack.yaml")
                .contains("\"" + name + "\""), () -> text(pack, "pack.yaml"));
    }

    @Test
    void theLongestIdentifierThatFitsStaysReadable() {
        assertEquals("kiblet-" + "a".repeat(56), PackContent.name(new ProjectId("a".repeat(56))));
    }

    // Files

    /** Every byte, so that a change of the form is seen: it makes every charter new. */
    @Test
    void theFilesAreThoseOfTheContract() {
        var pack = pack(kinds("server", "docs", "a--b"), rule(1, new Content("Caf\u00e9 \ud83d\ude80.\n\"Two\".",
                "Why?", Priority.P2, new Reach.AllProjects(), kinds("server", "docs"), Set.of(),
                List.of(new Link.ComesFrom("a talk")))));

        assertEquals(List.of("directives/RULE-00000000-0000-00AB-0000-000000000001-8D9001D3.directive.yaml",
                "facets.yaml", "pack.yaml", "policy.yaml"), List.copyOf(pack.files().keySet()));
        assertEquals("""
                {"schema_version":"1.0","id":"RULE-00000000-0000-00AB-0000-000000000001-8D9001D3",\
                "title":"P2: Caf\\u00E9 \\uD83D\\uDE80. (title only: read the whole rule)",\
                "intent":"\\nP2 rule 00000000-0000-00ab-0000-000000000001, version 3 \
                (00000000-0000-00cd-0000-000000000001)\\nRule: Caf\\u00E9 \\uD83D\\uDE80.\\n  \\"Two\\".\\nWhy: Why?\\n\
                For all projects.\\nFor kinds: docs, server\\nSource: a talk\\n\
                To ask for an exception, use Kiblet.",\
                "enforcement":"required","applicability":[{"facet":"kind","any_of":["docs","server"]}]}""",
                text(pack, "directives/RULE-00000000-0000-00AB-0000-000000000001-8D9001D3.directive.yaml"));
        assertEquals("""
                {"schema_version":"1.0","facets":[{"id":"kind","title":"Kind of work",\
                "description":"What kind of work is done","use":"applicability","cardinality":"many",\
                "values":[{"id":"docs","title":"docs"},{"id":"server","title":"server"}]}]}""",
                text(pack, "facets.yaml"));
        assertEquals("{\"schema_version\":1,\"kind_defaults\":{\"directive\":\"locked\"}}", text(pack, "policy.yaml"));
        assertEquals("{\"schema_version\":\"2.0\",\"pack_id\":\"278E4K4X6BAVZ8S2AKRW03WW9G\",\"name\":\"kiblet-shop\","
                + "\"pack_version\":\"" + pack.version() + "\",\"parent_pack\":null,"
                + "\"mutability_policy\":\"policy.yaml\"}", text(pack, "pack.yaml"));
    }

    /** The number alone stands in the file while the digest is made. */
    @Test
    void theVersionIsTheNumberAndTheDigestOfTheContent() {
        var pack = pack(kinds("docs"), rule("One.", Set.of(), Set.of()));
        assertTrue(pack.version().matches("1\\.5\\+k[0-9a-f]{32}"), pack.version());

        var files = pack.files();
        files.put("pack.yaml", text(pack, "pack.yaml").replace(pack.version(), "1.5").getBytes(US_ASCII));

        assertEquals(PackVersion.of("1.5", files), pack.version());
    }

    /** Also one with a new number and the old digest. */
    @Test
    void anEditedCopyDoesNotFit() {
        var version = pack(Set.of(), rule("One.", Set.of(), Set.of())).version();
        var stored = List.of(version, version.replace("1.5", "1.6"),
                pack(Set.of(), rule("Two.", Set.of(), Set.of())).version());

        assertEquals(List.of(true, false, false), stored.stream().map(one -> PackContent.of(SHOP, Set.of(),
                        List.of(rule("One.", Set.of(), Set.of())), PackVersion.numberOf(one)).orElseThrow()
                .version().equals(one)).toList());
    }

    @Test
    void withoutRulesAndKindsThereAreTwoFiles() {
        assertEquals(Set.of("pack.yaml", "policy.yaml"), pack(Set.of()).files().keySet());
    }

    @Test
    void theOrderOfRulesKindsAndPathsChangesNoByte() {
        var names = List.of("a", "b", "c", "d", "e", "f");
        var archives = Stream.of(names, names.reversed()).map(order -> {
            var kinds = new LinkedHashSet<WorkKind>();
            order.forEach(name -> kinds.add(new WorkKind(name)));
            var rules = new ArrayList<GivenRule>();
            for (var id = 0; id < order.size(); id++) {
                var number = order.getFirst().equals("a") ? id : order.size() - 1 - id;
                rules.add(rule(number, new Content("Text " + number, "Because.", Priority.P0, IN_SHOP, kinds,
                        number == 0 ? new LinkedHashSet<>(order) : Set.of(), List.of())));
            }
            var pack = PackContent.of(SHOP, kinds, rules, "1.5").orElseThrow();
            return PackArchive.of(pack.name(), pack.files());
        }).toList();

        assertArrayEquals(archives.getFirst(), archives.getLast());
    }

    /** One activation can name the packs of two projects that share a rule. */
    @Test
    void theSameRuleHasAnotherIdentifierInAnotherProject() {
        var rules = List.of(rule("One.", Set.of(), Set.of()));
        var here = PackContent.of(SHOP, Set.of(), rules, "1.5").orElseThrow();
        var there = PackContent.of(new ProjectId("docs"), Set.of(), rules, "1.5").orElseThrow();

        assertEquals("RULE-00000000-0000-00AB-0000-000000000001-8D9001D3", onlyRule(here).get("id").asString());
        assertEquals("RULE-00000000-0000-00AB-0000-000000000001-46B42B42", onlyRule(there).get("id").asString());
    }

    // Titles

    private static String title(String text) {
        return onlyRule(pack(Set.of(), rule(text, Set.of(), Set.of()))).get("title").asString();
    }

    @Test
    void theTitleIsTheFirstLineAndSaysThatItIsNotTheRule() {
        assertEquals("P0: One. (title only: read the whole rule)", title("One."));
        assertEquals("P0: One. (title only: read the whole rule)", title("One.\r\nNot two."));
        assertEquals("P0:  (title only: read the whole rule)", title("\nOne."));
    }

    @Test
    void theTitleIsCutBetweenCharacters() {
        var rocket = "\ud83d\ude80";
        assertEquals("P0: " + rocket.repeat(80) + " (title only: read the whole rule)", title(rocket.repeat(80)));
        assertEquals("P0: " + rocket.repeat(80) + " (title only: read the whole rule)", title(rocket.repeat(81)));
    }

    // Conditions

    @Test
    void onlyARuleWithoutPathsWhoseKindsAreAllDeclaredHasACondition() {
        var declared = kinds("docs", "server", "a--b");
        assertEquals("[{\"facet\":\"kind\",\"any_of\":[\"docs\"]}]", condition(declared, kinds("docs"), Set.of()));
        assertEquals("none", condition(declared, Set.of(), Set.of()));
        assertEquals("none", condition(declared, Set.of(), Set.of("src/**")));
        assertEquals("none", condition(declared, kinds("docs"), Set.of("src/**")));
        assertEquals("none", condition(declared, kinds("docs", "elsewhere"), Set.of()));
        assertEquals("none", condition(declared, kinds("docs", "a--b"), Set.of()));
        assertEquals("none", condition(Set.of(), kinds("docs"), Set.of()));
    }

    private static String condition(Set<WorkKind> declared, Set<WorkKind> kinds, Set<String> paths) {
        var rule = onlyRule(pack(declared, rule("One.", kinds, paths)));
        return rule.has("applicability") ? rule.get("applicability").toString() : "none";
    }

    @Test
    void withoutAKindInTheFormOfANameNothingIsDeclared() {
        assertEquals(Set.of("pack.yaml", "policy.yaml"), pack(kinds("a--b", "c---d")).files().keySet());
    }

    // Size

    private static GivenRule large(int id, int length) {
        return rule(id, new Content("x".repeat(length), "Because.", Priority.P0, IN_SHOP,
                Set.of(), Set.of(), List.of()));
    }

    private static int size(PackContent pack) {
        return pack.files().values().stream().mapToInt(file -> file.length).sum();
    }

    @Test
    void thirtyTwoMebibytesFitAndOneByteMoreDoesNot() {
        // The core allows shorter texts only. With them it would be the same, but slower.
        var room = 32 * 1024 * 1024 - size(pack(Set.of(), large(1, 100), large(2, 100)));

        var fits = PackContent.of(SHOP, Set.of(), List.of(large(1, 100), large(2, 100 + room)), "1.5");
        assertEquals(Optional.of(32 * 1024 * 1024), fits.map(PackContentTest::size));
        assertEquals(Optional.empty(),
                PackContent.of(SHOP, Set.of(), List.of(large(1, 100), large(2, 101 + room)), "1.5"));
        // The number is in a file too.
        assertEquals(Optional.empty(),
                PackContent.of(SHOP, Set.of(), List.of(large(1, 100), large(2, 100 + room)), "1.55"));
    }

    @Test
    void itStopsWhenItIsTooMuch() {
        var asked = new ArrayList<Integer>();
        var rules = new AbstractList<GivenRule>() {
            @Override
            public GivenRule get(int index) {
                asked.add(index);
                return large(index, 1024 * 1024);
            }

            @Override
            public int size() {
                return 40;
            }
        };

        assertEquals(Optional.empty(), PackContent.of(SHOP, Set.of(), rules, "1.5"));
        assertEquals(32, asked.size());
    }
}
