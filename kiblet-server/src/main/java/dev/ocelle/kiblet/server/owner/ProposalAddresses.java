// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Look;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner sees what waits for an answer. */
@RestController
class ProposalAddresses {

    // The query is read as text: Spring would take 1 or "yes" for true.
    @GetMapping(path = "/owner/proposals", produces = MediaType.APPLICATION_JSON_VALUE)
    Page<VersionBody> proposals(OwnerDesk desk, @RequestParam(required = false) String project,
            @RequestParam(required = false) String allProjects, @RequestParam(required = false) String source,
            @RequestParam(required = false) String proposedBy, @RequestParam(required = false) String after,
            @RequestParam(required = false) String limit) {
        var wanted = reach(project, allProjects);
        Predicate<Look.Named> isListed = named -> wanted.test(named.version().content())
                && (source == null || beginsWith(named.version().content(), source))
                && (proposedBy == null
                        || named.version().proposer().equals(new Identity(proposedBy, Identity.Kind.AGENT)));
        var list = VersionBody.list("proposals", project, String.valueOf(isTrue(allProjects)), source, proposedBy);
        return VersionBody.shown(desk, Page.cut(list, (last, most) -> waiting(desk, isListed, last, most),
                VersionBody::byPriority, VersionBody::characters, after, limit));
    }

    /** Only so many are held: all that wait can be more than the memory takes. */
    private static List<Look.Named> waiting(OwnerDesk desk, Predicate<Look.Named> isListed,
            Optional<Page.Place> last, int most) {
        return desk.waitingProposals(rule -> isListed.test(VersionBody.only(rule)) && last.stream()
                        .allMatch(place -> Page.Place.ORDER.compare(place(rule), place) > 0),
                Comparator.comparing(ProposalAddresses::place, Page.Place.ORDER), most).stream()
                .map(VersionBody::only).toList();
    }

    private static Page.Place place(Rule rule) {
        return VersionBody.byPriority(VersionBody.only(rule));
    }

    /** The filter for where a rule applies, as it was sent. */
    static Predicate<Content> reach(String project, String allProjects) {
        var onlyForAll = isTrue(allProjects);
        if (project != null && onlyForAll) {
            throw Problem.badRequest();
        }
        return content -> switch (content.reach()) {
            case Reach.OneProject one -> !onlyForAll && (project == null || one.project().value().equals(project));
            case Reach.AllProjects _ -> project == null;
        };
    }

    /** A query that is true or false, and false if it is left out. */
    static boolean isTrue(String sent) {
        if (sent == null || "false".equals(sent)) {
            return false;
        }
        if ("true".equals(sent)) {
            return true;
        }
        throw Problem.badRequest();
    }

    private static boolean beginsWith(Content content, String beginning) {
        return content.links().stream()
                .anyMatch(link -> link instanceof Link.ComesFrom from && from.text().startsWith(beginning));
    }
}
