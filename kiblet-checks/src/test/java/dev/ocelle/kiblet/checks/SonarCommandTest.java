// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SonarCommandTest {

    @TempDir
    Path folder;

    private final Map<String, String> env = new HashMap<>();
    private final ByteArrayOutputStream printed = new ByteArrayOutputStream();

    @BeforeEach
    void aTrustedPullRequest() throws IOException {
        Files.writeString(folder.resolve("output"), "before=1\n");
        env.putAll(Map.of(
                "GITHUB_EVENT_NAME", "pull_request",
                "GITHUB_EVENT_PATH", folder.resolve("event").toString(),
                "GITHUB_ACTOR", "someone",
                "GITHUB_REPOSITORY", "Ocelle-HQ/kiblet",
                "GITHUB_OUTPUT", folder.resolve("output").toString(),
                "GITHUB_STEP_SUMMARY", folder.resolve("summary").toString(),
                "SONAR_ENABLED", "true",
                "SONAR_TOKEN_PRESENT", "true"));
        event(false);
    }

    @Test
    void anAnalysisIsWrittenToTheOutput() throws IOException {
        assertEquals(0, run("decide"));
        assertEquals("before=1\nanalyse=true\n", read("output"));
        assertEquals("", printed.toString());
        assertFalse(Files.exists(folder.resolve("summary")));
    }

    @Test
    void aDraftSaysNothing() throws IOException {
        event(true);
        assertEquals(0, run("decide"));
        assertEquals("before=1\nanalyse=false\n", read("output"));
        assertEquals("", printed.toString());
        assertFalse(Files.exists(folder.resolve("summary")));
    }

    @Test
    void aNoticeIsPrintedAndPutInTheSummary() throws IOException {
        env.remove("SONAR_ENABLED");
        assertEquals(0, run("decide"));
        assertEquals("before=1\nanalyse=false\n", read("output"));
        assertTrue(printed.toString().startsWith("::notice title=Sonar did not run::Sonar is not enabled yet"), printed.toString());
        assertTrue(read("summary").startsWith("Sonar did not run: Sonar is not enabled yet"), read("summary"));
    }

    @Test
    void anErrorIsRedAndWritesNoDecision() throws IOException {
        env.put("SONAR_TOKEN_PRESENT", "false");
        assertEquals(1, run("decide"));
        assertTrue(printed.toString().startsWith("::error::SONAR_TOKEN is missing"), printed.toString());
        assertEquals("before=1\n", read("output"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GITHUB_EVENT_NAME", "GITHUB_EVENT_PATH", "GITHUB_ACTOR", "GITHUB_REPOSITORY", "GITHUB_OUTPUT",
            "GITHUB_STEP_SUMMARY"})
    void aMissingVariableIsRed(String name) {
        env.remove("SONAR_ENABLED");
        env.remove(name);
        assertEquals(1, run("decide"));
        assertTrue(printed.toString().contains("::error::"), printed.toString());
    }

    @Test
    void anUnreadableEventFileIsRed() throws IOException {
        Files.write(folder.resolve("event"), new byte[] {'{', (byte) 0xff, '}'});
        assertEquals(1, run("decide"));
        Files.delete(folder.resolve("event"));
        assertEquals(1, run("decide"));
        assertTrue(printed.toString().contains("::error::"), printed.toString());
    }

    @Test
    void theGateDecidesTheExitCode() throws IOException {
        env.put("SONAR_TOKEN", FakeSonar.TOKEN);
        FakeSonar.writeReport(folder);
        try (var sonar = new FakeSonar()) {
            assertEquals(0, run(sonar.client(), "gate"));
            assertEquals("Sonar gate passed with zero new issues\n", printed.toString());
            sonar.answers.put(FakeSonar.GATE, new FakeSonar.Answer(200, FakeSonar.gate("ERROR")));
            assertEquals(1, run(sonar.client(), "gate"));
        }
        assertTrue(printed.toString().contains("::error::the quality gate is not OK"), printed.toString());
        assertFalse(printed.toString().contains(FakeSonar.TOKEN));
    }

    @Test
    void theGateWithoutTokenIsRed() throws IOException {
        FakeSonar.writeReport(folder);
        assertEquals(1, run("gate"));
        assertTrue(printed.toString().startsWith("::error::SONAR_TOKEN is missing"), printed.toString());
    }

    @Test
    void anythingElseIsRed() {
        assertEquals(1, run());
        assertEquals(1, run("Decide"));
        assertEquals(1, run("decide", "gate"));
        assertEquals(1, run("gate", "decide"));
        assertEquals(4, printed.toString().split("::error::", -1).length - 1);
    }

    private int run(String... args) {
        return run(new SonarGate(), args);
    }

    private int run(SonarGate gate, String... args) {
        return new SonarCommand(env, folder, gate, new PrintStream(printed, true, StandardCharsets.UTF_8)).run(args);
    }

    private void event(boolean draft) throws IOException {
        Files.writeString(folder.resolve("event"), """
                {"pull_request": {"draft": %s, "head": {"repo": {"full_name": "Ocelle-HQ/kiblet"}},
                "user": {"login": "someone"}}}""".formatted(draft));
    }

    private String read(String name) throws IOException {
        return Files.readString(folder.resolve(name));
    }
}
