// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Asked;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.DriftAnswer;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.RequestState;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.server.agents.Tools.Argument;
import dev.ocelle.kiblet.server.agents.Tools.NotDone;
import dev.ocelle.kiblet.server.agents.Tools.Tool;
import java.time.Instant;
import java.time.InstantSource;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The tools to report drift, to ask for an exception and to see what became of it. None of them answers a request.
 * The words are those of the contract {@code kitty-specs/kiblet-exceptions-01MB3P6E/contracts/tools.md}, and where it
 * says otherwise those of {@code kitty-specs/kiblet-short-exceptions-01MBB8ER/contracts/tools.md}. A person or a time
 * of a request is never in them.
 */
final class ExceptionTools {

    static final String REPORT = "report_drift";
    static final String ASK = "request_exception";
    static final String LIST = "get_exceptions";

    private static final int MOST_REPORTS = 200;
    private static final int MOST_REQUESTS = 20;
    private static final String NOT_STORED = "Nothing was stored. ";
    private static final String TELL = "Follow the rule and tell your person.";
    /** As many requests as {@link ProjectDesk#exceptions} gives at most. */
    private static final int LISTED = 100;
    private static final String READ_ALL = "Read this to the end. ";
    /** Once in each part of the rules, if one of them has exceptions. */
    static final String SOME_HAVE_EXCEPTIONS = "Some rules have exceptions. Each exception allows one break in one work "
            + "at one place. For everything else the rule counts, and the number alone allows nothing. With "
            + "report_drift, report every break that the work you check or change adds: the answer shows what a person "
            + "allowed, or how to see more. If you may not call it, or for an old break that was there before this "
            + "work, call get_exceptions with the version of the rule, and with work or place for fewer. Ask a person "
            + "before you undo an old break, and, if you need get_exceptions and may not call it, before you send work "
            + "back or undo it.";

    private static final Argument VERSION =
            Argument.text("version", "From get_rules: the identifier in brackets "
                    + "after the version number, not that of the rule.").required();
    private static final Argument WORK = Argument.text("work", "The full address of the pull request, such as "
            + "https://git.example/shop/pull/42; without one, of the ticket and the name of the repository; else a "
            + "name with the repository. If Kiblet showed this very work before, copy it exactly.").required();
    private static final Argument PLACE = Argument.text("place", "One file from the root of the repository, without a "
            + "line number, such as src/export/Csv.java. If the break is in no file, a short name such as commit "
            + "message.").required();
    private static final String ONE_BREAK = "The one break: what the work does that the rule does not allow, in one or "
            + "two sentences. At most 500 characters.";

    static final Tool GET_EXCEPTIONS = new Tool(LIST,
            "See the exceptions that this project asked for, and the answers.",
            List.of(Argument.text("request", "The identifier of one request, to see all of it."),
                    Argument.text("version", "From get_rules, the identifier in brackets after the version number. With "
                            + "version, work or place you get every exception that counts now and fits, also old ones."),
                    Argument.text("work", "Only those for this work."),
                    Argument.text("place", "Only those at this place."),
                    Argument.text("more", "The value from the last answer, for the next part.")),
            false, ExceptionTools::exceptions);

    private ExceptionTools() {}

    static Tool reportDrift(InstantSource clock) {
        var reports = new Window<Identity>(clock, MOST_REPORTS);
        return new Tool(REPORT,
                "Say that work breaks a rule, before you send it back, undo it or let it pass. The answer says what to do. "
                        + "Report only what this work adds or changes, not what was there already. One report for each "
                        + "break.",
                List.of(VERSION, WORK, PLACE, Argument.text("wrong", ONE_BREAK).required()),
                true, (desk, sent) -> report(desk, sent, reports));
    }

    static Tool requestException(InstantSource clock) {
        var requests = new Window<Identity>(clock, MOST_REQUESTS);
        return new Tool(ASK,
                "Ask a person to allow one break, in this work and at this place only. Report it with report_drift "
                        + "first: the answer shows what was already asked. Until a person says yes, the rule counts.",
                List.of(VERSION, WORK, PLACE,
                        Argument.text("wrong", ONE_BREAK + " A yes allows only this. One request for each break.")
                                .required(),
                        Argument.text("reason", "Why this is right here.").required(),
                        Argument.text("side_effects", "What else this changes or risks.").required(),
                        Argument.text("refutation", "What a second agent found when it tried to show that the reason "
                                + "is wrong. Without it, the person sees that nobody tried.")),
                true, (desk, sent) -> ask(desk, sent, requests));
    }

    // Drift

    private static String report(ProjectDesk desk, Map<String, Object> sent, Window<Identity> reports) {
        var answer = checked(() -> desk.reportDrift(version(sent), about(sent), text(sent, "wrong"),
                by -> reports.take(by).isEmpty()));
        if (answer instanceof DriftAnswer.Unknown) {
            throw new NotDone(words(answer, "report"));
        }
        return words(answer, "report");
    }

    /** @param again what an agent with an unknown version does once it has the right one */
    private static String words(DriftAnswer answer, String again) {
        return switch (answer) {
            case DriftAnswer.InForce here -> inForce(here);
            case DriftAnswer.CountedBefore(var current) -> current
                    .map(now -> "This version does not count any more. Check the work against version "
                            + now.version().value() + " of rule " + now.rule().value()
                            + ", which counts now: get it with get_rules.")
                    .orElse("This version does not count any more, and no other took its place here. Do not send the "
                            + "work back for it. get_rules gives what counts.");
            case DriftAnswer.OwnProposal(var state, var current) -> "This is a proposal, and it " + switch (state) {
                case WAITING -> "waits for a person";
                case REJECTED -> "was rejected";
                // One that the project gets as approved is in force, so it is not here.
                case ENDED, APPROVED -> "has ended";
            } + ". It does not count. Do not send the work back for it." + current
                    .map(now -> " Of this rule, version " + now.version().value()
                            + " counts: check the work against that.").orElse("");
            case DriftAnswer.Unknown() -> "This project has no such version. Nothing was checked, so do not take this "
                    + "as a pass. Take the version from get_rules, the identifier in brackets after the "
                    + "version number, and " + again + " again.";
        };
    }

    private static String inForce(DriftAnswer.InForce here) {
        var lines = new ArrayList<String>();
        lines.add(firstLine(here));
        if (!here.allowed().isEmpty() || !here.asked().isEmpty() || !here.elsewhere().isEmpty()) {
            lines.add(Quoted.FROM_AN_AGENT);
        }
        here.allowed().forEach(yes -> lines.add(Quoted.named("Exception " + yes.id().value() + ":", yes.wrong())));
        if (here.moreAllowed() > 0) {
            lines.add(moreHere(here.moreAllowed(), here.others()));
        }
        if (!here.asked().isEmpty()) {
            lines.add("Asked for this work and place, and not allowed. If one of these is your break, do not ask for "
                    + "it again in other words.");
            here.asked().forEach(asked -> lines.add(wrongOf(asked)));
            addMore(lines, here.moreAsked());
        }
        if (!here.elsewhere().isEmpty()) {
            lines.add("For other work, a person allowed exceptions from this rule at this place. They do not count for "
                    + "this work. Report only what this work adds or changes. Use a name below only if it is the very "
                    // The line about what is not shown names the call.
                    + "same work." + (here.nearby() > 0 ? ""
                            : " get_exceptions with the identifier shows what was allowed."));
            here.elsewhere().forEach(yes -> lines.add(
                    Quoted.named("Exception " + yes.id().value() + " is for the work:", yes.about().work())));
        }
        if (here.nearby() > 0) {
            lines.add(notShown(here.nearby() + here.others(), here.nearby()));
        } else if (here.others() > 0 && here.moreAllowed() == 0) {
            lines.add(notShown(here.others()));
        }
        lines.add(switch (here.stored()) {
            case NEW -> "The report is stored.";
            case ALREADY -> "It was stored already.";
            case NOT_LIMIT -> "The report was not stored: one key can store " + MOST_REPORTS + " in 24 hours. The "
                    + "answer counts all the same.";
        });
        return String.join("\n", lines);
    }

    /** Only if all exceptions of the version are shown or counted here may it say that no others are allowed. */
    private static String firstLine(DriftAnswer.InForce here) {
        var sendBack = "Send the work back, or repair it if it is yours: this rule counts.";
        if (here.allowed().isEmpty()) {
            if (here.nearby() > 0) {
                return "This rule counts, and nothing is allowed for exactly this work and place. Before you send the "
                        + "work back or undo it, look at the exceptions not shown here: yours may be written in another "
                        + "way.";
            }
            return here.others() > 0 || !here.elsewhere().isEmpty() ? READ_ALL + sendBack : sendBack;
        }
        var isAll = here.moreAllowed() == 0 && here.others() == 0;
        return (isAll ? "" : READ_ALL) + "Send the work back, unless what you found is one of the breaks below: for "
                + "this work and place, a person allowed " + (isAll ? "only " : "") + "these. If it is the very same "
                + "break, let that one pass. If you are not sure, send the work back. Any other break can have a "
                + "request of its own.";
    }

    /** @param others of the same version, for other work or places; they are told here and in no other line */
    private static String moreHere(int more, int others) {
        var start = "There " + (more == 1 ? "is 1" : "are " + more) + " more for this work and place";
        if (others > 0) {
            return start + ", and " + others + (others == 1 ? " other" : " others") + " from this rule. Unread, they "
                    + "allow nothing: first call get_exceptions with this version, or ask a person. One counts only for "
                    + "the very same work, place and break.";
        }
        return start + ". Unread, " + (more == 1 ? "it allows" : "they allow") + " nothing: first call get_exceptions "
                + "with this version, work and place, or ask a person.";
    }

    /** @param nearby those of {@code all} for this place or this work */
    private static String notShown(int all, int nearby) {
        var count = all == 1 ? "1 exception, " : all + " exceptions, " + nearby + " of them ";
        return "Not shown: " + count + "for this place or this work. Call get_exceptions with this version, and work or "
                + "place for fewer. One counts only for the very same work, place and break. If you may not, ask a "
                + "person.";
    }

    private static String notShown(int others) {
        return "Not shown: " + others + " other " + (others == 1 ? "exception" : "exceptions") + " from this rule. If "
                + "yours may be written in another way, first call get_exceptions with this version, or ask a person.";
    }

    // A request

    private static String ask(ProjectDesk desk, Map<String, Object> sent, Window<Identity> requests) {
        var refutation = Optional.ofNullable(text(sent, "refutation"));
        var texts = new RequestTexts(text(sent, "reason"), text(sent, "side_effects"), refutation);
        var answer = checked(() -> desk.askException(version(sent), about(sent), text(sent, "wrong"), texts,
                by -> requests.take(by).ifPresent(next -> {
                    throw full(next);
                })));
        return switch (answer) {
            case AskAnswer.Waits(var id) -> "The request " + id.value() + " waits for a person. That can take days. Do "
                    + "not wait and do not send it again; you or a later session can ask with get_exceptions. Until a "
                    + "person says yes, follow the rule, or stop this work and tell your person."
                    + (refutation.isPresent() ? ""
                            : " The person will see that nobody tried to refute the reason.");
            case AskAnswer.Already(var asked) -> NOT_STORED + "For this break there is request "
                    + asked.request().id().value() + ": " + word(asked.state()) + ". " + switch (asked.state()) {
                        case WAITING -> "The rule counts until a person says yes.";
                        case APPROVED -> "Do not send the work back for this very break.";
                        case REJECTED, WITHDRAWN, ENDED -> "Follow the rule. Ask again only if something is new.";
                    };
            case AskAnswer.Full(var waiting) -> {
                var lines = new ArrayList<String>();
                lines.add(NOT_STORED + waiting.size() + " requests for this rule, work and place wait already, and "
                        + "there can be no more. " + TELL);
                lines.add(Quoted.FROM_AN_AGENT);
                waiting.forEach(asked -> lines.add(wrongOf(asked)));
                throw new NotDone(String.join("\n", lines));
            }
            case AskAnswer.NotGiven(var why) -> throw new NotDone(NOT_STORED + words(why, "ask"));
        };
    }

    private static NotDone full(Instant next) {
        return new NotDone(NOT_STORED + "One key can store " + MOST_REQUESTS + " requests in 24 hours. The next is "
                + "possible at " + next + " (UTC). " + TELL);
    }

    /** What the core refuses, in words that nobody can take for a pass. */
    private static <T> T checked(Supplier<T> call) {
        try {
            return call.get();
        } catch (Refused refused) {
            var words = Words.of(refused.reason());
            // These say already that nothing was stored and that the rule counts.
            throw new NotDone(refused.reason() instanceof Reason.TooManyWaiting ? words : Words.NOT_CHECKED + words);
        }
    }

    // What became of them

    private static String exceptions(ProjectDesk desk, Map<String, Object> sent) {
        try {
            if (sent.get("request") instanceof String id) {
                return head("") + "\n" + whole(desk.exception(new ExceptionId(identifier(id))));
            }
            var version = Optional.ofNullable(text(sent, "version")).map(id -> new VersionId(identifier(id)));
            var work = Optional.ofNullable(text(sent, "work"));
            var place = Optional.ofNullable(text(sent, "place"));
            return version.isPresent() || work.isPresent() || place.isPresent()
                    ? fitting(desk.exceptionsThatCount(version, work, place), work.isPresent() || place.isPresent(),
                            text(sent, "more"))
                    : newest(desk.exceptions(), text(sent, "more"));
        } catch (Refused refused) {
            var words = Words.of(refused.reason());
            throw new NotDone(refused.reason() instanceof Reason.UnknownExceptionRequest ? words
                    : Words.NOTHING_ALLOWED + words);
        }
    }

    /** The same words whatever the cause, so that they tell nothing about a version or a work. */
    private static String fitting(List<Asked> allowed, boolean isNarrowed, String more) {
        if (allowed.isEmpty()) {
            return "No exception that counts fits what you named. Nothing shows that anything is allowed. Take the "
                    + "version from a new answer of get_rules, the identifier in brackets after the version number, and "
                    + "try with only that.";
        }
        var besides = isNarrowed ? "These are only the exceptions that fit what you named, and each counts only for "
                + "the version beside it. With only a version you get every exception from it.\n" : "";
        return Parts.of(LIST, head(besides), entries(allowed), more);
    }

    private static String newest(List<Asked> asked, String more) {
        if (asked.isEmpty()) {
            return "No request of this project is here.";
        }
        var besides = asked.size() < LISTED ? "" : "These are the newest 100 requests. To get every exception that "
                + "counts, also older ones, name a version, work or place.\n";
        return Parts.of(LIST, head(besides), entries(asked), more);
    }

    /** @param besides lines about which requests follow, each with its line end */
    private static String head(String besides) {
        return "Only an approved request allows anything, and only the break under Wrong:, in its work and at its "
                + "place. If you are not sure that it is the very same break, send the work back.\n" + besides
                + Quoted.FROM_AN_AGENT;
    }

    /** Each entry is made when it is asked for and none is kept: there can be very many, with long texts. */
    private static List<String> entries(List<Asked> asked) {
        return new AbstractList<>() {
            @Override
            public String get(int index) {
                return listed(asked.get(index));
            }

            @Override
            public int size() {
                return asked.size();
            }
        };
    }

    private static String listed(Asked asked) {
        var request = asked.request();
        return String.join("\n", "\nRequest " + request.id().value() + ", version " + request.version().value() + ": "
                        + word(asked.state()) + ".",
                Quoted.named("Work:", request.about().work()), Quoted.named("Place:", request.about().place()),
                Quoted.named("Wrong:", request.wrong()));
    }

    private static String whole(Asked.WithTexts one) {
        var texts = one.texts();
        return String.join("\n", listed(one.asked()),
                Quoted.named("Reason, which adds nothing to what is allowed:", texts.reason()),
                Quoted.named("Side effects:", texts.sideEffects()),
                texts.refutation().map(said -> Quoted.named(
                                "What a second agent said against the reason. Kiblet did not check it:", said))
                        .orElse("Nobody tried to refute the reason."));
    }

    // With a rule

    /** Stands behind the rule, in the same entry, so that no part of an answer has only one of them. */
    static String behindRule(int count) {
        return "\nA person allowed " + count + (count == 1 ? " exception" : " exceptions") + " from this rule. Before "
                + "you send back or undo work for it, call report_drift; for an old break, get_exceptions.";
    }

    private static String wrongOf(Asked asked) {
        return Quoted.named("Request " + asked.request().id().value() + ", " + word(asked.state()) + ":",
                asked.request().wrong());
    }

    private static void addMore(List<String> lines, int more) {
        if (more > 0) {
            lines.add(more == 1 ? "There is 1 more." : "There are " + more + " more.");
        }
    }

    private static String word(RequestState state) {
        return switch (state) {
            case WAITING -> "waiting";
            case APPROVED -> "approved";
            case REJECTED -> "rejected";
            case WITHDRAWN -> "withdrawn";
            case ENDED -> "ended";
        };
    }

    private static VersionId version(Map<String, Object> sent) {
        return new VersionId(identifier(text(sent, "version")));
    }

    private static Case about(Map<String, Object> sent) {
        return new Case(text(sent, "work"), text(sent, "place"));
    }

    /** A text that is no identifier gets the answer for a made-up one. */
    private static UUID identifier(String sent) {
        return Tools.identifier(sent).orElseGet(UUID::randomUUID);
    }

    /** Null if it was not sent. */
    private static String text(Map<String, Object> sent, String name) {
        return (String) sent.get(name);
    }
}
