// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.access.BadSetting;
import dev.ocelle.kiblet.source.git.SourcesRefused;
import dev.ocelle.kiblet.store.sqlite.BadFileName;
import dev.ocelle.kiblet.store.sqlite.DatabaseRefused;
import java.util.Arrays;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.boot.json.JsonParseException;
import org.springframework.util.PlaceholderResolutionException;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.scanner.ScannerException;

/** Ends a refused start with the message for the operator instead of a stack trace. */
class RefusedStartAnalyzer implements FailureAnalyzer {

    @Override
    public FailureAnalysis analyze(Throwable failure) {
        for (var cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof YAMLException yaml) {
                // Without the cause: its message shows the line, and a key may stand in it.
                return new FailureAnalysis("A settings file is not valid YAML" + line(yaml)
                        + ". Its text is not shown, because a key may stand in it.", null, null);
            }
            // The same for JSON, and for a YAML number that is none: that error comes from Java, not from the parser.
            if (cause instanceof JsonParseException || cause instanceof NumberFormatException && Arrays
                    .stream(cause.getStackTrace()).anyMatch(at -> at.getClassName().startsWith("org.yaml."))) {
                return new FailureAnalysis("A setting in JSON or a number in a YAML file cannot be read."
                        + " Its text is not shown, because a key may stand in it.", null, null);
            }
            if (cause instanceof AdapterRefused || cause instanceof DatabaseRefused || cause instanceof BadFileName
                    || cause instanceof BadSetting || cause instanceof SettingsRefused
                    || cause instanceof SourcesRefused || cause instanceof AccessFile.Failed) {
                return new FailureAnalysis(cause.getMessage(), null, cause);
            }
            // The store of the rules. No advice: to move that file away would lose the rules.
            if (cause instanceof StoreFailed) {
                return new FailureAnalysis(cause.getMessage() + ". The cause: " + cause.getCause(), null, cause);
            }
            // Spring does not say which setting it is.
            if (cause instanceof PlaceholderResolutionException) {
                var refused = BadSetting.unresolved("A setting");
                return new FailureAnalysis(refused.getMessage(), null, refused);
            }
        }
        return null;
    }

    /** Where the mistake is, if the parser says so. */
    private static String line(YAMLException yaml) {
        if (!(yaml instanceof MarkedYAMLException marked)) {
            return "";
        }
        // A quote that is never closed is found at the end of the file: the line where it opens helps more.
        var mark = marked instanceof ScannerException && marked.getContextMark() != null
                ? marked.getContextMark()
                : marked.getProblemMark();
        return ", at line " + (mark.getLine() + 1);
    }
}
