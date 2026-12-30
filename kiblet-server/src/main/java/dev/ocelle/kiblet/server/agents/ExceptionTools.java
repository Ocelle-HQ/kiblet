// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Asked;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.DriftAnswer;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.GivenExceptions;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The tools to report drift, to ask for an exception and to see what became of it. None of them answers a request.
 * The words are those of the contract {@code kitty-specs/kiblet-exceptions-01MB3P6E/contracts/tools.md}. A person or a
 * time of a request is never in them.
 */
final class ExceptionTools {

    static final String REPORT = "report_drift";
    static final String ASK = "request_exception";
    static final String LIST = "get_exceptions";

    private static final int MOST_REPORTS = 200;
    private static final int MOST_REQUESTS = 20;
    /** No version and no request has it, so a text that is no identifier gets the answer for a made-up one. */
    private static final UUID NOTHING = new UUID(0, 0);

    private static final String NOT_STORED = "Nothing was stored. ";
    private static final String TELL = "Follow the rule and tell your person.";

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
                    Argument.text("more", "The value from the last answer, for the next part.")),
            false, ExceptionTools::exceptions);

    private ExceptionTools() {}

    static Tool reportDrift(InstantSource clock) {
        var reports = new Window<Identity>(clock, MOST_REPORTS);
        return new Tool(REPORT,
                "Say that work breaks a rule, before you send it back or let it pass. The answer says what to do. "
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
        if (here.allowed().isEmpty()) {
            lines.add("Send the work back, or repair it if it is yours: this rule counts.");
            if (!here.asked().isEmpty() || !here.elsewhere().isEmpty()) {
                lines.add(Quoted.FROM_AN_AGENT);
            }
        } else {
            lines.add("Send the work back, unless what you found is one of the breaks below: for this work and place, "
                    + "a person allowed only these. If it is the very same break, let that "
                    + "one pass. If you are not sure, send the work back. Any other break can have a request of its own.");
            lines.add(Quoted.FROM_AN_AGENT);
            here.allowed().forEach(yes ->
                    lines.add(Quoted.named("Exception " + yes.id().value() + ":", yes.wrong())));
        }
        if (here.moreAllowed() > 0) {
            lines.add((here.moreAllowed() == 1
                    ? "There is 1 more exception here. Until you have read it with get_exceptions, it allows nothing."
                    : "There are " + here.moreAllowed() + " more exceptions here. Until you have read them with "
                            + "get_exceptions, they allow nothing.")
                    + " Without an identifier it lists the newest 100 requests.");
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
                    + "same work. get_exceptions with the identifier shows what was allowed.");
            here.elsewhere().forEach(yes -> lines.add(
                    Quoted.named("Exception " + yes.id().value() + " is for the work:", yes.about().work())));
            addMore(lines, here.moreElsewhere());
        }
        lines.add(switch (here.stored()) {
            case NEW -> "The report is stored.";
            case ALREADY -> "It was stored already.";
            case NOT_LIMIT -> "The report was not stored: one key can store " + MOST_REPORTS + " in 24 hours. The "
                    + "answer counts all the same.";
        });
        return String.join("\n", lines);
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
                return head() + "\n" + whole(desk.exception(new ExceptionId(identifier(id))));
            }
            var asked = desk.exceptions();
            return asked.isEmpty() ? "No request of this project is here."
                    : Parts.of(LIST, head(), asked.stream().map(ExceptionTools::listed).toList(), text(sent, "more"));
        } catch (Refused refused) {
            var words = Words.of(refused.reason());
            throw new NotDone(refused.reason() instanceof Reason.UnknownExceptionRequest ? words
                    : Words.NOTHING_ALLOWED + words);
        }
    }

    private static String head() {
        return "Only an approved request allows anything, and only the break under Wrong:, in its work and at its "
                + "place. If you are not sure that it is the very same break, send the work back.\n"
                + Quoted.FROM_AN_AGENT;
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
    static String behindRule(GivenExceptions given) {
        var lines = new ArrayList<String>();
        var count = given.newest10().size() + given.others();
        lines.add("\nA person allowed " + (count == 1 ? "1 exception from this rule. It"
                : count + " exceptions from this rule. Each") + " covers only the one break that its request "
                + "describes, not the whole work or place. For everything else the rule counts. Report every break "
                + "that you find, also at a work and place below: the answer shows what each exception covers.");
        lines.add(Quoted.FROM_AN_AGENT);
        given.newest10().forEach(yes -> {
            lines.add(Quoted.named("Exception " + yes.id().value() + ", work:", yes.about().work()));
            lines.add(Quoted.named("Place:", yes.about().place()));
        });
        addMore(lines, given.others());
        return String.join("\n", lines);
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

    private static UUID identifier(String sent) {
        return Tools.identifier(sent).orElse(NOTHING);
    }

    /** Null if it was not sent. */
    private static String text(Map<String, Object> sent, String name) {
        return (String) sent.get(name);
    }
}
