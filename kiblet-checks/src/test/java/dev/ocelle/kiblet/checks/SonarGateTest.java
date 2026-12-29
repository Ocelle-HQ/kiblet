// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import static dev.ocelle.kiblet.checks.FakeSonar.GATE;
import static dev.ocelle.kiblet.checks.FakeSonar.TASK;
import static dev.ocelle.kiblet.checks.FakeSonar.TOKEN;
import static dev.ocelle.kiblet.checks.FakeSonar.condition;
import static dev.ocelle.kiblet.checks.FakeSonar.gate;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.checks.FakeSonar.Answer;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Every red case differs from the passing one in one thing only. */
class SonarGateTest {

    private static final String NONE = condition("new_violations", "OK", "0");

    @TempDir
    Path folder;

    private FakeSonar sonar;

    @BeforeEach
    void start() throws IOException {
        sonar = new FakeSonar();
        FakeSonar.writeReport(folder);
    }

    @AfterEach
    void stop() {
        sonar.close();
    }

    @Test
    void aPassedGateWithZeroNewIssuesPasses() {
        assertDoesNotThrow(() -> sonar.client().check(folder, TOKEN));
        assertEquals(List.of(TASK, GATE), sonar.requests);
        assertEquals(List.of("Bearer " + TOKEN, "Bearer " + TOKEN), sonar.tokens);
    }

    @Test
    void onlySonarQubeCloudIsAsked() {
        assertEquals(URI.create("https://sonarcloud.io"), new SonarGate().address());
    }

    @Test
    void aFailedGateIsRed() {
        sonar.answers.put(GATE, new Answer(200, gate("ERROR", NONE)));
        assertRed("the quality gate is not OK");
    }

    @Test
    void aFailedConditionIsRed() {
        sonar.answers.put(GATE, new Answer(200, gate("OK", condition("new_violations", "ERROR", "0"))));
        assertRed("zero new issues");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "", "00", "0.5"})
    void anotherValueThanZeroIsRed(String value) {
        sonar.answers.put(GATE, new Answer(200, gate("OK", condition("new_violations", "OK", value))));
        assertRed("zero new issues");
    }

    @Test
    void aSecondConditionThatIsNotZeroIsRed() {
        sonar.answers.put(GATE, new Answer(200, gate("OK", NONE, condition("new_violations", "OK", "1"))));
        assertRed("zero new issues");
    }

    @Test
    void aGateWithoutTheConditionIsRed() {
        sonar.answers.put(GATE, new Answer(200, gate("OK", condition("violations", "OK", "0"))));
        assertRed("zero new issues");
        sonar.answers.put(GATE, new Answer(200, "{\"projectStatus\":{\"status\":\"OK\"}}"));
        assertRed("unexpected");
    }

    @Test
    void aTaskWithoutAnalysisIsRed() {
        sonar.answers.put(TASK, new Answer(200, "{\"task\":{\"status\":\"PENDING\"}}"));
        assertRed("unexpected");
    }

    @ParameterizedTest
    @ValueSource(strings = {"<html>" + TOKEN + "</html>", "{\"a\": " + TOKEN, "[]",
            "{\"a\": !!float \"" + TOKEN + "\"}"})
    void anAnswerThatIsNotAJsonObjectIsRed(String body) {
        sonar.answers.put(GATE, new Answer(200, body));
        assertRed("unexpected");
    }

    @ParameterizedTest
    @ValueSource(ints = {201, 401, 500})
    void anotherStatusIsRed(int status) {
        sonar.answers.computeIfPresent(GATE, (path, answer) -> new Answer(status, answer.body()));
        assertRed("status " + status);
    }

    @ParameterizedTest
    @ValueSource(ints = {301, 302, 303, 307, 308})
    void aRedirectIsRedAndNotFollowed(int status) {
        sonar.answers.computeIfPresent(TASK, (path, answer) -> new Answer(status, answer.body()));
        assertRed("status " + status);
        assertEquals(List.of(TASK), sonar.requests);
    }

    @Test
    void anAnswerThatDoesNotEndIsRed() {
        sonar.answers.put(GATE, new Answer(200, ""));
        var impatient = new SonarGate(sonar.client().address(), Duration.ofMillis(500));
        assertTrue(red(impatient, TOKEN).contains("no answer"));
    }

    @Test
    void noConnectionIsRed() {
        var gate = sonar.client();
        sonar.close();
        assertTrue(red(gate, TOKEN).contains("no answer"));
    }

    @Test
    void anInterruptIsRedAndStaysVisible() {
        sonar.answers.put(TASK, new Answer(200, ""));
        Thread.currentThread().interrupt();
        var message = red(sonar.client(), TOKEN);
        assertTrue(Thread.interrupted());
        assertEquals("SonarQube Cloud gave no answer: InterruptedException", message);
    }

    @Test
    void aMissingReportFileIsRed() throws IOException {
        Files.delete(folder.resolve(".scannerwork/report-task.txt"));
        assertRed("report-task.txt");
        assertEquals(List.of(), sonar.requests);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ceTaskId=\n", "projectKey=x\n"})
    void aReportWithoutTaskIsRed(String text) throws IOException {
        Files.writeString(folder.resolve(".scannerwork/report-task.txt"), text);
        assertRed("report-task.txt");
        assertEquals(List.of(), sonar.requests);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", TOKEN + "\n", TOKEN + "\u00e4"})
    void aMissingOrBrokenTokenIsRedAndNotShown(String token) {
        assertTrue(red(sonar.client(), token).contains("SONAR_TOKEN is missing or"));
        assertEquals(List.of(), sonar.requests);
    }

    private void assertRed(String reason) {
        var message = red(sonar.client(), TOKEN);
        assertTrue(message.contains(reason), message);
    }

    /** The message of the failure. Neither it nor a cause may contain the token. */
    private String red(SonarGate gate, String token) {
        var failure = assertThrows(IllegalStateException.class, () -> gate.check(folder, token));
        var trace = new StringWriter();
        failure.printStackTrace(new PrintWriter(trace));
        assertFalse(trace.toString().contains(TOKEN), trace.toString());
        return failure.getMessage();
    }
}
