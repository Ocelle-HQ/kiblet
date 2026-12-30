// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.dialect.Dialects;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.store.StoreFailed;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What an agent can ask for. None of them approves anything, and none takes a project. */
final class Tools {

    /** For every client, when it connects. */
    static final String INSTRUCTIONS = "Kiblet holds the rules that a person approved for this project. Call "
            + "get_rules before you plan or change anything, and again when you know which files you will touch. "
            + "Follow every rule it gives. You can propose a rule; it counts only after a person approved it.";

    private static final Logger LOG = LoggerFactory.getLogger(Tools.class);

    private Tools() {}

    /** In the order in which the agent sees them. */
    static List<Tool> all() {
        return List.of(RuleTools.GET_RULES);
    }

    /** @param form its JSON schema */
    record Argument(String name, Map<String, Object> form) {

        static Argument text(String name, String description) {
            return new Argument(name, inOrder("type", "string", "description", description));
        }

        static Argument list(String name, String description) {
            return new Argument(name, inOrder("type", "array", "items", Map.of("type", "string"),
                    "description", description));
        }
    }

    /** @param isError whether the agent did not get what it asked for */
    record Answer(String text, boolean isError) {}

    /**
     * Needs no server, only a desk and arguments that fit its schema.
     *
     * @param changes whether something is stored
     */
    record Tool(String name, String description, List<Argument> arguments, boolean changes,
            BiFunction<ProjectDesk, Map<String, Object>, String> work) {

        /** Never throws. What the agent does not need to know is only in the log. */
        Answer call(ProjectDesk desk, Map<String, Object> sent) {
            try {
                return new Answer(work.apply(desk, sent), false);
            } catch (Refused refused) {
                return new Answer(Words.of(refused.reason()), true);
            } catch (StoreFailed failure) {
                LOG.error("The storage failed at {}", name, failure);
                return new Answer(failure.outcomeUnknown() ? Words.OUTCOME_UNKNOWN : Words.NOTHING_STORED, true);
            } catch (RuntimeException failure) {
                LOG.error("The tool {} failed", name, failure);
                return new Answer(Words.FAILED, true);
            }
        }

        Map<String, Object> schema() {
            var properties = new LinkedHashMap<String, Object>();
            arguments.forEach(argument -> properties.put(argument.name(), argument.form()));
            return inOrder("type", "object", "properties", properties, "additionalProperties", false);
        }
    }

    /** The one of the library collects every mistake: many wrong values need more memory than a small server has. */
    static final class FirstMistake implements JsonSchemaValidator {

        private static final int LONGEST = 500;

        private final SchemaRegistry registry = SchemaRegistry.withDefaultDialect(Dialects.getDraft202012());
        private final JsonMapper mapper = new JsonMapper();
        private final Map<Map<String, Object>, Schema> read = new ConcurrentHashMap<>();

        @Override
        public ValidationResponse validate(Map<String, Object> schema, Object sent) {
            var found = mistakes(schema, sent);
            if (found.isEmpty()) {
                return ValidationResponse.asValid(null);
            }
            // The name of an argument can have lines that look like a rule.
            var words = Words.cut(found.getFirst().toString(), LONGEST).replace('\n', ' ');
            return ValidationResponse.asInvalid(Words.visible(words));
        }

        List<Error> mistakes(Map<String, Object> schema, Object sent) {
            return read.computeIfAbsent(schema, one -> registry.getSchema(mapper.<JsonNode>valueToTree(one)))
                    .validate(mapper.<JsonNode>valueToTree(sent),
                            run -> run.executionConfig(config -> config.failFast(true).locale(Locale.ENGLISH)));
        }
    }

    /** Empty if it was not sent. */
    static List<String> list(Map<String, Object> sent, String name) {
        return sent.get(name) instanceof List<?> list ? list.stream().map(String.class::cast).toList() : List.of();
    }

    /** The order of {@link Map#of} is another one after each start. */
    private static Map<String, Object> inOrder(String one, Object first, String two, Object second, String three,
            Object third) {
        var map = new LinkedHashMap<String, Object>();
        map.put(one, first);
        map.put(two, second);
        map.put(three, third);
        return map;
    }

    private static Map<String, Object> inOrder(String one, Object first, String two, Object second) {
        var map = new LinkedHashMap<String, Object>();
        map.put(one, first);
        map.put(two, second);
        return map;
    }
}
