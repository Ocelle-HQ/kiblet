// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static java.util.stream.Collectors.joining;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.TextRules;
import dev.ocelle.kiblet.core.WorkKind;
import io.modelcontextprotocol.spec.McpSchema.ErrorCodes;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The sentences for what is refused or fails, and the form of text that is not a rule. */
final class Words {

    static final String TOO_LONG = "The call is too long. Nothing was done. Send less text. For get_rules leave out "
            + "files: then no rule is left out because of a file.";
    static final String NOTHING_STORED = "Kiblet could not do this. Nothing was stored. Try again later.";
    static final String OUTCOME_UNKNOWN = "Kiblet could not confirm this. Send the same proposal again later: it will "
            + "not be stored twice.";
    static final String FAILED = "Kiblet could not do this.";

    private static final String ONLY_A_PERSON = " Only a person can change that.";
    private static final int LONGEST_SHOWN = 200;
    private static final Pattern LINE_END = Pattern.compile("\r?\n");

    private Words() {}

    /** What is wrong and what to do. It names nothing that the agent did not send, except the kinds of its project. */
    static String of(Reason reason) {
        return switch (reason) {
            case Reason.BadCharacter(var field, var position, var codePoint) -> "The character " + code(codePoint)
                    + " at position " + position + " of " + nameOf(field) + " is not allowed, or there are too many "
                    + "invisible characters in a row. Leave it out.";
            case Reason.TooLong(var field, var limit) -> "One text in " + nameOf(field) + " has more than " + limit
                    + " characters. Make it shorter.";
            case Reason.TooMany(var field, var limit) -> "There are more than " + limit + " entries in "
                    + nameOf(field) + ". Send fewer.";
            case Reason.Blank(var field) -> "There is nothing to read in " + nameOf(field) + ". Write something, or "
                    + "leave it out if it is not needed.";
            case Reason.BadPath(var path) -> "One of the paths cannot be used. Write it from the root of the "
                    + "repository, with one / between folders, none at the beginning or the end, and without . or .. "
                    + "as a folder. The lines that begin with > are what you sent:\n"
                    + quoted(cut(path, LONGEST_SHOWN));
            case Reason.ProposalTooLong(var limit) -> "The proposal has more than " + limit + " characters in all. "
                    + "Make it shorter, or propose several rules.";
            case Reason.NotAPerson _ -> "Only a person can do this. Ask one.";
            case Reason.UnknownProject _ -> "Kiblet does not have this project any more. Ask the person who gave you "
                    + "the key.";
            case Reason.ProjectExists _ -> "There is a project with this identifier already. Choose another one.";
            case Reason.UnknownKinds(var kinds) -> kinds.isEmpty()
                    ? "This project has no kinds of work. Leave the kinds out."
                    : "This project does not have all of these kinds. Use only those that it has, or leave the kinds "
                            + "out: " + kinds.stream().map(WorkKind::value).sorted().collect(joining(", ")) + ".";
            case Reason.UnknownRule(var rule) -> "This project has no rule " + rule.value() + ". Take the identifier "
                    + "of a rule from an answer of Kiblet.";
            case Reason.UnknownVersion(var version) -> "This project has no version " + version.value() + ". Take the "
                    + "identifier of a version from an answer of Kiblet.";
            case Reason.ReachNotAllowed _ -> "You can propose a rule only for this project or for all projects, and a "
                    + "new version only for this project.";
            case Reason.NewVersionsFromOwner _ -> "Only a person can write a new version of this rule. Tell a person "
                    + "what should change.";
            case Reason.Unchanged _ -> "The rule, or a proposal for it that waits, says this already. There is "
                    + "nothing to do.";
            case Reason.OwnRule _ -> "A rule cannot replace or contradict itself. Leave this link out.";
            case Reason.NotInForce(var version) -> "Version " + version.value() + " does not count now, so it cannot "
                    + "be replaced. Call get_rules and take a version from its answer, or leave the link out.";
            case Reason.ReachNotCovered(var version) -> "Version " + version.value() + " also applies where the new "
                    + "rule would not, so it cannot be replaced as a whole. Leave the link out and say in the text "
                    + "what is different here.";
            case Reason.NotTheVersionInForce _ -> "This version does not count now. Look at the rule again.";
            case Reason.AlreadyAnswered _ -> "A person has answered this already." + ONLY_A_PERSON;
            case Reason.NotNewest _ -> "There is a newer version of this rule. Look at the rule again.";
            case Reason.RuleWithdrawn _ -> "This rule was withdrawn." + ONLY_A_PERSON;
            case Reason.RuleReplaced _ -> "Another rule replaced this one. Call get_rules again.";
            case Reason.AlreadyAllowed _ -> "This version is allowed in public already. There is nothing to do.";
            case Reason.UnknownReport _ -> "This report is not there. Call waiting_records for the list as it is now.";
            case Reason.UnknownSource _ -> "Kiblet does not have this source. Ask a person.";
            case Reason.UnknownQuestion _ -> "This question is not there. Only a person can answer questions.";
            case Reason.RecordChanged _ -> "The record has changed since. Call waiting_records for the list as it is "
                    + "now.";
            case Reason.QuestionAnswered _ -> "A person has answered this question already. There is nothing to do.";
        };
    }

    private static String nameOf(Reason.Field field) {
        return switch (field) {
            case TEXT -> "the text";
            case REASON -> "the reason";
            case SOURCE -> "the source";
            case PART -> "the part of a version";
            case PATHS -> "the paths";
            case KINDS -> "the kinds";
            case LINKS -> "the source and the links to other rules together";
            case PROJECT_NAME, IDENTITY_NAME -> "the name";
        };
    }

    /** For an error of the library, whose own words can hold details from inside. */
    static String ofError(int code) {
        return switch (code) {
            case ErrorCodes.METHOD_NOT_FOUND -> "Kiblet does not have this method.";
            case ErrorCodes.INVALID_PARAMS -> "Kiblet does not have this tool, or the params are wrong.";
            default -> "Kiblet could not do this. The params may be wrong.";
        };
    }

    /** Text that is not a rule: every line begins with a mark, and no character hides or changes anything. */
    static String quoted(String text) {
        return Stream.of(LINE_END.split(text, -1)).map(line -> "> " + visible(line)).collect(joining("\n"));
    }

    /** One line of at most 9,999 characters, in which each that the core refuses is written as its code. */
    static String visible(String line) {
        var shown = new StringBuilder();
        var rest = line;
        for (var bad = firstRefused(rest); bad.isPresent(); bad = firstRefused(rest)) {
            var index = rest.offsetByCodePoints(0, bad.get().position() - 1);
            var codePoint = bad.get().codePoint();
            shown.append(rest, 0, index).append(code(codePoint));
            rest = rest.substring(index + Character.charCount(codePoint));
        }
        return shown.append(rest).toString();
    }

    private static Optional<Reason.BadCharacter> firstRefused(String line) {
        try {
            // The letter is there because the core also refuses a text in which there is nothing to see.
            TextRules.check(new Content(line + "x", "x", null, new Reach.AllProjects(), Set.of(), Set.of(), List.of()));
            return Optional.empty();
        } catch (Refused refused) {
            if (refused.reason() instanceof Reason.BadCharacter bad) {
                return Optional.of(bad);
            }
            throw refused;
        }
    }

    static String cut(String text, int longest) {
        return text.codePointCount(0, text.length()) <= longest ? text
                : text.substring(0, text.offsetByCodePoints(0, longest));
    }

    private static String code(int codePoint) {
        return "[U+%04X]".formatted(codePoint);
    }
}
