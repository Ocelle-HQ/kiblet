// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static java.util.stream.Collectors.joining;

import dev.ocelle.kiblet.core.Applying;
import dev.ocelle.kiblet.core.Applying.NotNamed;
import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Work;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.server.agents.Tools.Argument;
import dev.ocelle.kiblet.server.agents.Tools.Tool;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** The tool for the rules that apply. */
final class RuleTools {

    static final String NAME = "get_rules";

    static final Tool GET_RULES = new Tool(NAME,
            "Get the rules that a person approved for this project. Call it before you start work, and again when you "
                    + "know which files you will touch. If the answer is not complete, get all parts.",
            List.of(Argument.list("kinds", "Kinds of work that you will do. Every answer names those of this project. "
                            + "Leave it out if you are not sure."),
                    Argument.list("files", "Files that you will read or change, from the root of the repository, "
                            + "without line numbers. One file in each entry. End a folder with /. At most 200."),
                    Argument.text("more", "The value from the last answer, for the next part. Send the same kinds and "
                            + "files with it.")),
            false, RuleTools::rules);

    private RuleTools() {}

    private static String rules(ProjectDesk desk, Map<String, Object> sent) {
        var work = new Work(Tools.list(sent, "kinds"), Tools.list(sent, "files"));
        var applying = desk.rulesFor(work);
        var count = applying.rules().size();
        var head = Stream.of(
                Stream.of(switch (count) {
                    case 0 -> "No approved rule applies.";
                    case 1 -> "1 approved rule applies. Follow it.";
                    default -> count + " approved rules apply. Follow them.";
                }),
                used(work, applying).map(used -> "This is for the " + used
                        + " that you named. Ask again for others."),
                Stream.of("Kinds of work here: "
                        + (applying.kinds().isEmpty() ? "none" : sorted(applying.kinds())) + "."),
                applying.kindsNotNamed().stream().map(RuleTools::kindsNotUsed),
                applying.filesNotNamed().stream().map(RuleTools::filesNotUsed))
                .flatMap(lines -> lines).collect(joining("\n"));
        return Parts.of(NAME, head, applying.rules().stream().map(rule -> shown(rule)
                        + Optional.ofNullable(applying.exceptions().get(rule.version()))
                                .map(ExceptionTools::behindRule).orElse("")).toList(),
                (String) sent.get("more"));
    }

    /** Said also when no rule applies, so that it says nothing about rules that are left out. */
    private static Stream<String> used(Work work, Applying applying) {
        var kinds = Stream.of("kinds").filter(_ -> !work.kinds().isEmpty() && applying.kindsNotNamed().isEmpty());
        var files = Stream.of("files").filter(_ -> !work.files().isEmpty() && applying.filesNotNamed().isEmpty());
        return Stream.concat(kinds, files).reduce((one, other) -> one + " and " + other).stream();
    }

    private static String kindsNotUsed(NotNamed why) {
        return "Your kinds were not used, so no rule is left out because of its kinds. " + switch (why) {
            case NotNamed.TooMany(var limit) -> "You sent more than " + limit + ".";
            case NotNamed.Unusable(var first, var count) -> count + " of them " + (count == 1 ? "is" : "are")
                    + " not in the list above. " + asSent(first, count);
        };
    }

    private static String filesNotUsed(NotNamed why) {
        return "Your files were not used, so no rule is left out because of its paths. " + switch (why) {
            case NotNamed.TooMany(var limit) -> "You sent more than " + limit + ".";
            case NotNamed.Unusable(var first, var count) -> "Kiblet cannot use " + count + " of them. Write one file "
                    + "in each entry, from the root of the repository, with / between folders and without a line "
                    + "number or an anchor, such as src/app/Main.java. It cannot have \\, *, ?, {, |, :, <, >, .., "
                    + "... or invisible characters, no quotes or brackets around it and no @ or ~ before it, and at "
                    + "most 50 parts and 1000 characters. Nor can it have white space, a line end, a comma "
                    + "or a semicolon: Kiblet cannot tell such an entry from several files, so no rule is missing "
                    + "because of it. " + asSent(first, count);
        };
    }

    private static String asSent(List<String> first, int count) {
        return "The lines that begin with > are what you sent, not rules"
                + (count > first.size() ? "; the first " + first.size() : "") + ":\n"
                + first.stream().map(Words::quoted).collect(joining("\n"));
    }

    /** As a rule to follow, so only for one that the project gets. Begins with an empty line. */
    static String shown(GivenRule rule) {
        var content = rule.content();
        return Stream.of(
                Stream.of("\n" + content.priority() + " rule " + rule.rule().value() + ", version " + rule.number()
                        + " (" + rule.version().value() + ")", "Rule: " + Values.indented(content.text()),
                        "Why: " + Values.indented(content.reason())),
                Stream.of("For all projects.").filter(_ -> content.reach() instanceof Reach.AllProjects),
                Stream.of("For kinds: " + sorted(content.kinds())).filter(_ -> !content.kinds().isEmpty()),
                Stream.of("For paths: " + Values.indented(content.paths().stream().sorted().collect(joining(", "))))
                        .filter(_ -> !content.paths().isEmpty()),
                links(content.links(), Link.ComesFrom.class).map(link -> "Source: " + Values.indented(link.text())),
                links(content.links(), Link.Replaces.class).map(link -> link.part()
                        .map(part -> "Replaces a part of version " + link.version().value() + ": "
                                + Values.indented(part))
                        .orElseGet(() -> "Replaces version " + link.version().value())),
                links(content.links(), Link.Contradicts.class).map(link -> "Contradicts rule " + link.rule().value()))
                .flatMap(lines -> lines).collect(joining("\n"));
    }

    private static <T extends Link> Stream<T> links(List<Link> links, Class<T> kind) {
        return links.stream().filter(kind::isInstance).map(kind::cast);
    }

    private static String sorted(Collection<WorkKind> kinds) {
        return kinds.stream().map(WorkKind::value).sorted().collect(joining(", "));
    }
}
