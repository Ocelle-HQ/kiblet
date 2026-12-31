// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static dev.ocelle.kiblet.server.charter.OwnList.EVERYWHERE;
import static dev.ocelle.kiblet.server.charter.OwnList.IN_OTHER;
import static dev.ocelle.kiblet.server.charter.OwnList.IN_SHOP;
import static dev.ocelle.kiblet.server.charter.OwnList.SHOP;
import static dev.ocelle.kiblet.server.charter.OwnList.workKinds;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Work;
import dev.ocelle.kiblet.server.agents.AskedRules;
import dev.ocelle.kiblet.server.charter.OwnList.Listed;
import dev.ocelle.kiblet.server.charter.OwnList.Server;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The charter has exactly the rules of {@code get_rules}, and nothing shows that another one exists: issue 24,
 * criteria 3, 4 and 5. The three items are those of PD-14 in the plan of the mission
 * {@code kiblet-charter-01MB4SAF}; the planted mistakes are its fourth.
 */
@Execution(ExecutionMode.CONCURRENT)
class ComparisonTest {

    private static final int HISTORIES = 200;
    private static final String NUMBER = "1.5";
    private static final String EXCEPTIONS = "\nA person allowed ";
    private static final String ASK_IN_KIBLET = "\nTo ask for an exception, use Kiblet.";
    private static final String TITLE_ONLY = " (title only: read the whole rule)";
    private static final String MARK_OF_SHOP = "-8D9001D3";
    private static final Pattern FIRST_LINE = Pattern.compile("^\nP\\d rule (\\S+), version ");
    private static final Pattern WORD = Pattern.compile("w\\d{6}z");
    private static final Pattern NAME = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    /** What has to come up in every run, so that the comparison looks at it. */
    private static final List<String> SITUATIONS = List.of("a hidden rule", "a hidden version over a permitted one",
            "a hidden link target", "a whole replacement", "a replacement of a part", "a contradiction", "a source",
            "a hidden source", "a waiting proposal", "a rejected proposal", "an ended proposal", "a withdrawn rule",
            "an exception", "a rule of another project", "a change to public", "a change to private",
            "a condition", "a twin with less");

    // Random histories

    /** {@code -Pseed=<number>} repeats a whole run. */
    @Test
    void theCharterSaysWhatGetRulesSaysAndNothingElse() {
        var given = System.getProperty("seed");
        var seed = given == null ? ThreadLocalRandom.current().nextLong() : Long.parseLong(given);
        var counts = new TreeMap<String, Integer>();
        var seeds = new SplittableRandom(seed);
        for (var history = 0; history < HISTORIES; history++) {
            var list = OwnList.random(new SplittableRandom(seeds.nextLong()), history % 2 == 0);
            try {
                compare(list, counts);
            } catch (RuntimeException | Error failure) {
                throw new AssertionError("history " + history + " failed; repeat the run with -Pseed=" + seed + "\n"
                        + failure.getMessage() + "\n" + String.join("\n", list.done) + "\n"
                        + list.versions.stream().map(Listed::toString).collect(joining("\n")), failure);
            }
        }
        assertEquals(List.of(), SITUATIONS.stream().filter(name -> !counts.containsKey(name)).toList(),
                () -> "never came up with -Pseed=" + seed);
    }

    /** The short rules above fit into one part. */
    @Test
    void aLongAnswerIsComparedInAllItsParts() {
        var list = new OwnList(new SplittableRandom(1));
        for (var rule = 0; rule < 4; rule++) {
            Shop.approved(list, new Content(list.word() + "\n" + "long ".repeat(1_900), list.word(), Priority.P0,
                    IN_SHOP, Set.of(), Set.of(), List.of()));
        }

        compare(list, new TreeMap<>());

        assertEquals(4, list.given().size());
    }

    private static void compare(OwnList list, Map<String, Integer> counts) {
        var archive = archive(list.server);
        var files = PackArchiveTest.unpack(archive);
        sameAsGetRules(files, list);
        sameAsTheOwnList(files, list);
        assertArrayEquals(archive(list.twin()), archive, () -> "item 3: the twin has " + difference(
                PackArchiveTest.unpack(archive(list.twin())), files));
        count(list, counts);
    }

    /** As a publication makes it. */
    private static byte[] archive(Server server) {
        var applying = server.shop.rulesFor(new Work(List.of(), List.of()));
        var pack = PackContent.of(SHOP, applying.kinds(), applying.rules(), NUMBER).orElseThrow();
        return PackArchive.of(pack.name(), pack.files());
    }

    private static String difference(Map<String, String> expected, Map<String, String> files) {
        return Stream.of(expected, files).flatMap(one -> one.entrySet().stream())
                .filter(file -> !file.getValue().equals(expected.get(file.getKey()))
                        || !file.getValue().equals(files.get(file.getKey())))
                .map(Object::toString).collect(joining("\n"));
    }

    private static void count(OwnList list, Map<String, Integer> counts) {
        var given = list.given();
        var seen = given.stream().flatMap(version -> list.linksSeen(version).stream()).toList();
        var all = given.stream().flatMap(version -> version.content.links().stream()).toList();
        var versions = list.versions;
        var states = versions.stream().map(version -> version.state).collect(toSet());
        var came = new TreeMap<String, Boolean>();
        came.put("a hidden rule", versions.stream().anyMatch(version -> version.state == State.IN_FORCE
                && list.ofRule(version.rule).noneMatch(list::isKnown)));
        came.put("a hidden version over a permitted one", versions.stream().anyMatch(version ->
                version.state == State.IN_FORCE && !list.isKnown(version) && list.ofRule(version.rule)
                        .anyMatch(list::isKnown)));
        came.put("a hidden link target", all.stream().anyMatch(link -> !(link instanceof Link.ComesFrom)
                && !seen.contains(link)));
        came.put("a whole replacement", seen.stream().anyMatch(link -> link instanceof Link.Replaces(_, var part)
                && part.isEmpty()));
        came.put("a replacement of a part", seen.stream().anyMatch(link -> link instanceof Link.Replaces(_, var part)
                && part.isPresent()));
        came.put("a contradiction", seen.stream().anyMatch(Link.Contradicts.class::isInstance));
        came.put("a source", seen.stream().anyMatch(Link.ComesFrom.class::isInstance));
        came.put("a hidden source", list.isPublic && all.stream().anyMatch(Link.ComesFrom.class::isInstance));
        came.put("a waiting proposal", states.contains(State.WAITING));
        came.put("a rejected proposal", states.contains(State.REJECTED));
        came.put("an ended proposal", states.contains(State.OUTDATED));
        came.put("a withdrawn rule", states.contains(State.WITHDRAWN));
        came.put("an exception", AskedRules.of(list.server.shop, List.of()).stream()
                .anyMatch(rule -> rule.contains(EXCEPTIONS)));
        came.put("a rule of another project", versions.stream().anyMatch(version ->
                version.state == State.IN_FORCE && version.content.reach().equals(IN_OTHER)));
        came.put("a change to public", changes(list, "private", "public"));
        came.put("a change to private", changes(list, "public", "private"));
        came.put("a condition", given.stream().anyMatch(version -> !conditionOf(version, list).isEmpty()));
        came.put("a twin with less", versions.stream().anyMatch(version ->
                version.hadYes() && list.isLeftOut(version)));
        came.forEach((name, isThere) -> {
            if (isThere) {
                counts.merge(name, 1, Integer::sum);
            }
        });
    }

    /** The shop is private at first. */
    private static boolean changes(OwnList list, String from, String to) {
        var settings = Stream.concat(Stream.of("private"), list.done.stream()
                .filter(step -> step.equals("public") || step.equals("private"))).toList();
        return IntStream.range(1, settings.size()).anyMatch(at -> settings.get(at - 1).equals(from)
                && settings.get(at).equals(to));
    }

    // Item 1

    private static void sameAsGetRules(Map<String, String> files, OwnList list) {
        var expected = AskedRules.of(list.server.shop, List.of()).stream().map(rule -> rule.split(EXCEPTIONS, 2)[0])
                .collect(toMap(ComparisonTest::pathOf, rule -> rule + ASK_IN_KIBLET));
        var intents = files.entrySet().stream().filter(file -> file.getKey().contains("/directives/"))
                .collect(toMap(Map.Entry::getKey, file -> json(file.getValue()).path("intent").asString()));

        assertEquals(new TreeMap<>(expected), new TreeMap<>(intents), "item 1: the rules of get_rules");
    }

    private static String pathOf(String asked) {
        var first = FIRST_LINE.matcher(asked);
        assertTrue(first.find(), asked);
        return pathOf(UUID.fromString(first.group(1)));
    }

    private static String pathOf(UUID rule) {
        return "kiblet-shop/directives/" + idOf(rule) + ".directive.yaml";
    }

    private static String idOf(UUID rule) {
        return "RULE-" + rule.toString().toUpperCase(Locale.ROOT) + MARK_OF_SHOP;
    }

    private static JsonNode json(String file) {
        return JsonMapper.shared().readTree(file);
    }

    // Item 2

    /** Uses only the list of the test and the contract, not the classes that make the text and choose the rules. */
    private static void sameAsTheOwnList(Map<String, String> files, OwnList list) {
        var given = list.given();
        var declared = declared(list);
        var paths = new TreeSet<>(Set.of("kiblet-shop/pack.yaml", "kiblet-shop/policy.yaml"));
        if (!declared.isEmpty()) {
            paths.add("kiblet-shop/facets.yaml");
        }
        given.forEach(version -> paths.add(pathOf(version.rule.value())));
        assertEquals(paths, new TreeSet<>(files.keySet()), "item 2: the files");

        for (var version : given) {
            assertRule(json(files.get(pathOf(version.rule.value()))), version, list);
        }
        assertOtherFiles(files, declared);
        assertNothingElse(files, list);
        everyConditionFits(files, list, declared);
    }

    /** For each choice of declared kinds: what get_rules gives for it is not marked as something for other work. */
    private static void everyConditionFits(Map<String, String> files, OwnList list, List<String> declared) {
        for (var kinds : choices(declared)) {
            for (var asked : AskedRules.of(list.server.shop, kinds)) {
                var condition = json(files.get(pathOf(asked))).path("applicability").path(0).path("any_of");
                assertTrue(kinds.isEmpty() || condition.isMissingNode()
                        || condition.valueStream().anyMatch(kind -> kinds.contains(kind.asString())),
                        () -> "item 2: for " + kinds + " the condition leaves out " + asked);
            }
        }
    }

    private static List<String> declared(OwnList list) {
        return list.kinds.stream().filter(kind -> NAME.matcher(kind).matches()).sorted().toList();
    }

    private static List<Set<String>> choices(List<String> declared) {
        return IntStream.range(0, 1 << declared.size()).mapToObj(choice -> IntStream.range(0, declared.size())
                .filter(at -> (choice >> at & 1) == 1).mapToObj(declared::get).collect(toSet())).toList();
    }

    private static List<String> conditionOf(Listed version, OwnList list) {
        var kinds = version.content.kinds().stream().map(kind -> kind.value()).sorted().toList();
        return version.content.paths().isEmpty() && declared(list).containsAll(kinds) ? kinds : List.of();
    }

    private static void assertRule(JsonNode file, Listed version, OwnList list) {
        var content = version.content;
        var condition = conditionOf(version, list);
        var firstLine = content.text().substring(0, content.text().indexOf('\n'));
        var cut = firstLine.codePointCount(0, firstLine.length()) <= 80 ? firstLine
                : firstLine.substring(0, firstLine.offsetByCodePoints(0, 80));
        assertField(idOf(version.rule.value()), file, "id");
        assertField(content.priority() + ": " + cut + TITLE_ONLY, file, "title");
        assertField("required", file, "enforcement");
        assertField("1.0", file, "schema_version");
        assertEquals(condition.isEmpty() ? "" : "[{\"facet\":\"kind\",\"any_of\":[" + condition.stream()
                        .map(kind -> "\"" + kind + "\"").collect(joining(",")) + "]}]",
                file.has("applicability") ? file.get("applicability").toString() : "", "item 2: the condition");
        var fields = new HashSet<>(Set.of("id", "title", "enforcement", "schema_version", "intent"));
        if (!condition.isEmpty()) {
            fields.add("applicability");
        }
        assertEquals(fields, Set.copyOf(file.propertyNames()), "item 2: the fields");
        assertText(file.path("intent").asString(), version, list);
    }

    private static void assertField(String expected, JsonNode file, String field) {
        assertEquals(expected, file.path(field).asString(), () -> "item 2: " + field);
    }

    private static void assertText(String text, Listed version, OwnList list) {
        var content = version.content;
        var lines = new ArrayList<String>();
        lines.add("");
        lines.add(content.priority() + " rule " + version.rule.value() + ", version " + version.number + " ("
                + version.id.value() + ")");
        lines.addAll(List.of(("Rule: " + content.text().replace("\n", "\n  ")).split("\n")));
        lines.addAll(List.of(("Why: " + content.reason().replace("\n", "\n  ")).split("\n")));
        if (content.reach().equals(EVERYWHERE)) {
            lines.add("For all projects.");
        }
        if (!content.kinds().isEmpty()) {
            lines.add("For kinds: " + content.kinds().stream().map(kind -> kind.value()).sorted()
                    .collect(joining(", ")));
        }
        if (!content.paths().isEmpty()) {
            lines.add("For paths: " + content.paths().stream().sorted().collect(joining(", ")));
        }
        for (var link : list.linksSeen(version)) {
            lines.add(switch (link) {
                case Link.ComesFrom(var source) -> "Source: " + source;
                case Link.Replaces(var old, var part) -> part.map(words -> "Replaces a part of version "
                        + old.value() + ": " + words).orElse("Replaces version " + old.value());
                case Link.Contradicts(var rule) -> "Contradicts rule " + rule.value();
            });
        }
        lines.add("To ask for an exception, use Kiblet.");

        // The order of the lines is that of get_rules, which item 1 compares.
        assertEquals(lines.stream().sorted().collect(joining("\n")), text.lines().sorted().collect(joining("\n")),
                "item 2: the text");
    }

    private static void assertOtherFiles(Map<String, String> files, List<String> declared) {
        var pack = json(files.get("kiblet-shop/pack.yaml"));
        assertTrue(pack.path("pack_version").asString().matches("1\\.5\\+k[0-9a-f]{32}"), () -> "item 2: " + pack);
        assertEquals(json("""
                {"schema_version": "2.0", "pack_id": "278E4K4X6BAVZ8S2AKRW03WW9G", "name": "kiblet-shop",
                "pack_version": %s, "parent_pack": null, "mutability_policy": "policy.yaml"}"""
                .formatted(pack.path("pack_version"))), pack, "item 2: pack.yaml");
        assertEquals(json("{\"schema_version\": 1, \"kind_defaults\": {\"directive\": \"locked\"}}"),
                json(files.get("kiblet-shop/policy.yaml")), "item 2: policy.yaml");
        if (!declared.isEmpty()) {
            assertEquals(json("""
                    {"schema_version": "1.0", "facets": [{"id": "kind", "title": "Kind of work",
                    "description": "What kind of work is done", "use": "applicability", "cardinality": "many",
                    "values": [%s]}]}""".formatted(declared.stream().map(kind ->
                            "{\"id\": \"%s\", \"title\": \"%s\"}".formatted(kind, kind)).collect(joining(",")))),
                    json(files.get("kiblet-shop/facets.yaml")), "item 2: facets.yaml");
        }
    }

    /** In every path and content, in capitals or not. */
    private static void assertNothingElse(Map<String, String> files, OwnList list) {
        var ids = list.versions.stream().flatMap(version -> Stream.of(version.rule.value(), version.id.value()))
                .map(UUID::toString).collect(toSet());
        var words = new HashSet<>(list.words);
        words.add(OwnList.OTHER.value());
        words.addAll(ids);
        var allowed = new TreeMap<String, Set<String>>();
        for (var version : list.given()) {
            allowed.put(pathOf(version.rule.value()), allowedIn(version, list));
        }
        files.forEach((path, content) -> {
            var here = (path + "\n" + content).toLowerCase(Locale.ROOT);
            var own = allowed.getOrDefault(path, Set.of());
            assertEquals(List.of(), words.stream().filter(word -> !own.contains(word) && here.contains(word)).toList(),
                    () -> "item 2: words that do not belong into " + path);
        });
    }

    private static Set<String> allowedIn(Listed version, OwnList list) {
        var content = version.content;
        var links = list.linksSeen(version);
        var texts = content.text() + content.reason() + content.paths() + links;
        var allowed = WORD.matcher(texts).results().map(found -> found.group()).collect(toSet());
        allowed.add(version.rule.value().toString());
        allowed.add(version.id.value().toString());
        for (var link : links) {
            switch (link) {
                case Link.ComesFrom _ -> { }
                case Link.Contradicts(var rule) -> allowed.add(rule.value().toString());
                case Link.Replaces(var old, _) -> allowed.add(old.value().toString());
            }
        }
        return allowed;
    }

    // Item 4

    /**
     * A shop with a rule that has everything.
     *
     * @param full has every field and a condition
     * @param withPaths is for other work and only for the shop
     * @param hidden is in force, and the shop does not get it
     */
    record Shop(OwnList list, Listed full, Listed withPaths, Listed hidden) {

        static Shop of(boolean isPublic) {
            var list = new OwnList(new SplittableRandom(1));
            list.changeShop(Set.of("kind-a", "kind-b"));
            var old = approved(list, content(list));
            var partly = approved(list, content(list));
            var against = approved(list, content(list));
            var hidden = list.propose(null, false, new Content(list.word(), list.word(), Priority.P0,
                    isPublic ? IN_SHOP : IN_OTHER, Set.of(), Set.of(list.word()),
                    List.of(new Link.ComesFrom(list.word()))));
            list.yes(hidden);
            var full = approved(list, new Content(list.word() + "\n" + list.word(), list.word(), Priority.P2,
                    EVERYWHERE, workKinds(Set.of("kind-a", "kind-b")), Set.of(), List.of(
                            new Link.ComesFrom(list.word()), new Link.Replaces(old.id, Optional.empty()),
                            new Link.Replaces(partly.id, Optional.of(list.word())),
                            new Link.Contradicts(against.rule), new Link.Contradicts(hidden.rule))));
            var withPaths = approved(list, new Content(list.word() + "\n" + list.word(), list.word(), Priority.P0,
                    IN_SHOP, workKinds(Set.of("kind-a")), Set.of(list.word() + "/**"), List.of()));
            // A project that becomes public loses its exceptions.
            list.setPublic(isPublic);
            list.exception(full, true);
            return new Shop(list, full, withPaths, hidden);
        }

        private static Content content(OwnList list) {
            return new Content(list.word() + "\n", list.word(), Priority.P0, IN_SHOP, Set.of(), Set.of(),
                    List.of());
        }

        private static Listed approved(OwnList list, Content content) {
            var version = list.propose(null, false, content);
            list.yes(version);
            list.allow(version);
            return version;
        }

        String hiddenWord() {
            return hidden.content.text();
        }

        String sourceOf(Listed version) {
            return ((Link.ComesFrom) version.content.links().getFirst()).text();
        }

        String firstOf(Listed version) {
            return version.content.text().split("\n")[0];
        }
    }

    /** @param items those that are meant to find it */
    record Planted(String name, List<Integer> items, boolean isPublic, BiConsumer<Map<String, String>, Shop> change) {

        @Override
        public String toString() {
            return name;
        }
    }

    /** In the text of the full rule, which {@code get_rules} and the own list both know. */
    private static Planted inText(String name, boolean isPublic, Function<Shop, String> from,
            Function<Shop, String> to) {
        return new Planted(name, List.of(1, 2), isPublic,
                (files, shop) -> edit(files, shop.full(), from.apply(shop), to.apply(shop)));
    }

    private static Planted inFile(String name, Function<Shop, String> from,
            Function<Shop, String> to) {
        return new Planted(name, List.of(2), true,
                (files, shop) -> edit(files, shop.full(), from.apply(shop), to.apply(shop)));
    }

    private static void edit(Map<String, String> files, Listed version, String from, String to) {
        edit(files, pathOf(version.rule.value()), from, to);
    }

    private static void edit(Map<String, String> files, String path, String from, String to) {
        var before = files.get(path);
        var after = before.replace(from, to);
        assertNotEquals(before, after, () -> "nothing was planted: " + from);
        files.put(path, after);
    }

    private static String part(Shop shop) {
        return "\\nReplaces a part of version " + replaced(shop, true);
    }

    private static UUID replaced(Shop shop, boolean isPart) {
        return shop.full().content.links().stream().filter(Link.Replaces.class::isInstance)
                .map(Link.Replaces.class::cast).filter(link -> link.part().isPresent() == isPart).findFirst()
                .orElseThrow().version().value();
    }

    private static UUID against(Shop shop) {
        return shop.full().content.links().stream().filter(Link.Contradicts.class::isInstance)
                .map(Link.Contradicts.class::cast).findFirst().orElseThrow().rule().value();
    }

    static Stream<Planted> planted() {
        return Stream.of(
                // The set
                new Planted("leak: a hidden rule", List.of(1, 2), true, (files, shop) -> files.put(
                        pathOf(shop.hidden().rule.value()), files.get(pathOf(shop.full().rule.value())))),
                new Planted("loss: a rule", List.of(1, 2), true,
                        (files, shop) -> files.remove(pathOf(shop.withPaths().rule.value()))),
                // The fields of get_rules
                inText("leak: the priority of a hidden rule", true, _ -> "\\nP2 rule", _ -> "\\nP0 rule"),
                inText("loss: the priority", true, _ -> "\\nP2 rule", _ -> "\\nrule"),
                inText("leak: the identifier of a hidden rule", true, shop -> "rule " + shop.full().rule.value(),
                        shop -> "rule " + shop.full().rule.value() + " after " + shop.hidden().rule.value()),
                inText("loss: the identifier of the rule", true,
                        shop -> " rule " + shop.full().rule.value(), _ -> " rule"),
                inText("leak: the identifier of a hidden version", true, shop -> "(" + shop.full().id.value() + ")",
                        shop -> "(" + shop.full().id.value() + ", " + shop.hidden().id.value() + ")"),
                inText("loss: the identifier of the version", true,
                        shop -> " (" + shop.full().id.value() + ")", _ -> ""),
                inText("leak: the number of versions", true, _ -> ", version 1", _ -> ", version 1 of 2"),
                inText("loss: the number", true, _ -> ", version 1", _ -> ", version"),
                inText("leak: the text of a hidden rule", true, _ -> "\\nWhy: ",
                        shop -> "\\n  " + shop.hiddenWord() + "\\nWhy: "),
                inText("loss: the second line of the text", true,
                        shop -> "\\n  " + shop.full().content.text().split("\n")[1], _ -> ""),
                inText("leak: the reason of a hidden rule", true, _ -> "\\nWhy: ",
                        shop -> "\\nWhy: " + shop.hidden().content.reason() + " "),
                inText("loss: the reason", true, shop -> "\\nWhy: " + shop.full().content.reason(), _ -> ""),
                new Planted("leak: that another rule is for all projects", List.of(1, 2), true, (files, shop) ->
                        edit(files, shop.withPaths(), "\\nFor kinds", "\\nFor all projects.\\nFor kinds")),
                inText("loss: that the rule is for all projects", true, _ -> "\\nFor all projects.", _ -> ""),
                inText("leak: a kind of another project", true, _ -> "\\nFor kinds: ", _ -> "\\nFor kinds: kind-e, "),
                inText("loss: a kind", true, _ -> "\\nFor kinds: kind-a, ", _ -> "\\nFor kinds: "),
                new Planted("leak: a path of a hidden rule", List.of(1, 2), true, (files, shop) ->
                        edit(files, shop.withPaths(), "\\nFor paths: ", "\\nFor paths: "
                                + shop.hidden().content.paths().iterator().next() + ", ")),
                new Planted("loss: the paths", List.of(1, 2), true, (files, shop) ->
                        edit(files, shop.withPaths(), "\\nFor paths: " + shop.withPaths().content.paths().iterator()
                                .next(), "")),
                inText("leak: the source in public", true, _ -> ASK_IN_KIBLET.replace("\n", "\\n"),
                        shop -> "\\nSource: " + shop.sourceOf(shop.full()) + "\\nTo ask for an exception, use Kiblet."),
                inText("leak: the source of a hidden rule", false, _ -> "\\nSource: ",
                        shop -> "\\nSource: " + shop.sourceOf(shop.hidden()) + " "),
                inText("loss: the source in private", false,
                        shop -> "\\nSource: " + shop.sourceOf(shop.full()), _ -> ""),
                inText("leak: a hidden version that it replaces", true, _ -> "\\nReplaces version ",
                        shop -> "\\nReplaces version " + shop.hidden().id.value() + "\\nReplaces version "),
                inText("loss: the version that it replaces", true,
                        shop -> "\\nReplaces version " + replaced(shop, false), _ -> ""),
                inText("leak: a hidden version that it replaces in part", true, ComparisonTest::part,
                        shop -> "\\nReplaces a part of version " + shop.hidden().id.value() + ": this" + part(shop)),
                inText("loss: which part it replaces", true, ComparisonTest::part,
                        shop -> "\\nReplaces version " + replaced(shop, true)),
                inText("leak: a hidden rule that it contradicts", true, _ -> "\\nContradicts rule ",
                        shop -> "\\nContradicts rule " + shop.hidden().rule.value() + "\\nContradicts rule "),
                inText("loss: the rule that it contradicts", true, shop -> "\\nContradicts rule " + against(shop),
                        _ -> ""),
                inText("leak: an exception", true, _ -> "\\nTo ask for", _ -> "\\nA person allowed 1.\\nTo ask for"),
                inText("loss: where to ask for an exception", true, _ -> "\\nTo ask for an exception, use Kiblet.",
                        _ -> ""),
                // What only the charter has
                inFile("leak: a hidden word in the title", _ -> TITLE_ONLY,
                        shop -> " " + shop.hiddenWord() + TITLE_ONLY),
                inFile("loss: that the title is not the rule", _ -> TITLE_ONLY, _ -> ""),
                inFile("leak: a kind of another project in the condition", _ -> "\"any_of\":[",
                        _ -> "\"any_of\":[\"kind-e\","),
                inFile("loss: a kind in the condition", _ -> "\"any_of\":[\"kind-a\",", _ -> "\"any_of\":["),
                new Planted("leak: a condition for a rule that has paths", List.of(2), true, (files, shop) ->
                        edit(files, shop.withPaths(), "\"enforcement\":\"required\"", "\"enforcement\":\"required\","
                                + "\"applicability\":[{\"facet\":\"kind\",\"any_of\":[\"kind-a\"]}]")),
                inFile("loss: the condition", _ -> ",\"applicability\":[{\"facet\":\"kind\",\"any_of\":"
                        + "[\"kind-a\",\"kind-b\"]}]", _ -> ""),
                new Planted("leak: a declared kind of another project", List.of(2), true, (files, _) ->
                        edit(files, "kiblet-shop/facets.yaml", "\"values\":[",
                                "\"values\":[{\"id\":\"kind-e\",\"title\":\"kind-e\"},")),
                new Planted("loss: a declared kind", List.of(2), true, (files, _) ->
                        edit(files, "kiblet-shop/facets.yaml", "{\"id\":\"kind-a\",\"title\":\"kind-a\"},", "")),
                inFile("leak: a field with a hidden word in capitals", _ -> "{\"schema_version\"",
                        shop -> "{\"note\":\"" + shop.hiddenWord().toUpperCase(Locale.ROOT)
                                + "\",\"schema_version\""),
                new Planted("leak: a hidden rule in a path", List.of(2), true, (files, shop) ->
                        files.put("kiblet-shop/without-" + shop.hidden().rule.value() + ".yaml", "{}")));
    }

    @ParameterizedTest
    @MethodSource("planted")
    void aPlantedMistakeIsFoundByTheItemsThatAreMeantTo(Planted planted) {
        var shop = Shop.of(planted.isPublic());
        var list = shop.list();
        assertDoesNotThrow(() -> compare(list, new TreeMap<>()));
        var files = PackArchiveTest.unpack(archive(list.server));

        planted.change().accept(files, shop);

        for (var item : planted.items()) {
            var found = assertThrows(AssertionError.class, () -> {
                if (item == 1) {
                    sameAsGetRules(files, list);
                } else {
                    sameAsTheOwnList(files, list);
                }
            }, () -> "item " + item);
            assertTrue(found.getMessage().startsWith("item " + item + ": "), found::getMessage);
        }
    }

    /** The search alone finds a word too, whatever the other checks of item 2 say. */
    @Test
    void theSearchFindsEveryWordAndIdentifierInAnyLetters() {
        var shop = Shop.of(true);
        var hidden = List.of(shop.hiddenWord(), shop.hidden().content.reason(), shop.sourceOf(shop.full()),
                shop.hidden().rule.value().toString(), shop.hidden().id.value().toString(), OwnList.OTHER.value(),
                shop.list().words.getFirst(), shop.list().words.getLast(), shop.firstOf(shop.withPaths()));
        for (var word : hidden) {
            for (var written : List.of(word, word.toUpperCase(Locale.ROOT))) {
                for (var path : List.of(pathOf(shop.full().rule.value()), "kiblet-shop/pack.yaml")) {
                    var files = PackArchiveTest.unpack(archive(shop.list().server));
                    assertNothingElse(files, shop.list());
                    files.put(path, files.get(path) + written);
                    assertThrows(AssertionError.class, () -> assertNothingElse(files, shop.list()), written);
                    var paths = PackArchiveTest.unpack(archive(shop.list().server));
                    paths.put(written, "");
                    assertThrows(AssertionError.class, () -> assertNothingElse(paths, shop.list()), written);
                }
            }
        }
    }

    /** The other checks of item 2 come first and find this one too. */
    @Test
    void aConditionThatLeavesOutAKindIsFoundByTheChoiceOfThatKind() {
        var shop = Shop.of(true);
        var files = PackArchiveTest.unpack(archive(shop.list().server));
        var declared = List.of("kind-a", "kind-b");
        everyConditionFits(files, shop.list(), declared);
        edit(files, shop.full(), "\"any_of\":[\"kind-a\",", "\"any_of\":[");

        var found = assertThrows(AssertionError.class, () -> everyConditionFits(files, shop.list(), declared));

        assertTrue(found.getMessage().startsWith("item 2: for [kind-a] the condition leaves out "), found::getMessage);
    }

    /** Item 3: what a number or a missing rule could tell. */
    @Test
    void theTwinsFindWhatNoWordGivesAway() {
        var list = Shop.of(true).list();
        var twin = list.twin();
        BiConsumer<Server, Map<String, String>> countsAll = (server, files) -> edit(files, "kiblet-shop/pack.yaml",
                "+k", "+k" + server.owner.rulesInForce().size() % 10);
        BiConsumer<Server, Map<String, String>> leavesOut = (server, files) -> files.keySet().removeIf(path ->
                server.shop.rulesFor(new Work(List.of(), List.of())).exceptions().keySet().stream()
                        .anyMatch(version -> path.equals(pathOf(list.find(version).rule.value()))));
        for (var program : List.of(countsAll, leavesOut)) {
            var here = PackArchiveTest.unpack(archive(list.server));
            var there = PackArchiveTest.unpack(archive(twin));
            assertEquals(there, here);
            program.accept(list.server, here);
            program.accept(twin, there);
            assertNotEquals(there, here);
        }
    }
}
