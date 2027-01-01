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
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** The sentences for what is refused or fails, and the form of text that is not a rule. */
final class Words {

    static final String TOO_LONG = "The call is too long. Nothing was done. Rules that you have still count. Send "
            + "less text. For get_rules leave out files: then no rule is left out because of a file.";
    static final String BUSY = "Kiblet is busy with other calls of this project. Nothing was done, and no rules were "
            + "given. Rules that you have still count. Try again in a minute, with fewer calls at once.";
    /** Before what is wrong, for the tools that store a drift report or a request. */
    static final String NOT_CHECKED = "Nothing was stored or checked. Until Kiblet answers, the rule counts. ";
    /** Before what is wrong, for {@code get_exceptions}. */
    static final String NOTHING_ALLOWED = "Kiblet could not do this. Nothing shows that anything is allowed: the rule "
            + "counts. ";
    private static final String NOT_CONFIRMED = "Kiblet could not confirm this. Until Kiblet answers, the rule counts. "
            + "Send the same again later: it is not stored twice.";
    private static final String NOTHING_STORED = "Kiblet could not do this. Nothing was stored. Try again later.";
    private static final String OUTCOME_UNKNOWN = "Kiblet could not confirm this. Send the same proposal again later: "
            + "it will not be stored twice.";
    private static final String DONE_UNKNOWN = "Kiblet could not confirm this. Call record_done again later with the "
            + "same values: that is safe.";
    private static final String FAILED = "Kiblet could not do this.";
    /** For every failure of get_rules: it stores nothing, and an agent must not take it for "no rule applies". */
    private static final String NO_RULES = "Kiblet could not do this. No rules were given. Try again in a minute. "
            + "If it fails again, tell a person, and do not work without the rules.";

    private static final String ONLY_A_PERSON = " Only a person can change that.";
    private static final int LONGEST_SHOWN = 200;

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
            case Reason.TooMuchNotApproved(var limit) -> "This project has too many proposals that wait. "
                    + "With this one they would have more than " + limit + " characters. Trying again does not help. "
                    + "Tell a person to look at them: an answer makes room, a yes or a no. If a report is not "
                    + "finished, do not mark it as done.";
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
            case Reason.TooManyVersions _ -> "Kiblet takes no more versions of this rule from an agent. Only the owner "
                    + "can add one. Tell a person which rule it is, and what should change.";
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
            case Reason.VersionExists _ -> "There is a version with this identifier already." + ONLY_A_PERSON;
            case Reason.NeedsSeparateYes _ -> "This needs a yes of its own for public projects." + ONLY_A_PERSON;
            case Reason.UnknownExceptionRequest _ -> "This project has no such request. Nothing shows that anything is "
                    + "allowed.";
            case Reason.ExceptionAnswered _ -> "A person has answered this request already." + ONLY_A_PERSON;
            case Reason.ExceptionEnded _ -> "This request has ended. The rule counts.";
            case Reason.ExceptionNotApproved _ -> "This request is not approved. The rule counts.";
            case Reason.TooManyWaiting(var limit) -> "Nothing was stored. This project has " + limit + " requests that "
                    + "wait, and there can be no more. There is room when a person answers one. Follow the rule and "
                    + "tell your person.";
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
            case SEARCH_WORDS -> "the search words";
            case PROJECT_NAME, IDENTITY_NAME -> "the name";
            case WORK -> "the work";
            case PLACE -> "the place";
            case WRONG -> "what is wrong";
            case SIDE_EFFECTS -> "the side effects";
            case REFUTATION -> "the refutation";
        };
    }

    /** @param outcomeUnknown whether nobody can tell if the store has changed */
    static String storeFailed(String tool, boolean outcomeUnknown) {
        return switch (tool) {
            case RuleTools.NAME, ExceptionTools.LIST -> failed(tool);
            case ExceptionTools.REPORT, ExceptionTools.ASK -> outcomeUnknown ? failed(tool)
                    : NOT_CHECKED + "Sending the same again is safe.";
            case "record_done" -> outcomeUnknown ? DONE_UNKNOWN : NOTHING_STORED;
            default -> outcomeUnknown ? OUTCOME_UNKNOWN : NOTHING_STORED;
        };
    }

    static String failed(String tool) {
        return switch (tool) {
            case RuleTools.NAME -> NO_RULES;
            case ExceptionTools.LIST -> NOTHING_ALLOWED + "Try again in a minute.";
            case ExceptionTools.REPORT, ExceptionTools.ASK -> NOT_CONFIRMED;
            default -> FAILED;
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
        return Stream.of(visible(text).split("\n", -1)).map(line -> "> " + line).collect(joining("\n"));
    }

    /**
     * The text with each character that the core refuses in a proposal written as its code. Of the invisible ones
     * that it accepts, that is every one after the second without a visible character between them, also over line
     * ends. So a value is given here as a whole, not line by line. The CR of a CRLF is left out.
     */
    static String visible(String text) {
        var shown = new StringBuilder();
        var known = new HashMap<Integer, Kind>();
        var hidden = 0;
        var codePoints = text.codePoints().toArray();
        for (var index = 0; index < codePoints.length; index++) {
            var codePoint = codePoints[index];
            if (codePoint == '\r' && index + 1 < codePoints.length && codePoints[index + 1] == '\n') {
                continue;
            }
            var kind = known.computeIfAbsent(codePoint, Words::kindOf);
            if (kind == Kind.SEEN) {
                hidden = 0;
            } else if (kind == Kind.JOINER) {
                hidden++;
            }
            if (kind == Kind.REFUSED || kind == Kind.JOINER && hidden > 2) {
                shown.append(code(codePoint));
            } else {
                shown.appendCodePoint(codePoint);
            }
        }
        return shown.toString();
    }

    /** What the core does with a character. The joiners and selectors are invisible and accepted. */
    private enum Kind { REFUSED, JOINER, BLANK, SEEN }

    private static Kind kindOf(int codePoint) {
        // Nothing to ask about: these are most of a text.
        if (codePoint > ' ' && codePoint < 0x7F) {
            return Kind.SEEN;
        }
        var character = Character.toString(codePoint);
        if (isRefused(character + "x")) {
            return Kind.REFUSED;
        }
        if (codePoint == 0x200C || codePoint == 0x200D || codePoint == 0xFE0E || codePoint == 0xFE0F) {
            return Kind.JOINER;
        }
        // A third joiner is refused only if this character does not end the row of the first two.
        return isRefused("\u200d\u200d" + character + "\u200dx") ? Kind.BLANK : Kind.SEEN;
    }

    private static boolean isRefused(String text) {
        try {
            TextRules.check(new Content(text, "x", null, new Reach.AllProjects(), Set.of(), Set.of(), List.of()));
            return false;
        } catch (Refused refused) {
            if (refused.reason() instanceof Reason.BadCharacter) {
                return true;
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
