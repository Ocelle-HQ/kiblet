// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.Cause.Kind;
import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.FileAt.UnreadableFile;
import dev.ocelle.kiblet.core.source.Standing.How;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StandingsTest {

    static final String THREE = "1. One.\n2. Two.\n3. Three.";

    static TextFile file(int number, String docStatus, String status, String decision) {
        return new TextFile("adr/000" + number + "-r.md", "---\ntitle: \"ADR-000" + number + ": Rule " + number
                + "\"\ndoc_status: " + docStatus + "\nkind: ADR\n---\n## Status\n\n" + status + "\n\n## Decision\n\n"
                + decision + "\n");
    }

    static TextFile file(int number, String status) {
        return file(number, "active", status, THREE);
    }

    /** The result for the files in every order. There must be only one. */
    static Standings read(FileAt... files) {
        var results = orders(List.of(files)).stream().map(o -> Standings.of(new FolderAt("r1", o)))
                .collect(Collectors.toSet());
        assertEquals(1, results.size());
        return results.iterator().next();
    }

    private static List<List<FileAt>> orders(List<FileAt> files) {
        if (files.isEmpty()) {
            return List.of(List.of());
        }
        var orders = new ArrayList<List<FileAt>>();
        for (var first : files) {
            var rest = new ArrayList<>(files);
            rest.remove(first);
            for (var order : orders(rest)) {
                var all = new ArrayList<FileAt>(List.of(first));
                all.addAll(order);
                orders.add(all);
            }
        }
        return orders;
    }

    /** How a record stands, in the words of section 6 of the contract. */
    static String says(Standings standings, int number) {
        var found = standings.records().get(number);
        var stands = Standings.stand(found.adr(), found.reasons(), Optional.empty());
        assertEquals(Point.WHOLE, stands.getFirst().point());
        return switch (stands.getFirst().how()) {
            case WAITS -> "question, whole";
            case NO_LONGER_COUNTS -> "no longer counts";
            case NOT_ACCEPTED_YET -> "not accepted yet";
            case LEFT_OUT -> "left out";
            case COUNTS -> {
                var ended = numbers(stands, How.NO_LONGER_COUNTS);
                var waiting = numbers(stands, How.WAITS);
                var parts = new ArrayList<String>();
                if (!ended.isEmpty()) {
                    parts.add(ended + (ended.contains(" and ") ? " no longer count" : " no longer counts"));
                }
                if (!waiting.isEmpty()) {
                    parts.add("question about " + waiting);
                }
                yield parts.isEmpty() ? "counts" : String.join(", ", parts);
            }
        };
    }

    private static String numbers(List<Standing> stands, How how) {
        return stands.stream().skip(1).filter(s -> s.how() == how)
                .map(s -> String.valueOf(s.point().decision().orElseThrow())).collect(Collectors.joining(" and "));
    }

    private static Cause cause(Kind kind, int other, String sentence) {
        return new Cause(kind, OptionalInt.of(other), Optional.of(sentence));
    }

    // The folder

    @Test
    void eachNumberHasItsPageAndEachFileWithAFaultAMessage() {
        var good = file(1, "Accepted.");
        var broken = new TextFile("adr/broken.md", "text");
        var standings = read(good, broken, new UnreadableFile("adr/a.md", FileAt.Why.TOO_LARGE),
                new TextFile("adr/guide.md", "---\nkind: Guide\n---\n"));

        assertEquals(Set.of(1), standings.records().keySet());
        assertEquals(new Page(good.path(), "r1", good.text()), standings.records().get(1).page());
        assertEquals(How.COUNTS, standings.records().get(1).statuses());
        assertEquals(Map.of(), standings.records().get(1).reasons());
        assertEquals(List.of(new Standings.Message("adr/a.md", FileFault.TOO_LARGE),
                new Standings.Message("adr/broken.md", FileFault.NO_FIELDS)), standings.messages());
    }

    @Test
    void aDraftWithoutANumberIsOnlyWatched() {
        var standings = read(new TextFile("adr/template.md",
                "---\ntitle: Template\ndoc_status: draft\nkind: ADR\n---\n"));

        assertEquals(new Standings(new TreeMap<>(), List.of()), standings);
    }

    @Test
    void everyReasonThatAFileCannotBeReadIsAFault() {
        for (var why : FileAt.Why.values()) {
            assertEquals(List.of(new Standings.Message("a.md", FileFault.valueOf(why.name()))),
                    read(new UnreadableFile("a.md", why)).messages());
        }
    }

    @Test
    void twoFilesWithOneNumberGiveNoRecordAndTwoMessages() {
        var one = file(1, "Accepted. Supersedes ADR-0003.");
        var other = new TextFile("adr/0001-other.md", one.text());
        var standings = read(one, other, file(2, "Accepted. Supersedes ADR-0001."), file(3, "Accepted."));

        assertEquals(Set.of(2, 3), standings.records().keySet());
        assertEquals(List.of(new Standings.Message("adr/0001-other.md", FileFault.NUMBER_TWICE),
                new Standings.Message("adr/0001-r.md", FileFault.NUMBER_TWICE)), standings.messages());
        assertEquals("question, whole", says(standings, 2));
        assertEquals("counts", says(standings, 3));
    }

    // Chains and circles; "read" tries every order

    @Test
    void inAChainOnlyTheLastReplacementIsCertain() {
        var standings = read(file(1, "Accepted."), file(2, "Accepted. Supersedes ADR-0001."),
                file(3, "Accepted. Supersedes ADR-0002."));

        assertEquals("question, whole", says(standings, 1));
        assertEquals("no longer counts", says(standings, 2));
        assertEquals("counts", says(standings, 3));
    }

    @Test
    void inACircleEverythingIsAQuestion() {
        var two = read(file(1, "Accepted. Supersedes ADR-0002."), file(2, "Accepted. Supersedes ADR-0001."));
        assertEquals("question, whole", says(two, 1));
        assertEquals("question, whole", says(two, 2));

        var three = read(file(1, "Accepted. Supersedes ADR-0002."), file(2, "Accepted. Supersedes ADR-0003."),
                file(3, "Accepted. Supersedes ADR-0001."));
        for (int n = 1; n <= 3; n++) {
            assertEquals("question, whole", says(three, n));
        }
    }

    @Test
    void aRecordThatNamesItselfIsAQuestion() {
        assertEquals("question, whole", says(read(file(1, "Accepted. Supersedes ADR-0001.")), 1));
        assertEquals("question, whole",
                says(read(file(1, "Accepted. Supersedes decision 2 of ADR-0001.")), 1));
    }

    @Test
    void aRecordThatIsNotAcceptedYetHasNoEffectAndIsNotAsked() {
        var standings = read(file(1, "Accepted."),
                file(2, "active", "Proposed. Supersedes ADR-0001. Superseded in part by ADR-0001.", THREE));

        assertEquals("counts", says(standings, 1));
        assertEquals("not accepted yet", says(standings, 2));
        assertEquals("not accepted yet", says(read(file(1, "Proposed."), file(2, "Accepted. Reverses ADR-0001 "
                + "in part.")), 1));
    }

    @Test
    void reasonsNameTheOtherRecordAndTheSentence() {
        var standings = read(file(1, "Accepted. Withdrawn in part."), file(2, "Accepted. Supersedes ADR-0001 "
                + "in part."), file(3, "Accepted. Supersedes decision 2 of ADR-0001."), file(4, "Draft."));

        assertEquals(Map.of(
                Point.WHOLE, List.of(cause(Kind.ASKED, 2, "Supersedes ADR-0001 in part."),
                        Cause.of(Kind.STATUSES),
                        new Cause(Kind.ITSELF, OptionalInt.empty(), Optional.of("Withdrawn in part."))),
                Point.of(2), List.of(cause(Kind.REPLACED, 3, "Supersedes decision 2 of ADR-0001."))),
                standings.records().get(1).reasons());
        assertEquals(Map.of(Point.WHOLE, List.of(Cause.of(Kind.STATUSES))), standings.records().get(4).reasons());
        assertEquals(How.WAITS, standings.records().get(4).statuses());
    }

    @Test
    void aLongSentenceIsCutButAnotherOneIsStillAnotherReason() {
        var sentence = "Reverses ADR-0001 in part, " + "x".repeat(972) + ".";
        assertEquals(1000, sentence.length());
        assertEquals(sentence, reason(sentence));

        var longer = sentence.replace(".", "yz.");
        assertEquals(sentence.replace(".", "y") + " [...] (1002 characters, " + print(longer)
                + ")", reason(longer));
        assertNotEquals(reason(longer), reason(sentence.replace(".", "yw.")));
        // Two texts of the same length and hash code, and two that differ in one byte of a character
        assertNotEquals(reason(sentence.replace(".", "Aa.")), reason(sentence.replace(".", "BB.")));
        assertNotEquals(reason(sentence.replace(".", "ya.")), reason(sentence.replace(".", "y\u0161.")));
        assertNotEquals(reason(sentence.replace(".", "ya.")), reason(sentence.replace(".", "yb.")));
        // A character of two parts stays whole: a store could not keep half of it.
        assertTrue(reason(sentence.replace(".", "\ud83d\ude00 and more.")).startsWith(
                sentence.replace(".", " [...] (")));
    }

    private static UUID print(String text) {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_16BE));
    }

    @Test
    void aControlCharacterIsNotKeptInAReason() {
        assertEquals("Reverses\ufffd ADR-0001.", reason("Reverses\u0001 ADR-0001."));
    }

    // At most 20 reasons

    private static TextFile reverses(int number, int from, int to) {
        return file(number, "Accepted. " + IntStream.rangeClosed(from, to)
                .mapToObj(n -> "Reverses decision 2 of ADR-0001, " + n + ".").collect(Collectors.joining(" ")));
    }

    private static List<Standing> stand(Map<Point, List<Cause>> reasons, FileAt... files) {
        return Standings.stand(read(files).records().get(1).adr(), reasons, Optional.empty());
    }

    private static List<Kind> kinds(Map<Point, List<Cause>> reasons, Point point) {
        return reasons.getOrDefault(point, List.of()).stream().map(Cause::kind).distinct().toList();
    }

    @Test
    void twentyReasonsAreKeptAndMoreAreOne() {
        var one = file(1, "Accepted.");
        assertEquals(20, read(one, reverses(2, 1, 20)).records().get(1).reasons().get(Point.of(2)).size());

        var more = read(one, reverses(2, 1, 21)).records().get(1).reasons();
        assertEquals(Set.of(Point.WHOLE), more.keySet());
        assertEquals(List.of(Kind.MANY), kinds(more, Point.WHOLE));
        assertNotEquals(more, read(one, reverses(2, 2, 22)).records().get(1).reasons());
        assertNotEquals(more, read(one, reverses(3, 1, 21)).records().get(1).reasons());
        // The same sentences ask about the whole record if it has no decision 2.
        assertNotEquals(more, read(file(1, "active", "Accepted.", "1. One."), reverses(2, 1, 21))
                .records().get(1).reasons());
        // The same sentence twice is one reason.
        assertEquals(20, read(one, file(2, "Accepted. " + "Reverses decision 2 of ADR-0001. ".repeat(30)),
                reverses(3, 1, 19)).records().get(1).reasons().get(Point.of(2)).size());
        // The statuses count too.
        assertEquals(List.of(Kind.MANY), kinds(read(file(1, "draft", "Accepted.", THREE), reverses(2, 1, 20))
                .records().get(1).reasons(), Point.WHOLE));
    }

    @Test
    void manyGoesOnUnlessThisReadingGivesMany() {
        var one = file(1, "Accepted.");
        var many = goOn(List.of(), one, reverses(2, 1, 21));
        var earlier = stand(many, one);

        assertEquals(many, goOn(earlier, one));
        assertEquals(many, goOn(earlier, one, file(2, "Accepted.")));
        var next = goOn(earlier, one, reverses(2, 1, 3));
        assertEquals(many.get(Point.WHOLE), next.get(Point.WHOLE));
        assertEquals(3, next.get(Point.of(2)).size());
        assertEquals(goOn(List.of(), one, reverses(2, 1, 22)), goOn(earlier, one, reverses(2, 1, 22)));
    }

    /** Counted twice, the eleven that go on and the same eleven of this reading would be more than 20. */
    @Test
    void theSameReasonsReadTwiceAreNotCountedTwice() {
        var sentences = IntStream.rangeClosed(1, 11).mapToObj(n -> "Reverses decision 2 of ADR-0001, " + n + ".")
                .collect(Collectors.joining(" "));
        var files = new FileAt[] {file(1, "Accepted."), file(2, "superseded", "Accepted. " + sentences, THREE)};
        var once = goOn(List.of(), files);
        assertEquals(11, once.get(Point.of(2)).size());

        assertEquals(once, goOn(stand(once, files), files));
    }

    /** In each case the reasons of this reading and those that go on are more than 20 together. */
    @ParameterizedTest
    @CsvSource({"1", "19", "20", "21"})
    void theLimitHoldsForTheSumAndASecondReadingAddsNothing(int now) {
        var one = file(1, "Accepted.");
        var before = stand(goOn(List.of(), one, reverses(3, 1, 20)), one);
        var files = new FileAt[] {one, reverses(2, 1, now), file(3, "Proposed.")};

        var sum = goOn(before, files);

        assertTrue(sum.values().stream().mapToInt(List::size).sum() <= 20);
        assertEquals(List.of(Kind.MANY), kinds(sum, Point.WHOLE));
        assertEquals(sum, goOn(stand(sum, files), files));
        assertNotEquals(sum, goOn(stand(sum, files), one, reverses(2, 2, now + 1), file(3, "Proposed.")));
    }

    private static String reason(String sentence) {
        return read(file(1, "Accepted."), file(2, "Accepted. " + sentence)).records().get(1).reasons()
                .get(Point.WHOLE).getFirst().sentence().orElseThrow();
    }

    // "Reasons go on"

    private static final String TWO_REPLACES = "Supersedes decision 2 of ADR-0001.";

    private static List<Standing> earlier(Point point, Cause... causes) {
        return List.of(new Standing(Point.WHOLE, How.COUNTS, List.of(), false),
                new Standing(point, How.WAITS, Arrays.asList(causes), true));
    }

    private static Map<Point, List<Cause>> goOn(List<Standing> earlier, FileAt... files) {
        return read(files).goOn(1, earlier, Optional.empty());
    }

    @ParameterizedTest
    @CsvSource({"REPLACED", "HAD_REPLACED"})
    void aReplacementThatIsNotSaidAnyMoreHadReplaced(Kind before) {
        var earlier = earlier(Point.of(2), cause(before, 2, TWO_REPLACES));
        var had = Map.of(Point.of(2), List.of(cause(Kind.HAD_REPLACED, 2, TWO_REPLACES)));

        assertEquals(had, goOn(earlier, file(1, "Accepted."), file(2, "Accepted.")));
        assertEquals(had, goOn(earlier, file(1, "Accepted.")));
    }

    @Test
    void aReplacementThatIsStillSaidStays() {
        var now = Map.of(Point.of(2), List.of(cause(Kind.REPLACED, 2, TWO_REPLACES)));
        for (var kind : List.of(Kind.REPLACED, Kind.HAD_REPLACED)) {
            assertEquals(now, goOn(earlier(Point.of(2), cause(kind, 2, "Replaces decision 2 of ADR-0001.")),
                    file(1, "Accepted."), file(2, "Accepted. " + TWO_REPLACES)));
        }
    }

    @Test
    void whoReplacesTheWholeRecordReplacesEachDecision() {
        assertEquals(Map.of(Point.WHOLE, List.of(cause(Kind.REPLACED, 2, "Supersedes ADR-0001."))),
                goOn(earlier(Point.of(2), cause(Kind.REPLACED, 2, TWO_REPLACES)),
                        file(1, "Accepted."), file(2, "Accepted. Supersedes ADR-0001.")));
    }

    @Test
    void whoReplacesOneDecisionDoesNotReplaceTheWholeRecord() {
        var whole = List.of(new Standing(Point.WHOLE, How.NO_LONGER_COUNTS,
                List.of(cause(Kind.REPLACED, 2, "Supersedes ADR-0001.")), false));

        assertEquals(Map.of(Point.WHOLE, List.of(cause(Kind.HAD_REPLACED, 2, "Supersedes ADR-0001.")),
                        Point.of(2), List.of(cause(Kind.REPLACED, 2, TWO_REPLACES))),
                goOn(whole, file(1, "Accepted."), file(2, "Accepted. " + TWO_REPLACES)));
    }

    @Test
    void anotherRecordThatReplacesNowDoesNotEndTheReason() {
        assertEquals(Map.of(Point.of(2), List.of(cause(Kind.REPLACED, 3, TWO_REPLACES),
                        cause(Kind.HAD_REPLACED, 2, TWO_REPLACES))),
                goOn(earlier(Point.of(2), cause(Kind.REPLACED, 2, TWO_REPLACES)),
                        file(1, "Accepted."), file(3, "Accepted. " + TWO_REPLACES)));
    }

    @ParameterizedTest
    @CsvSource({
        "active, Accepted., false",
        "durable, Accepted., false",
        "active, Proposed., true",
        "superseded, Accepted., true",
        "superseded, Superseded by ADR-0003., true",
        "active, Withdrawn., true",
    })
    void aQuestionStaysOnlyIfTheOtherRecordIsNoLongerAccepted(String docStatus, String status, boolean stays) {
        var asked = cause(Kind.ASKED, 2, "Reverses decision 2 of ADR-0001.");

        assertEquals(stays ? Map.of(Point.of(2), List.of(asked)) : Map.of(),
                goOn(earlier(Point.of(2), asked), file(1, "Accepted."), file(2, docStatus, status, THREE),
                        file(3, "Accepted.")));
    }

    @Test
    void aQuestionStaysIfTheOtherRecordIsGoneOrBroken() {
        var asked = cause(Kind.ASKED, 2, "Reverses decision 2 of ADR-0001.");
        var stays = Map.of(Point.of(2), List.of(asked));

        assertEquals(stays, goOn(earlier(Point.of(2), asked), file(1, "Accepted.")));
        assertEquals(stays, goOn(earlier(Point.of(2), asked), file(1, "Accepted."),
                new TextFile("adr/0002-r.md", "broken")));
    }

    @Test
    void aReasonGoesToTheWholeRecordIfTheDecisionIsGone() {
        var asked = cause(Kind.ASKED, 3, "Reverses decision 2 of ADR-0001.");
        var had = cause(Kind.HAD_REPLACED, 2, TWO_REPLACES);
        var earlier = earlier(Point.of(2), cause(Kind.REPLACED, 2, TWO_REPLACES), asked);
        var shorter = file(1, "active", "Accepted.", "1. One.");

        assertEquals(Map.of(Point.WHOLE, List.of(had, asked)), goOn(earlier, shorter));
        assertEquals(Map.of(Point.WHOLE, List.of(cause(Kind.REPLACED, 2, "Supersedes ADR-0001."), asked)),
                goOn(earlier, shorter, file(2, "Accepted. Supersedes ADR-0001.")));
    }

    @Test
    void theOwnReasonsOfARecordDoNotGoOn() {
        assertEquals(Map.of(), goOn(earlier(Point.of(2), Cause.of(Kind.NO_FILE), Cause.of(Kind.STATUSES),
                new Cause(Kind.ITSELF, OptionalInt.empty(), Optional.of("Withdrawn."))), file(1, "Accepted.")));
    }

    @Test
    void aReasonThatIsStillSaidIsNotDoubled() {
        var sentence = "Reverses decision 2 of ADR-0001.";
        var asked = cause(Kind.ASKED, 2, sentence);

        assertEquals(Map.of(Point.of(2), List.of(asked)), goOn(earlier(Point.of(2), asked), file(1, "Accepted."),
                file(2, "superseded", "Accepted. " + sentence, THREE)));
    }

    // "How does a point stand?"

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
        "NOT_ACCEPTED_YET, -, -, NOT_ACCEPTED_YET",
        "NOT_ACCEPTED_YET, REPLACED, true, NOT_ACCEPTED_YET",
        "NO_LONGER_COUNTS, -, -, NO_LONGER_COUNTS",
        "NO_LONGER_COUNTS, HAD_REPLACED, true, NO_LONGER_COUNTS",
        "COUNTS, REPLACED, -, NO_LONGER_COUNTS",
        "COUNTS, REPLACED ASKED, true, NO_LONGER_COUNTS",
        "COUNTS, HAD_REPLACED, -, WAITS",
        "COUNTS, ASKED, -, WAITS",
        "WAITS, STATUSES, -, WAITS",
        "COUNTS, ITSELF, -, WAITS",
        "COUNTS, NO_FILE, -, WAITS",
        "COUNTS, ASKED, true, COUNTS",
        "WAITS, STATUSES, true, COUNTS",
        "COUNTS, ASKED, false, LEFT_OUT",
        "COUNTS, -, -, COUNTS",
        "COUNTS, -, false, COUNTS",
    })
    void howAPointStands(How statuses, String kinds, Boolean answer, How expected) {
        var reasons = kinds == null ? List.<Cause>of()
                : Arrays.stream(kinds.split(" ")).map(k -> Cause.of(Kind.valueOf(k))).toList();

        assertEquals(expected, Standings.how(statuses, reasons, Optional.ofNullable(answer)));
    }

    @Test
    void whatHoldsForTheWholeRecordHoldsForEachDecision() {
        var adr = read(file(1, "Accepted.")).records().get(1).adr();
        var asked = List.of(cause(Kind.ASKED, 2, "a"));
        var replaced = List.of(cause(Kind.REPLACED, 3, "b"));

        assertEquals(List.of(new Standing(Point.WHOLE, How.WAITS, asked, false),
                        new Standing(Point.of(1), How.WAITS, List.of(), false),
                        new Standing(Point.of(2), How.NO_LONGER_COUNTS, replaced, false),
                        new Standing(Point.of(3), How.WAITS, List.of(), false)),
                Standings.stand(adr, Map.of(Point.WHOLE, asked, Point.of(2), replaced), Optional.empty()));
        assertEquals(List.of(How.COUNTS, How.COUNTS, How.LEFT_OUT, How.COUNTS),
                Standings.stand(adr, Map.of(Point.of(2), asked), Optional.of(false)).stream()
                        .map(Standing::how).toList());
    }

    @Test
    void theStandingsOfARecordWithoutAListAreOne() {
        var found = read(file(1, "active", "Accepted.", "We keep them.")).records().get(1);

        assertEquals(List.of(new Standing(Point.WHOLE, How.COUNTS, List.of(), false)),
                Standings.stand(found.adr(), found.reasons(), Optional.empty()));
    }

    // A list that is numbered anew

    private static final String ONE_REPLACES = "Supersedes decision 1 of ADR-0001.";

    /** What waits after each reading of record 1 with these decisions, one reading after the other. */
    private static List<List<Integer>> waiting(String second, String... decisions) {
        var waiting = new ArrayList<List<Integer>>();
        var earlier = List.<Standing>of();
        var before = Optional.<RecordReader.Adr>empty();
        for (var decision : decisions) {
            var now = read(file(1, "active", "Accepted.", decision), file(2, second));
            var reasons = now.goOn(1, earlier, before);
            before = Optional.of(now.records().get(1).adr());
            earlier = Standings.stand(before.get(), reasons, Optional.empty());
            assertEquals(reasons, now.goOn(1, earlier, before), "a second reading");
            waiting.add(earlier.stream().filter(s -> s.how() == How.WAITS)
                    .map(s -> s.point().decision().orElse(0)).toList());
        }
        return waiting;
    }

    @ParameterizedTest
    @CsvSource({
        "1. a 2. b, 1. b 2. a, 1. b 2. c 3. a",
        "1. a 2. b, 1. b 2. **a**, 1. b 2. c 3. a\u200b",
        "1. a 2. a, 1. b 2. a 3. a, ''",
    })
    void theWordsOfAReplacedDecisionAreAskedUnderAnotherNumber(String first, String then, String last) {
        var texts = Arrays.asList(first, then, last).stream().filter(text -> !text.isEmpty())
                .map(text -> text.replaceAll(" (?=[0-9]\\.)", "\n")).toArray(String[]::new);
        var expected = last.isEmpty() ? List.of(List.of(), List.of(3)) : List.of(List.of(), List.of(2), List.of(2, 3));

        assertEquals(expected, waiting("Accepted. " + ONE_REPLACES, texts));
    }

    @Test
    void aRenumberedListKeepsWhoReplacedTheDecision() {
        var replaced = cause(Kind.REPLACED, 2, ONE_REPLACES);
        var before = read(file(1, "active", "Accepted.", "1. a\n2. b")).records().get(1).adr();
        var now = read(file(1, "active", "Accepted.", "1. b\n2. a"), file(2, "Accepted. " + ONE_REPLACES));

        assertEquals(Map.of(Point.of(1), List.of(replaced),
                        Point.of(2), List.of(cause(Kind.HAD_REPLACED, 2, ONE_REPLACES))),
                now.goOn(1, earlier(Point.of(1), replaced), Optional.of(before)));
        assertEquals(Map.of(Point.of(1), List.of(replaced)),
                now.goOn(1, earlier(Point.of(1), replaced), Optional.empty()));
    }
}
