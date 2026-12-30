// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Runs oasdiff with the arguments of the build's two tasks, which hands them over as system properties. */
class OpenApiCheckTest {

    private static final String SPEC = "openapi.yaml";

    private static final String OTHERS = """
              /others:
                get:
                  responses:
                    "204": {description: Nothing.}
            """;

    private static final String POST = """
            post:
              requestBody:
                required: true
                content:
                  application/json:
                    schema: {type: object, required: [name], properties: {name: {type: string, maxLength: 100}}}
              responses:
                "201": {description: Made.}
            """.indent(4);

    private static final String BASE = """
            openapi: 3.1.0
            info: {title: Made up, version: "1"}
            paths:
              /things:
                get:
                  responses:
                    "200":
                      description: The thing.
                      content:
                        application/json:
                          schema: {type: object, required: [id, size], properties: {id: {type: string}, size: {type: integer}}}
                          example: {id: a, size: 1}
            """ + POST + OTHERS;

    @TempDir
    Path folder;

    static Stream<Arguments> harmfulChanges() {
        return Stream.of(
                Arguments.of("address removed", OTHERS, ""),
                Arguments.of("method removed", POST, ""),
                Arguments.of("new required field in the content",
                        "required: [name], properties: {",
                        "required: [name, colour], properties: {colour: {type: string}, "),
                Arguments.of("field removed from an answer",
                        "required: [id, size], properties: {id: {type: string}, size: {type: integer}}}",
                        "required: [id], properties: {id: {type: string}}}"),
                Arguments.of("type of a field changed", "size: {type: integer}", "size: {type: boolean}"),
                Arguments.of("required answer field becomes optional", "required: [id, size]", "required: [id]"),
                Arguments.of("success status changed", "\"201\":", "\"200\":"),
                Arguments.of("longest length made shorter", "maxLength: 100", "maxLength: 99"));
    }

    static Stream<Arguments> harmlessChanges() {
        return Stream.of(
                Arguments.of("new address", "paths:\n",
                        "paths:\n  /more: {get: {responses: {\"204\": {description: Nothing.}}}}\n"),
                Arguments.of("new optional field in the content",
                        "maxLength: 100}", "maxLength: 100}, colour: {type: string}"),
                Arguments.of("new field in an answer",
                        "size: {type: integer}", "size: {type: integer}, colour: {type: string}"),
                Arguments.of("new refusal", "\"201\": {description: Made.}\n",
                        "\"201\": {description: Made.}\n        \"409\": {description: There is one already.}\n"),
                Arguments.of("text of a description", "description: The thing.", "description: One thing."));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("harmfulChanges")
    void aHarmfulChangeIsRed(String name, String from, String to) throws Exception {
        // The example would no longer fit a changed schema, and red for that would prove nothing.
        var result = compare(changed(from, to).replaceFirst("\n *example: .*", ""));

        assertEquals(1, result.exit(), result.output());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("harmlessChanges")
    void aHarmlessChangePasses(String name, String from, String to) throws Exception {
        var result = compare(changed(from, to));

        assertEquals(0, result.exit(), result.output());
        assertFalse(result.output().contains("skipped"), result.output());
    }

    @Test
    void aFileThatIsNotOnTheBasePassesAndSaysSo() throws Exception {
        git("init", "--quiet");
        git("commit", "--quiet", "--allow-empty", "--message", "nothing");
        write(BASE);

        var result = oasdiff("oasdiff.breaking", "HEAD", SPEC);

        assertEquals(0, result.exit(), result.output());
        assertTrue(result.output().contains("skipped"), result.output());
    }

    @Test
    void aGoodFileIsValid() throws Exception {
        write(BASE);

        var result = oasdiff("oasdiff.validate", SPEC);

        assertEquals(0, result.exit(), result.output());
    }

    @Test
    void aFileThatIsNotValidIsRed() throws Exception {
        write(changed(", version: \"1\"", ""));

        var result = oasdiff("oasdiff.validate", SPEC);

        assertEquals(1, result.exit(), result.output());
    }

    @Test
    void anExampleThatDoesNotFitIsRed() throws Exception {
        write(changed("example: {id: a, size: 1}", "example: {id: a, size: big}"));

        var result = oasdiff("oasdiff.validate", SPEC);

        assertEquals(1, result.exit(), result.output());
    }

    private static String changed(String from, String to) {
        assertTrue(BASE.contains(from), "not in the base file: " + from);
        return BASE.replace(from, to);
    }

    private Result compare(String newText) throws Exception {
        git("init", "--quiet");
        write(BASE);
        git("add", SPEC);
        git("commit", "--quiet", "--message", "base");
        write(newText);
        // A change that breaks the file itself would be red for the wrong reason.
        var valid = oasdiff("oasdiff.validate", SPEC);
        assertEquals(0, valid.exit(), valid.output());
        return oasdiff("oasdiff.breaking", "HEAD", SPEC);
    }

    private void write(String text) throws IOException {
        Files.writeString(folder.resolve(SPEC), text);
    }

    private Result oasdiff(String arguments, String... rest) throws Exception {
        var command = new ArrayList<String>();
        command.add(System.getProperty("oasdiff.program"));
        command.addAll(List.of(System.getProperty(arguments).split(" ")));
        command.addAll(List.of(rest));
        return run(command);
    }

    private void git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                "-c", "commit.gpgsign=false", "-c", "core.hooksPath=none"));
        command.addAll(List.of(arguments));
        var result = run(command);
        assertEquals(0, result.exit(), result.output());
    }

    private Result run(List<String> command) throws IOException, InterruptedException {
        var process = new ProcessBuilder(command).directory(folder.toFile()).redirectErrorStream(true).start();
        var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(process.waitFor(), output);
    }

    private record Result(int exit, String output) {}
}
