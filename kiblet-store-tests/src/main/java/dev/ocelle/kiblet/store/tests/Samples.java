// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Made-up projects, people and rules for the contract. */
final class Samples {

    static final Identity ALICE = new Identity("Alice", Identity.Kind.PERSON);
    static final Identity BORIS = new Identity("Boris", Identity.Kind.PERSON);
    static final Identity ROBOT = new Identity("robot", Identity.Kind.AGENT);

    static final ProjectId APPLE = new ProjectId("apple");
    static final ProjectId BANANA = new ProjectId("banana");

    static final Reach EVERYWHERE = new Reach.AllProjects();
    static final Reach IN_APPLE = new Reach.OneProject(APPLE);
    static final Reach IN_BANANA = new Reach.OneProject(BANANA);

    private Samples() {}

    /** A time with milliseconds, which a store must keep. */
    static Instant at(int minute) {
        return Instant.parse("2026-01-02T03:00:00.123Z").plusSeconds(60L * minute);
    }

    static RuleId rule(int number) {
        return new RuleId(new UUID(1, number));
    }

    static VersionId version(int number) {
        return new VersionId(new UUID(2, number));
    }

    static Project project(ProjectId id, String name, boolean isPublic, String... kinds) {
        return new Project(id, name, isPublic, kinds(kinds));
    }

    static Set<WorkKind> kinds(String... kinds) {
        return Set.copyOf(List.of(kinds).stream().map(WorkKind::new).toList());
    }

    static Content content(String text, Reach reach, Link... links) {
        return new Content(text, "because", Priority.P0, reach, Set.of(), Set.of(), List.of(links));
    }

    static Act.Proposed proposed(int rule, int version, int number, Content content) {
        return new Act.Proposed(rule(rule), version(version), number, content, Optional.empty());
    }

    static Act.Proposed proposed(int rule, int version, int number, Content content, List<String> searchWords) {
        return new Act.Proposed(rule(rule), version(version), number, content, Optional.empty(), searchWords);
    }

    /** Proposed from these records. Each needs an entry first. */
    static Act.Proposed proposed(int rule, int version, int number, Content content, Item... madeFrom) {
        return new Act.Proposed(rule(rule), version(version), number, content, Optional.empty(), List.of(),
                List.of(madeFrom));
    }

    static Item record(SourceKey source, int number) {
        return new Item(ItemKind.RECORD, ItemId.ofRecord(source, number));
    }

    /** An entry about a record, which makes an item of it. */
    static Noticed entry(int id, int number) {
        return new Noticed(new EntryId(new UUID(3, id)), number, "docs/adr-" + number + ".md", "rev " + id,
                "text " + id, "standings 1\nwhole COUNTS\ndiffers decision " + id + "\n",
                Optional.of(ReportKind.NEW), Optional.empty());
    }

    static Act.Approved approved(int version) {
        return new Act.Approved(version(version), Set.of(), Set.of());
    }

    static Entry byOwner(int minute, Act act) {
        return new Entry(at(minute), ALICE, Optional.empty(), act);
    }

    static Entry byProject(ProjectId project, int minute, Act.Proposed act) {
        return new Entry(at(minute), ROBOT, Optional.of(project), act);
    }

    static Optional<Answer> yes(Entry entry) {
        return Optional.of(new Answer(true, entry.by(), entry.at()));
    }

    static Optional<Answer> no(Entry entry) {
        return Optional.of(new Answer(false, entry.by(), entry.at()));
    }
}
