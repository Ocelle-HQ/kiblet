// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import java.util.Map;
import java.util.regex.Pattern;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

/** Reads JSON with SnakeYAML. Failures never repeat the text, because it could contain a secret. */
final class Json {

    /** Allowed in JSON, but refused or read as the end of a line in YAML. */
    private static final Pattern NOT_FOR_YAML = Pattern.compile("[\\x7F-\\x9F\\x{2028}\\x{2029}\\x{FFFE}\\x{FFFF}]");

    /** SnakeYAML does not know the escape of a slash. The first group skips all other escapes. */
    private static final Pattern ESCAPED_SLASH = Pattern.compile("(\\\\[^/])|\\\\(/)");

    private Json() {
    }

    static Map<?, ?> object(String text) {
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        var yaml = ESCAPED_SLASH.matcher(NOT_FOR_YAML.matcher(text).replaceAll(" ")).replaceAll("$1$2");
        try {
            Object value = new Yaml(new SafeConstructor(options)).load(yaml);
            if (value instanceof Map<?, ?> map) {
                return map;
            }
        } catch (YAMLException | IllegalArgumentException e) {
            // The message repeats the text.
        }
        throw new IllegalArgumentException("not a JSON object");
    }

    /** The value of a field that must exist and have this type. */
    static <T> T field(Map<?, ?> object, String name, Class<T> type) {
        var value = object.get(name);
        if (!type.isInstance(value)) {
            throw new IllegalArgumentException("no usable field " + name);
        }
        return type.cast(value);
    }
}
