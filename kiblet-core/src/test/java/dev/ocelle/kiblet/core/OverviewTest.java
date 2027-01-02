// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NO_RULE;
import static dev.ocelle.kiblet.core.DeskFixture.against;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.part;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static dev.ocelle.kiblet.core.DeskFixture.withKinds;
import static dev.ocelle.kiblet.core.SourceFixture.TEAM;
import static dev.ocelle.kiblet.core.SourceFixture.path;
import static dev.ocelle.kiblet.core.SourceFixture.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.OverviewItem.OfRecord;
import dev.ocelle.kiblet.core.OverviewRule.Beginning;
import dev.ocelle.kiblet.core.OverviewRule.Clash;
import dev.ocelle.kiblet.core.OverviewRule.Hanging;
import dev.ocelle.kiblet.core.OverviewRule.ShortVersion;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.MapView.JoinedBy;
import dev.ocelle.kiblet.core.map.MapView.PairKey;
import dev.ocelle.kiblet.core.map.MapView.SaidBy;
import dev.ocelle.kiblet.core.map.Numbers;
import dev.ocelle.kiblet.core.source.LinkForm;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What the owner's desk adds to the numbers of the overview: texts, how a record stands, and where it is now. */
class OverviewTest {

    /** Two signs for Java, one for a reader. */
    private static final String CHEESE = "\ud83e\uddc0";
    private static final int ALL = 100;

    final SourceFixture source = new SourceFixture();

    /** The desk that gives the overview. {@link BesideTest} has another one. */
    OwnerDesk desk() {
        return source.owner;
    }

    void configure(Source... sources) {
        source.configure(sources);
    }

    private static Source open(SourceKey key) {
        return new Source(key, false, Optional.of(new LinkForm("https://git.example/{revision}/{file}")));
    }

    private static SourceKey named(String name) {
        return new SourceKey(name, TEAM.address(), TEAM.branch(), TEAM.folder(), TEAM.project());
    }

    private static ItemId id(int number) {
        return ItemId.ofRecord(TEAM, number);
    }

    private OwnProposal from(String text, int record) {
        return source.apple.proposeRule(content(text, IN_APPLE), List.of(), (_, _) -> {},
                Optional.of(source.report(record))).own();
    }

    private OverviewRule rule(RuleId rule) {
        return desk().mapRule(rule).orElseThrow().answer();
    }

    private OverviewItem item(ItemId item) {
        return desk().mapItem(item).orElseThrow().answer();
    }

    private List<Integer> numbersWithoutRule(Optional<Reach> reach) {
        return desk().mapItemsWithoutRule(reach, Optional.of(ItemKind.RECORD), Optional.empty(), ALL).answer()
                .stream().map(item -> item.record().number()).toList();
    }

    // Rules

    @Test
    void aRuleShowsWhatIsInForceAndWhatWaits() {
        var other = source.desks.inForce("other", EVERYWHERE);
        var first = source.desks.inForce("first", IN_APPLE);
        var content = new Content("sec\u200cond", "because", Priority.P2, IN_BANANA, DeskFixture.kinds("build"),
                Set.of("src"), List.of(new Link.ComesFrom("a talk"), against(other)));
        var second = source.owner.proposeVersion(first.rule(), content);

        assertEquals(new OverviewRule(first.rule(), true, 0, 1, List.of(
                new ShortVersion(first.version(), 1, State.IN_FORCE, Priority.P0, IN_APPLE, Set.of(), Set.of(),
                        new Beginning("first", false), Optional.empty()),
                new ShortVersion(second.version(), 2, State.WAITING, Priority.P2, IN_BANANA,
                        DeskFixture.kinds("build"), Set.of(Reason.Field.TEXT), new Beginning("sec\u200cond", false),
                        Optional.of(new Beginning("a talk", false))))), rule(first.rule()));
    }

    @ParameterizedTest
    @CsvSource({"200, false", "201, true"})
    void onlyTheBeginningOfATextIsGiven(int length, boolean isCut) {
        var text = "a" + CHEESE.repeat(length - 1);
        var beginning = new Beginning("a" + CHEESE.repeat(199), isCut);
        var rule = source.desks.inForce(text, IN_APPLE, new Link.ComesFrom(text));

        var shown = rule(rule.rule()).versions().getFirst();

        assertEquals(beginning, shown.text());
        assertEquals(Optional.of(beginning), shown.source());
    }

    @Test
    void aRuleThatEndedShowsItsNewestVersionAndNothingElse() {
        source.put(1, "Accepted.", "We do.").read();
        var other = source.desks.inForce("other", IN_APPLE);
        var ended = from("ended", 1);
        source.owner.yes(ended.version());
        var last = source.owner.proposeVersion(ended.rule(), content("last", IN_APPLE, against(other)));
        source.owner.no(last.version());
        source.owner.withdraw(ended.version());

        var shown = rule(ended.rule());

        assertEquals(List.of(false, 0, 0), List.of(shown.isCurrent(), shown.itemsUsed(), shown.clashes()));
        assertEquals(List.of(last.version()), shown.versions().stream().map(ShortVersion::id).toList());
        assertEquals(List.of(), desk().mapItemsOf(ended.rule(), Optional.empty(), ALL).orElseThrow().answer());
        assertEquals(List.of(), desk().mapClashesOf(ended.rule(), Optional.empty(), ALL).orElseThrow().answer());
    }

    @Test
    void whatThereIsNotIsEmpty() {
        source.put(1, "Accepted.", "We do.").read();
        var unknown = new ItemId(new UUID(9, 4));

        assertEquals(Optional.empty(), desk().mapRule(NO_RULE));
        assertEquals(Optional.empty(), desk().mapItemsOf(NO_RULE, Optional.empty(), ALL));
        assertEquals(Optional.empty(), desk().mapClashesOf(NO_RULE, Optional.empty(), ALL));
        assertEquals(Optional.empty(), desk().mapItem(unknown));
        assertEquals(Optional.empty(), desk().mapRulesFrom(unknown, Optional.empty(), ALL));
        assertEquals(List.of(), desk().mapRulesFrom(id(1), Optional.empty(), ALL).orElseThrow().answer());
        assertEquals(Optional.empty(), desk().mapHanging(unknown, true, Optional.empty(), ALL));
        assertEquals(List.of(), desk().mapHanging(id(1), true, Optional.empty(), ALL).orElseThrow().answer());
    }

    /** The second part begins after the rule in the middle, which still is the one that the first rule hangs on. */
    @Test
    void whatHangsOnAnItemComesWithItsRulesAndInParts() {
        source.put(1, "Accepted.", "We do.").read();
        var origin = from("origin", 1);
        source.owner.yes(origin.version());
        var exception = source.desks.inForce("exception", IN_APPLE, part(origin.version()));
        var clashing = source.desks.inForce("clashing", IN_BANANA, against(exception));
        var last = new Hanging(rule(clashing.rule()), 3, Optional.of(exception.rule()), JoinedBy.CLASH);
        var middle = new Hanging(rule(exception.rule()), 2, Optional.of(origin.rule()), JoinedBy.REPLACES_PART);
        var first = new Hanging(rule(origin.rule()), 1, Optional.empty(), JoinedBy.COMES_FROM);

        assertEquals(List.of(last, middle), hanging(true, Optional.empty(), 2));
        assertEquals(List.of(first), hanging(true, Optional.of(exception.rule()), 2));
        assertEquals(List.of(middle, first), hanging(false, Optional.empty(), 2));
    }

    private List<Hanging> hanging(boolean withClashes, Optional<RuleId> after, int most) {
        return desk().mapHanging(id(1), withClashes, after, most).orElseThrow().answer();
    }

    /** issue 32, criterion 4. */
    @Test
    void aRuleHasItsItemsAndItsClashesInBothDirections() {
        source.put(1, "Accepted.", "We do.").put(2, "Accepted.", "We do.").read();
        var older = source.desks.inForce("older", IN_APPLE);
        var rule = from("rule", 1);
        source.owner.yes(rule.version());
        var next = source.apple.proposeVersion(rule.rule(), content("next", IN_APPLE, against(older)), List.of(),
                (_, _) -> {}, Optional.of(source.report(2))).own();
        var newer = source.desks.inForce("newer", IN_BANANA, new Link.Contradicts(rule.rule()));

        assertEquals(List.of(new Clash(rule(newer.rule()), SaidBy.OTHER), new Clash(rule(older.rule()), SaidBy.THIS)),
                desk().mapClashesOf(rule.rule(), Optional.empty(), ALL).orElseThrow().answer());
        assertEquals(List.of(new Clash(rule(rule.rule()), SaidBy.OTHER)),
                desk().mapClashesOf(older.rule(), Optional.empty(), ALL).orElseThrow().answer());
        assertEquals(List.of(2, 1), desk().mapItemsOf(rule.rule(), Optional.empty(), ALL).orElseThrow().answer()
                .stream().map(item -> item.record().number()).toList());
        assertEquals(List.of(rule(rule.rule())),
                desk().mapRulesFrom(id(2), Optional.empty(), ALL).orElseThrow().answer());
        assertEquals(next.version(), rule(rule.rule()).versions().getLast().id());
    }

    @Test
    void theRulesOfAChoiceAndTheNumbersComeInParts() {
        var kind = new GroupKey.OfKind(Optional.of(new WorkKind("build")));
        var none = new GroupKey.OfKind(Optional.empty());
        var apple = source.desks.yes(source.owner.proposeRule(withKinds(content("a", IN_APPLE), "build")));
        var banana = source.desks.inForce("b", IN_BANANA, against(apple));
        source.desks.inForce("c", IN_BANANA);
        var all = Choice.EVERYTHING;

        var rules = desk().mapRules(all, Optional.empty(), 2);
        var groups = desk().mapGroups(all, By.KIND, Optional.of(none), ALL);
        var pairs = desk().mapConnections(all, By.KIND, Optional.empty(), ALL);

        assertEquals(2, rules.answer().size());
        assertEquals(List.of(rule(apple.rule())),
                desk().mapRules(all, Optional.of(banana.rule()), 2).answer());
        assertEquals(new Numbers(3, 0, 1, 0, Optional.of(new Numbers.Held(0, 0))), groups.answer().total());
        assertEquals(List.of(kind), groups.answer().part().stream().map(group -> group.key()).toList());
        assertEquals(List.of(new PairKey(none, kind)), pairs.answer().stream().map(pair -> pair.key()).toList());
        for (var answer : List.of(rules, groups, pairs)) {
            assertEquals(source.owner.history().size(), answer.position().upTo());
            assertTrue(answer.position().isNewest());
            assertEquals(Set.of(APPLE, BANANA), Set.copyOf(answer.projects().stream().map(Project::id).toList()));
        }
    }

    // What the link survives, and how a record stands

    /** issue 32: the file changes, and the owner says yes to the record again. */
    @Test
    void anItemShowsTheNewestTextOfItsRecord() {
        configure(open(TEAM));
        source.put(1, "Accepted.", "1. We do.\n2. We don't.").read();
        var rule = from("a", 1).rule();
        source.put(1, "draft", "Accepted.", "1. We do.\n2. We never do.").read();
        source.answer(1, true);

        var shown = item(id(1));
        assertEquals(new Item(ItemKind.RECORD, id(1)), shown.item());
        assertEquals(1, shown.rules());
        assertEquals(List.of(1, "team", true, "ADR-0001: Rule 1", path(1), "r3"), List.of(shown.record().number(),
                shown.record().source(), shown.record().inSettings(), shown.record().title(), shown.record().file(),
                shown.record().revision()));
        assertEquals(Optional.of("https://git.example/r3/" + path(1)), shown.record().link());
        assertEquals(Optional.of(text(1, "draft", "Accepted.", "1. We do.\n2. We never do.")), shown.record().text());
        assertEquals(List.of("1 COUNTS", "2 COUNTS"), decisions(shown.record()));
        assertTrue(shown.record().decisions().getFirst().unclear().stream()
                .anyMatch(why -> why.kind().words(why.number()).contains("do not agree")));
        // A list has all but the text.
        var inList = desk().mapItemsOf(rule, Optional.empty(), ALL).orElseThrow().answer().getFirst();
        assertEquals(Optional.empty(), inList.record().text());
        assertEquals(shown, withText(inList, shown.record().text()));
    }

    private static List<String> decisions(OfRecord record) {
        return record.decisions().stream().map(d -> SourceFixture.name(d.point()) + " " + d.how()).toList();
    }

    private static OverviewItem withText(OverviewItem item, Optional<String> text) {
        var of = item.record();
        return new OverviewItem(item.item(), item.rules(), new OfRecord(of.number(), of.source(), of.inSettings(),
                of.title(), of.file(), of.link(), of.decisions(), of.revision(), text));
    }

    /** The link stays when the owner refuses the record, and the owner still reads its text. */
    @Test
    void aRecordThatTheOwnerLeftOutIsStillThere() {
        source.put(1, "Accepted.", "We do.").read();
        var rule = from("a", 1).rule();
        source.put(1, "draft", "Accepted.", "We never do.").read();
        source.answer(1, false);

        assertEquals(List.of("whole LEFT_OUT"), decisions(item(id(1)).record()));
        assertEquals(Optional.of(text(1, "draft", "Accepted.", "We never do.")), item(id(1)).record().text());
        assertEquals(1, rule(rule).itemsUsed());
    }

    @Test
    void anItemSaysHowItsRecordStands() {
        source.put(1, "draft", "Accepted.", "We do.").put(2, "draft", "Draft.", "We do.")
                .put(3, "Accepted.", "We do.").put(4, "Accepted.", "We do.").put(5, "Accepted.\n\nSupersedes ADR-0004.",
                        "We do.").read();
        source.remove(3).read();
        assertEquals(List.of("whole WAITS"), decisions(item(id(1)).record()));
        assertEquals(List.of("whole NOT_ACCEPTED_YET"), decisions(item(id(2)).record()));
        assertEquals(List.of("whole WAITS"), decisions(item(id(3)).record()));
        assertEquals(Optional.of(text(3, "active", "Accepted.", "We do.")), item(id(3)).record().text());
        assertEquals(List.of(5), item(id(4)).record().decisions().getFirst().replacedBy());
        assertEquals(List.of(5, 4, 3, 2, 1), numbersWithoutRule(Optional.empty()));
    }

    /** Until the source is read under its new name, its entries are those under the old one. */
    @Test
    void aSourceWithANewNameShowsTheSameRecord() {
        source.put(1, "Accepted.", "We do.").read();
        var renamed = named("renamed");
        configure(open(renamed));

        var before = item(id(1)).record();
        source.on(renamed).put(1, "Accepted.", "We do more.").read();
        var after = item(id(1)).record();

        assertEquals(List.of("team", true, Optional.of("https://git.example/r1/" + path(1))),
                List.of(before.source(), before.inSettings(), before.link()));
        assertEquals(List.of("renamed", true, Optional.of("https://git.example/r3/" + path(1))),
                List.of(after.source(), after.inSettings(), after.link()));
        assertEquals(Optional.of(text(1, "active", "Accepted.", "We do more.")), after.text());
        assertEquals(List.of(1), numbersWithoutRule(Optional.empty()));
    }

    @Test
    void aRecordWhoseSourceWasRemovedKeepsItsLastText() {
        source.put(1, "Accepted.", "We do.").put(2, "Accepted.", "We do.").read();
        var rule = from("a", 1).rule();
        source.put(1, "Accepted.", "We do more.").read();
        configure();

        var shown = desk().mapItemsOf(rule, Optional.empty(), ALL).orElseThrow().answer().getFirst();

        assertEquals(id(1), shown.item().id());
        assertEquals(List.of("team", false, Optional.empty()),
                List.of(shown.record().source(), shown.record().inSettings(), shown.record().link()));
        assertEquals(Optional.of(text(1, "active", "Accepted.", "We do more.")), item(id(1)).record().text());
        assertEquals(List.of(), numbersWithoutRule(Optional.empty()));
    }

    /** Another folder, branch, address or project is another place, and another number is another record. */
    @Test
    void theLinkLeadsToTheOldRecordWhenItsPlaceOrItsNumberChanges() {
        source.put(1, "Accepted.", "We do.").read();
        var rule = from("a", 1).rule();
        var moved = new SourceKey("team", TEAM.address(), TEAM.branch(), TEAM.folder(), Optional.of(APPLE));
        configure(open(moved));
        source.on(moved).remove(1).put("adr/0001-r.md", text(2, "active", "Accepted.", "We do.")).read();

        assertEquals(List.of(id(1)), desk().mapItemsOf(rule, Optional.empty(), ALL).orElseThrow().answer()
                .stream().map(item -> item.item().id()).toList());
        assertEquals(Optional.empty(), item(id(1)).record().link());
        assertEquals(List.of(2), numbersWithoutRule(Optional.of(IN_APPLE)));
        assertEquals(List.of(), numbersWithoutRule(Optional.of(EVERYWHERE)));
        assertEquals(0, item(ItemId.ofRecord(moved, 2)).rules());
    }

    /** Two sources read one place: the first in the settings that has the record shows it. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theFirstSourceThatHasTheRecordShowsIt(boolean isReadByBoth) {
        var first = named("first");
        var second = named("second");
        configure(new Source(first, false, Optional.empty()), open(second));
        source.put(1, "Accepted.", "We do.");
        if (isReadByBoth) {
            source.readOnce(first);
        }
        source.readOnce(second);

        var shown = item(id(1)).record();

        assertEquals(isReadByBoth ? "first" : "second", shown.source());
        // The link has the form of the first source that reads the place, whoever has the entry.
        assertEquals(Optional.of(TEAM.address() + " r1 " + path(1)), shown.link());
    }

    /** issue 32, criterion 6. */
    @Test
    void aRecordComesBackToTheListWhenItsRuleEnds() {
        source.put(1, "Accepted.", "We do.").read();
        assertEquals(List.of(1), numbersWithoutRule(Optional.empty()));
        var rejected = from("a", 1);
        assertEquals(List.of(), numbersWithoutRule(Optional.empty()));
        source.owner.no(rejected.version());
        assertEquals(List.of(1), numbersWithoutRule(Optional.empty()));
        var again = from("b", 1);
        source.owner.yes(again.version());
        assertEquals(List.of(), numbersWithoutRule(Optional.empty()));
        source.desks.inForce("c", IN_APPLE, whole(again.version()));
        assertEquals(List.of(1), numbersWithoutRule(Optional.empty()));
    }
}
