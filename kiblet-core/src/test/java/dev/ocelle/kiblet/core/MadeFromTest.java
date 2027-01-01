// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.NO_RULE;
import static dev.ocelle.kiblet.core.DeskFixture.NO_VERSION;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static dev.ocelle.kiblet.core.DeskFixture.withKinds;
import static dev.ocelle.kiblet.core.SourceFixture.TEAM;
import static dev.ocelle.kiblet.core.SourceFixture.key;
import static dev.ocelle.kiblet.core.SourceFixture.path;
import static dev.ocelle.kiblet.core.SourceFixture.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The report that a proposal comes from. Which one a project may name, and what the owner sees of it. */
class MadeFromTest {

    private static final EntryId MADE_UP = new EntryId(new UUID(9, 3));

    // Each is read from files of its own, so the same number is another record in each.
    private static final SourceKey OWN = key("own", Optional.of(APPLE));
    private static final SourceKey OWN_OPEN = key("own-open", Optional.of(APPLE));
    private static final SourceKey TEAM_OPEN = key("team-open", Optional.empty());
    private static final SourceKey OF_BANANA = key("of-banana", Optional.of(BANANA));
    private static final SourceKey GONE = key("gone", Optional.empty());

    private static final Content OTHER = content("other", IN_APPLE);
    private static final String TOO_MUCH = "x".repeat(4_999_990);

    private final SourceFixture source = new SourceFixture();
    private final OwnerDesk owner = source.desks.owner;
    private final List<Optional<RuleId>> counted = new ArrayList<>();
    private final Limit limit = (_, rule) -> counted.add(rule);

    private static Source source(SourceKey key, boolean isOpen) {
        return new Source(key, isOpen, Optional.empty());
    }

    private static Item record(SourceKey source, int number) {
        return new Item(ItemKind.RECORD, ItemId.ofRecord(source, number));
    }

    // The two ways to name a report

    private OwnProposal rule(Content content, EntryId report) {
        return source.apple.proposeRule(content, List.of(), limit, Optional.of(report)).own();
    }

    private OwnProposal version(RuleId rule, Content content, EntryId report) {
        return source.apple.proposeVersion(rule, content, List.of(), limit, Optional.of(report)).own();
    }

    private List<Item> madeFrom(OwnProposal proposed) {
        return source.owner.rule(proposed.rule()).versions().stream()
                .filter(version -> version.id().equals(proposed.version())).findFirst().orElseThrow().madeFrom();
    }

    // Reports that the project may not name

    /** The source that is meant gets these files, and the owner sees what is in it. */
    private SourceView read(SourceKey key) {
        source.on(key).readOnce(key);
        return source.team();
    }

    private EntryId reported(SourceKey key, int number) {
        return read(key).reports().stream().filter(report -> report.record().number() == number).findFirst()
                .orElseThrow().id();
    }

    /**
     * One of each kind in User Story 2, of sources that are configured at the end but for the one that is gone. For a
     * public project those of closed sources come with them.
     */
    private Map<String, EntryId> hidden(boolean isPublic) {
        source.configure(source(TEAM, false), source(OWN, false), source(OWN_OPEN, true), source(TEAM_OPEN, true),
                source(OF_BANANA, true), source(GONE, true));
        source.put(1, "Accepted.", "We do.").put(2, "Accepted.", "We do.").put(3, "Perhaps.", "We do.");
        var hidden = new LinkedHashMap<String, EntryId>();
        hidden.put("made up", MADE_UP);
        hidden.put("another project", reported(OF_BANANA, 1));
        hidden.put("source that is gone", reported(GONE, 1));
        hidden.put("older", reported(OWN_OPEN, 1));
        hidden.put("held back", reported(OWN_OPEN, 2));
        hidden.put("never reported", source.question(3).entry());
        var closed = Map.of("closed", reported(TEAM, 1), "own and closed", reported(OWN, 1));
        source.put(1, "Accepted.", "We do more.").put(2, "Perhaps.", "We do.");
        read(OWN_OPEN);
        source.configure(source(TEAM, false), source(OWN, false), source(OWN_OPEN, true), source(TEAM_OPEN, true),
                source(OF_BANANA, true));
        source.desks.setPublic(APPLE, isPublic);
        if (isPublic) {
            hidden.putAll(closed);
        }
        return hidden;
    }

    /** The last report of the changed record 1. Everybody who may see the source may name it. */
    private EntryId good() {
        return source.apple.reports().stream().filter(report -> report.record().source().equals(OWN_OPEN.name())
                && report.record().number() == 1).findFirst().orElseThrow().id();
    }

    private void assertRefused(Reason expected, Runnable call, String why) {
        var before = owner.history();
        assertEquals(expected, assertThrows(Refused.class, call::run, why).reason(), why);
        assertEquals(before, owner.history(), why);
    }

    /** issue 32, criterion 1: a new rule and a new version, each from the record of its report. */
    @Test
    void theOwnerSeesWhichRecordAProposalComesFrom() {
        source.put(1, "Accepted.", "We do.").put(2, "Accepted.", "We do.").read();
        var first = rule(content("a", IN_APPLE), source.report(1));
        var second = version(first.rule(), content("b", IN_APPLE), source.report(2));
        var without = source.apple.proposeRule(content("c", IN_APPLE), List.of(), limit).own();

        assertEquals(List.of(record(TEAM, 1)), madeFrom(first));
        assertEquals(List.of(record(TEAM, 2)), madeFrom(second));
        assertEquals(List.of(), madeFrom(without));
        assertEquals(List.of(Optional.empty(), Optional.of(first.rule()), Optional.empty()), counted);
        var acts = owner.history().stream().map(entry -> entry.act()).filter(Act.Proposed.class::isInstance)
                .map(act -> ((Act.Proposed) act).madeFrom()).toList();
        assertEquals(List.of(List.of(record(TEAM, 1)), List.of(record(TEAM, 2)), List.of()), acts);
    }

    @Test
    void aReportThatWasDealtWithCanStillBeNamed() {
        source.put(1, "Accepted.", "We do.").put(2, "Accepted.", "We do.").read();
        var byTheProject = source.report(1);
        var byTheOwner = source.report(2);
        source.apple.dealtWith(byTheProject);
        source.owner.dealtWith(byTheOwner);

        assertEquals(List.of(record(TEAM, 1)), madeFrom(rule(content("a", IN_APPLE), byTheProject)));
        assertEquals(List.of(record(TEAM, 2)), madeFrom(rule(content("b", IN_APPLE), byTheOwner)));
    }

    /** issue 32, criterion 2: nothing tells why, nothing is stored, and the limit is not even asked. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void everyReportThatTheProjectMayNotNameIsRefusedAsAMadeUpOne(boolean isPublic) {
        var hidden = hidden(isPublic);
        var known = source.apple.proposeRule(content("known", IN_APPLE)).rule();
        hidden.forEach((why, report) -> {
            var refused = new Reason.UnknownReport(report);
            assertRefused(refused, () -> rule(content("a", IN_APPLE), report), why);
            assertRefused(refused, () -> rule(content("a", EVERYWHERE), report), why);
            assertRefused(refused, () -> version(known, content("a", IN_APPLE), report), why);
            assertRefused(refused, () -> source.apple.dealtWith(report), why);
        });
        assertEquals(List.of(), counted);
        assertEquals(List.of(record(OWN_OPEN, 1)), madeFrom(rule(content("a", IN_APPLE), good())));
    }

    /** What a private project may name of sources that are closed to public ones. */
    @Test
    void aPrivateProjectMayNameAReportOfAClosedSource() {
        hidden(false);
        var own = source.apple.reports().stream().filter(report -> report.record().source().equals("own"))
                .findFirst().orElseThrow();
        assertEquals(List.of(record(OWN, own.record().number())), madeFrom(rule(OTHER, own.id())));
    }

    /** issue 32, criterion 2: the answer to a repeat is that without a report, and its link is not stored. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aRepeatIsAnsweredBeforeTheReportIsLookedAt(boolean isPublic) {
        var reports = hidden(isPublic);
        reports.put("good", good());
        var content = content("a", IN_APPLE);
        var changed = content("b", IN_APPLE);
        var first = source.apple.proposeRule(content);
        source.apple.proposeVersion(first.rule(), changed);
        var closed = source.apple.proposeRule(content("closed", IN_APPLE));
        owner.no(closed.version());
        var before = owner.history();

        reports.forEach((why, report) -> {
            for (var sent : List.of(content, content("closed", IN_APPLE))) {
                assertEquals(source.apple.proposeRule(sent, List.of(), limit).own(), rule(sent, report), why);
            }
            assertEquals(source.apple.proposeVersion(first.rule(), changed, List.of(), limit).own(),
                    version(first.rule(), changed, report), why);
        });
        assertEquals(before, owner.history());
        assertEquals(List.of(), counted);
        assertTrue(owner.rules().stream().flatMap(rule -> rule.versions().stream())
                .allMatch(version -> version.madeFrom().isEmpty()));
    }

    /** Else the two refusals would tell apart what is hidden and what is not there. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void everyOtherRefusalComesFirst(boolean isPublic) {
        var reports = hidden(isPublic);
        reports.put("good", good());
        var forAll = source.desks.released(source.desks.inForce("for all", EVERYWHERE));
        var mine = source.apple.proposeRule(content("mine", IN_APPLE)).rule();
        var theirs = source.apple.proposeRule(content("theirs", EVERYWHERE)).rule();
        var others = new LinkedHashMap<Reason, Consumer<EntryId>>();
        others.put(new Reason.ReachNotAllowed(), report -> rule(content("a", IN_BANANA), report));
        others.put(new Reason.UnknownRule(NO_RULE), report -> version(NO_RULE, OTHER, report));
        others.put(new Reason.NewVersionsFromOwner(), report -> version(theirs, OTHER, report));
        others.put(new Reason.UnknownVersion(NO_VERSION),
                report -> rule(content("a", IN_APPLE, whole(NO_VERSION)), report));
        others.put(new Reason.UnknownKinds(DeskFixture.kinds("build", "docs")),
                report -> version(mine, withKinds(OTHER, "paint"), report));
        others.put(new Reason.ReachNotCovered(forAll.version()), report -> {
            var narrower = content("a", IN_APPLE, whole(forAll));
            assertRefused(new Reason.ReachNotCovered(forAll.version()), () -> version(mine, narrower, report), "");
            rule(narrower, report);
        });
        others.forEach((reason, call) -> reports.forEach((why, report) ->
                assertRefused(reason, () -> call.accept(report), why + " beside " + reason)));
        assertEquals(List.of(), counted);
    }

    /** The last of the other refusals. */
    @Test
    void tooMuchThatWaitsIsSaidBeforeTheReport() {
        var reports = hidden(false);
        reports.put("good", good());
        var mine = source.apple.proposeRule(content("mine", IN_APPLE)).rule();
        source.store.change(APPLE, changes -> {
            changes.propose(NOW, ROBOT, new Act.Proposed(new RuleId(new UUID(5, 1)), new VersionId(new UUID(5, 2)), 1,
                    content(TOO_MUCH, IN_APPLE), Optional.empty()));
            return null;
        });
        reports.forEach((why, report) -> {
            var full = new Reason.TooMuchNotApproved(5_000_000);
            assertRefused(full, () -> rule(OTHER, report), why);
            assertRefused(full, () -> version(mine, OTHER, report), why);
        });
        assertEquals(List.of(), counted);
    }

    /** issue 32, criterion 2. */
    @Test
    void aFullLimitIsSaidOnlyAfterTheReport() {
        var hidden = hidden(false);
        var mine = source.apple.proposeRule(content("mine", IN_APPLE)).rule();
        var before = owner.history();
        Limit full = (_, _) -> {
            throw new IllegalStateException("full");
        };
        hidden.forEach((why, report) -> {
            var sent = Optional.of(report);
            var refused = new Reason.UnknownReport(report);
            assertRefused(refused, () -> source.apple.proposeRule(OTHER, List.of(), full, sent), why);
            assertRefused(refused, () -> source.apple.proposeVersion(mine, OTHER, List.of(), full, sent), why);
            assertFalse(source.apple.proposeRule(content("mine", IN_APPLE), List.of(), full, sent).own().stored());
        });
        var good = Optional.of(good());
        assertThrows(IllegalStateException.class, () -> source.apple.proposeRule(OTHER, List.of(), full, good));
        assertThrows(IllegalStateException.class,
                () -> source.apple.proposeVersion(mine, OTHER, List.of(), full, good));
        assertEquals(before, owner.history());
    }

    /**
     * issue 32, criterion 2: the store is never told of a source that the project may not list, so it cannot take
     * longer for a report of one.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theStoreIsAskedOnlyAboutSourcesThatTheProjectMayList(boolean isPublic) {
        var reports = hidden(isPublic);
        reports.put("good", good());
        var asked = new ArrayList<List<Object>>();
        var desk = watchedDesk((question, arguments) -> {
            if (question.equals("report")) {
                asked.add(List.of(arguments));
            }
        });
        var mine = desk.proposeRule(content("mine", IN_APPLE)).rule();
        assertEquals(List.of(), asked, "without a report");

        var mayList = isPublic ? Set.of(OWN_OPEN, TEAM_OPEN) : Set.of(TEAM, OWN, OWN_OPEN, TEAM_OPEN);
        for (var report : reports.values()) {
            asked.clear();
            var sent = Optional.of(report);
            outcome(() -> desk.proposeRule(content("a " + report, IN_APPLE), List.of(), limit, sent));
            outcome(() -> desk.proposeVersion(mine, content("b " + report, IN_APPLE), List.of(), limit, sent));
            assertEquals(List.of(List.of(mayList, report), List.of(mayList, report)), asked);
            desk.proposeRule(content("mine", IN_APPLE), List.of(), limit, sent);
            assertEquals(2, asked.size(), "a repeat");
        }
    }

    /**
     * issue 32, criterion 2: the core asks the store the same for each of them, and not one question more for a report
     * that is there but held back. {@code record_done} asks the same question. How long the answer takes is for the
     * store ({@code ProjectQuestionTest}).
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theStoreIsAskedTheSameForEveryReportThatMayNotBeNamed(boolean isPublic) {
        var reports = hidden(isPublic);
        var asked = new ArrayList<List<Object>>();
        var desk = watchedDesk((question, arguments) -> asked.add(Stream.concat(Stream.of(question),
                Stream.of(arguments).map(argument -> reports.containsValue(argument) ? "a report" : argument))
                .toList()));
        var mine = desk.proposeRule(content("mine", IN_APPLE)).rule();

        for (var call : List.<Consumer<EntryId>>of(
                report -> desk.proposeRule(content("a", IN_APPLE), List.of(), limit, Optional.of(report)),
                report -> desk.proposeVersion(mine, content("b", IN_APPLE), List.of(), limit, Optional.of(report)),
                desk::dealtWith)) {
            var questions = new LinkedHashMap<String, List<List<Object>>>();
            reports.forEach((why, report) -> {
                asked.clear();
                assertThrows(Refused.class, () -> call.accept(report), why);
                questions.put(why, List.copyOf(asked));
            });
            var madeUp = questions.get("made up");
            assertEquals(1, madeUp.stream().filter(question -> question.getFirst().equals("report")).count());
            assertFalse(madeUp.stream().anyMatch(question -> question.getFirst().equals("reports")), "the whole list");
            questions.forEach((why, all) -> assertEquals(madeUp, all, why));
        }
    }

    /** Which standings are the older ones matters: the other way round this report would be offered. */
    @Test
    void aReportIsHeldBackIfAListIsNewAndPartOfItWaits() {
        var report = new EntryId(new UUID(9, 4));
        source.store.change(TEAM, changes -> {
            changes.noticed(NOW, entry(report, "whole COUNTS\n", Optional.of(ReportKind.NEW)));
            changes.noticed(NOW, entry(new EntryId(new UUID(9, 5)),
                    "whole COUNTS\ndecision 1 COUNTS\ndecision 2 WAITS\n", Optional.empty()));
            return null;
        });
        assertEquals(List.of(), source.apple.reports());
        assertRefused(new Reason.UnknownReport(report), () -> source.apple.dealtWith(report), "record_done");
        assertRefused(new Reason.UnknownReport(report), () -> rule(OTHER, report), "propose_rule");
    }

    private static Noticed entry(EntryId id, String standings, Optional<ReportKind> report) {
        return new Noticed(id, 1, path(1), "r1", text(1, "active", "Accepted.", "We do."), "standings 1\n" + standings,
                report, Optional.empty());
    }

    /** A store that gives more than it was asked for tells a project nothing. */
    @Test
    void aReportOfASourceThatWasNotNamedIsRefusedWhateverTheStoreSays() {
        var apple = new Project(APPLE, "Apple", false, Set.of());
        var records = new Records(List.of(source(TEAM, false), source(OF_BANANA, true)));
        for (var given : List.of(OF_BANANA, GONE)) {
            var view = (ProjectView) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[] {ProjectView.class},
                    (_, _, _) -> Optional.of(new LastReport(given, 1, MADE_UP, true)));
            assertEquals(new Reason.UnknownReport(MADE_UP), assertThrows(Refused.class,
                    () -> records.madeFrom(apple, view, Optional.of(MADE_UP))).reason(), given.name());
        }
    }

    /** With the sources that {@link #hidden} leaves configured. */
    private ProjectDesk watchedDesk(WatchedStore.Watch watch) {
        return new Kiblet(WatchedStore.of(source.store, watch), () -> NOW, UUID::randomUUID,
                List.of(source(TEAM, false), source(OWN, false), source(OWN_OPEN, true), source(TEAM_OPEN, true),
                        source(OF_BANANA, true))).forProject(APPLE, ROBOT);
    }

    private static void outcome(Runnable call) {
        try {
            call.run();
        } catch (Refused refused) {
            assertEquals(Reason.UnknownReport.class, refused.reason().getClass());
        }
    }

    // What the link survives

    /** issue 32: the file changes, and the owner says no to the record. */
    @Test
    void theLinkStaysWhenTheFileChangesAndWhenTheOwnerRefusesTheRecord() {
        source.put(1, "Accepted.", "We do.").read();
        var first = rule(content("a", IN_APPLE), source.report(1));
        source.put(1, "Accepted.", "We do more.").read();
        var second = rule(content("b", IN_APPLE), source.report(1));
        assertEquals(List.of(record(TEAM, 1)), madeFrom(first));
        assertEquals(madeFrom(first), madeFrom(second));

        source.put(1, "Perhaps.", "We hide.").read();
        var held = source.owner.sources().getFirst().questions().getFirst().entry();
        source.answer(1, false);
        assertRefused(new Reason.UnknownReport(held), () -> rule(content("c", IN_APPLE), held), "refused");
        assertEquals(List.of(record(TEAM, 1)), madeFrom(first));
        assertEquals(State.WAITING, source.desks.state(new Proposal(first.rule(), first.version(), 1)));
        assertFalse(source.apple.proposals().toString().contains("We hide"));
    }

    /** issue 32: another name, and no longer in the settings. */
    @Test
    void theLinkStaysWhenTheSourceGetsAnotherNameOrIsGone() {
        source.put(1, "Accepted.", "We do.").read();
        var first = rule(content("a", IN_APPLE), source.report(1));
        var renamed = new SourceKey("renamed", TEAM.address(), TEAM.branch(), TEAM.folder(), TEAM.project());
        source.configure(source(renamed, false));
        source.on(renamed).readOnce();
        var second = rule(content("b", IN_APPLE), source.report(1));
        assertEquals(madeFrom(first), madeFrom(second));

        source.configure();
        assertEquals(List.of(record(TEAM, 1)), madeFrom(first));
    }

    /** Two sources over one place: one record, whichever report is named. */
    @Test
    void twoSourcesOfOnePlaceHaveOneRecord() {
        var second = new SourceKey("second", TEAM.address(), TEAM.branch(), TEAM.folder(), TEAM.project());
        source.configure(source(TEAM, false), source(second, false));
        source.put(1, "Accepted.", "We do.").readOnce(TEAM);
        source.readOnce(second);
        var reports = source.apple.reports().stream().map(WaitingReport::id).toList();
        assertEquals(2, Set.copyOf(reports).size());
        var items = reports.stream().map(report -> madeFrom(rule(content("from " + report, IN_APPLE), report)))
                .collect(Collectors.toSet());
        assertEquals(Set.of(List.of(record(TEAM, 1))), items);
    }

    /** The old link keeps leading to the old record. */
    @Test
    void anotherPlaceOrAnotherNumberIsAnotherRecord() {
        source.put(1, "Accepted.", "We do.").read();
        var first = rule(content("first", IN_APPLE), source.report(1));
        source.remove(1).put(path(2), text(2, "active", "Accepted.", "We do.")).readOnce();
        var numbered = rule(content("numbered", IN_APPLE), source.report(2));
        var items = new ArrayList<>(List.of(madeFrom(first), madeFrom(numbered)));
        for (var moved : List.of(
                new SourceKey("team", "/repos/other", TEAM.branch(), TEAM.folder(), TEAM.project()),
                new SourceKey("team", TEAM.address(), "other", TEAM.folder(), TEAM.project()),
                new SourceKey("team", TEAM.address(), TEAM.branch(), "other", TEAM.project()),
                new SourceKey("team", TEAM.address(), TEAM.branch(), TEAM.folder(), Optional.of(APPLE)))) {
            source.configure(source(moved, false));
            source.on(moved).readOnce();
            items.add(madeFrom(rule(content(moved.toString(), IN_APPLE), source.report(2))));
        }
        assertEquals(items.size(), Set.copyOf(items).size(), items::toString);
        assertEquals(List.of(record(TEAM, 1)), madeFrom(first));
    }
}
