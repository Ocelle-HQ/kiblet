// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ValuesTest {

    private static final ProjectId DEMO = new ProjectId("demo");
    private static final Identity PERSON = new Identity("Ada Example", Identity.Kind.PERSON);
    private static final Instant AT = Instant.EPOCH;
    private static final RuleId RULE = new RuleId(new UUID(0, 1));
    private static final VersionId VERSION = new VersionId(new UUID(0, 2));
    private static final Reach ALL = new Reach.AllProjects();

    @Test
    void onlyAPersonCanBeTheOwner() {
        var agent = new Identity("helper", Identity.Kind.AGENT);

        assertEquals(PERSON, new Owner(PERSON).person());
        assertEquals(new Reason.NotAPerson(), assertThrows(Refused.class, () -> new Owner(agent)).reason());
    }

    @Test
    void aRefusalHasAShortMessageWithoutWhatWasSent() {
        var refused = new Refused(new Reason.BadPath("secret rule text"));

        assertEquals("refused: BadPath", refused.getMessage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "-a", "a-", "A", "a_b", "a b"})
    void aKindOfWorkHasTheFormOfAProjectId(String text) {
        assertThrows(IllegalArgumentException.class, () -> new WorkKind(text));
    }

    @Test
    void aKindOfWorkKeepsItsText() {
        assertEquals("a".repeat(63), new WorkKind("a".repeat(63)).value());
        assertThrows(IllegalArgumentException.class, () -> new WorkKind("a".repeat(64)));
    }

    @Test
    void thePriorityIsP0WhenNoneIsGiven() {
        assertEquals(Priority.P0, content(null, Set.of(), Set.of(), List.of()).priority());
        assertEquals(Priority.P2, content(Priority.P2, Set.of(), Set.of(), List.of()).priority());
    }

    @Test
    void kindsAndPathsAreComparedWithoutOrderAndLinksWithIt() {
        var one = new Link.ComesFrom("a note");
        var two = new Link.Contradicts(RULE);
        var kinds = List.of(new WorkKind("build"), new WorkKind("docs"));

        assertEquals(
                content(null, new HashSet<>(kinds), Set.of("a", "b"), List.of(one, two)),
                content(null, new HashSet<>(kinds.reversed()), Set.of("b", "a"), List.of(one, two)));
        assertNotEquals(content(null, Set.of(), Set.of(), List.of(one, two)),
                content(null, Set.of(), Set.of(), List.of(two, one)));
        assertNotEquals(content(null, Set.of(), Set.of(), List.of(one)),
                content(null, Set.of(), Set.of(), List.of(one, one)));
    }

    @Test
    void listsAndSetsAreCopiedAndCannotBeChanged() {
        var kinds = new HashSet<WorkKind>();
        var paths = new HashSet<String>();
        var links = new ArrayList<Link>();
        var versions = new ArrayList<Version>();
        var content = content(null, kinds, paths, links);
        var project = new Project(DEMO, "Demo", false, kinds);
        var rule = new Rule(RULE, versions);
        var unknown = new Reason.UnknownKinds(kinds);

        kinds.add(new WorkKind("docs"));
        paths.add("a");
        links.add(new Link.ComesFrom("a note"));
        versions.add(new Version(VERSION, 1, content, PERSON, AT, Optional.empty(), State.WAITING,
                Optional.empty(), Optional.empty()));

        assertEquals(Set.of(), content.kinds());
        assertEquals(Set.of(), content.paths());
        assertEquals(List.of(), content.links());
        assertEquals(Set.of(), project.kinds());
        assertEquals(List.of(), rule.versions());
        assertEquals(Set.of(), unknown.kinds());
        assertThrows(UnsupportedOperationException.class, () -> content.paths().add("b"));
        assertThrows(UnsupportedOperationException.class, () -> content.links().clear());
    }

    @Test
    void nothingMayBeMissing() {
        var id = new UUID(0, 3);
        var content = content(null, Set.of(), Set.of(), List.of());
        var version = new Version(VERSION, 1, content, PERSON, AT, Optional.empty(), State.WAITING,
                Optional.empty(), Optional.empty());
        var given = new GivenRule(RULE, VERSION, 1, content);
        var own = new OwnProposal(RULE, VERSION, 1, content, ProposalState.WAITING, true);

        assertMissing(() -> new Identity(null, Identity.Kind.PERSON), () -> new Identity("a", null),
                () -> new Owner(null),
                () -> new Project(null, "a", false, Set.of()), () -> new Project(DEMO, null, false, Set.of()),
                () -> new Project(DEMO, "a", false, null),
                () -> new RuleId(null), () -> new VersionId(null),
                () -> new Reach.OneProject(null),
                () -> new Link.ComesFrom(null), () -> new Link.Contradicts(null),
                () -> new Link.Replaces(null, Optional.empty()), () -> new Link.Replaces(new VersionId(id), null),
                () -> new Content(null, "b", null, ALL, Set.of(), Set.of(), List.of()),
                () -> new Content("a", null, null, ALL, Set.of(), Set.of(), List.of()),
                () -> new Content("a", "b", null, null, Set.of(), Set.of(), List.of()),
                () -> new Content("a", "b", null, ALL, null, Set.of(), List.of()),
                () -> new Content("a", "b", null, ALL, Set.of(), null, List.of()),
                () -> new Content("a", "b", null, ALL, Set.of(), Set.of(), null),
                () -> new Answer(true, null, AT), () -> new Answer(true, PERSON, null),
                () -> new PublicPermission(null, AT), () -> new PublicPermission(PERSON, null),
                () -> new Rule(null, List.of()), () -> new Rule(RULE, null),
                () -> new Version(null, 1, content, PERSON, AT, Optional.empty(), State.WAITING,
                        Optional.empty(), Optional.empty()),
                () -> new Version(VERSION, 1, null, PERSON, AT, Optional.empty(), State.WAITING,
                        Optional.empty(), Optional.empty()),
                () -> new Version(VERSION, 1, content, null, AT, Optional.empty(), State.WAITING,
                        Optional.empty(), Optional.empty()),
                () -> new Version(VERSION, 1, content, PERSON, null, Optional.empty(), State.WAITING,
                        Optional.empty(), Optional.empty()),
                () -> new Version(VERSION, 1, content, PERSON, AT, null, State.WAITING,
                        Optional.empty(), Optional.empty()),
                () -> new Version(VERSION, 1, content, PERSON, AT, Optional.empty(), null,
                        Optional.empty(), Optional.empty()),
                () -> new Version(VERSION, 1, content, PERSON, AT, Optional.empty(), State.WAITING,
                        null, Optional.empty()),
                () -> new Version(VERSION, 1, content, PERSON, AT, Optional.empty(), State.WAITING,
                        Optional.empty(), null),
                () -> new Reason.BadCharacter(null, 1, 'a'), () -> new Reason.TooLong(null, 1),
                () -> new Reason.TooMany(null, 1), () -> new Reason.Blank(null), () -> new Reason.BadPath(null),
                () -> new Reason.UnknownProject(null), () -> new Reason.ProjectExists(null),
                () -> new Reason.UnknownKinds(null), () -> new Reason.UnknownRule(null),
                () -> new Reason.UnknownVersion(null), () -> new Reason.NotInForce(null),
                () -> new Reason.ReachNotCovered(null), () -> new Reason.NotTheVersionInForce(null),
                () -> new Reason.AlreadyAnswered(null, Optional.empty()),
                () -> new Reason.AlreadyAnswered(new Answer(true, PERSON, AT), null),
                () -> new Reason.NotNewest(null), () -> new Reason.UnknownReport(null),
                () -> new Reason.UnknownSource(null), () -> new Reason.UnknownQuestion(null),
                () -> new Reason.QuestionAnswered(null), () -> new Reason.VersionExists(null),
                () -> new Reason.UnknownExceptionRequest(null), () -> new Reason.ExceptionAnswered(null, false),
                () -> new Reason.ExceptionEnded(null), () -> new Reason.ExceptionNotApproved(null),
                () -> new Look(null, version, Optional.empty(), List.of(), List.of(), List.of()),
                () -> new Look(RULE, null, Optional.empty(), List.of(), List.of(), List.of()),
                () -> new Look(RULE, version, null, List.of(), List.of(), List.of()),
                () -> new Look(RULE, version, Optional.empty(), null, List.of(), List.of()),
                () -> new Look(RULE, version, Optional.empty(), List.of(), null, List.of()),
                () -> new Look(RULE, version, Optional.empty(), List.of(), List.of(), null),
                () -> new Look.Named(null, version), () -> new Look.Named(RULE, null),
                () -> new Proposed(null, List.of()), () -> new Proposed(own, null),
                () -> new Preview(null, given, List.of()), () -> new Preview(Set.of(), null, List.of()),
                () -> new Preview(Set.of(), given, null), () -> new Preview.LeftOut(null, true));
    }

    @Test
    void nothingMayBeMissingInAnAnswerAboutAnException() {
        var request = new ExceptionRequest(new ExceptionId(new UUID(0, 4)), DEMO, VERSION, new Case("a", "b"), "c",
                PERSON, AT, "d", Optional.empty(), Optional.empty(), false);
        var asked = new Asked(request, RequestState.WAITING);
        var texts = new RequestTexts("a", "b", Optional.empty());
        var version = new Version(VERSION, 1, content(null, Set.of(), Set.of(), List.of()), PERSON, AT,
                Optional.empty(), State.IN_FORCE, Optional.empty(), Optional.empty());

        assertMissing(() -> new Asked(null, RequestState.WAITING), () -> new Asked(request, null),
                () -> new Asked.OfRule(null, RULE), () -> new Asked.OfRule(asked, null),
                () -> new Asked.WithTexts(null, texts), () -> new Asked.WithTexts(asked, null),
                () -> new Asked.ForOwner(null, texts, RULE, version, List.of(), 0),
                () -> new Asked.ForOwner(asked, null, RULE, version, List.of(), 0),
                () -> new Asked.ForOwner(asked, texts, null, version, List.of(), 0),
                () -> new Asked.ForOwner(asked, texts, RULE, null, List.of(), 0),
                () -> new Asked.ForOwner(asked, texts, RULE, version, null, 0),
                () -> new GivenExceptions(null, 0), () -> new DriftAnswer.Current(null, VERSION, 1),
                () -> new DriftAnswer.Current(RULE, null, 1),
                () -> new DriftAnswer.InForce(null, 0, List.of(), 0, List.of(), 0, DriftAnswer.Stored.NEW),
                () -> new DriftAnswer.InForce(List.of(), 0, null, 0, List.of(), 0, DriftAnswer.Stored.NEW),
                () -> new DriftAnswer.InForce(List.of(), 0, List.of(), 0, null, 0, DriftAnswer.Stored.NEW),
                () -> new DriftAnswer.InForce(List.of(), 0, List.of(), 0, List.of(), 0, null),
                () -> new DriftAnswer.CountedBefore(null), () -> new DriftAnswer.OwnProposal(null, Optional.empty()),
                () -> new DriftAnswer.OwnProposal(ProposalState.WAITING, null), () -> new AskAnswer.Waits(null),
                () -> new AskAnswer.Already(null), () -> new AskAnswer.Full(null), () -> new AskAnswer.NotGiven(null),
                () -> new Applying(Set.of(), Optional.empty(), Optional.empty(), List.of(), null));
    }

    /** Table 5 of the contract: a refusal goes to a project too, so a new part needs a look first. */
    @Test
    void theReasonsAreThoseOfTheContract() {
        var reasons = Arrays.stream(Reason.class.getPermittedSubclasses())
                .map(type -> type.getSimpleName() + Arrays.stream(type.getRecordComponents())
                        .map(c -> c.getName()).collect(Collectors.joining(",", "(", ")")))
                .collect(Collectors.toSet());

        assertEquals(Set.of("BadCharacter(field,position,codePoint)", "TooLong(field,limit)",
                "TooMany(field,limit)", "Blank(field)", "BadPath(path)", "ProposalTooLong(limit)",
                "TooMuchNotApproved(limit)", "NotAPerson()",
                "UnknownProject(project)", "ProjectExists(project)", "UnknownKinds(kinds)", "UnknownRule(rule)",
                "UnknownVersion(version)",
                "ReachNotAllowed()", "NewVersionsFromOwner()", "TooManyVersions()",
                "Unchanged()", "OwnRule()", "NotInForce(version)",
                "ReachNotCovered(version)", "NotTheVersionInForce(inForce)", "AlreadyAnswered(answer,newest)",
                "NotNewest(newest)", "RuleWithdrawn()", "RuleReplaced()", "AlreadyAllowed()", "UnknownReport(report)",
                "UnknownSource(source)", "UnknownQuestion(question)", "RecordChanged()",
                "QuestionAnswered(answer)", "VersionExists(version)", "NeedsSeparateYes()",
                "UnknownExceptionRequest(request)", "ExceptionAnswered(answer,withdrawn)", "ExceptionEnded(request)",
                "ExceptionNotApproved(request)", "TooManyWaiting(limit)"), reasons);
        assertEquals("[TEXT, REASON, SOURCE, PART, PATHS, KINDS, LINKS, SEARCH_WORDS, PROJECT_NAME, IDENTITY_NAME, "
                        + "WORK, PLACE, WRONG, SIDE_EFFECTS, REFUTATION]",
                Arrays.toString(Reason.Field.values()));
    }

    private static Content content(Priority priority, Set<WorkKind> kinds, Set<String> paths, List<Link> links) {
        return new Content("a", "b", priority, ALL, kinds, paths, links);
    }

    private static void assertMissing(Runnable... constructors) {
        for (var i = 0; i < constructors.length; i++) {
            var constructor = constructors[i];
            assertThrows(NullPointerException.class, constructor::run, "constructor " + i);
        }
    }
}
