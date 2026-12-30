// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.server.problem.Problem;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class StrictContentTest {

    private static final Set<String> KNOWN = Set.of("text", "list", "yes");

    private static LongText sent(String json) {
        return new LongText(new AtomicReference<>(ByteBuffer.wrap(json.getBytes(StandardCharsets.UTF_8))));
    }

    private static <T> T read(String json, Function<StrictContent, T> work) {
        return StrictContent.read(sent(json), KNOWN, work);
    }

    private static boolean says(String json, Predicate<StrictContent> work) {
        return read(json, work::test);
    }

    private static void assertBad(String json) {
        assertEquals("bad-request", assertThrows(Problem.class, () -> read(json, content -> content)).getMessage(),
                json);
    }

    @Test
    void whatIsNotOneObjectIsRefused() {
        for (var json : List.of("", " ", "null", "1", "\"text\"", "[]", "[{}]", "{", "{}{}", "{} x", "\ufeff{}",
                "{'text':1}", "{\"text\":1,}", "{}//", "{\"text\":" + "1".repeat(2_000) + "}")) {
            assertBad(json);
        }
        assertFalse(says(" {} ", content -> content.has("text")));
    }

    /** The message of a JSON reader holds words of the content, and the cause would bring it into the log. */
    @Test
    void theRefusalHoldsNothingThatWasSent() {
        var problem = assertThrows(Problem.class, () -> read("{\"made-up\" secret}", content -> content));

        assertNull(problem.getCause());
    }

    @Test
    void aFieldThatIsUnknownOrThereTwiceIsRefused() {
        assertBad("{\"more\":1}");
        assertBad("{\"Text\":\"a\"}");
        assertBad("{\"text\":\"a\",\"text\":\"a\"}");
        assertBad("{\"list\":[{\"text\":\"a\",\"text\":\"b\"}]}");
        var knownInside = Set.of("text");
        assertThrows(Problem.class,
                () -> read("{\"list\":[{\"yes\":true}]}", content -> content.objects("list", knownInside)));
    }

    @Test
    void aFieldIsWhatItIsAskedFor() {
        assertEquals("a", read("{\"text\":\"a\"}", content -> content.text("text")));
        assertEquals(Optional.of("a"), read("{\"text\":\"a\"}", content -> content.textOrNull("text")));
        assertEquals(Optional.empty(), read("{\"text\":null}", content -> content.textOrNull("text")));
        assertEquals(List.of("a", "a"), read("{\"list\":[\"a\",\"a\"]}", content -> content.texts("list")));
        assertTrue(says("{\"yes\":true}", content -> content.isTrue("yes")));
        assertFalse(says("{\"yes\":false}", content -> content.isTrue("yes")));
        assertFalse(says("{}", content -> content.isTrue("yes")));
        for (var wrong : List.of("null", "1", "0", "\"true\"", "\"\"", "[true]", "{}")) {
            assertThrows(Problem.class, () -> read("{\"yes\":" + wrong + "}", content -> content.isTrue("yes")));
        }
        // Missing is not the same as null.
        assertThrows(Problem.class, () -> read("{}", content -> content.textOrNull("text")));
    }

    /** So no text that is too long is kept while its request waits for the store. */
    @Test
    void whatTheCoreRefusesInATextIsRefusedBeforeTheStoreIsAsked() {
        var tooLong = sent(WithRules.written(new ProjectId("example"), "a".repeat(10_001)).toString());

        assertThrows(Refused.class, () -> Written.read(tooLong));
    }

    /** Each number is one token. The two brackets, the two braces and the name are five more. */
    @Test
    void thereAreAtMostTwoThousandTokens() {
        var most = "{\"list\":[" + "1,".repeat(1_994) + "1]}";

        assertTrue(says(most, content -> content.has("list")));
        assertBad(most.replace("1]", "1,1]"));
    }
}
