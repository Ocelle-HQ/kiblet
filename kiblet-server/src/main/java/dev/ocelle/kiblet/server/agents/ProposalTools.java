// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static java.util.stream.Collectors.toSet;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Limit;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnProposal;
import dev.ocelle.kiblet.core.OwnProposals;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProposalState;
import dev.ocelle.kiblet.core.Proposed;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.server.agents.Tools.Argument;
import dev.ocelle.kiblet.server.agents.Tools.NotDone;
import dev.ocelle.kiblet.server.agents.Tools.Tool;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** The tools to propose a rule and to see what became of the proposals. None of them approves anything. */
final class ProposalTools {

    private static final String LIST_TOOL = "get_proposals";
    /** Said with every repeat, whether or not a list would have something. */
    private static final String NOTHING_STORED = "Nothing of what you sent was stored. The list of rules that may look "
            + "alike comes only with the first answer, when a proposal is stored.";
    private static final String ONLY_A_PERSON = " If Kiblet refuses that, only a person can change it.";
    private static final int CHARS_SHOWN = 100;
    private static final String REPORT = "report";
    /** No entry has it, so it is refused as a made-up one is, and takes as long. */
    private static final UUID NO_IDENTIFIER = new UUID(0, 0);
    /** Words find an opposite too, so no text here may say that two rules are equal. */
    private static final String ALIKE = "\n\nThese rules and proposals may look alike. They were found by words alone, "
            + "so one can also say the opposite. This list changes nothing about your proposal. Only the first "
            + CHARS_SHOWN + " characters of each are here; get_rules gives the approved ones whole. If one seems to "
            + "say the same or the opposite, tell the person you work for.\n" + Quoted.FROM_PROPOSALS + "\n";

    private static final List<Argument> PROPOSAL = List.of(
            Argument.text("text", "The rule.").required(),
            Argument.text("reason", "Why it is needed.").required(),
            Argument.text("source", "Where it comes from, for a report its link."),
            Argument.text(REPORT, "The identifier of the report that this rule comes from, if any."),
            Argument.oneOf("priority", Stream.of(Priority.values()).map(Priority::name).toList(), "P0 without one."),
            Argument.list("kinds", "Kinds of work it is for, from those of get_rules."),
            Argument.list("paths", "Files it is for, as patterns such as src/**."),
            Argument.flag("for_all_projects", "For all projects, not only this one."),
            Argument.text("new_version_of", "The identifier of a rule, to propose a new version of it."),
            Argument.list("replaces", "Identifiers of versions that it replaces."),
            Argument.list("contradicts", "Identifiers of rules that it contradicts."),
            Argument.list("search_words", "About ten words in Dutch and ten in English by which people may look for "
                    + "it, also ones not in the text."));

    static final Tool GET_PROPOSALS = new Tool(LIST_TOOL,
            "See what became of the rules proposed for this project. No need to check back while you work.",
            List.of(Argument.text("more", "The value from the last answer, for the next part.")),
            false, ProposalTools::proposals);

    private ProposalTools() {}

    static Tool proposeRule(Limit limit) {
        return new Tool("propose_rule",
                "Propose a rule, for example from a decision record. A person must approve it before it counts; do "
                        + "not wait for that. Sending the same proposal again is safe. A new version is the whole "
                        + "rule: what you leave out is gone. The priority is only an order: P0 comes before P2, "
                        + "and both must be followed.",
                PROPOSAL, true, (desk, sent) -> propose(desk, sent, limit));
    }

    private static String propose(ProjectDesk desk, Map<String, Object> sent, Limit limit) {
        try {
            var content = content(desk, sent);
            var searchWords = Tools.list(sent, "search_words");
            var report = Optional.ofNullable((String) sent.get(REPORT))
                    .map(id -> new EntryId(Tools.identifier(id).orElse(NO_IDENTIFIER)));
            if (sent.get("new_version_of") instanceof String id) {
                var rule = new RuleId(identifier(id));
                return answer(desk.proposeVersion(rule, content, searchWords, limit, report), true);
            }
            return answer(desk.proposeRule(content, searchWords, limit, report), false);
        } catch (Refused refused) {
            // Before the words of the core, which can end with quoted lines.
            throw new NotDone("Nothing was stored. " + Words.of(refused.reason()));
        }
    }

    private static Content content(ProjectDesk desk, Map<String, Object> sent) {
        var links = new ArrayList<Link>();
        if (sent.get("source") instanceof String source) {
            links.add(new Link.ComesFrom(source));
        }
        Tools.list(sent, "replaces")
                .forEach(id -> links.add(new Link.Replaces(new VersionId(identifier(id)), Optional.empty())));
        Tools.list(sent, "contradicts")
                .forEach(id -> links.add(new Link.Contradicts(new RuleId(identifier(id)))));
        var project = desk.project();
        var reach = Boolean.TRUE.equals(sent.get("for_all_projects"))
                ? new Reach.AllProjects() : new Reach.OneProject(project.id());
        var priority = sent.get("priority") instanceof String name ? Priority.valueOf(name) : null;
        return new Content((String) sent.get("text"), (String) sent.get("reason"), priority, reach,
                kinds(Tools.list(sent, "kinds"), project.kinds()), Set.copyOf(Tools.list(sent, "paths")), links);
    }

    /** A kind in a wrong form is one that the project does not have. */
    private static Set<WorkKind> kinds(List<String> sent, Set<WorkKind> ofProject) {
        try {
            return sent.stream().map(WorkKind::new).collect(toSet());
        } catch (IllegalArgumentException _) {
            throw new Refused(new Reason.UnknownKinds(ofProject));
        }
    }

    private static UUID identifier(String sent) {
        return Tools.identifier(sent).orElseThrow(() -> new NotDone("Nothing was stored. One of the identifiers is "
                + "not one. Take identifiers of rules and versions from an answer of Kiblet."));
    }

    private static String answer(Proposed proposed, boolean isNewVersion) {
        var alike = proposed.alike().stream().map(ProposalTools::beginning).toList();
        return answer(proposed.own(), isNewVersion) + (alike.isEmpty() ? "" : ALIKE + String.join("\n", alike));
    }

    private static String answer(OwnProposal own, boolean isNewVersion) {
        var named = "rule " + own.rule().value() + " version " + own.number() + " (" + own.version().value()
                + "), priority " + own.content().priority();
        if (own.stored()) {
            return "Proposed as " + named + ". It waits for a person and does not count yet. You need not check back."
                    + (isNewVersion ? " If an earlier proposal of this project for this rule still waited, this one "
                            + "takes its place." : "");
        }
        var repeat = NOTHING_STORED + (isNewVersion ? "" : " To change only the reason, the priority or the links, "
                + "propose a new version of this rule." + ONLY_A_PERSON);
        var already = "This was proposed already, as " + named + ". ";
        return switch (own.state()) {
            case WAITING -> already + "It waits for a person and does not count yet. You need not check back. "
                    + repeat;
            case REJECTED -> already + "A person said no. Do not propose it again unless something is new. " + repeat;
            case ENDED -> already + "It has ended: it no longer waits, and this project does not get it. " + repeat
                    + (isNewVersion ? " If it should count again, say in the reason why." + ONLY_A_PERSON : "");
            // The project gets it, so a person approved it, and it is shown as a rule.
            case APPROVED -> "This is a rule that this project gets already. Follow it. " + repeat + "\n"
                    + RuleText.shown(new GivenRule(own.rule(), own.version(), own.number(), own.content()));
        };
    }

    private static String proposals(ProjectDesk desk, Map<String, Object> sent) {
        return list(desk.proposals(), (String) sent.get("more"));
    }

    static String list(OwnProposals list, String more) {
        var proposals = list.newest();
        if (proposals.isEmpty()) {
            return "Nothing was proposed for this project.";
        }
        // No number if some are left out: it would look like the number of all.
        var head = (list.someLeftOut()
                ? "Rules were proposed for this project, and not all are here: older rejected and ended ones are not "
                        + "listed. Of each rule here, this is the newest proposal.\n"
                : (proposals.size() == 1 ? "1 rule was" : proposals.size() + " rules were")
                        + " proposed for this project. Of each, the newest proposal is here.\n")
                + Quoted.FROM_PROPOSALS;
        return Parts.of(LIST_TOOL, head, proposals.stream().map(ProposalTools::listed).toList(), more);
    }

    private static String listed(OwnProposal own) {
        var lines = new ArrayList<>(List.of(beginning(own)));
        for (var link : own.content().links()) {
            if (link instanceof Link.ComesFrom(var source)) {
                lines.add(Quoted.named("Source:", source));
            }
        }
        return String.join("\n", lines);
    }

    /** Also of an approved rule: only its beginning is here, and half a rule can say the opposite of the whole one. */
    private static String beginning(OwnProposal own) {
        var content = own.content();
        return Quoted.named("\nRule " + own.rule().value() + " version " + own.number() + " (" + own.version().value()
                + "), priority " + content.priority() + ": " + words(own.state()) + ".",
                Words.cut(content.text(), CHARS_SHOWN));
    }

    private static String words(ProposalState state) {
        return switch (state) {
            case WAITING -> "waiting";
            case APPROVED -> "approved";
            case REJECTED -> "rejected";
            case ENDED -> "ended";
        };
    }
}
