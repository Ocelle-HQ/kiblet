// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Two projects with their agents and the owner, the tools and a store in memory. */
final class ShopWithAgents {

    static final ProjectId SHOP = new ProjectId("shop");
    static final Reach IN_SHOP = new Reach.OneProject(SHOP);
    static final ProjectId OTHER = new ProjectId("other");
    static final String WORK = "https://git.example/shop/pull/42";
    static final String PLACE = "src/export/Csv.java";

    final OwnerDesk owner;
    /** Of an agent of the shop. */
    final ProjectDesk desk;
    /** Of the shop too, with another key. */
    final ProjectDesk colleague;
    final ProjectDesk other;
    final List<Tools.Tool> tools;
    Instant now = Instant.parse("2030-01-01T10:00:00.250Z");
    private int lastId;

    ShopWithAgents() {
        var kiblet = new Kiblet(new MemoryStore(), () -> now, () -> new UUID(7, ++lastId));
        tools = Tools.all(() -> now);
        owner = kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON));
        desk = kiblet.forProject(SHOP, new Identity("first key", Identity.Kind.AGENT));
        colleague = kiblet.forProject(SHOP, new Identity("second key", Identity.Kind.AGENT));
        other = kiblet.forProject(OTHER, new Identity("their key", Identity.Kind.AGENT));
        owner.makeProject(SHOP, "Shop", Set.of());
        owner.makeProject(OTHER, "Other", Set.of());
    }

    static Content rule(String text, Reach reach, Link... links) {
        return new Content(text, "Because.", null, reach, Set.of(), Set.of(), List.of(links));
    }

    Proposal approved(Content content) {
        return approved(owner.proposeRule(content));
    }

    Proposal approved(Proposal proposal) {
        owner.yes(proposal.version());
        return proposal;
    }

    Tools.Answer call(ProjectDesk by, String tool, Map<String, Object> sent) {
        return tools.stream().filter(one -> one.name().equals(tool)).findFirst().orElseThrow().call(by, sent);
    }

    /** Asked with a key that has no limit. */
    ExceptionId waiting(VersionId version, String work, String place, String wrong) {
        return ((AskAnswer.Waits) colleague.askException(version, new Case(work, place), wrong,
                new RequestTexts("Its reason.", "Its side effects.", Optional.empty()), _ -> { })).id();
    }

    ExceptionId allowed(VersionId version, String work, String place, String wrong) {
        var id = waiting(version, work, place, wrong);
        owner.yes(id);
        return id;
    }

    ExceptionId rejected(VersionId version, String work, String place, String wrong) {
        var id = waiting(version, work, place, wrong);
        owner.no(id);
        return id;
    }
}
