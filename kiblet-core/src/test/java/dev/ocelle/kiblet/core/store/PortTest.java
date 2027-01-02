// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import static dev.ocelle.kiblet.core.State.IN_FORCE;
import static dev.ocelle.kiblet.core.State.OUTDATED;
import static dev.ocelle.kiblet.core.State.REJECTED;
import static dev.ocelle.kiblet.core.State.REPLACED;
import static dev.ocelle.kiblet.core.State.WAITING;
import static dev.ocelle.kiblet.core.State.WITHDRAWN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.Signed;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PortTest {

    private static final VersionId ONE = new VersionId(new UUID(0, 1));
    private static final VersionId TWO = new VersionId(new UUID(0, 2));
    private static final VersionId THREE = new VersionId(new UUID(0, 3));
    private static final RuleId RULE = new RuleId(new UUID(0, 4));
    private static final Project PROJECT = new Project(new ProjectId("demo"), "Demo", false, Set.of());
    private static final Content CONTENT =
            new Content("a", "b", null, new Reach.AllProjects(), Set.of(), Set.of(), List.of());
    private static final Identity PERSON = new Identity("Ada Example", Identity.Kind.PERSON);
    private static final EntryId ENTRY = new EntryId(new UUID(0, 5));
    private static final SourceKey SOURCE = new SourceKey("n", "a", "b", "f", Optional.empty());

    @Test
    void theEffectsFollowFromTheFields() {
        assertEquals(Set.of(), new Act.ProjectMade(PROJECT).effects());
        assertEquals(Set.of(), new Act.ProjectChanged(PROJECT).effects());
        assertEquals(Set.of(), new Act.AllowedInPublic(ONE).effects());
        assertEquals(effects(ONE, WAITING), proposed(ONE, Optional.empty()).effects());
        assertEquals(effects(ONE, WAITING, TWO, OUTDATED), proposed(ONE, Optional.of(TWO)).effects());
        assertEquals(effects(ONE, IN_FORCE), new Act.Approved(ONE, Set.of(), Set.of()).effects());
        assertEquals(effects(ONE, IN_FORCE, TWO, REPLACED, THREE, OUTDATED),
                new Act.Approved(ONE, Set.of(TWO), Set.of(THREE)).effects());
        assertEquals(effects(ONE, REJECTED), new Act.Rejected(ONE).effects());
        assertEquals(effects(ONE, WITHDRAWN), new Act.Withdrawn(ONE, Optional.empty()).effects());
        assertEquals(effects(ONE, WITHDRAWN, TWO, OUTDATED), new Act.Withdrawn(ONE, Optional.of(TWO)).effects());
    }

    @Test
    void listsAndSetsAreCopied() {
        var replaced = new HashSet<VersionId>();
        var versions = new ArrayList<VisibleVersion>();
        var searchWords = new ArrayList<>(List.of("one"));
        var approved = new Act.Approved(ONE, replaced, replaced);
        var proposed = new Act.Proposed(RULE, ONE, 1, CONTENT, Optional.empty(), searchWords);
        var version = new Version(ONE, 1, CONTENT, PERSON, Instant.EPOCH, Optional.empty(), WAITING, Optional.empty(),
                Optional.empty(), searchWords);
        var rule = new VisibleRule(RULE, versions, false, false, false, Optional.empty());

        replaced.add(TWO);
        searchWords.add("two");
        versions.add(new VisibleVersion(ONE, 1, CONTENT, WAITING, true, false));

        assertEquals(Set.of(), approved.replaced());
        assertEquals(Set.of(), approved.outdated());
        assertEquals(List.of(), rule.versions());
        assertEquals(List.of("one"), proposed.searchWords());
        assertEquals(List.of("one"), version.searchWords());
    }

    /** issue 28: a store that was written before there were search words says nothing of them. */
    @Test
    void withoutSearchWordsThereAreNone() {
        assertEquals(List.of(), proposed(ONE, Optional.empty()).searchWords());
        assertEquals(List.of(), new Version(ONE, 1, CONTENT, PERSON, Instant.EPOCH, Optional.empty(), WAITING,
                Optional.empty(), Optional.empty()).searchWords());
    }

    /** issue 32: each item once, in the order given; an act and a version from before there were items have none. */
    @Test
    void whatItWasMadeFromIsCopiedAndHasNoDoubles() {
        var one = new Item(ItemKind.RECORD, new ItemId(new UUID(7, 2)));
        var two = new Item(ItemKind.RECORD, new ItemId(new UUID(7, 1)));
        var items = new ArrayList<>(List.of(one, two, one));
        var proposed = new Act.Proposed(RULE, ONE, 1, CONTENT, Optional.empty(), List.of(), items);
        var version = new Version(ONE, 1, CONTENT, PERSON, Instant.EPOCH, Optional.empty(), WAITING, Optional.empty(),
                Optional.empty(), List.of(), items);
        items.clear();

        assertEquals(List.of(one, two), proposed.madeFrom());
        assertEquals(List.of(one, two), version.madeFrom());
        assertEquals(List.of(), proposed(ONE, Optional.empty()).madeFrom());
        assertEquals(List.of(), new Version(ONE, 1, CONTENT, PERSON, Instant.EPOCH, Optional.empty(), WAITING,
                Optional.empty(), Optional.empty()).madeFrom());
    }

    @Test
    void nothingMayBeMissing() {
        var at = Instant.EPOCH;
        var act = new Act.Rejected(ONE);
        var none = Optional.<ProjectId>empty();
        List<Runnable> constructors = List.of(
                () -> new Entry(null, PERSON, none, act), () -> new Entry(at, null, none, act),
                () -> new Entry(at, PERSON, null, act), () -> new Entry(at, PERSON, none, null),
                () -> new Effect(null, WAITING), () -> new Effect(ONE, null),
                () -> new Act.ProjectMade(null), () -> new Act.ProjectChanged(null),
                () -> new Act.Proposed(null, ONE, 1, CONTENT, Optional.empty()),
                () -> new Act.Proposed(RULE, null, 1, CONTENT, Optional.empty()),
                () -> new Act.Proposed(RULE, ONE, 1, null, Optional.empty()),
                () -> new Act.Proposed(RULE, ONE, 1, CONTENT, null),
                () -> new Act.Proposed(RULE, ONE, 1, CONTENT, Optional.empty(), null),
                () -> new Version(ONE, 1, CONTENT, PERSON, at, none, WAITING, Optional.empty(), Optional.empty(), null),
                () -> new Act.Proposed(RULE, ONE, 1, CONTENT, Optional.empty(), List.of(), null),
                () -> new Version(ONE, 1, CONTENT, PERSON, at, none, WAITING, Optional.empty(), Optional.empty(),
                        List.of(), null),
                () -> new Act.Approved(null, Set.of(), Set.of()), () -> new Act.Approved(ONE, null, Set.of()),
                () -> new Act.Approved(ONE, Set.of(), null), () -> new Act.Rejected(null),
                () -> new Act.Withdrawn(null, Optional.empty()), () -> new Act.Withdrawn(ONE, null),
                () -> new Act.AllowedInPublic(null),
                () -> new VisibleRule(null, List.of(), false, false, false, Optional.empty()),
                () -> new VisibleRule(RULE, null, false, false, false, Optional.empty()),
                () -> new VisibleRule(RULE, List.of(), false, false, false, null),
                () -> new VisibleVersion(null, 1, CONTENT, WAITING, false, false),
                () -> new VisibleVersion(ONE, 1, null, WAITING, false, false),
                () -> new VisibleVersion(ONE, 1, CONTENT, null, false, false));

        for (var i = 0; i < constructors.size(); i++) {
            var constructor = constructors.get(i);
            assertThrows(NullPointerException.class, constructor::run, "constructor " + i);
        }
    }

    @Test
    void whatIsKeptAboutSourcesIsCopied() {
        var entry = new Noticed(ENTRY, 1, "f", "r", "t", "s", Optional.empty(), Optional.empty());
        var answers = new HashMap<QuestionId, Answer>();
        var marks = new ArrayList<Mark>();
        var records = new ArrayList<KnownRecord>();
        var never = Optional.<Instant>empty();
        var record = new KnownRecord(entry, Optional.empty(), never, never, answers, marks);
        var source = new KnownSource(SOURCE, Optional.empty(), records);

        answers.put(new QuestionId(new UUID(0, 6)), new Answer(true, PERSON, Instant.EPOCH));
        marks.add(new Mark(Optional.empty(), PERSON, Instant.EPOCH));
        records.add(record);

        assertEquals(Map.of(), record.answers());
        assertEquals(List.of(), record.marks());
        assertEquals(List.of(), source.records());
    }

    @Test
    void nothingAboutSourcesMayBeMissing() {
        var at = Instant.EPOCH;
        var id = ENTRY;
        var entry = new Noticed(id, 1, "f", "r", "t", "s", Optional.empty(), Optional.empty());
        var none = Optional.<ProjectId>empty();
        var no = Optional.<String>empty();
        var never = Optional.<Instant>empty();
        var fine = Optional.<Failure>empty();
        List<Runnable> constructors = List.of(
                () -> new Noticed(null, 1, "f", "r", "t", "s", Optional.empty(), Optional.empty()),
                () -> new Noticed(id, 1, null, "r", "t", "s", Optional.empty(), Optional.empty()),
                () -> new Noticed(id, 1, "f", null, "t", "s", Optional.empty(), Optional.empty()),
                () -> new Noticed(id, 1, "f", "r", null, "s", Optional.empty(), Optional.empty()),
                () -> new Noticed(id, 1, "f", "r", "t", null, Optional.empty(), Optional.empty()),
                () -> new Noticed(id, 1, "f", "r", "t", "s", null, Optional.empty()),
                () -> new Noticed(id, 1, "f", "r", "t", "s", Optional.empty(), null),
                () -> new SourceState(null, never, fine, never, ""), () -> new SourceState(no, null, fine, never, ""),
                () -> new SourceState(no, never, null, never, ""), () -> new SourceState(no, never, fine, null, ""),
                () -> new SourceState(no, never, fine, never, null),
                () -> new KnownSource(null, Optional.empty(), List.of()),
                () -> new KnownSource(SOURCE, null, List.of()),
                () -> new KnownSource(SOURCE, Optional.empty(), null),
                () -> new KnownRecord(null, Optional.empty(), never, never, Map.of(), List.of()),
                () -> new KnownRecord(entry, null, never, never, Map.of(), List.of()),
                () -> new KnownRecord(entry, Optional.empty(), never, never, null, List.of()),
                () -> new KnownRecord(entry, Optional.empty(), never, never, Map.of(), null),
                () -> new KnownRecord(entry, Optional.empty(), null, never, Map.of(), List.of()),
                () -> new KnownRecord(entry, Optional.empty(), never, null, Map.of(), List.of()),
                () -> new VisibleReport(null, entry, entry, false),
                () -> new VisibleReport(SOURCE, null, entry, false),
                () -> new VisibleReport(SOURCE, entry, null, false),
                () -> new LastReport(null, 1, entry.id(), true), () -> new LastReport(SOURCE, 1, null, true),
                () -> new Mark(null, PERSON, at), () -> new Mark(none, null, at), () -> new Mark(none, PERSON, null));

        for (var i = 0; i < constructors.size(); i++) {
            var constructor = constructors.get(i);
            assertThrows(NullPointerException.class, constructor::run, "constructor " + i);
        }
    }

    @Test
    void nothingAboutExceptionsMayBeMissing() {
        var at = Instant.EPOCH;
        var id = new ExceptionId(new UUID(0, 7));
        var project = PROJECT.id();
        var about = new Case("w", "p");
        var none = Optional.<Answer>empty();
        var never = Optional.<Signed>empty();
        var report = new DriftReport(ONE, about, "x");
        List<Runnable> constructors = List.of(
                () -> new ExceptionId(null), () -> new Case(null, "p"), () -> new Case("w", null),
                () -> new RequestTexts(null, "s", Optional.empty()), () -> new RequestTexts("r", null, Optional.empty()),
                () -> new RequestTexts("r", "s", null), () -> new Signed(null, at), () -> new Signed(PERSON, null),
                () -> new DriftReport(null, about, "x"), () -> new DriftReport(ONE, null, "x"),
                () -> new DriftReport(ONE, about, null), () -> new StoredDrift(1, null, report, PERSON, at),
                () -> new StoredDrift(1, project, null, PERSON, at), () -> new StoredDrift(1, project, report, null, at),
                () -> new StoredDrift(1, project, report, PERSON, null),
                () -> new ExceptionRequest(null, project, ONE, about, "x", PERSON, at, "d", none, never, false),
                () -> new ExceptionRequest(id, null, ONE, about, "x", PERSON, at, "d", none, never, false),
                () -> new ExceptionRequest(id, project, null, about, "x", PERSON, at, "d", none, never, false),
                () -> new ExceptionRequest(id, project, ONE, null, "x", PERSON, at, "d", none, never, false),
                () -> new ExceptionRequest(id, project, ONE, about, null, PERSON, at, "d", none, never, false),
                () -> new ExceptionRequest(id, project, ONE, about, "x", null, at, "d", none, never, false),
                () -> new ExceptionRequest(id, project, ONE, about, "x", PERSON, null, "d", none, never, false),
                () -> new ExceptionRequest(id, project, ONE, about, "x", PERSON, at, null, none, never, false),
                () -> new ExceptionRequest(id, project, ONE, about, "x", PERSON, at, "d", null, never, false),
                () -> new ExceptionRequest(id, project, ONE, about, "x", PERSON, at, "d", none, null, false));

        for (var i = 0; i < constructors.size(); i++) {
            var constructor = constructors.get(i);
            assertThrows(NullPointerException.class, constructor::run, "constructor " + i);
        }
    }

    private static Act.Proposed proposed(VersionId version, Optional<VersionId> outdated) {
        return new Act.Proposed(RULE, version, 1, CONTENT, outdated);
    }

    private static Set<Effect> effects(Object... pairs) {
        var effects = new HashSet<Effect>();
        for (var i = 0; i < pairs.length; i += 2) {
            effects.add(new Effect((VersionId) pairs[i], (State) pairs[i + 1]));
        }
        return effects;
    }
}
