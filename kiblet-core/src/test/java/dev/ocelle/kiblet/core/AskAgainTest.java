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
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A text that the owner left out never counts again without a new answer, except in the ways that the guide names. A
 * refused text has the word "zebra": while Kiblet waits for the answer, no agent may get it. Each reading here is done
 * again and must add nothing.
 */
class AskAgainTest {

    private static final String REPORT_LEFT_OUT = "Before, you left out the text that was last reported, here or in a "
            + "source with the same project setting.";
    private static final String BEFORE = "You left out the same text before, here or in a source with the same "
            + "project setting. A yes lets it count, a no leaves it out again.";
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
    /** The same project setting as {@code TEAM}. */
    private static final SourceKey SIBLING = key("sibling", Optional.empty());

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
        var ofApple = key("apples", Optional.of(APPLE));
        var ofBanana = key("bananas", Optional.of(BANANA));
        var all = key("all", Optional.empty());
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
        var entry = new Noticed(new EntryId(new UUID(7, id)), 1, path(1), "r0", text, "standings 1\n" + standings,
                report, question == 0 ? Optional.empty() : Optional.of(new QuestionId(new UUID(8, question))));
        if (answer.isPresent()) {
            source.store.change(new Owner(ALICE), changes -> {
                changes.answer(NOW, TEAM, entry, answer.get());
                return null;
            });
        } else {
            source.store.change(TEAM, changes -> {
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
