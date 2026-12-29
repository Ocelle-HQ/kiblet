// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;

/** The command that the workflow calls: "decide" before the scan and "gate" after it. */
public record SonarCommand(Map<String, String> env, Path folder, SonarGate gate, PrintStream out) {

    public static void main(String[] args) {
        System.exit(new SonarCommand(System.getenv(), Path.of(""), new SonarGate(), System.out).run(args));
    }

    /** Returns the exit code. */
    int run(String... args) {
        try {
            if (List.of("decide").equals(List.of(args))) {
                decide();
            } else if (List.of("gate").equals(List.of(args))) {
                gate.check(folder, env.get("SONAR_TOKEN"));
                out.println("Sonar gate passed with zero new issues");
            } else {
                throw new IllegalStateException("The command is 'decide' or 'gate'.");
            }
            return 0;
        } catch (IllegalStateException e) {
            out.println("::error::" + e.getMessage());
        } catch (IOException e) {
            out.println("::error::A file from GitHub cannot be used: " + e.getClass().getSimpleName());
        }
        return 1;
    }

    private void decide() throws IOException {
        var outcome = SonarDecision.decide(new SonarDecision.Input(env.get("GITHUB_EVENT_NAME"),
                Files.readString(file("GITHUB_EVENT_PATH")), env.get("GITHUB_ACTOR"), env.get("GITHUB_REPOSITORY"),
                env.get("SONAR_ENABLED"), env.get("SONAR_TOKEN_PRESENT")));
        if (outcome.result() == SonarDecision.Result.ERROR) {
            throw new IllegalStateException(outcome.reason());
        }
        if (outcome.result() == SonarDecision.Result.NOTICE) {
            out.println("::notice title=Sonar did not run::" + outcome.reason());
            append("GITHUB_STEP_SUMMARY", "Sonar did not run: " + outcome.reason());
        }
        append("GITHUB_OUTPUT", "analyse=" + (outcome.result() == SonarDecision.Result.ANALYSE));
    }

    private void append(String variable, String line) throws IOException {
        Files.writeString(file(variable), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private Path file(String variable) {
        var name = env.get(variable);
        if (name == null || name.isEmpty()) {
            throw new IllegalStateException(variable + " is not set");
        }
        return Path.of(name);
    }
}
