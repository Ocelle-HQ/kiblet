// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.server.agents.RuleText;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The pack of one project, as in the contract {@code kitty-specs/kiblet-charter-01MB4SAF/contracts/pack.md}. It knows
 * only what the project gets, so it can tell nothing else.
 *
 * @param name of the pack and of its activation
 * @param files by their path below the folder of that name
 */
record PackContent(String name, String version, SortedMap<String, byte[]> files) {

    private static final int MOST_BYTES = 32 * 1024 * 1024;
    private static final int MOST_IN_NAME = 63;
    private static final int MOST_IN_TITLE = 80;
    private static final Pattern ACCEPTED_NAME = Pattern.compile("[a-z0-9]++(?:-[a-z0-9]++)*+");
    /** Of a ULID. */
    private static final String DIGITS = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private static final int BITS_OF_DIGIT = 5;
    private static final int DIGITS_OF_ULID = 26;

    private static final String PACK_FILE = "pack.yaml";
    private static final String POLICY_FILE = "policy.yaml";
    private static final String FORM = "schema_version";
    private static final String TITLE = "title";
    private static final String KIND = "kind";
    private static final JsonMapper JSON = JsonMapper.builder().enable(JsonWriteFeature.ESCAPE_NON_ASCII).build();

    /**
     * The same input gives the same bytes, in whatever order the rules and sets are.
     *
     * @param kinds those of the project
     * @param rules all that the project gets, each once
     * @param number of the version
     * @return empty if all files together have more than 32 MiB
     */
    static Optional<PackContent> of(ProjectId project, Set<WorkKind> kinds, List<GivenRule> rules, String number) {
        var files = new TreeMap<String, byte[]>();
        files.put(PACK_FILE, packFile(project, number));
        var policy = object().put(FORM, 1);
        policy.putObject("kind_defaults").put("directive", "locked");
        files.put(POLICY_FILE, bytes(policy));
        var declared = sorted(kinds).filter(kind -> ACCEPTED_NAME.matcher(kind).matches()).toList();
        if (!declared.isEmpty()) {
            files.put("facets.yaml", facetsFile(declared));
        }
        var size = files.values().stream().mapToLong(file -> file.length).sum();
        for (var rule : rules) {
            var id = idOf(rule, project);
            var file = ruleFile(id, rule, declared);
            files.put("directives/" + id + ".directive.yaml", file);
            size += file.length;
            if (size > MOST_BYTES) {
                return Optional.empty();
            }
        }
        var version = PackVersion.of(number, files);
        files.put(PACK_FILE, packFile(project, version));
        size += version.length() - number.length();
        return size > MOST_BYTES ? Optional.empty() : Optional.of(new PackContent(name(project), version, files));
    }

    static String name(ProjectId project) {
        var name = "kiblet-" + project.value();
        return name.length() <= MOST_IN_NAME && ACCEPTED_NAME.matcher(name).matches() ? name
                : "kiblet-" + HexFormat.of().formatHex(sha256(project.value()), 0, 16);
    }

    /** Shows that a pack is the one of Kiblet for this project. */
    static String packId(ProjectId project) {
        var number = new BigInteger(1, sha256("kiblet-charter:" + project.value()), 0, 16);
        var id = new StringBuilder();
        for (var place = DIGITS_OF_ULID - 1; place >= 0; place--) {
            id.append(DIGITS.charAt(number.shiftRight(place * BITS_OF_DIGIT).intValue() & (DIGITS.length() - 1)));
        }
        return id.toString();
    }

    private static byte[] packFile(ProjectId project, String version) {
        return bytes(object().put(FORM, "2.0").put("pack_id", packId(project)).put("name", name(project))
                .put("pack_version", version).putNull("parent_pack").put("mutability_policy", POLICY_FILE));
    }

    private static byte[] facetsFile(List<String> declared) {
        var file = object().put(FORM, "1.0");
        var values = file.putArray("facets").addObject().put("id", KIND).put(TITLE, "Kind of work")
                .put("description", "What kind of work is done").put("use", "applicability")
                .put("cardinality", "many").putArray("values");
        declared.forEach(kind -> values.addObject().put("id", kind).put(TITLE, kind));
        return bytes(file);
    }

    private static byte[] ruleFile(String id, GivenRule rule, List<String> declared) {
        var content = rule.content();
        var line = content.text().lines().findFirst().orElse("").codePoints().limit(MOST_IN_TITLE)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append);
        var file = object().put(FORM, "1.0").put("id", id)
                .put(TITLE, content.priority() + ": " + line + " (title only: read the whole rule)")
                .put("intent", RuleText.shown(rule) + "\nTo ask for an exception, use Kiblet.")
                .put("enforcement", "required");
        var kinds = sorted(content.kinds()).toList();
        // In doubt without a condition, so that an agent gets the rule.
        if (!kinds.isEmpty() && content.paths().isEmpty() && declared.containsAll(kinds)) {
            var anyOf = file.putArray("applicability").addObject().put("facet", KIND).putArray("any_of");
            kinds.forEach(anyOf::add);
        }
        return bytes(file);
    }

    /** With a part for the project, because one activation can name the packs of two projects that share a rule. */
    private static String idOf(GivenRule rule, ProjectId project) {
        return ("RULE-" + rule.rule().value() + "-" + HexFormat.of().formatHex(sha256(project.value()), 0, 4))
                .toUpperCase(Locale.ROOT);
    }

    private static Stream<String> sorted(Set<WorkKind> kinds) {
        return kinds.stream().map(WorkKind::value).sorted();
    }

    private static byte[] sha256(String text) {
        return PackVersion.sha256().digest(text.getBytes(StandardCharsets.UTF_8));
    }

    private static ObjectNode object() {
        return JSON.createObjectNode();
    }

    private static byte[] bytes(ObjectNode file) {
        return JSON.writeValueAsBytes(file);
    }
}
