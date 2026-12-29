// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

/** The rules for files in this repository. Search words are built from parts, so that a rule does not find itself. */
public final class RepositoryRules {

    private static final String LICENCE = "// SPDX-License-Identifier: EUPL-1.2";
    private static final String WRAPPER = "gradle/wrapper/gradle-wrapper.properties";
    private static final Pattern WORKFLOW_OR_ACTION =
            Pattern.compile("\\.github/workflows/[^/]+\\.ya?ml|(.*/)?action\\.ya?ml");
    private static final Pattern PINNED = Pattern.compile("[^@\\s]+@[0-9a-f]{40}");
    private static final Pattern CHECKSUM = Pattern.compile("[0-9a-fA-F]{64}");

    private static final List<String> SUPPRESSIONS = List.of("Suppress" + "Warnings", "NO" + "SONAR");
    /** JaCoCo drops code when the name of an annotation contains this word. */
    private static final String HIDES_FROM_COVERAGE = "Gener" + "ated";

    private final Path root;
    private final List<String> findings = new ArrayList<>();

    private RepositoryRules(Path root) {
        this.root = root;
    }

    /** Checks the files, given relative to the root folder. Each finding is "path: what is wrong". */
    public static List<String> findings(Path root, List<String> paths) {
        var rules = new RepositoryRules(root);
        if (!paths.contains(WRAPPER)) {
            rules.add(WRAPPER, "is not in the list of files");
        }
        for (var path : paths) {
            // A link without target still exists. Only the wrapper must not be deleted.
            if (path.equals(WRAPPER) || Files.exists(root.resolve(path), LinkOption.NOFOLLOW_LINKS)) {
                rules.check(path);
            }
        }
        return rules.findings;
    }

    private void check(String path) {
        try {
            if (path.endsWith(".java")) {
                checkJava(path, read(path));
            } else if (WORKFLOW_OR_ACTION.matcher(path).matches()) {
                checkYaml(path, read(path));
            } else if (path.equals(WRAPPER)) {
                checkWrapper(path);
            }
        } catch (IOException | IllegalArgumentException e) {
            add(path, "cannot be read: " + e);
        }
    }

    private void checkJava(String path, String text) {
        if (!LICENCE.equals(text.lines().findFirst().orElse(""))) {
            add(path, "the first line is not '" + LICENCE + "'");
        }
        var code = JavaText.asCompiled(text);
        for (var word : SUPPRESSIONS) {
            if (code.contains(word)) {
                add(path, "contains " + word);
            }
        }
        if (AnnotationSearch.finds(HIDES_FROM_COVERAGE, code)) {
            add(path, "uses an annotation that hides code from the coverage check");
        }
    }

    private void checkYaml(String path, String text) {
        // Without this option the last of two equal keys would hide the first one.
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        try {
            checkUses(path, new Yaml(new SafeConstructor(options)).load(text));
        } catch (YAMLException e) {
            add(path, "is not readable YAML: " + e.getMessage());
        }
    }

    private void checkUses(String path, Object node) {
        if (node instanceof Map<?, ?> map) {
            map.forEach((key, value) -> {
                if ("uses".equals(key) && !isPinned(value)) {
                    add(path, "'" + value + "' is not pinned to a full commit");
                }
                checkUses(path, value);
            });
        } else if (node instanceof List<?> list) {
            list.forEach(item -> checkUses(path, item));
        } else if (!isPlainValue(node)) {
            add(path, "contains a YAML type that is not checked");
        }
    }

    private static boolean isPlainValue(Object node) {
        return node == null || node instanceof String || node instanceof Number || node instanceof Boolean
                || node instanceof Date;
    }

    private static boolean isPinned(Object value) {
        return value instanceof String text && (text.startsWith("./") || PINNED.matcher(text).matches());
    }

    private void checkWrapper(String path) throws IOException {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(root.resolve(path))) {
            properties.load(reader);
        }
        if (!CHECKSUM.matcher(properties.getProperty("distributionSha256Sum", "")).matches()) {
            add(path, "has no distributionSha256Sum of 64 hex digits");
        }
    }

    private String read(String path) throws IOException {
        return Files.readString(root.resolve(path));
    }

    private void add(String path, String problem) {
        findings.add(path + ": " + problem);
    }
}
