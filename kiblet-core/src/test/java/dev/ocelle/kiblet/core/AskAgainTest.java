// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.SourceFixture.TEAM;
import static dev.ocelle.kiblet.core.SourceFixture.key;
import static dev.ocelle.kiblet.core.SourceFixture.path;
import static dev.ocelle.kiblet.core.SourceFixture.says;
import static dev.ocelle.kiblet.core.SourceFixture.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.Store;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A text that the owner left out never counts again without a new answer, except in the ways that the guide names. A
 * refused text has the word "zebra": while Kiblet waits for the answer, no agent may get it. Each reading here is done
 * again and must add nothing.
 */
class AskAgainTest {

    private static final String REPORT_LEFT_OUT = "You left out the text that was last reported, or a sentence in it, "
            + "before, here or in a source whose answers also count here. So Kiblet asks before it counts again.";
    private static final String BEFORE = "You left out this text, or a sentence in it, before, here or in a source "
            + "whose answers also count here. So Kiblet asks before it counts again. A yes lets it count, a no leaves "
            + "it out again.";
    private static final String STATUSES = "The page status and the text of \"Status\" do not agree.";
    private static final String GONE = "Its file is gone or broken, or two files have its number.";
    private static final String AGAIN = " A yes gives agents again what was last reported.";
    private static final String NOTHING = " A yes gives agents nothing.";
    private static final String NEWER = " The text shown here is newer: it is not that text.";
    private static final String ZEBRA = "We paint each zebra.";
    private static final String TWO = "1. One.\n2. Two zebras.";
    private static final String ASKS_1 = "Accepted. Reverses decision 1 of ADR-0001 for now.";
    private static final String ASKS_2 = "Accepted. Reverses decision 2 of ADR-0001 for now.";
    private static final String UNCLEAR = " This decision is superseded by ADR-0009.";
    /** Another name for the files of {@code TEAM}. */
    private static final SourceKey SIBLING = over(TEAM, "sibling", Optional.empty());

    private final SourceFixture source = new SourceFixture();

    private AskAgainTest clear(String decision) {
        source.put(1, "Accepted.", decision).read();
        return this;
    }

    /** The two statuses do not agree. */
    private AskAgainTest unclear(String decision) {
        source.put(1, "draft", "Accepted.", decision).read();
        return this;
    }

    private void refuse(String decision) {
        unclear(decision);
        no();
    }

    private void yes() {
        source.answer(1, true);
    }

    private void no() {
        source.answer(1, false);
    }

    private void configure(SourceKey... keys) {
        source.configure(Stream.of(keys).map(key -> new Source(key, false, Optional.empty())).toArray(Source[]::new));
        source.on(keys[0]);
    }

    private static SourceKey over(SourceKey files, String name, Optional<ProjectId> project) {
        return new SourceKey(name, files.address(), files.branch(), files.folder(), project);
    }

    private static Source with(SourceKey key, boolean isOpen) {
        return new Source(key, isOpen, Optional.empty());
    }

    private AskAgainTest on(SourceKey key) {
        source.on(key);
        return this;
    }

    private void assertNoZebra() {
        for (var desk : List.of(source.apple, source.banana)) {
            var reports = desk.reports().toString();
            assertFalse(reports.toLowerCase(Locale.ROOT).contains("zebra"), reports);
        }
    }

    /** One question about these points, only because they were left out before, and nothing of it for agents. */
    private void assertAsksAgain(String points) {
        assertEquals(List.of("1: " + points), source.questions());
        assertEquals(Stream.of(points.split(", ")).map(point -> point + ": " + BEFORE).toList(), source.reasons(1));
        assertNoZebra();
    }

    /** None about record 1. */
    private void assertNoQuestion() {
        assertEquals(List.of(), source.questions().stream().filter(question -> question.startsWith("1:")).toList());
    }

    /** What the first project gets of record 1. */
    private WaitingReport told() {
        return source.apple.reports().stream().filter(report -> report.record().number() == 1).findFirst()
                .orElseThrow();
    }

    /** All of it counts and is given with its words. */
    private void assertGiven(String decision) {
        assertNoQuestion();
        assertTrue(told().record().text().orElseThrow().contains(decision), told().toString());
        assertTrue(told().record().decisions().stream().allMatch(d -> d.how() == How.COUNTS),
                told().toString());
        assertEquals(List.of(), RecordsTest.unclear(told()).stream().filter(why -> why.contains("LEFT_OUT")).toList());
    }

    /** Later readings that do not touch the words ask nothing. */
    private void assertStaysQuiet(String decision) {
        source.put(path(1), text(1, "active", "Accepted.", decision) + "\n## Context\n\nMore.\n").read();
        assertNoQuestion();
        source.put(path(1), text(1, "durable", "Accepted. In May.", decision).replace("Rule 1", "Rule one")).read();
        assertNoQuestion();
        source.remove(1).put("adr/moved.md", text(1, "active", "Accepted.", decision)).read();
        assertNoQuestion();
        source.files.remove("adr/moved.md");
    }

    // V1: the file is repaired

    static List<String> repairedDecisions() {
        return List.of(ZEBRA, "**We paint** each zebra.", "We paint\neach zebra", "- We paint each zebra!");
    }

    /** issue 37, criteria 1 and 4: V1. The status is repaired, and then also the form. */
    @ParameterizedTest
    @MethodSource("repairedDecisions")
    void aRepairedStatusAsksAndAYesIsTheLastWord(String repaired) {
        refuse(ZEBRA);

        clear(repaired).assertAsksAgain("whole");

        yes();
        assertGiven(repaired);
        assertStaysQuiet(repaired);
        assertGiven("");
    }

    /** issue 37, criterion 4: after a no the text stays out, and nobody asks. */
    @Test
    void afterAnotherNoNobodyAsksAboutTheSameText() {
        refuse(ZEBRA);
        clear(ZEBRA);

        no();

        assertStaysQuiet(ZEBRA);
        assertNoZebra();
        clear("Something else counts.").assertGiven("Something else counts.");
    }

    /** issue 37, criterion 1: V1. The sentence that was not clear goes, or moves out of the section. */
    @ParameterizedTest
    @CsvSource({"''", "'\n\n## Context\n\nThis decision is superseded by ADR-0009.'"})
    void anUnclearSentenceThatLeavesTheDecisionAsks(String more) {
        clear(ZEBRA + UNCLEAR);
        no();

        clear(ZEBRA + more).assertAsksAgain("whole");
    }

    /** A record that counted, and only its status broke: the owner said no to exactly these words. */
    @Test
    void aStatusThatBrokeAndIsRepairedAsks() {
        clear(ZEBRA);
        refuse(ZEBRA);

        clear(ZEBRA).assertAsksAgain("whole");
    }

    // V2 and V3: another record changes, the file comes back

    /** issue 37, criterion 2: V2, for a whole record and for one decision, which alone waits. */
    @ParameterizedTest
    @CsvSource({"'We paint each zebra.',Accepted. Reverses ADR-0001 for now.,whole",
            "'1. One.\n2. Two zebras.',Accepted. Reverses decision 2 of ADR-0001 for now.,2"})
    void aRecordThatNoLongerMakesItUnclearAsks(String decision, String status, String points) {
        source.put(2, status, "We do.");
        clear(decision);
        no();

        source.put(2, "Accepted.", "We do.").read();

        assertAsksAgain(points);
        if (points.equals("2")) {
            assertEquals("1 NEW: 1 COUNTS, 2 WAITS", says(told()));
            assertEquals(List.of(Optional.of("One."), Optional.empty()),
                    told().record().decisions().stream().map(WaitingReport.Decision::words).toList());
        }
        yes();
        assertGiven(decision);
    }

    /** issue 37, criterion 2: V3, also with an older yes to the missing file. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aFileThatComesBackAsks(boolean yesBefore) {
        clear(ZEBRA);
        if (yesBefore) {
            source.remove(1).read();
            yes();
            clear(ZEBRA).assertGiven(ZEBRA);
        }
        source.remove(1).read();
        no();
        assertNoZebra();

        clear(ZEBRA).assertAsksAgain("whole");

        yes();
        assertGiven(ZEBRA);
        assertStaysQuiet(ZEBRA);
    }

    /** V3: the no was about the text of the last report and about the newer one. */
    @ParameterizedTest
    @ValueSource(strings = {ZEBRA, "We feed each zebra."})
    void aNoToAMissingFileIsAboutBothTexts(String back) {
        clear(ZEBRA).unclear("We feed each zebra.");
        source.remove(1).read();
        no();

        clear(back).assertAsksAgain("whole");
    }

    /** What had ended before is not refused by a no to the missing file: no question was about it. */
    @Test
    void aTextThatHadEndedBeforeTheFileWasGoneCountsAgain() {
        clear("We do.");
        source.put(1, "active", "Proposed.", "We do.").read();
        unclear(ZEBRA);
        source.remove(1).read();
        assertEquals(List.of("whole: " + STATUSES, "whole: " + GONE + NOTHING), source.reasons(1));
        no();

        clear("We do.").assertGiven("We do.");
    }

    /** A yes to a missing file is a yes to the last report and to nothing newer. */
    @Test
    void aYesToAMissingFileLetsNoNewerTextCount() {
        clear("We do.");
        refuse(ZEBRA);
        unclear(ZEBRA + " And we wash it.");
        source.remove(1).read();
        yes();

        clear(ZEBRA).assertAsksAgain("whole");
        clear("We do.").assertGiven("We do.");
    }

    // V4: the list is numbered anew

    /** issue 37, criterion 1: V4. Refused is the text, whatever its number, and only that decision is asked about. */
    @ParameterizedTest
    @CsvSource({"'1. Two zebras.\n2. One.',1", "'1. New.\n2. One.\n3. Two zebras.',3", "'1. One. Two zebras.',1",
            "'1. New.\n2. One.\n   - Two zebras',2", "'One. Two zebras.',whole", "'1. Two zebras. Two zebras.',1"})
    void aRefusedDecisionIsFoundUnderAnotherNumber(String list, String point) {
        source.put(2, ASKS_2, "We do.");
        clear(TWO);
        no();

        source.put(2, "Accepted.", "We do.");
        clear(list).assertAsksAgain(point);

        yes();
        assertGiven(list);
    }

    /** A list that is numbered anew after a no to the new question gives no new one, however often. */
    @Test
    void aNoHoldsAlsoUnderAnotherNumber() {
        source.put(2, ASKS_2, "We do.");
        clear(TWO);
        no();
        source.put(2, "Accepted.", "We do.").read();
        no();

        for (var list : List.of("1. New.\n2. One.\n3. Two zebras.", "1. Two zebras.\n2. One.", TWO)) {
            clear(list).assertNoQuestion();
            assertNoZebra();
            assertTrue(says(told()).contains("LEFT_OUT"), says(told()));
        }
    }

    /** A decision that nobody refused counts beside those that were, and asks nothing again. */
    @Test
    void aClearDecisionBesideRefusedOnesCounts() {
        refuse("1. One zebra.\n2. Two zebras.");
        clear("1. One zebra.\n2. Two zebras.").assertAsksAgain("1, 2");
        no();

        clear("1. One zebra.\n2. Two zebras.\n3. Three.").assertNoQuestion();

        assertEquals("1 NEW: 1 LEFT_OUT, 2 LEFT_OUT, 3 COUNTS", says(told()));
        assertNoZebra();
    }

    /** One of two texts in an open question changes: the question goes on for the other one. */
    @Test
    void anOpenQuestionGoesOnForWhatIsLeft() {
        refuse("1. One zebra.\n2. Two zebras.");
        clear("1. One zebra.\n2. Two zebras.");
        var question = source.question(1).id();

        clear("1. One.\n2. Two zebras.").assertAsksAgain("2");

        assertEquals(question, source.question(1).id());
        no();
        clear("1. One zebra.\n2. Two zebras.").assertAsksAgain("1, 2");
    }

    /** A sentence that also stands in a decision that was not left out does not make a text refused. */
    @Test
    void aSentenceOfTwoDecisionsIsRefusedOnlyWithBoth() {
        source.put(2, ASKS_2, "We do.");
        clear("1. We measure. One.\n2. We measure. Two zebras.");
        no();
        source.put(2, "Accepted.", "We do.");

        clear("1. We measure.").assertGiven("We measure.");
        clear("1. We measure. Two zebras.").assertAsksAgain("1");
    }

    /**
     * issue 37: decision 1 has the sentence of decision 2 too. A no to decision 2 is about its words all the same,
     * whether decision 1 has ended before, still counts, or ends later.
     */
    @ParameterizedTest
    @ValueSource(strings = {"another record", "status", "ended later"})
    void aSentenceOfAnotherDecisionTakesNothingFromTheNo(String why) {
        var list = "1. We measure. Two zebras.\n2. Two zebras.\n3. Three.";
        var ends = "Accepted. Supersedes decision 1 of ADR-0001.";
        source.put(3, why.equals("ended later") ? "Accepted." : ends, "We do.");
        if (why.equals("status")) {
            unclear(list);
        } else {
            source.put(2, ASKS_2, "We do.");
            clear(list);
        }
        no();

        source.put(2, "Accepted.", "We do.").put(3, ends, "We do.");
        clear(list);

        assertEquals(List.of("1: " + (why.equals("status") ? "2, 3" : "2")), source.questions());
        assertTrue(source.reasons(1).contains("2: " + BEFORE), source.reasons(1).toString());
        assertNoZebra();
        yes();
        assertNoQuestion();
    }

    // issue 37, criterion 6: new texts

    /** issue 37, criterion 6: another word, sentence, line of code or target of a link makes a new text. */
    @ParameterizedTest
    @CsvSource({"We paint each horse.", "We paint each zebra. And we wash it.",
            "'We paint each zebra.\n\n```\nblue\n```'", "We paint each [zebra](b.md)."})
    void aNewTextIsTreatedAsOnMain(String changed) {
        refuse(ZEBRA);

        clear(changed).assertGiven(changed);

        unclear(changed);
        assertEquals(List.of("whole: " + STATUSES), source.reasons(1));
    }

    /** Code and links are part of a text: the same ones are asked about, others are new. */
    @ParameterizedTest
    @CsvSource({"'Run:\n\n```\nzebra 1\n```','Run:\n\n```\nzebra 2\n```'", "See [zebra](a.md).,See [zebra](b.md)."})
    void codeAndLinksArePartOfAText(String refused, String changed) {
        refuse(refused);
        clear(refused).assertAsksAgain("whole");

        clear(changed).assertGiven(changed);
    }

    /** What a reader does not see of a block of code makes no new text; a changed line does. */
    @ParameterizedTest
    @ValueSource(strings = {"```sh\nrun zebra\n```", "~~~ sh -x\nrun zebra\n~~~", "```\nrun zebra  \t\n```",
            "```sh\nrun zebra", "    run zebra"})
    void theLanguageOfCodeAndSpacesAtTheEndOfALineMakeNoNewText(String code) {
        refuse("Run:\n\n```\nrun zebra\n```");

        clear("Run:\n\n" + code).assertAsksAgain("whole");

        var changed = "Run:\n\n" + code.replace("run zebra", "run horse");
        clear(changed).assertGiven(changed);
    }

    @Test
    void aTextThatIsOnlyTheFirstLineOfCodeAsksToo() {
        refuse("```zebra may\n```");

        clear("```zebra may\n```").assertAsksAgain("whole");
    }

    /** issue 37, criterion 6: a new decision counts at once, those that were refused wait. */
    @Test
    void aNewDecisionBesideARefusedOneCountsAtOnce() {
        refuse("1. One zebra.");

        clear("1. One zebra.\n2. Two.").assertAsksAgain("1");

        assertEquals("1 NEW: 1 WAITS, 2 COUNTS", says(told()));
    }

    /** issue 37: marks around the words make no new text, whether they are taken away or added. */
    @ParameterizedTest
    @ValueSource(strings = {"~~We paint each zebra.~~", "~We paint each zebra.~", "We ~~paint~~ each zebra.",
            "~~We paint~~ each zebra.", "<del>We paint each zebra.</del>", "<S>We paint</S> each zebra.",
            "<strike class=\"a\">We paint</strike> each zebra.", "We <u>paint</u> <ins>each</ins> zebra.",
            "<b>We</b> <mark>paint</mark> <kbd>each</kbd> zebra.", "We `paint` each zebra.",
            "We **paint** _each_ zebra.", "We <dfn>paint</dfn> <cite>each</cite> zebra.",
            "We <q>paint</q> <abbr>each</abbr> ze<wbr>bra.", "<h2>We paint each zebra.</h2>",
            "<blockquote>We paint each zebra.</blockquote>", "We <span title=\"a>b\">paint</span> each zebra.",
            "We paint&nbsp;each &#122;ebr&#x61;.", "We paint<br>each zebra.", "We paint each zebra\\.",
            "> We paint each zebra.", "### We paint each zebra.", "- [ ] We paint each zebra.",
            "- [x] We paint each zebra.", "- We paint each zebra.", "| We paint each zebra. |\n|---|"})
    void marksMakeNoNewText(String marked) {
        refuse(marked);
        clear(ZEBRA).assertAsksAgain("whole");

        yes();
        refuse(ZEBRA);
        source.put(1, "Accepted.", marked).read();
        assertEquals(List.of("1: whole"), source.questions());
        assertTrue(source.reasons(1).contains("whole: " + BEFORE), source.reasons(1).toString());
        assertNoZebra();
    }

    /** issue 37: a mark that a reader sees, or a sign in code, is part of the text. */
    @ParameterizedTest
    @ValueSource(strings = {"We paint each &lt;b>zebra.", "We paint each `<b>`zebra.", "We paint each \\<b>zebra.",
            "We paint each <zebra>.", "We paint each ~zebra."})
    void whatAReaderSeesMakesANewText(String changed) {
        refuse(ZEBRA);

        clear(changed).assertGiven(changed);
    }

    /** issue 37: a no is about a sentence too that stood only in a decision that had ended beside the refused one. */
    @Test
    void aRefusedDecisionThatLosesASentenceIsFoundBesideAnEndedOne() {
        source.put(2, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.");
        refuse("1. We walk. We paint each zebra.\n2. We paint each zebra.");

        clear("1. We paint each zebra.\n2. Two.");

        assertEquals(List.of("1: 1"), source.questions());
        assertTrue(source.reasons(1).contains("1: " + BEFORE), source.reasons(1).toString());
        assertNoZebra();
    }

    /** issue 37: words that are struck out can turn the meaning, so a yes to them ends no no to the text without. */
    @ParameterizedTest
    @ValueSource(strings = {"We may ~~not~~ paint a zebra.", "We may ~not~ paint a zebra.",
            "We may <s>not</s> paint a zebra.", "We may <DEL>not</DEL> paint a zebra.",
            "We may <strike>not</strike> paint a zebra."})
    void aYesToStruckOutWordsIsNoYesToTheTextWithoutTheMarks(String struck) {
        var plain = "We may not paint a zebra.";
        refuse(plain);
        clear(struck).assertAsksAgain("whole");
        yes();
        assertGiven(struck);
        assertStaysQuiet(struck);

        clear(plain).assertAsksAgain("whole");
        no();
        clear(struck).assertGiven(struck);
    }

    /** issue 37: tags strike out whatever stands between them, also other paragraphs, a list and code. */
    @ParameterizedTest
    @ValueSource(strings = {"We walk. <del>\n\n%s\n\n</del>", "We walk.\n\n- So <S>\n\n%s\n\n</S>",
            "We <strike>walk.\n\n%s\n\nWe sing.</strike>", "We walk. <del>\n\n%s"})
    void aYesToATextBetweenStrikingTagsIsNoYesToTheTextWithoutThem(String around) {
        for (var text : List.of("We paint a zebra.", "1. We paint a zebra.\n2. Two zebras.",
                "```\npaint a zebra\n```")) {
            var struck = around.formatted(text);
            var plain = struck.replaceAll("</?\\w+>", "");
            var points = text.startsWith("1") ? "1, 2" : "whole";
            var story = new AskAgainTest();
            story.refuse(plain);
            story.clear(struck).assertAsksAgain(points);
            story.yes();
            story.assertNoQuestion();

            story.clear(plain).assertAsksAgain(points);
        }
    }

    /** A closing tag with another name closes nothing, also not in another block. */
    @ParameterizedTest
    @ValueSource(strings = {"We may <del></s>not</del> paint zebras.", "We may <s></del>not</s> paint zebras.",
            "We may <strike></s></del>not</strike> paint zebras.", "We walk. <del>\n\n</s>We paint zebras.\n\n</del>"})
    void aYesToATextIsNoYesToWordsInTagsThatAnotherTagDoesNotClose(String struck) {
        var plain = struck.replaceAll("</?\\w+>", "");
        refuse(struck);
        clear(plain).assertAsksAgain("whole");
        yes();
        assertNoQuestion();

        clear(struck).assertAsksAgain("whole");
    }

    /** The same if a sentence more was refused, and beside a decision that has the sentence too and counts. */
    @Test
    void aYesToStruckOutWordsIsNoYesToAPartOfTheTextWithoutTheMarks() {
        var plain = "We may not paint a zebra.";
        var struck = "We may ~~not~~ paint a zebra.";
        refuse(plain + " We walk. We run.");
        clear(struck + " We walk.").assertAsksAgain("whole");
        yes();
        clear(plain).assertAsksAgain("whole");
        yes();

        source.put(2, ASKS_2, "We do.");
        clear("1. We sing. " + plain + "\n2. " + plain);
        no();
        source.put(2, "Accepted.", "We do.");
        clear("1. We sing. " + plain + "\n2. " + struck);
        assertEquals(List.of("1: 2"), source.questions());
        yes();
        clear("1. We sing. " + plain + "\n2. " + plain);
        assertEquals(List.of("1: 2"), source.questions());
    }

    /** issue 37: a text that has the sentence with and without the marks also says what was refused. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aRefusedSentenceIsFoundBesideTheSameOneWithStruckOutWords(boolean countedFirst) {
        var plain = "We may not paint a zebra.";
        var struck = "We may ~~not~~ paint a zebra.";
        if (countedFirst) {
            clear(struck);
            refuse(plain);
        } else {
            refuse(plain);
            clear(struck);
            yes();
        }

        clear(struck + " " + plain).assertAsksAgain("whole");
        yes();
        clear(plain).assertGiven(plain);
        clear(struck).assertGiven(struck);
    }

    /** issue 37: a part of a refused text is found also if words were struck out at the no. */
    @Test
    void aPartOfARefusedTextWithStruckOutWordsIsFoundWithoutTheMarks() {
        refuse("We may ~~not~~ paint a zebra. We walk.");

        clear("We may not paint a zebra.").assertAsksAgain("whole");
    }

    /** issue 37: struck-out words in one decision take nothing from a yes to the other. */
    @Test
    void aYesBesideStruckOutWordsEndsTheNoToTheOtherSentences() {
        refuse("1. Lock doors. Use ink.\n2. We may not paint a zebra.");
        clear("1. Lock doors. Use ink.\n2. We may ~~not~~ paint a zebra.").assertAsksAgain("1, 2");
        yes();

        clear("1. Use ink.\n2. We may ~~not~~ paint a zebra.");
        assertNoQuestion();
        clear("1. Use ink.\n2. We may not paint a zebra.");
        assertEquals(List.of("1: 2"), source.questions());
    }

    /** issue 37: nothing of a no is left when each of its sentences got a yes since, together or not. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aNoEndsWhenEachSentenceOfItGotAYes(boolean both) {
        refuse("One zebra. Two zebras.");
        clear("1. One zebra.").assertAsksAgain("1");
        yes();
        if (both) {
            clear("1. Two zebras.").assertAsksAgain("1");
            yes();
        }

        clear("1. One zebra. Two zebras.");

        assertEquals(both ? List.of() : List.of("1: 1"), source.questions());
    }

    /** issue 37: a no to the one is an answer about the other too, and a yes ends a no to the same form. */
    @Test
    void aNoToStruckOutWordsIsAnswerEnoughForTheTextWithoutTheMarks() {
        var struck = "We may ~~not~~ paint a zebra.";
        refuse(struck);
        clear("We may not paint a zebra.").assertAsksAgain("whole");
        no();
        clear(struck).assertNoQuestion();
        assertNoZebra();

        refuse("1. " + struck + "\n2. Two.");
        clear("1. " + struck + "\n2. Two.");
        yes();
        clear(struck).assertGiven(struck);
    }

    // issue 37, criterion 5: a return

    /** issue 37, criterion 5. */
    @Test
    void theTextThatCountedReturnsWithoutAQuestion() {
        clear("We do.");
        refuse("We do. Also with a zebra.");

        clear("We do.").assertGiven("We do.");
        clear("We do. Also with a zebra.").assertAsksAgain("whole");
    }

    /** issue 37, criterion 5: decision 2 stands in both texts, and the no was to the whole list. */
    @Test
    void aListReturnsAsAWhole() {
        clear("1. One.\n2. Two.");
        refuse("1. One zebra.\n2. Two.");

        clear("1. One.\n2. Two.").assertGiven("2. Two.");
        assertEquals("1 NEW: 1 COUNTS, 2 COUNTS", says(told()));
    }

    /** Another record had replaced decision 2 all the time: the no left out all that still counted. */
    @Test
    void aListReturnsAlsoBesideAReplacedDecision() {
        source.put(2, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.");
        clear("1. One.\n2. Two.\n3. Three.");
        refuse("1. One zebra.\n2. Two.\n3. Three.");

        clear("1. One.\n2. Two.\n3. Three.");

        assertNoQuestion();
        assertEquals("1 NEW: 1 COUNTS, 2 NO_LONGER_COUNTS by 2, 3 COUNTS", says(told()));
    }

    /** Decision 1 has the same words and counts beside it, so the no to decision 2 is not about them. */
    @Test
    void aNoToOneOfTwoSameDecisionsLeavesTheOther() {
        clear("1. One.\n2. One.\n3. Three.");
        refuse("1. One.\n2. One.\n3. New.");
        clear("1. One.\n2. One.\n3. Three.");
        source.put(2, ASKS_2, "We do.").read();
        assertEquals(List.of("1: 2"), source.questions());

        no();
        source.read();

        assertNoQuestion();
        assertEquals("1 CHANGED: 1 COUNTS, 2 LEFT_OUT, 3 COUNTS", says(told()));
    }

    /** The no was to one decision with the words that had counted, so another list does not bring them back. */
    @Test
    void aListBringsBackNoWordsThatHadCountedAndGotANo() {
        clear("1. Two zebras.\n2. Two.");
        source.put(2, ASKS_1, "We do.").put(3, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.");
        clear("1. Two zebras.\n2. New.");
        assertEquals(List.of("1: 1"), source.questions());
        no();
        source.put(2, "Accepted.", "We do.");

        clear("1. Two zebras.\n2. Two.").assertAsksAgain("1");
    }

    /** issue 37: the words counted once and got a no with a new decision, then one by themselves: that one holds. */
    @Test
    void aListBringsBackNoWordsThatGotTwoNoes() {
        clear("1. Two zebras.\n2. Two.");
        refuse("1. Two zebras.\n2. New.");
        refuse("1. Two zebras.");

        clear("1. Two zebras.\n2. Two.").assertAsksAgain("1");
    }

    /** issue 37: the no to decision 2 alone has ended with the yes, so a later no to a changed list is not that one. */
    @Test
    void aListReturnsAfterAYesToTheDecisionThatWasRefusedAlone() {
        source.put(2, ASKS_2, "We do.");
        clear(TWO);
        no();
        source.put(2, "Accepted.", "We do.");
        clear(TWO).assertAsksAgain("2");
        yes();
        refuse("1. New.\n2. Two zebras.");

        clear(TWO).assertGiven("2. Two zebras.");
    }

    /** A sentence above the list was left out too. If it was new, the no was not about the words of the decision. */
    @ParameterizedTest
    @CsvSource({"Above.,1: 1", "New.,"})
    void aSentenceAboveTheListCanBeWhatWasRefused(String above, String question) {
        clear("Above.\n\n1. Two zebras.\n2. Two.");
        refuse(above + "\n\n1. Two zebras.");

        clear("Above.\n\n1. Two zebras.\n2. Two.");

        assertEquals(Stream.ofNullable(question).toList(), source.questions());
    }

    /** The section counted without the marks of a list, so none of its decisions counted. */
    @Test
    void aSectionWithoutAListBringsBackNoDecision() {
        clear("One. Two zebras.");
        refuse("1. One more.\n2. Two zebras.");

        clear("1. One.\n2. Two zebras.").assertAsksAgain("2");
    }

    /** A refused text comes back over a new text around it and a list made of that. */
    @Test
    void aRefusedTextDoesNotReturnOverAListMadeOfANewText() {
        refuse(ZEBRA);
        clear(ZEBRA);
        no();
        clear("Other. " + ZEBRA).assertGiven(ZEBRA);

        clear("1. Other.\n2. " + ZEBRA).assertAsksAgain("2");
        no();
        clear(ZEBRA);

        assertNoQuestion();
        assertNoZebra();
    }

    /** A no to one decision was about its own words, so the list does not bring it back. */
    @Test
    void aReturnedListBringsBackNoDecisionThatWasRefusedByItself() {
        clear("1. One.\n2. Two zebras.");
        source.put(2, ASKS_2, "We do.");
        clear("1. One.\n2. Two zebras.\n3. Three.");
        no();
        refuse("1. Other.\n2. Two zebras.");
        source.put(2, "Accepted.", "We do.");

        clear("1. One.\n2. Two zebras.").assertAsksAgain("2");
    }

    /** The last answer about the list was a no. That one decision counted in it later, after its own yes, is no yes. */
    @Test
    void aListThatWasRefusedReturnsOnlyAfterAYesToIt() {
        refuse("1. One.\n2. Two zebras.");
        clear("1. Two zebras.");
        yes();
        clear("1. One.\n2. Two zebras.");
        assertEquals(List.of("1: 1"), source.questions());
        refuse("1. Two zebras.\n2. New.");

        clear("1. One.\n2. Two zebras.");

        assertAsksAgain("1, 2");
    }

    /** The same sentences counted, but never as this decision. */
    @Test
    void aListWithOtherDecisionsIsNoReturn() {
        clear("1. One. Two zebras.\n2. One.");
        refuse("1. Two zebras.\n2. New.");

        clear("1. One.\n2. Two zebras.");

        assertEquals(List.of("1: 2"), source.questions());
        assertNoZebra();
    }

    // The last answer

    /** No, yes and no again, each about the same words. */
    @Test
    void theLastAnswerCounts() {
        refuse(ZEBRA);
        clear(ZEBRA);
        yes();
        unclear(ZEBRA);
        assertEquals(List.of("whole: " + STATUSES), source.reasons(1));
        no();

        clear(ZEBRA).assertAsksAgain("whole");

        yes();
        assertGiven(ZEBRA);
    }

    /** A no to all and later a yes to one: the other one stays refused. */
    /** issue 37: the owner said yes to each sentence of the longer text, so what is left of it counts. */
    @Test
    void aYesToALongerTextIsAlsoAboutTheRefusedSentenceInIt() {
        refuse(ZEBRA);
        unclear("We paint each zebra. And we wash it.");
        yes();

        clear(ZEBRA).assertGiven(ZEBRA);
    }

    @Test
    void aYesToOneDecisionLeavesTheOthersRefused() {
        refuse("1. One.\n2. Two zebras.");
        source.put(2, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.");
        clear("1. One.\n2. Two zebras.").assertAsksAgain("1");
        yes();
        source.put(2, "Accepted.", "We do.").read();

        assertEquals(List.of("1: 2"), source.questions());
        assertTrue(source.reasons(1).contains("2: " + BEFORE), source.reasons(1).toString());
        assertNoZebra();
    }

    /** A no about a longer text ends only with a yes to all of it. A yes about a text covers its parts then. */
    @Test
    void aYesToAWholeTextEndsTheNo() {
        refuse("We paint each zebra. We wash it.");
        clear("We paint each zebra. We wash it.");
        yes();

        clear(ZEBRA).assertGiven(ZEBRA);
    }

    /** issue 37, criterion 4: the yes was only about decision 1, and that decision loses a sentence. */
    @Test
    void aYesToAPartHoldsForWhatIsLeftOfIt() {
        refuse("1. One. More.\n2. Two zebras.");
        source.put(2, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.");
        clear("1. One. More.\n2. Two zebras.");
        assertEquals(List.of("1: 1"), source.questions());
        yes();

        clear("1. One.\n2. Two zebras.");

        assertNoQuestion();
        assertEquals("1 CHANGED: 1 COUNTS, 2 NO_LONGER_COUNTS by 2", says(told()));
        source.put(2, "Accepted.", "We do.").read();
        assertFalse(source.questions().isEmpty());
        assertNoZebra();
    }

    /** issue 37, criterion 4: each decision got a yes of its own, and then they are joined. */
    @Test
    void twoDecisionsThatEachGotAYesCountTogether() {
        refuse("1. One.\n2. Two.");
        clear("1. One.");
        yes();
        clear("1. Two.");
        yes();

        clear("1. One. Two.").assertGiven("One. Two.");
    }

    // FR-001: other reasons too

    /** One question with all reasons, in the own source and in a changed one. */
    @Test
    void aRefusedTextWithAnotherReasonGivesOneQuestionWithBoth() {
        source.put(2, "Accepted. Reverses ADR-0001 for now.", "We do.");
        clear(ZEBRA);
        no();
        source.put(2, "Accepted.", "We do.");

        unclear(ZEBRA);
        assertEquals(List.of("1: whole"), source.questions());
        assertEquals(List.of("whole: " + STATUSES, "whole: " + BEFORE), source.reasons(1));
        no();

        configure(SIBLING);
        source.read();
        assertEquals(List.of("whole: " + STATUSES, "whole: " + BEFORE), source.reasons(1));
        assertNoZebra();
        yes();
        assertEquals(List.of("whole: STATUSES"), RecordsTest.unclear(told()));
    }

    // V5 and siblings

    static List<SourceKey> changedSources() {
        return List.of(new SourceKey("other", TEAM.address(), "main", "adr", Optional.empty()),
                new SourceKey("team", "/repos/moved", "main", "adr", Optional.empty()),
                new SourceKey("team", TEAM.address(), "next", "adr", Optional.empty()),
                new SourceKey("team", TEAM.address(), "main", "docs", Optional.empty()));
    }

    /** issue 37, criterion 3: V5, one part of the source after the other, and back. */
    @ParameterizedTest
    @MethodSource("changedSources")
    void aChangedSourceAsksAtItsFirstReading(SourceKey changed) {
        refuse(ZEBRA);
        configure(changed);

        source.read();
        assertEquals(List.of("whole: " + STATUSES, "whole: " + BEFORE), source.reasons(1));
        assertNoZebra();
        no();

        configure(TEAM);
        clear(ZEBRA).assertAsksAgain("whole");
    }

    /** issue 37, criterion 3: the reason is gone from the files before the new source reads them. */
    @Test
    void aChangedSourceAsksAlsoIfItsFilesAreClear() {
        clear(ZEBRA);
        source.put(2, "Accepted. Supersedes ADR-0001.", "We do.").read();
        source.remove(2).read();
        no();
        source.answer(2, false);

        configure(SIBLING);
        source.read();

        assertAsksAgain("whole");
        yes();
        assertGiven(ZEBRA);
    }

    /** A second source over the same files. */
    @Test
    void aSecondSourceAsksForItself() {
        configure(TEAM, SIBLING);
        refuse(ZEBRA);

        on(SIBLING).clear(ZEBRA).assertAsksAgain("whole");
        no();
        on(TEAM).clear(ZEBRA).assertAsksAgain("whole");
    }

    /** issue 37, criterion 3: agents get only the other decision, whatever the refused one waits for. */
    @ParameterizedTest
    @CsvSource({"Accepted.,WAITS", "Accepted. Reverses decision 2 of ADR-0001 for now.,WAITS",
            "Accepted. Supersedes decision 2 of ADR-0001.,NO_LONGER_COUNTS by 2"})
    void ofAChangedSourceAgentsGetOnlyWhatCounts(String status, String how) {
        source.put(2, ASKS_2, "We do.");
        clear(TWO);
        no();
        configure(SIBLING);

        source.put(2, status, "We do.").read();

        assertEquals("1 NEW: 1 COUNTS, 2 " + how, says(told()));
        assertEquals(List.of(Optional.of("One."), Optional.empty()),
                told().record().decisions().stream().map(WaitingReport.Decision::words).toList());
        assertNoZebra();
        assertEquals(source.apple.reports(), source.banana.reports());
    }

    /** The sibling refused another text under this number: here a report is whole only while all of it counts. */
    @Test
    void aNoOfASiblingNarrowsAReportOfWhichNotAllCounts() {
        configure(TEAM, SIBLING);
        refuse(ZEBRA);

        on(SIBLING).clear("1. One.\n2. Two.");
        assertGiven("2. Two.");

        source.put(2, ASKS_2, "We do.").read();
        assertEquals("1 CHANGED: 1 COUNTS, 2 WAITS", says(told()));
        assertEquals(Optional.empty(), told().record().text());
        assertEquals(List.of(Optional.of("One."), Optional.empty()),
                told().record().decisions().stream().map(WaitingReport.Decision::words).toList());
    }

    /** The old report has words that its source never refused, and its newest entry has others. */
    @Test
    void aLaterNoHidesTheWordsOfAnOldReport() {
        configure(TEAM, SIBLING);
        on(SIBLING).clear(ZEBRA);
        source.put(1, "deprecated", "Deprecated.", ZEBRA).read();
        source.put(1, "deprecated", "Deprecated.", "We do.").read();
        assertTrue(told().record().text().orElseThrow().contains("zebra"), told().toString());

        on(TEAM).refuse(ZEBRA);

        assertEquals("1 NO_LONGER_COUNTS: whole NO_LONGER_COUNTS", says(told()));
        assertEquals(Optional.empty(), told().record().text());
        assertNoZebra();
        on(SIBLING);
        source.put(1, "deprecated", "Deprecated.", "We do.").read();
        assertNoZebra();
    }

    /** What the sibling got no to later is hidden at the next reading, also if it had ended here. */
    @Test
    void aLaterNoHidesWhatHadEndedHere() {
        configure(TEAM, SIBLING);
        source.put(2, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.");
        clear(TWO);
        on(SIBLING);
        source.put(2, ASKS_2, "We do.");
        clear(TWO);
        no();

        on(TEAM);
        source.put(2, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.");
        clear(TWO).assertNoQuestion();

        var ofTeam = source.apple.reports().stream().filter(report -> report.record().source().equals("team")
                && report.record().number() == 1).findFirst().orElseThrow();
        assertEquals("1 NEW: 1 COUNTS, 2 NO_LONGER_COUNTS by 2", says(ofTeam));
        assertNoZebra();
        source.remove(1).read();
        yes();
        assertNoZebra();
    }

    /** Two sources, one desk each. A yes here and a later no there, and the other way round. */
    @Test
    void theLastAnswerOfAllSiblingsCountsAtTheNextReading() {
        configure(TEAM, SIBLING);
        unclear(ZEBRA);
        yes();
        on(SIBLING).unclear(ZEBRA);
        assertEquals(List.of("whole: " + STATUSES), source.reasons(1));
        no();

        // The yes is older than the no, so it is not used, and Kiblet asks anew.
        on(TEAM);
        source.read();
        assertEquals(List.of("whole: " + STATUSES, "whole: " + BEFORE), source.reasons(1));
        assertNoZebra();
        yes();

        // The own no stays while its question is the same. Once that is gone, the later yes holds.
        on(SIBLING);
        source.read();
        assertNoQuestion();
        assertEquals(1, source.apple.reports().size());
        clear(ZEBRA).assertNoQuestion();
        assertEquals(2, source.apple.reports().size());
    }

    /** An open question gets the reason, with the same identifier, when the no of the sibling comes later. */
    @Test
    void anOpenQuestionGetsTheReasonLater() {
        configure(TEAM, SIBLING);
        unclear(ZEBRA);
        var question = source.question(1);
        on(SIBLING).unclear(ZEBRA);
        no();

        on(TEAM);
        assertEquals(0, source.read().questions());

        assertEquals(question.id(), source.question(1).id());
        assertNotEquals(question.entry(), source.question(1).entry());
        assertEquals(List.of("whole: " + STATUSES, "whole: " + BEFORE), source.reasons(1));
    }

    /** What counted in a sibling returns here too. */
    @Test
    void aReturnToWhatCountedInASiblingAsksNothing() {
        clear("We do.");
        refuse("We do. Also with a zebra.");
        configure(SIBLING);

        clear("We do.").assertGiven("We do.");
    }

    // A missing file and siblings

    /** The file is gone here and a yes gives its text; then the sibling gets a no. */
    @Test
    void aLaterNoOfASiblingAsksAboutAMissingFileAgain() {
        configure(TEAM, SIBLING);
        clear(ZEBRA);
        on(SIBLING).unclear(ZEBRA);
        on(TEAM);
        source.remove(1).read();
        yes();
        assertFalse(source.apple.reports().isEmpty());
        on(SIBLING);
        source.put(1, "draft", "Accepted.", ZEBRA).read();
        no();

        on(TEAM);
        assertEquals(1, source.remove(1).read().questions());

        assertEquals(List.of("whole: " + GONE + AGAIN, "whole: " + REPORT_LEFT_OUT), source.reasons(1));
        assertNoZebra();
        yes();
        assertEquals(1, source.apple.reports().size());
        source.read();
        assertNoQuestion();
    }

    /**
     * The same after a yes that gave the last report, which has an older text with the same words and in which
     * decision 1 waited. That report stays the last one: the new question is about it.
     */
    @Test
    void aLaterNoOfASiblingAsksAgainAboutTheLastReport() {
        configure(TEAM, SIBLING);
        clear("1. One.\n2. Two zebras.");
        source.put(2, ASKS_1, "We do.").read();
        source.put(2, "Accepted. Reverses ADR-0001 for now.", "We do.").read();
        source.put(2, "draft", "Accepted. Reverses ADR-0001 for now.", "We do.");
        clear("1. Two zebras.\n2. One.\n3. One.");
        source.remove(1).read();
        yes();
        assertEquals("1 CHANGED: 1 WAITS, 2 COUNTS", says(told()));
        on(SIBLING);
        refuse("1. Two zebras.\n2. One.\n3. One.");

        on(TEAM);
        source.remove(1).read();

        assertEquals(List.of("whole: " + GONE + AGAIN + NEWER, "whole: " + REPORT_LEFT_OUT),
                source.reasons(1).stream().filter(reason -> !reason.contains("ADR")).toList());
        yes();
        assertEquals("1 CHANGED: 1 WAITS, 2 COUNTS", says(told()));
    }

    /** Nothing of the list counts or waits, so nothing ends with its file. */
    @Test
    void aMissingFileOfAListThatIsLeftOutAsksNothing() {
        refuse("1. One zebra.\n2. Two.");
        clear("1. One zebra.\n2. Two.");
        no();

        for (int time = 0; time < 2; time++) {
            source.remove(1).read();
            assertNoQuestion();
            clear("1. One zebra.\n2. Two.");
            assertNoQuestion();
        }
        assertNoZebra();
    }

    /** The newest text is left out, but the yes gave agents the last report, which the sibling refuses later. */
    @Test
    void aLaterNoOfASiblingAsksAlsoBesideANewestTextThatIsLeftOut() {
        configure(TEAM, SIBLING);
        source.put(2, ASKS_1, "We do.");
        clear("1. One.\n2. Two zebras.");
        no();
        on(SIBLING);
        source.read();
        no();
        on(TEAM).unclear("1. New.");
        source.remove(1).read();
        yes();
        assertTrue(told().toString().contains("zebras"), told().toString());
        on(SIBLING);
        source.read();
        no();

        on(TEAM);
        source.read();

        assertTrue(source.questions().contains("1: whole"), source.questions().toString());
        assertNoZebra();
    }

    /** The no of the sibling comes first, and then the file goes: the question says it once, for a list too. */
    @ParameterizedTest
    @ValueSource(strings = {ZEBRA, "1. One zebra.\n2. Two zebras."})
    void theQuestionAboutAMissingFileSaysThatTheTextWasLeftOut(String decision) {
        configure(TEAM, SIBLING);
        clear(decision);
        on(SIBLING).unclear(decision);
        no();

        on(TEAM);
        source.remove(1).read();

        assertEquals(List.of("whole: " + GONE + AGAIN, "whole: " + REPORT_LEFT_OUT), source.reasons(1));
        assertEquals(1, source.questions().size());
    }

    /** It says so also if the question before the file was gone is answered, and in an open question later. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void itSaysSoAlsoAfterAnAnsweredQuestionAndLater(boolean goneFirst) {
        configure(TEAM, SIBLING);
        unclear(ZEBRA);
        yes();
        on(SIBLING).unclear(ZEBRA);
        if (goneFirst) {
            on(TEAM);
            source.remove(1).read();
            assertEquals(List.of("whole: " + GONE + AGAIN), source.reasons(1));
            source.put(1, "draft", "Accepted.", ZEBRA);
        }
        var before = goneFirst ? source.question(1).id() : null;
        on(SIBLING);
        source.read();
        no();

        on(TEAM);
        assertEquals(goneFirst ? 0 : 1, source.remove(1).read().questions());

        assertEquals(List.of("whole: " + GONE + AGAIN, "whole: " + REPORT_LEFT_OUT), source.reasons(1));
        assertTrue(before == null || before.equals(source.question(1).id()));
    }

    /** Only the last report comes back, so the question says nothing about a newer text that was refused. */
    @Test
    void theQuestionAboutAMissingFileSaysNothingAboutANewerText() {
        configure(SIBLING, TEAM);
        refuse(ZEBRA);
        on(TEAM).clear("We do.");
        clear(ZEBRA).assertAsksAgain("whole");
        source.remove(1).read();

        assertEquals(List.of("whole: " + GONE + AGAIN + NEWER), source.reasons(1));
        yes();
        assertGiven("We do.");
        clear(ZEBRA).assertAsksAgain("whole");
    }

    /** A refused decision that did not count in the last report brings no new question after a yes. */
    @Test
    void aYesToAMissingFileHoldsBesideARefusedDecision() {
        source.put(2, ASKS_2, "We do.");
        clear(TWO);
        no();
        source.remove(1).read();
        yes();

        source.read();

        assertNoQuestion();
        assertEquals("1 NEW: 1 COUNTS, 2 LEFT_OUT", says(told()));
        assertNoZebra();
    }

    /** After a yes to the missing file the sibling refuses a decision that only waited here. */
    @Test
    void aLaterNoHidesADecisionThatTheYesDidNotGive() {
        configure(TEAM, SIBLING);
        source.put(2, ASKS_2, "We do.");
        clear(TWO);
        on(SIBLING).clear(TWO);
        on(TEAM);
        source.remove(1).read();
        yes();
        on(SIBLING);
        source.put(1, "Accepted.", TWO).read();
        no();

        on(TEAM);
        source.remove(1).read();

        assertNoQuestion();
        assertNoZebra();
    }

    /** The answered question was about decision 2 only, so its no is not used for decision 1. */
    @Test
    void aNoIsNotUsedForATextThatTheSiblingRefusedWhileTheFileWasGone() {
        configure(TEAM, SIBLING);
        var list = "1. One zebra.\n2. Two zebras.";
        source.put(2, ASKS_2, "We do.");
        clear(list);
        no();
        source.put(2, "Accepted.", "We do.").read();
        no();
        source.remove(1).read();
        on(SIBLING);
        source.put(2, ASKS_1, "We do.");
        clear(list);
        no();
        on(TEAM);
        source.remove(1).put(2, "Accepted.", "We do.").read();

        clear(list).assertAsksAgain("1, 2");
    }

    /** The last report is that of the source whose file is gone, not of its sibling. */
    @Test
    void aNoToAMissingFileIsAboutTheLastReportOfItsOwnSource() {
        configure(TEAM, SIBLING);
        clear(ZEBRA);
        on(SIBLING).clear("We do.");
        on(TEAM);
        source.remove(1).read();
        no();

        clear("We do.").assertGiven("We do.");
        clear(ZEBRA).assertAsksAgain("whole");
    }

    // BD-3: another project

    static List<List<SourceKey>> otherSettings() {
        var ofApple = over(TEAM, "apples", Optional.of(APPLE));
        var ofBanana = over(TEAM, "bananas", Optional.of(BANANA));
        var all = over(TEAM, "all", Optional.empty());
        return List.of(List.of(ofApple, ofBanana), List.of(ofApple, all), List.of(all, ofApple));
    }

    /** V6, V10: neither questions nor reports depend on an answer in a source with another project setting. */
    @ParameterizedTest
    @MethodSource("otherSettings")
    void aNoSaysNothingToASourceWithAnotherProjectSetting(List<SourceKey> keys) {
        source.put(2, "Accepted. Reverses decision 1 of ADR-0003 for now.", "We do.").put(3, "Accepted.", "1. Three.");
        configure(keys.get(0), keys.get(1));
        source.put(1, "Accepted.", ZEBRA).read();
        on(keys.get(1));
        source.read();
        source.answer(3, true);
        var before = other(keys.get(1));

        on(keys.get(0));
        source.put(2, "draft", "Accepted. Reverses decision 1 of ADR-0003 for now.", "We do.");
        unclear(ZEBRA);
        no();
        source.answer(2, false);
        source.put(2, "Accepted. Reverses decision 1 of ADR-0003 for now.", "We do.");
        on(keys.get(1)).clear(ZEBRA);

        assertEquals(before.toString(), other(keys.get(1)).toString());
        assertTrue(before.toString().contains("zebra"), before.toString());
        assertTrue(before.toString().contains("Reverses decision 1 of ADR-0003"), before.toString());
    }

    /** What the owner and the projects see of a source. */
    private List<Object> other(SourceKey key) {
        return List.of(source.team().questions(), Stream.of(source.apple, source.banana)
                .map(desk -> desk.reports().stream().filter(report -> report.record().source().equals(key.name()))
                        .map(report -> List.of(says(report), report.record().text(), report.record().decisions()))
                        .toList()).toList());
    }

    // BD-4: which sources share answers

    private enum Other { OPEN, CLOSED, GONE }

    /** Each row for a source over the same files, and for three over others. */
    static List<Arguments> whoSharesAnswers() {
        var rows = new ArrayList<Arguments>();
        for (boolean isOpen : List.of(false, true)) {
            for (var other : Other.values()) {
                rows.add(Arguments.of(SIBLING, other, isOpen, other != Other.CLOSED || !isOpen));
                changedSources().stream().skip(1).forEach(files -> rows.add(Arguments.of(
                        over(files, "elsewhere", Optional.empty()), other, isOpen, other == Other.GONE && !isOpen)));
            }
        }
        return rows;
    }

    /** issue 37: whether a no counts in another source, for its question and for what each kind of project gets. */
    @ParameterizedTest
    @MethodSource("whoSharesAnswers")
    void aNoCountsOnlyInASourceThatSharesAnswers(SourceKey key, Other other, boolean isOpen, boolean isShared) {
        source.desks.setPublic(BANANA, true);
        configure(key);
        source.put(3, "draft", "Accepted.", "Three.");
        refuse(ZEBRA);
        source.answer(3, false);
        source.put(3, "Accepted.", "1. One.\n2. Two.").put(2, "Accepted. Reverses decision 2 of ADR-0003 for now.",
                "We do.");

        source.configure(other == Other.GONE ? new Source[] {with(TEAM, isOpen)}
                : new Source[] {with(TEAM, isOpen), with(key, other == Other.OPEN)});
        on(TEAM).clear(ZEBRA);

        if (isShared) {
            assertEquals(List.of("1: whole", "3: 2"), source.questions());
            assertEquals(List.of("whole: " + BEFORE), source.reasons(1));
        } else {
            assertEquals(List.of("3: 2"), source.questions());
        }
        for (var desk : isOpen ? List.of(source.apple, source.banana) : List.of(source.apple)) {
            var ofTeam = desk.reports().stream().filter(r -> r.record().source().equals("team")).toList();
            assertEquals(!isShared, ofTeam.stream().anyMatch(r -> r.record().number() == 1));
            assertEquals(!isShared, ofTeam.stream().filter(r -> r.record().number() == 3).findFirst().orElseThrow()
                    .record().title().isPresent());
        }
        assertEquals(isOpen, source.banana.reports().stream().anyMatch(r -> r.record().source().equals("team")));
    }

    /** issue 37: all that a public project gets is the same whether the closed source over these files has a no. */
    @Test
    void aPublicProjectNoticesNothingOfANoInAClosedSource() {
        assertEquals(ofAPublicProject(true), ofAPublicProject(false));
    }

    /** What it gets in each step while the closed source gets this answer. */
    private static List<String> ofAPublicProject(boolean yes) {
        var both = new AskAgainTest();
        var source = both.source;
        source.desks.setPublic(BANANA, true);
        source.configure(with(TEAM, true), with(SIBLING, false));
        source.put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.");
        both.on(TEAM).clear(TWO);
        var steps = new ArrayList<String>();
        steps.add(source.banana.reports().toString());
        both.on(SIBLING).clear(TWO);
        source.answer(1, yes);
        steps.add(source.banana.reports().toString());
        source.put(2, "Accepted. Supersedes ADR-0001 for some zebras.", "We do.");
        for (var decision : List.of(TWO, "1. One.", "1. One.\n2. Two zebras.\n3. Three.")) {
            both.on(TEAM).clear(decision);
            steps.add(source.banana.reports().toString() + source.team().questions());
        }
        assertTrue(steps.getLast().contains("some zebras"), steps.toString());
        return steps;
    }

    /** issue 37: a source that was closed keeps its old no when it is opened, also under a new name. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aNoOfAClosedSourceHoldsWhenItIsOpened(boolean isRenamed) {
        source.desks.setPublic(BANANA, true);
        refuse(ZEBRA);
        var opened = isRenamed ? SIBLING : TEAM;
        source.configure(with(opened, true));

        on(opened).clear(ZEBRA).assertAsksAgain("whole");
    }

    /** issue 37, V13: an open source that moves forgets its no, unless it moves while it is closed. */
    @Test
    void anOpenSourceThatMovesForgetsItsNoUnlessItIsClosedMeanwhile() {
        var moved = changedSources().get(1);
        source.configure(with(TEAM, true));
        refuse(ZEBRA);

        source.configure(with(moved, true));
        on(moved).clear(ZEBRA).assertGiven(ZEBRA);

        source.configure(with(moved, false));
        source.read();
        assertAsksAgain("whole");
        no();
        source.configure(with(moved, true));
        source.read();
        assertNoQuestion();
        assertNoZebra();
    }

    /**
     * issue 37: the files are as they were, but after a restart the no of an unrelated source counts here, because it
     * is no longer configured. A yes that came after it is the last word.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aRestartWithOtherSettingsFindsTheNoOfASourceThatIsGone(boolean isAnswered) {
        var unrelated = key("unrelated", Optional.empty());
        configure(unrelated, TEAM);
        refuse(ZEBRA);
        on(TEAM);
        if (isAnswered) {
            unclear(ZEBRA);
            assertEquals(List.of("whole: " + STATUSES), source.reasons(1));
            yes();
        } else {
            clear(ZEBRA);
        }
        assertGiven(ZEBRA);

        configure(TEAM);
        source.read();

        if (isAnswered) {
            assertGiven(ZEBRA);
        } else {
            assertAsksAgain("whole");
        }
    }

    /** issue 37: an open question says so, too, when a no counts here after a restart. */
    @Test
    void anOpenQuestionSaysAfterARestartThatTheTextWasLeftOut() {
        configure(key("unrelated", Optional.empty()), TEAM);
        refuse(ZEBRA);
        on(TEAM).unclear(ZEBRA);
        var question = source.question(1).id();

        configure(TEAM);
        source.read();

        assertEquals(List.of("whole: " + STATUSES, "whole: " + BEFORE), source.reasons(1));
        assertEquals(question, source.question(1).id());
    }

    // FR-006: sentences of a refused record

    /** Record 2 got its no only in the sibling. Its sentence about record 1 is not given here either. */
    @Test
    void aSentenceOfARecordThatOnlyASiblingRefusedIsNotGiven() {
        configure(TEAM, SIBLING);
        source.put(2, "draft", "Accepted. Supersedes ADR-0001 for some zebras.", "We do.");
        clear("We do.");
        source.answer(2, false);
        on(SIBLING);
        source.put(2, "Accepted. Supersedes ADR-0001 for some zebras.", "We do more.").read();
        yes();

        assertEquals(List.of("whole: ASKED 2"), RecordsTest.unclear(told()));
        assertTrue(source.team().reports().toString().contains("zebras"));
    }

    /** The own sentence, too: the yes to the missing file gives the first text, and its reasons are of the refused. */
    @Test
    void anOwnSentenceThatOnlyASiblingRefusedIsNotGivenWithAnotherText() {
        configure(SIBLING, TEAM);
        var refused = "We do. This decision is superseded by ADR-0009, the zebra.";
        clear("We do.");
        on(TEAM).clear(refused);
        no();
        on(SIBLING).clear(refused);
        source.remove(1).read();

        yes();

        assertEquals(List.of("whole: ITSELF", "whole: NO_FILE"), RecordsTest.unclear(told()));
        assertNoZebra();
    }

    // issue 37, criterion 7: old databases

    private void stored(int id, String text, String standings, Optional<ReportKind> report, int question,
            Optional<Boolean> answer) {
        stored(TEAM, id, text, standings, report, question, answer);
    }

    private void stored(SourceKey key, int id, String text, String standings, Optional<ReportKind> report,
            int question, Optional<Boolean> answer) {
        var entry = new Noticed(new EntryId(new UUID(7, id)), 1, path(1), "r0", text, "standings 1\n" + standings,
                report, question == 0 ? Optional.empty() : Optional.of(new QuestionId(new UUID(8, question))));
        store(key, entry, answer);
    }

    private void store(SourceKey key, Noticed entry, Optional<Boolean> answer) {
        if (answer.isPresent()) {
            source.store.change(new Owner(ALICE), changes -> {
                changes.answer(NOW, key, entry, answer.get());
                return null;
            });
        } else {
            source.store.change(key, changes -> {
                changes.noticed(NOW, entry);
                return null;
            });
        }
    }

    /**
     * issue 37, criterion 7. Entries as Kiblet wrote them before: a text that counted, a refused one that counts again,
     * and among them one that cannot be read today. The return after it is no question.
     */
    @Test
    void aRefusedTextThatCountsInAnOldDatabaseIsAskedAbout() {
        var draft = text(1, "draft", "Accepted.", ZEBRA);
        stored(1, text(1, "active", "Accepted.", "We do."), "whole COUNTS given\n", Optional.of(ReportKind.NEW), 0,
                Optional.empty());
        stored(2, draft, "whole WAITS\n  STATUSES -\n", Optional.empty(), 1, Optional.empty());
        stored(3, draft, "whole LEFT_OUT\n  STATUSES -\n", Optional.of(ReportKind.NO_LONGER_COUNTS), 1,
                Optional.of(false));
        stored(4, "old", "whole WAITS\n  STATUSES -\n", Optional.empty(), 2, Optional.empty());
        stored(5, "old", "whole COUNTS\n  STATUSES -\n", Optional.empty(), 2, Optional.of(true));
        stored(6, text(1, "active", "Accepted.", ZEBRA), "whole COUNTS given\n", Optional.of(ReportKind.NEW), 0,
                Optional.empty());
        assertTrue(source.apple.reports().toString().contains("zebra"));

        clear(ZEBRA).assertAsksAgain("whole");

        clear("We do.").assertGiven("We do.");
        clear(ZEBRA).assertAsksAgain("whole");
        yes();
        assertGiven(ZEBRA);
    }

    /**
     * issue 37: the newest entry is the last one of all and counts by a yes, but it was stored by a Kiblet that did not
     * look at the no of the sibling in between. A yes after that no is the last word.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aNoBetweenTheYesAndTheNewestEntryIsNotOverlooked(boolean yesAgain) {
        configure(TEAM, SIBLING);
        var text = text(1, "draft", "Accepted.", ZEBRA);
        var more = text + "\n## Context\n\nMore.\n";
        stored(1, text, "whole WAITS\n  STATUSES -\n", Optional.empty(), 1, Optional.empty());
        stored(2, text, "whole COUNTS given\n  STATUSES -\n", Optional.of(ReportKind.NEW), 1, Optional.of(true));
        stored(SIBLING, 3, text, "whole WAITS\n  STATUSES -\n", Optional.empty(), 2, Optional.empty());
        stored(SIBLING, 4, text, "whole LEFT_OUT\n  STATUSES -\n", Optional.empty(), 2, Optional.of(false));
        if (yesAgain) {
            stored(SIBLING, 7, text, "whole WAITS\n  STATUSES -\n", Optional.empty(), 3, Optional.empty());
            stored(SIBLING, 5, text, "whole COUNTS\n  STATUSES -\n", Optional.empty(), 3, Optional.of(true));
        }
        stored(6, more, "whole COUNTS given\n  STATUSES -\n", Optional.of(ReportKind.CHANGED), 1, Optional.empty());

        source.put(path(1), more).read();

        assertEquals(yesAgain ? List.of() : List.of("1: whole"), source.questions());
        assertEquals(yesAgain, source.apple.reports().toString().contains("zebra"));
    }

    /**
     * issue 37: the no of the sibling is older than the yes, but that was about decision 2 only. Decision 1 counts by
     * itself in the newest entry, which was stored without a look at the sibling.
     */
    @Test
    void aYesToOneDecisionHidesNoOlderNoToAnother() {
        var alone = new SourceFixture();
        alone.put(1, "Accepted.", "1. We paint each zebra.\n2. Two.").put(2, ASKS_2, "We do.").read();
        alone.answer(1, true);
        var past = new ArrayList<Past>();
        alone.store.change(TEAM, changes -> {
            changes.past(1, TEAM::equals, past::add);
            return null;
        });
        configure(TEAM, SIBLING);
        var text = text(1, "draft", "Accepted.", ZEBRA);
        stored(SIBLING, 1, text, "whole WAITS\n  STATUSES -\n", Optional.empty(), 1, Optional.empty());
        stored(SIBLING, 2, text, "whole LEFT_OUT\n  STATUSES -\n", Optional.empty(), 1, Optional.of(false));
        past.forEach(entry -> store(TEAM, entry.entry(), entry.answer()));
        source.files.putAll(alone.files);
        source.ids = alone.ids;

        source.read();

        assertTrue(source.reasons(1).contains("1: " + BEFORE), source.reasons(1).toString());
        assertNoZebra();
    }

    /** issue 37: with thousands of records a reading may not go through the past of each that is as it was. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void thePastOfARecordThatIsLeftOutIsReadOnlyAfterAChange(boolean isGone) {
        refuse(ZEBRA);
        if (isGone) {
            source.remove(1);
        }
        source.read();
        var asked = new ArrayList<Integer>();
        var desk = new Kiblet(new Watched(source.store, asked, new AtomicBoolean()), () -> NOW, UUID::randomUUID,
                List.of(new Source(TEAM, false, Optional.empty()))).forSource(TEAM);

        desk.read(source.folder());
        assertEquals(List.of(), asked);

        source.put(1, "Accepted.", ZEBRA);
        desk.read(source.folder());
        assertEquals(List.of(1), asked);
    }

    /**
     * issue 37: that is so also if a part of the list counts, and if a sibling has the last entry. The first reading
     * after a start compares it once.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void thePastOfARecordOfWhichAPartCountsIsReadOnceAfterAStart(boolean isSiblingLast) {
        configure(TEAM, SIBLING);
        source.put(2, ASKS_2, "We do.");
        clear(TWO);
        no();
        if (isSiblingLast) {
            on(SIBLING);
            source.read();
        }
        var asked = new ArrayList<Integer>();
        var desk = watching(new Watched(source.store, asked, new AtomicBoolean()));

        desk.read(source.folder());
        assertEquals(List.of(1), asked);
        desk.read(source.folder());
        assertEquals(List.of(1), asked);

        source.put(1, "Accepted.", TWO + "\n3. Three.");
        desk.read(source.folder());
        desk.read(source.folder());
        assertEquals(List.of(1, 1), asked);
        on(SIBLING);
        source.read();
        source.answer(1, false);
        desk.read(source.folder());
        assertEquals(List.of(1, 1, 1), asked);
    }

    /** issue 37: a yes of the sibling that came while the file was gone here is seen when the file is back. */
    @Test
    void aYesOfASiblingWhileTheFileIsGoneCountsWhenItIsBack() {
        configure(TEAM, SIBLING);
        on(SIBLING);
        refuse(ZEBRA);
        on(TEAM).clear(ZEBRA);
        no();
        source.remove(1).read();
        on(SIBLING).clear(ZEBRA);
        yes();
        on(TEAM);
        source.remove(1).read();
        assertEquals(List.of(), source.team().reports());

        clear(ZEBRA).assertNoQuestion();
        assertEquals(1, source.team().reports().size());
    }

    /** issue 37: what a reading found is only used later if it was stored. */
    @Test
    void aReadingThatFailedLeavesNothingBehind() {
        configure(TEAM, SIBLING);
        on(SIBLING);
        refuse(ZEBRA);
        source.put(1, "Accepted.", ZEBRA);
        var fails = new AtomicBoolean(true);
        var desk = watching(new Watched(source.store, new ArrayList<>(), fails));
        var folder = source.folder();
        assertThrows(IllegalStateException.class, () -> desk.read(folder));

        fails.set(false);

        assertEquals(1, desk.read(folder).questions());
        assertEquals(0, desk.read(folder).questions());
    }

    private static ReadingDesk watching(Store store) {
        return new Kiblet(store, () -> NOW, UUID::randomUUID, List.of(with(TEAM, false), with(SIBLING, false)))
                .forSource(TEAM);
    }

    /** A store that notes of which records a reading wants the past. */
    private record Watched(Store store, List<Integer> asked, AtomicBoolean fails) implements Store {

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, question);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, question);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, change);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> {
                var result = change.apply(new WatchedChanges(changes, asked));
                if (fails.get()) {
                    throw new IllegalStateException("cut off");
                }
                return result;
            });
        }

        @Override
        public void close() {
            store.close();
        }
    }

    private record WatchedChanges(SourceChanges changes, List<Integer> asked) implements SourceChanges {

        @Override
        public KnownSource known() {
            return changes.known();
        }

        @Override
        public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
            return changes.leftOutRecords(which);
        }

        @Override
        public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
            asked.add(number);
            changes.past(number, which, each);
        }

        @Override
        public void noticed(Instant at, Noticed entry) {
            changes.noticed(at, entry);
        }

        @Override
        public void state(Instant at, SourceState state) {
            changes.state(at, state);
        }
    }

    /** V12: a text that is read with other numbers today has no effect. */
    @Test
    void anOldEntryWithOtherNumbersHasNoEffect() {
        var text = text(1, "draft", "Accepted.", ZEBRA);
        stored(1, text, "whole WAITS\n  STATUSES -\ndecision 1 WAITS\n", Optional.empty(), 1, Optional.empty());
        stored(2, text, "whole LEFT_OUT\n  STATUSES -\ndecision 1 LEFT_OUT\n", Optional.empty(), 1,
                Optional.of(false));

        clear(ZEBRA).assertGiven(ZEBRA);
    }
}
