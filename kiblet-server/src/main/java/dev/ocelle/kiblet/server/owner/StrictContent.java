// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An object of the content that belongs to a yes. Nothing in it is passed over or guessed: a field that is not known,
 * is there twice, is missing or has another type is 400, so an app never believes that it said something else.
 */
final class StrictContent {

    /** The largest content that the core takes has about 650. Many small tokens take far more memory than text. */
    private static final int MOST_TOKENS = 2_000;

    private static final JsonMapper READER = JsonMapper.builder(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxTokenCount(MOST_TOKENS).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build()).build();

    private final JsonNode fields;

    private StrictContent(JsonNode sent, Set<String> known) {
        if (!sent.isObject() || !known.containsAll(sent.propertyNames())) {
            throw Problem.badRequest();
        }
        fields = sent;
    }

    /** @param work as in {@link LongText#with}: it gives back something small and does not wait for the store */
    static <T> T read(LongText sent, Set<String> known, Function<StrictContent, T> work) {
        return sent.with(text -> work.apply(new StrictContent(parsed(text), known)));
    }

    private static JsonNode parsed(String text) {
        try {
            return READER.readTree(text);
        } catch (JacksonException e) {
            // Its message holds words of the content.
            throw Problem.badRequest();
        }
    }

    boolean has(String field) {
        return fields.has(field);
    }

    String text(String field) {
        return text(there(field));
    }

    Optional<String> textOrNull(String field) {
        var sent = there(field);
        return sent.isNull() ? Optional.empty() : Optional.of(text(sent));
    }

    /** The only kind of field that may be left out, which means false. */
    boolean isTrue(String field) {
        if (!has(field)) {
            return false;
        }
        var sent = fields.get(field);
        if (!sent.isBoolean()) {
            throw Problem.badRequest();
        }
        return sent.booleanValue();
    }

    List<String> texts(String field) {
        return list(field).map(StrictContent::text).toList();
    }

    List<StrictContent> objects(String field, Set<String> known) {
        return list(field).map(entry -> new StrictContent(entry, known)).toList();
    }

    private Stream<JsonNode> list(String field) {
        var sent = there(field);
        if (!sent.isArray()) {
            throw Problem.badRequest();
        }
        return sent.valueStream();
    }

    private JsonNode there(String field) {
        if (!has(field)) {
            throw Problem.badRequest();
        }
        return fields.get(field);
    }

    private static String text(JsonNode sent) {
        if (!sent.isString()) {
            throw Problem.badRequest();
        }
        return sent.stringValue();
    }
}
