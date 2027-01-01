// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.RecordReader.Adr;
import dev.ocelle.kiblet.core.source.RecordReader.DocStatus;
import dev.ocelle.kiblet.core.source.RecordReader.TextStatus;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RecordReaderTest {

    private static final String FIELDS = "---\ntitle: \"ADR-0012: Keep logs\"\ndoc_status: active\nkind: ADR\n---\n";

    static Adr adr(String status, String decision) {
        return read(FIELDS + "## Status\n\n" + status + "\n\n## Decision\n\n" + decision + "\n");
    }

    static Adr read(String text) {
        return assertInstanceOf(Adr.class, RecordReader.read(text));
    }

    private static Map<Point, Set<String>> words(String decision) {
        var page = new Page("a.md", "r1", FIELDS + "## Status\n\nAccepted.\n\n## Decision\n\n" + decision + "\n");
        var points = Stream.concat(Stream.of(Point.WHOLE), page.adr().orElseThrow().decisions().stream()
                .map(one -> Point.of(one.number()))).collect(Collectors.toSet());
        assertEquals(points, page.words().keySet());
        return page.words();
    }

    private static List<Integer> numbers(String decision) {
        return adr("Accepted.", decision).decisions().stream().map(RecordReader.Decision::number).toList();
    }

    private static List<String> texts(String decision) {
        return adr("Accepted.", decision).decisions().stream().map(RecordReader.Decision::text).toList();
    }

    private static FileFault fault(String text) {
        return assertInstanceOf(RecordReader.Faulty.class, RecordReader.read(text)).fault();
    }

    private static String withFields(String fields) {
        return "---\n" + fields + "\n---\n## Status\nAccepted.\n## Decision\nWe keep them.\n";
    }

    @Test
    void aRecordGivesItsNumberTitleStatusesAndSections() {
        var adr = adr("Accepted.", "1. Keep them.");

        assertEquals(12, adr.number());
        assertEquals("ADR-0012: Keep logs", adr.title());
        assertEquals(DocStatus.ACTIVE, adr.docStatus());
        assertEquals(TextStatus.ACCEPTED, adr.textStatus());
        assertEquals(List.of("Status", "Decision"), adr.sections().stream().map(RecordReader.Section::name).toList());
        assertEquals("Accepted.", adr.sections().getFirst().text());
    }

    @Test
    void aMarkAtTheStartAndOtherLineEndsArePassedOver() {
        var unix = FIELDS + "## Status\nAccepted.\n## Decision\n1. a\n2. b\n";

        assertEquals(read(unix), read("\ufeff" + unix.replace("\n", "\r\n")));
        assertEquals(read(unix), read(unix.replace("\n", "\r")));
    }

    @Test
    void anotherKindIsLeftAlone() {
        assertInstanceOf(RecordReader.LeftAlone.class, RecordReader.read("---\nkind: Guide\n---\nText"));
        assertInstanceOf(RecordReader.LeftAlone.class,
                RecordReader.read("---\nkind: 'Guide'\ntitle: >-\n  long\n---\n"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Text", "# Title\n---\nkind: ADR\n---", "\n---\nkind: ADR\n---"})
    void aFileWithoutFieldsIsAMessage(String text) {
        assertEquals(FileFault.NO_FIELDS, fault(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "---\nkind: ADR\n",
        "---\ntitle: x\n---\n",
        "---\nkind: ADR\nkind: ADR\n---\n",
        "---\nkind: Guide\nkind: Guide\n---\n",
        "---\nkind: ADR\ntitle: a\ntitle: a\n---\n",
        "---\nkind: ADR\ndoc_status: active\ndoc_status: draft\n---\n",
        "---\nkind: ADR\ndoc_status: active\n\"doc_status\": superseded\n---\n",
        "---\nkind: ADR\ndoc_status: active\n'doc_status' : superseded\n---\n",
        "---\nkind: ADR\ndoc_status: active\ndoc_status : superseded\n---\n",
        "---\nkind: ADR\ndoc_status: active\ndoc_status\t:\n---\n",
        "---\nkind: [ADR]\n---\n",
        "---\nkind:\n  - ADR\n---\n",
        "---\nkind: ADR\ntitle: |\n  x\n---\n",
        "---\nkind: ADR\ntitle: a\n  b\n---\n",
        "---\nkind: ADR\ntitle: \"a\n---\n",
        "---\nkind: ADR\ntitle: \"a\" b\n---\n",
        "---\nkind: ADR\ntitle: \"a\\n\"\n---\n",
        "---\nkind: ADR\ntitle: 'a\n---\n",
        "---\nkind: ADR\ndoc_status: &x active\n---\n",
        "---\nkind: ADR\ndoc_status:\n---\n"})
    void brokenFieldsAreAMessage(String text) {
        assertEquals(FileFault.BROKEN_FIELDS, fault(text));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '=', quoteCharacter = '~', value = {
        "ADR-0012: A \"b\" \\ c = \"ADR-0012: A \\\"b\\\" \\\\ c\"",
        "ADR-0012: it's # not = 'ADR-0012: it''s # not'",
        "ADR-0012: Plain = ADR-0012: Plain # a comment",
        "ADR-12: Quoted = \"ADR-12: Quoted\"  # a comment"})
    void aFieldIsPlainOrQuotedTextOnOneLine(String title, String written) {
        var adr = read(withFields("kind: \"ADR\"\nother: [x]\n  indented: y\ndoc_status: 'durable'\ntitle: " + written));

        assertEquals(title, adr.title());
        assertEquals(12, adr.number());
        assertEquals(DocStatus.DURABLE, adr.docStatus());
    }

    @Test
    void theNameOfAFieldMayStandInQuotesOrBeforeASpace() {
        assertEquals(DocStatus.DURABLE,
                read(withFields("\"kind\": ADR\n'title' : \"ADR-1: x\"\ndoc_status : durable")).docStatus());
        assertInstanceOf(RecordReader.LeftAlone.class,
                RecordReader.read("---\nkind : Guide\n\"kind: ADR\nkinds: ADR\n---\n"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Keep logs", "ADR-: x", "ADR-12 x", "adr 12: x", "ADR-123456789012345678901234567890: x"})
    void aTitleWithoutANumberIsAMessage(String title) {
        assertEquals(FileFault.NO_NUMBER, fault(withFields("kind: ADR\ndoc_status: active\ntitle: \"" + title + "\"")));
    }

    @Test
    void aDraftWithoutANumberIsOnlyWatched() {
        assertInstanceOf(RecordReader.Watched.class,
                RecordReader.read("---\nkind: ADR\ndoc_status: draft\ntitle: Idea\n---\n"));
        assertInstanceOf(RecordReader.Watched.class, RecordReader.read("---\nkind: ADR\ndoc_status: draft\n---\n"));
        assertEquals(12, read(withFields("kind: ADR\ndoc_status: draft\ntitle: \"ADR-00000000012: x\"")).number());
    }

    @ParameterizedTest
    @ValueSource(strings = {"title: \"ADR-1: x\"", "title: \"ADR-1: x\"\ndoc_status: Active",
        "title: \"ADR-1: x\"\ndoc_status: retired", "title: none\ndoc_status: \"\""})
    void anUnknownPageStatusIsAMessage(String fields) {
        assertEquals(FileFault.UNKNOWN_DOC_STATUS, fault(withFields("kind: ADR\n" + fields)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "## Status\na\n",
        "## Decision\na\n",
        "## Status\na\n## Decision\nb\n## status\nc\n",
        "## Status\na\n## Decision\nb\n## DECISION\nc\n",
        "### Status\na\n## Decision\nb\n",
        "## Status:\na\n## Decision\nb\n",
        "## Status\na\n```\n## Decision\nb\n```\n",
        "## Status\na\n~~~~\n## Decision\n~~~\n```\n",
        "## Status\na\n<!--\n## Decision\nb\n-->\n",
        "```\n## Status\na\n## Decision\nb\n",
        "## Status\na\n    ## Decision\n",
        "- item\n\n  ## Status\n  a\n## Decision\nb\n",
        // Only "#" makes a heading.
        "Status\n------\na\n\nDecision\n---\nb\n"})
    void statusAndDecisionAreNeededOnceEach(String body) {
        assertEquals(FileFault.SECTIONS, fault(FIELDS + body));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "## STATUS\na\n## decision\nb\n",
        "## **Status** ##\na\n## Decision\nb\n",
        "## Status\na\n```\n## Status\n```\n## Decision\nb\n",
        "## Status\na\n   ~~~~ text\n## Status\n~~~\n## Status\n~~~~~\n## Decision\nb\n",
        "## Status\na\n<!-- old\n\n## Status\n-->\n## Decision\nb\n",
        "## Status\na\n- ```\n  code\n## Decision\nb\n",
        "## Status\na\n    ```\n\n## Decision\nb\n",
        "## Status\na\n<!-- never closed\n## Decision\nb\n"})
    void headingsInCodeAndCommentsDoNotCount(String body) {
        read(FIELDS + body);
    }

    @Test
    void aSectionEndsAtTheNextHeadingOfLevelOneOrTwo() {
        var adr = read(FIELDS + "Intro.\n## Status\na\n### More\nb\n# Appendix\nc\n## Decision\nd\n");

        assertEquals(List.of(new RecordReader.Section("Status", "a ### More b"),
                new RecordReader.Section("Decision", "d"),
                new RecordReader.Section("", "Intro. # Appendix c")), adr.sections());
    }

    @Test
    void theFirstNumberCountsOn() {
        assertEquals(List.of(1, 2, 3), numbers("1. a\n1. b\n1. c"));
        assertEquals(List.of(0, 1), numbers("0. a\n1. b"));
        assertEquals(List.of(3, 4), numbers("3. a\n\n4. b"));
        assertEquals(List.of(9, 10), numbers("  9) a\n 10) b"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "We keep them.",
        "- a\n- b",
        "- a\n  1. b",
        "> 1. a",
        "```\n1. a\n```",
        "    1. a",
        "We will\n2. keep",
        "1. a\n\nText.\n\n2. b",
        "1. a\n- b\n2. c",
        "1. a\n2) b",
        "1.  a\n - x\n1. b",
        "1. a\n\n  - x\n\n2. b",
        "### Part\n\n1. a",
        "1. a\n3. b\n4. c",
        "1. a\n1. b\n7. c",
        "1. a\n1. b\n2. c",
        "1. a\n2. b\n2. c",
        "1. a\n\n### Part\n\n1. b",
        "1234567890. a"})
    void noListOrMoreThanOneMeansThatTheWholeSectionIsOneDecision(String decision) {
        assertEquals(List.of(), numbers(decision));
    }

    @Test
    void aListOfMoreThan500PointsHasNoNumbers() {
        assertEquals(IntStream.rangeClosed(1, 500).boxed().toList(), numbers("1. a\n".repeat(500)));
        assertEquals(List.of(), numbers("1. a\n".repeat(501)));
    }

    @Test
    void aSubHeadingAfterTheListLeavesItsNumbers() {
        assertEquals(List.of(1, 2), numbers("1. a\n2. b\n### Notes\nc"));
    }

    @Test
    void aPointHoldsEverythingUpToTheNextPoint() {
        assertEquals(List.of("a lazy more deeper indented\n```\ncode\n```\n", "b"),
                texts("1. a\nlazy\n\n   more\n\n   - deeper\n\n indented\n\n   ```\n   code\n   ```\n2. b"));
        assertEquals(List.of("a one two", "b"), texts("1. a\n   1. one\n   2. two\n2. b"));
        assertEquals(List.of("a b", "c"), texts("1. a\n <!-- x -->\n   - b\n2. c"));
        assertEquals(List.of("a", "b"), texts("1. a\n\n<!-- between -->\n\n2. b"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"- bullet", "> quote", "| a |\n|---|", "```\ncode\n```", "\nText.", "***", "### Sub"})
    void theListEndsBeforeWhatIsNotIndented(String after) {
        assertEquals(List.of("a"), texts("1. a\n" + after));
        assertEquals(List.of(), texts("1. a\n" + after + "\n\n2. b"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '=', value = {
        "Accepted. = ACCEPTED", "**Accepted** (2026-05-01). = ACCEPTED", "accepted, with care = ACCEPTED",
        "Proposed. = PROPOSED", "Draft = DRAFT", "Superseded by ADR-2. = SUPERSEDED_BY",
        "Superseded. = OTHER", "Superseded in part by ADR-2. = OTHER", "Deprecated. = ENDED", "Rejected: no. = ENDED",
        "Withdrawn = ENDED", "Accepted-ish. = OTHER", "Agreed. = OTHER", "Rejection. = OTHER",
        "Accepted. Superseded by ADR-2. = SUPERSEDED_BY", "Accepted. Deprecated since May. = ENDED",
        "Accepted. Rejected. = ENDED", "Accepted. Withdrawn. = ENDED",
        "Accepted. It was not superseded by ADR-2. = ACCEPTED",
        "Proposed (2026-01-01). Accepted (2026-02-01). = OTHER", "Draft. It was long. Accepted = OTHER",
        "Proposed. It was not accepted. = PROPOSED", "Accepted in May. Proposed in April. = ACCEPTED"})
    void theTextStatusIsTheFirstWordUnlessASentenceGoesBeforeIt(String status, TextStatus expected) {
        assertEquals(expected, adr(status, "a").textStatus());
    }

    @Test
    void anEmptyStatusIsNoneOfTheKnown() {
        assertEquals(TextStatus.OTHER, adr("", "a").textStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "[", "]", "`", "``a`", "<!--", "<!-- a\n", "- ", "> ", "1. ", "a", "a ", "a.", ".) ",
        "[](", "[a](a \"", "[a](a (", "<a ", "http://", "_a ", "a* ", "|", "|a|\n|-|\n", "\n", "#", "\\", "-->",
        "<b \"", "<b \"<b '", "<b \" '", "<s>", "&#1", "~a"})
    void aHostileTextEndsInTime(String piece) {
        var text = piece.repeat(256 * 1024 / piece.length());

        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            RecordReader.read(FIELDS + "## Status\n\n" + text + "\n\n## Decision\n\n" + text + "\n");
            RecordReader.read(FIELDS + "## Status\n1. " + text + "\n## Decision\n1. " + text);
            RecordReader.read(FIELDS + "## Status\nx\n## Decision\nx\n## More\n" + text);
            words(text);
            RecordReader.read("---\nkind: ADR\ndoc_status: active\ntitle: \"" + text.replace("\n", " ") + "\"\n---\n");
        });
    }

    @Test
    void deepListsAndManyLengthsOfBackticksEndInTime() {
        var deep = new StringBuilder();
        for (int i = 0; i < 700; i++) {
            deep.append(" ".repeat(i)).append("- a\n");
        }
        var ticks = new StringBuilder();
        for (int i = 1; i < 700; i++) {
            ticks.append("`".repeat(i)).append(' ');
        }

        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            adr(deep.toString(), deep.toString());
            adr(ticks.toString(), ticks.toString());
        });
    }

    @Test
    void aSentenceAfterAnEmptyLineBehindTheLastPointIsAboutTheWholeRecord() {
        var adr = adr("Accepted.", "1. a\n2. b\n\nSuperseded by ADR-0002.");

        assertEquals(List.of("a", "b"), adr.decisions().stream().map(RecordReader.Decision::text).toList());
        assertEquals(Point.WHOLE, adr.decision().getLast().point());
    }

    @Test
    void aCommentAfterAFieldDoesNotHideARecord() {
        read(withFields("kind: ADR\t# a comment\ndoc_status: active\t# one\ntitle: ADR-1: x"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\f", "\u000b", "\u3000", "<!-- c -->\f", "- \f", "> \f", "a\n\f\nb"})
    void aLineOfOtherSpacesIsReadAsAnEmptyOne(String line) {
        read(FIELDS + "## Status\n" + line + "\n## Decision\n" + line + "\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"- ## Decision", "1. # Appendix", "* Status\n  ---"})
    void aHeadingBehindAMarkerIsNoSection(String point) {
        var adr = read(FIELDS + "## Status\na\n## Decision\nb\n" + point + "\n");

        assertEquals(List.of("Status", "Decision"), adr.sections().stream().map(RecordReader.Section::name).toList());
    }

    private static List<String> sentences(List<Sentences.Sentence> part) {
        return part.stream().map(Sentences.Sentence::text).toList();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '=', quoteCharacter = '^', value = {
        "1. Use it.\\n```\\ncode\\n\\nmore\\n```\\n\\nSuperseded by ADR-0002. = Use it.;Superseded by ADR-0002.",
        "1. Install.\\n```bash\\n# install\\nnpm i\\n```\\n2. Keep.\\n\\nSuperseded by ADR-0002. = "
                + "Install.;Keep.;Superseded by ADR-0002.",
        "1. Use it.\\n```\\n## Status\\n```\\n2. Keep. = Use it.;Keep.",
        "1. Use it.\\n ~~~\\n## Status\\n ~~~\\n2. Keep. = Use it.;Keep."})
    void aCodeBlockLeftOfAPointEndsAtItsOwnFence(String written, String read) {
        var text = written.replace("\\n", "\n");
        var expected = List.of(read.split(";"));

        assertEquals(expected, sentences(adr("Accepted.", text).decision()));
        assertEquals(expected, sentences(adr(text, "x").status()));
    }

    @Test
    void anIndentedParagraphLessDeepThanThePointKeepsTheNextPoints() {
        assertEquals(List.of("a more", "b", "c"), texts("1. a\n\n  more\n2. b\n3. c"));
        assertEquals(List.of(1, 2, 3), numbers("1. a\n\n  more\n2. b\n3. c"));
        assertEquals(List.of("a", "b more", "c"), texts("9. a\n10. b\n\n   more\n11. c"));
        assertEquals(List.of(9, 10, 11), numbers("9. a\n10. b\n\n   more\n11. c"));
    }

    @Test
    void aNumberAfterTheEndOfTheListIsASecondList() {
        assertEquals(List.of(), numbers("1. a\n\nText.\n2. b"));
    }

    @Test
    void textDeepInNestedListsIsNotReadAsCode() {
        var decision = adr("Accepted.", "1. a\n   - b\n     - c\n\n       Superseded by ADR-2.\n2. d").decision();

        assertEquals(List.of("a", "b", "c", "Superseded by ADR-2.", "d"), sentences(decision));
        assertEquals(Point.of(1), decision.get(3).point());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "[2026-05-01]: Superseded (see ADR-0002).",
        "[Update]: Withdrawn \"for now\" by ADR-0002.",
        "[^1]: Withdrawn",
        "Superseded by ADR-0002.\n---\nMore"})
    void noLineIsHiddenAsADefinitionOrMadeAHeading(String text) {
        var adr = adr("Accepted.\n\n" + text, "1. a\n\n" + text);
        var first = text.split("\n")[0];

        assertEquals(List.of("Status", "Decision"), adr.sections().stream().map(RecordReader.Section::name).toList());
        assertTrue(sentences(adr.status()).contains(first), () -> sentences(adr.status()).toString());
        assertTrue(sentences(adr.decision()).contains(first), () -> sentences(adr.decision()).toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Superseded\u00a0by ADR-0002.", "Superseded&nbsp;by ADR-0002.",
        "\u00a0Superseded\u2007by ADR-0002."})
    void aNoBreakSpaceIsASpace(String status) {
        var adr = adr(status, "x");

        assertEquals(TextStatus.SUPERSEDED_BY, adr.textStatus());
        assertEquals(List.of("Superseded by ADR-0002."), sentences(adr.status()));
    }

    @Test
    void aNoBreakSpaceAroundAFieldIsNoPartOfItsValue() {
        read(withFields("kind: ADR\u00a0\ndoc_status: \u00a0active\u00a0\ntitle: ADR-1: x"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"adr", "Adr", "\"aDR\"", "\"ADR \"", "'\u00a0ADR'", "\"A D R\"", "ADR\u200b",
        "\ufeffADR", "A\ufe0fDR"})
    void theKindInAnotherFormIsAMessage(String kind) {
        assertEquals(FileFault.BROKEN_FIELDS, fault(withFields("kind: " + kind)));
    }

    @Test
    void aCommentThatIsNeverClosedIsText() {
        assertEquals(List.of("a <!-- Superseded by ADR-2", "old"),
                sentences(adr("Accepted.", "1. a\n<!-- Superseded by ADR-2\n2. old").decision()));
    }

    /** A browser ends a comment there, while the text up to "-->" is still no Markdown. */
    @ParameterizedTest
    @ValueSource(strings = {
        "<!-- a --!> Superseded by ADR-2. -->",
        "<!-- a\nb --!>\n```\nSuperseded by ADR-2.\n```\n-->",
        "<!----!> Superseded by ADR-2. -->",
        "- <!-- a --!>\n    Superseded by ADR-2.\n-->",
        "So <!-- a --!> it is. Superseded by ADR-2. -->",
        "So <!-- it is. Superseded by ADR-2. --!>"})
    void aCommentHidesNothingThatABrowserShows(String text) {
        assertTrue(sentences(adr("Accepted.\n\n" + text, "x").status()).stream()
                .anyMatch(sentence -> sentence.contains("Superseded by ADR-2.")));
        assertEquals(List.of("a", "b"), texts("1. a\n<!-- one --!> -->\n2. b"));
    }

    @Test
    void threeBackticksWithABacktickBehindThemStartNoCode() {
        read(FIELDS + "## Status\n``` a`b\n## Decision\nx\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"<!-- c -->```", "<!--\nc\n--> ~~~"})
    void aFenceBehindACommentOnItsLineStartsNoCode(String line) {
        var adr = adr("Accepted.", "x\n\n" + line + "\n- Superseded by ADR-2.");

        assertTrue(sentences(adr.decision()).contains("Superseded by ADR-2."));
    }

    @Test
    void aTitleIsAsItIsWritten() {
        var title = "ADR-1: keep the --x-* names of `a_` and _b_";

        assertEquals(title, read(withFields("kind: ADR\ndoc_status: active\ntitle: \"" + title + "\"")).title());
    }

    @Test
    void aCodeBlockInADeeperListEndsAtItsOwnFence() {
        var decision = adr("Accepted.", "1. a\n   - b\n     - c\n\n       ```\n       x\n       ```\n"
                + "       Superseded by ADR-0002.\n2. d");

        var status = adr("Accepted.\n- a\n  - b\n    - c\n\n      ```\n      x\n      ```\n"
                + "      Superseded by ADR-0002.", "x");

        assertAll(
                () -> assertEquals(List.of("a", "b", "c", "Superseded by ADR-0002.", "d"),
                        sentences(decision.decision())),
                () -> assertEquals(TextStatus.SUPERSEDED_BY, status.textStatus()));
    }

    /** By CommonMark a closing fence stands at most three columns right of the point that holds the block. */
    @ParameterizedTest
    @CsvSource(delimiter = '=', quoteCharacter = '^', value = {
        "a\\n\\n   ```\\n   x\\n    ```\\n   y\\n   ```\\nSuperseded by ADR-2. = a;Superseded by ADR-2.",
        "- a\\n     ```\\n     x\\n      ```\\n     y\\n     ```\\n\\n  Superseded by ADR-2. = a;Superseded by ADR-2.",
        "- a\\n  - b\\n    ```\\n    x\\n  Superseded by ADR-2. = a;b;Superseded by ADR-2.",
        "- a\\n  - b\\n\\n  c\\n\\n    ```\\n    x\\n      ```\\n    y\\n    ```\\n  Superseded by ADR-2. = "
                + "a;b;c;Superseded by ADR-2.",
        "-\ta\\n\\n    ```\\n    x\\n       ```\\n    Superseded by ADR-2. = a;Superseded by ADR-2.",
        "- - a\\n    ```\\n    x\\n  Superseded by ADR-2. = a;Superseded by ADR-2."})
    void aFenceBelongsToTheInnermostPoint(String written, String read) {
        var text = written.replace("\\n", "\n");

        assertEquals(List.of(read.split(";")), sentences(adr(text, "x").status()));
        assertEquals(List.of(read.split(";")), sentences(adr("Accepted.", text).decision()));
    }

    /** With more than four spaces behind its marker a point starts with indented code. */
    @Test
    void aFenceFarBehindAMarkerStartsNoCode() {
        assertTrue(sentences(adr("Accepted.\n\n-      ```\n\n  Superseded by ADR-2.", "x").status())
                .contains("Superseded by ADR-2."));
    }

    @Test
    void theWordsOfADecisionAreItsSentencesWithLinksAndCode() {
        var words = words("""
                Before.

                1. **Keep** them! Why? Read [the guide](https://example.org/a).
                2. Why? Keep them.

                   ```
                   keep

                   Before.
                   ```
                """);

        assertEquals(Map.of(Point.WHOLE, Set.of("Before", "Keep them", "Why", "Read the guide\nhttps://example.org/a",
                        "```\nkeep", "```\nBefore."),
                Point.of(1), Set.of("Keep them", "Why", "Read the guide\nhttps://example.org/a"),
                Point.of(2), Set.of("Why", "Keep them", "```\nkeep", "```\nBefore.")), words);
    }

    /** The first line of an indented block is code, that of a block with a fence is its language. */
    @ParameterizedTest
    @CsvSource({"'```\nkeep\n  all\n```'", "'```sh\nkeep\n  all\n```'", "'~~~ sh -x\nkeep \t\n  all  \n~~~'",
            "'```sh\nkeep\n  all'", "'    keep\n      all'"})
    void theWordsOfCodeAreItsLinesWithoutItsLanguage(String code) {
        assertEquals(Set.of("a", "```\nkeep", "```\n  all"), words("a\n\n" + code).get(Point.WHOLE));
    }

    @Test
    void codeWithoutALineHasOnlyItsLanguage() {
        assertEquals(Set.of("a"), words("a\n\n```\n\n```").get(Point.WHOLE));
        assertEquals(Set.of("a", "```\nsh"), words("a\n\n```sh\n```").get(Point.WHOLE));
        assertEquals(Set.of("a", "```\nsh"), words("a\n\n```sh").get(Point.WHOLE));
    }

    /** issue 37: what only changes the look of words is no part of them. The sentences of a decision keep it. */
    @ParameterizedTest
    @CsvSource(delimiterString = "=>", quoteCharacter = '\0', textBlock = """
            ~~One.~~ Two. => One;Two
            <del>One.</del> Two! => One;Two
            One ~~~two~~~ => One ~~~two~~~
            ~5 days => ~5 days
            a <b class="x">b</b><I/> c => a b c
            a<br/>b<BR>c => a b c
            a <b b => a <b b
            a <b <i>b</i> => a <b b
            a <bb>b</bb> <b1>c => a <bb>b</bb> <b1>c
            a </ b> < b > => a </ b> < b >
            `a <b>b</b> ~~c~~ &amp;` => a <b>b</b> ~~c~~ &amp;
            `a. B` c => a;B c
            `a b => `a b
            &lt;b&gt; &amp;lt; &quot; => <b> &lt; "
            a&shy;b&#8203;c&nbsp;d&#xA0;e => abc d e
            &#65;&#x42;&#X43; => ABC
            a&#128512;b&#x1F600;&#x10FFFF; => a\uD83D\uDE00b\uD83D\uDE00\uDBFF\uDFFF
            a&#xE0001;b&#917760; => ab
            &#0; &#xD800; &#x110000; &#; &#x; &#-5; &foo; & a; => &#0; &#xD800; &#x110000; &#; &#x; &#-5; &foo; & a;
            a <dfn>b</dfn> <cite>c</cite> <q>d</q> <abbr title="e">f</abbr><wbr>g => a b c d fg
            a<h1>b</h1>c<H6 id=d>e</H6>f<blockquote>g</blockquote> => a b c e f g
            a <h7>b</h7> <h>c => a <h7>b</h7> <h>c
            a <span title="b>c<d">e</span> <b title='"f>'>g</b> => a e g
            a <b title="c>d => a <b title="c>d
            a <b title="c">d" <b e='>f => a d" <b e='>f
            &averylongname; => &averylongname;
            a\\~b\\~ \\<b> => a~b~ <b>
            [ ] One => [ ] One
            """)
    void marksAreNoPartOfTheWords(String text, String words) {
        assertEquals(Set.of(words.split(";(?=[A-Z])")), withoutNotes(words(text)));
    }

    /** The words of the section without the notes of what is struck out. */
    private static Set<String> withoutNotes(Map<Point, Set<String>> words) {
        return words.get(Point.WHOLE).stream().map(Page::withoutStrikes)
                .collect(Collectors.toSet());
    }

    /** issue 37: the marks can turn the meaning, so there is a note of what they strike out. */
    @ParameterizedTest
    @CsvSource(delimiterString = " => ", textBlock = """
            May ~~not~~ go. => {4, 5, 6}May not go
            May ~not~ go. => {4, 5, 6}May not go
            May <s>not</s> go. => {4, 5, 6}May not go
            May <DEL class="a">not</DEL> go. => {4, 5, 6}May not go
            May <strike>n**o**t</strike> go. => {4, 5, 6}May not go
            ~~Go. May not~~ go. => {0, 1, 2, 3, 4, 5, 6}May not go
            """)
    void aNoteSaysWhatIsStruckOut(String text, String note) {
        assertTrue(words(text).get(Point.WHOLE).contains("\n~~" + note), text);
    }

    /** issue 37: tags strike out all between them, also in other paragraphs. A "~~" ends with its paragraph. */
    @ParameterizedTest
    @CsvSource(delimiterString = " => ", textBlock = """
            '<del>\n\nA.\n\n</del>\n\nB.' => A => B
            'A <s>b.\n\n- C.\n\n</s> D.' => C => D
            '<s>\n\n<del>A.</del>\n\nB.\n\n</s>\n\nC.' => B => C
            '</s>\n\n<s>\n\nA.\n\n</s></s>\n\nB.' => A => B
            '<del>\n\n| A. |\n|---|\n\n</del>\n\nB.' => A => B
            """)
    void tagsStrikeOutWhatStandsBetweenThem(String text, String struck, String plain) {
        var words = words(text.replace("\\n", "\n")).get(Point.WHOLE);

        assertTrue(words.contains("\n~~{0, 1}" + struck), words.toString());
        assertTrue(words.contains(plain), words.toString());
    }

    @Test
    void tagsStrikeOutCodeAndReachIntoTheSection() {
        assertEquals(Set.of("\n~~{0, 1}```\nab", "c"),
                words("<s>\n\n```\nab\n```\n\n</s>c").get(Point.WHOLE));
        assertEquals(Set.of("\n~~{0}a", "b"), new Page("a.md", "r1", FIELDS + "<s>\n## Status\n\nAccepted.\n\n"
                + "## Decision\n\na\n\n</s>\n\nb\n").words().get(Point.WHOLE));
        assertTrue(words("~~a b\n\nc~~").get(Point.WHOLE).contains("c"));
    }

    @Test
    void aSentenceWithAndWithoutTheMarksIsTwo() {
        assertEquals(Set.of("\n~~{4, 5, 6}May not go", "May not go"),
                words("May ~~not~~ go. May not go.").get(Point.WHOLE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"May **not** go.", "May <u>not</u> go.", "May ~3 go.",
            "May \\~not\\~ go.", "May `~~not~~` go."})
    void whatIsNotStruckOutHasNoNote(String text) {
        assertEquals(withoutNotes(words(text)), words(text).get(Point.WHOLE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a", "---\nkind: Guide\n---\n", "---\nkind: ADR\n---\n"})
    void aTextThatIsNoRecordHasNoWords(String text) {
        assertEquals(Map.of(), new Page("a.md", "r1", text).words());
        assertEquals(Map.of(), new Page("a.md", "r1", withFields("doc_status: draft\nkind: ADR")).words());
    }

    @Test
    void theBoxOfATaskIsNoPartOfTheWords() {
        assertEquals(Set.of("One", "Two", "[y] Three"),
                words("- [ ] One.\n- [X] Two.\n- [y] Three.").get(Point.WHOLE));
    }

    @Test
    void aStruckOutAddressIsTheSameLink() {
        assertEquals(Set.of("https://example.org/a\nhttps://example.org/a"),
                withoutNotes(words("~~https://example.org/a~~")));
    }

    @Test
    void theSentencesKeepWhatIsStruckOut() {
        assertEquals(List.of("~~One.~~ Two <u>more</u>."),
                sentences(adr("Accepted.", "~~One.~~ Two <u>more</u>.").decision()));
    }

    @Test
    void withoutAListTheWordsAreThoseOfTheSection() {
        assertEquals(Map.of(Point.WHOLE, Set.of("Keep them", "Always")),
                words("Keep them. Always. Keep them."));
    }
}
