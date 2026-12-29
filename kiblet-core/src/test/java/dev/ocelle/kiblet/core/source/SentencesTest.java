// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.source.Sentences.Link;
import dev.ocelle.kiblet.core.source.Sentences.Sentence;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SentencesTest {

    private static List<Sentence> status(String status) {
        return RecordReaderTest.adr(status, "x").status();
    }

    private static List<String> texts(String status) {
        return status(status).stream().map(Sentence::text).toList();
    }

    private static List<String> targets(String status) {
        return status(status).stream().flatMap(s -> s.links().stream()).map(Link::target).toList();
    }

    @Test
    void aSentenceEndsAtAMarkOrAtTheEndOfAParagraphOrPoint() {
        assertEquals(List.of("A.", "Why?", "No!", "(Yes.)", "B; c", "d", "e", "f", "g", "h i"),
                texts("A. Why? No! (Yes.) B; c\n\nd\n- e\n- f\n### g\nh\ni"));
    }

    @Test
    void codeBlocksAndCommentsAreNotRead() {
        assertEquals(List.of("a b", "c"), texts("a <!-- Superseded by X. --> b\n\n```\nReplaces Y.\n```\n\n"
                + "    Replaces Z.\n\nc"));
    }

    @Test
    void aLinkIsOnlyItsOwnTextAndKeepsItsPlace() {
        var sentence = status("Supersedes **[ADR-0001](0001-a%20b.md \"The old one\")** and [two](<0002 b.md>).")
                .getFirst();

        assertEquals("Supersedes ADR-0001 and two.", sentence.text());
        assertEquals(List.of(new Link("0001-a%20b.md", 11, 19), new Link("0002 b.md", 24, 27)), sentence.links());
        assertEquals(Point.WHOLE, sentence.point());
    }

    @Test
    void linksOfEveryFormAreRead() {
        assertEquals(List.of("a.md", "b.md#part", "c.md", "c.md", "https://h.example/d_e_.md",
                        "https://h.example/f.md", "g(1).md"),
                targets("[x][one] [y](b.md#part) [Two][] [two] <https://h.example/d_e_.md> "
                        + "(https://h.example/f.md). [z](g(1).md 'g')\n\n[one]: a.md\n[TWO]: <c.md> (t)"));
        assertEquals("x [ADR-1]", texts("[x][one] [ADR-1]\n\n[one]: a.md \"A.\"").getFirst());
    }

    @Test
    void whatIsNoLinkStaysAsItIsWritten() {
        var text = "[a] [b][none] [c] (d) [e](f g) `[h](i)` \\[j](k) [l](<m) [n](o \"p) ] [";

        assertEquals(List.of(), targets(text));
        assertEquals(text.replace("\\", ""), String.join(" ", texts(text)));
    }

    @Test
    void marksOfEmphasisAreNotPartOfTheText() {
        assertEquals(List.of("Supersedes the old a_b_c rule: 2 * 3 `*x*` *."),
                texts("Super*sedes* __the__ ***old*** a_b_c rule: 2 * 3 `*x*` \\*."));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Supersedes [the rule. Old](a.md) today.",
        "Supersedes `a. B` today.",
        "Supersedes 0001-use.md today.",
        "Supersedes the rule of 2026-05-01 and version 1.2.3 today.",
        "Supersedes e.g. ADR-1 today.",
        "Supersedes the rule, i.e. ADR-1 today.",
        "Supersedes approx. three rules etc. and more."})
    void aFullStopThatEndsNoSentenceLosesNone(String sentence) {
        assertEquals(1, status(sentence).size(), () -> texts(sentence).toString());
    }

    @Test
    void theExamplesOfTheContractAreSplitAsMeant() {
        var x = "[ADR-0001](0001-a.md)";

        assertEquals(List.of("Accepted.", "Builds on ADR-0001.", "It supersedes that record."),
                texts("Accepted. Builds on " + x + ". It supersedes that record."));
        assertEquals(List.of("Accepted.", "Supersedes ADR-0001.", "Only for new sites."),
                texts("Accepted. Supersedes " + x + ". Only for new sites."));
        assertEquals(List.of("Supersedes ADR-0001; only for sites that opt in."),
                texts("Supersedes " + x + "; only for sites that opt in."));
        assertEquals(List.of("Supersedes a.md.", "Supersedes b.md."),
                texts("Supersedes [a.md](a.md). Supersedes [b.md](b.md)."));
        assertEquals(List.of("Superseded by ADR-0002 (2026-05-01)."), texts("Superseded by ADR-0002 (2026-05-01)."));
    }

    @Test
    void theRowsOfATableAreReadOneByOne() {
        assertEquals(List.of("A B", "c d"), texts("| A | B |\n|:--|--:|\n| c | d |"));
    }

    @Test
    void aSentenceKnowsThePointItStandsIn() {
        var sentences = RecordReaderTest.adr("x", "Before.\n\n3. a. b\n\n   c\n4. d\n\nAfter.").decision();

        assertEquals(List.of(Point.WHOLE, Point.of(3), Point.of(3), Point.of(4), Point.WHOLE),
                sentences.stream().map(Sentence::point).toList());
        assertEquals(List.of("Before.", "a. b", "c", "d", "After."),
                sentences.stream().map(Sentence::text).toList());
    }

    @Test
    void withoutNumbersEverySentenceIsAboutTheWholeRecord() {
        assertEquals(List.of(Point.WHOLE, Point.WHOLE, Point.WHOLE),
                RecordReaderTest.adr("x", "1. a\n\nb\n\n1. c").decision().stream().map(Sentence::point).toList());
    }

    @Test
    void aLinkWithoutTextStaysWithItsSentence() {
        var sentences = status("Replaces [](a.md)\n\n[](b.md) now.");

        assertEquals(List.of(new Link("a.md", 8, 8)), sentences.getFirst().links());
        assertEquals(List.of(new Link("b.md", 0, 0)), sentences.getLast().links());
    }

    @Test
    void noAbbreviationButSingleLettersHoldsASentenceTogether() {
        assertEquals(List.of("Keep it or no.", "Withdrawn."), texts("Keep it or no. Withdrawn."));
        assertEquals(List.of("See cf.", "ADR-2."), texts("See cf. ADR-2."));
    }

    @Test
    void aLinkHoldsNoOtherLink() {
        var sentence = status("[a [b](c.md) d](e.md)").getFirst();

        assertEquals("[a b d](e.md)", sentence.text());
        assertEquals(List.of(new Link("c.md", 3, 4)), sentence.links());
        assertEquals(List.of("a.md"), targets("[https://h.example/x](a.md)"));
    }

    @Test
    void anAddressInAngleBracketsIsReadWithoutThem() {
        var sentence = status("By <https://h.example/a.md>.").getFirst();

        assertEquals("By https://h.example/a.md.", sentence.text());
        assertEquals(List.of(new Link("https://h.example/a.md", 3, 25)), sentence.links());
    }

    @Test
    void theLineOfADefinitionIsReadAsItIsWritten() {
        assertEquals(List.of("x", "[one]: a.md", "[two]: b.md"), texts("x\n\n[one]: a.md\n[two]: b.md"));
        assertEquals(List.of("a.md", "b.md"), targets("[x][one] [two]\n\n[one]: a.md\n[two]: b.md"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0xad, 0x200b, 0x2060, 0xfeff, 0x34f, 0x115f, 0x1160, 0x3164, 0xffa0, 0x17b4, 0x17b5, 0x180b,
        0x180f, 0xfe00, 0xfe0f, 0xe0001, 0xe0100, 0xe01ef})
    void signsThatNobodySeesArePassedOver(int sign) {
        var hidden = Character.toString(sign);

        assertEquals(List.of("Superseded by ADR-2.", "A"),
                texts("Super" + hidden + "seded by A" + hidden + "DR-" + hidden + "2" + hidden + "." + hidden + " A"));
        assertEquals(RecordReader.TextStatus.ENDED,
                RecordReaderTest.adr("Accepted. De" + hidden + "precated.", "x").textStatus());
    }

    @Test
    void signsNextToThoseThatNobodySeesStay() {
        var text = "a\u034e\u0350\u115e\u1161\u3163\u3165\uff9f\uffa1\ufdff\ufe10\u17b6\u180a\ud83d\ude00";

        assertEquals(List.of(text), texts(text));
    }
}
