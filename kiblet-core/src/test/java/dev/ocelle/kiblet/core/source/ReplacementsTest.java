// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static dev.ocelle.kiblet.core.source.StandingsTest.THREE;
import static dev.ocelle.kiblet.core.source.StandingsTest.file;
import static dev.ocelle.kiblet.core.source.StandingsTest.read;
import static dev.ocelle.kiblet.core.source.StandingsTest.says;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Section 3 of the contract, beyond its examples. Record 1 is the older one, record 2 speaks, record 3 is another. */
class ReplacementsTest {

    private static final String X = "[ADR-0001](0001-r.md)";
    /** Asks about the whole record. */
    private static final String ASK = "question, whole";

    private static Standings two(String status) {
        return read(file(1, "Accepted."), file(2, "Accepted. " + status.replace("X", X)), file(3, "Accepted."));
    }

    private static void assertStand(String status, String one, String two, String three) {
        var standings = two(status);

        assertEquals(List.of(one, two, three),
                List.of(says(standings, 1), says(standings, 2), says(standings, 3)), status);
    }

    // 3.2: words

    @ParameterizedTest
    @ValueSource(strings = {"This record superseding X", "It supercedes X.", "Supersession of X.", "It replaces X.",
        "Replacing X with a shorter rule.", "A replacement for X.", "It withdraws X.", "It withdrew X.",
        "The withdrawal of X.", "It reverses X.", "Reversing X.", "The reversal of X.", "It revokes X.",
        "Revoking X.", "The revocation of X.", "It repeals X.", "The repeal of X.", "X is deprecated.",
        "X was rejected.", "We decided to SUPERSEDE X.", "X, superseded.", "(Supersedes X.)", "- [x] Supersedes X",
        "It obsoletes X.", "Obsoletes X.", "X is obsolete.",
        "It super\u00adsedes X.", "It super\ufe0fsedes ADR\u200b-00\u034f01."})
    void everyFormOfTheWordsAsksAboutTheRecord(String status) {
        assertStand(status, ASK, "counts", "counts");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Extends X.", "Refines X.", "Corrects X.", "Restores decision 1 of X.",
        "Does not replace X.", "It does not amend or supersede X.", "Does not supersede it.",
        "Does not supersede X, ADR-0003 or them.", "Does not supersede either X or ADR-0003; both stand.",
        "(Does not supersede X.)", "Our reversible, irreplaceable rule keeps X.", "Uses the title "
        + "[ADR-0001: Rule 1](0001-r.md)."})
    void otherSentencesAskNothing(String status) {
        assertStand(status, "counts", "counts", "counts");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Does not supersede X in part.|question, whole|counts|counts",
        "Does not supersede X?|question, whole|counts|counts",
        "Does not only supersede X.|question, whole|counts|counts",
        "Does not revoke X.|question, whole|counts|counts",
        "Does not supersede X; replaces ADR-0003.|counts|counts|question, whole",
        "Does not supersede ADR-0003; ADR-0001 is replaced.|question, whole|counts|question, whole",
    })
    void aNegationHoldsOnlyInTheFormOfTheContract(String status, String one, String two, String three) {
        assertStand(status, one, two, three);
    }

    // 3.3: names

    @ParameterizedTest
    @ValueSource(strings = {"ADR-1", "adr-0001", "ADR 1", "ADR\u20110001", "[1](0001-r.md)", "[ADR-1](./0001-r.md)",
        "[ADR-0001](../adr/0001-r.md)", "[ADR-0001](x/../0001%2dr.md)", "[Rule 1](0001-r.md)",
        "[ADR-0001: Rule 1](0001-r.md)", "[0001-r.md](0001-r.md \"title\")", "**[ADR-0001][one]**"})
    void aSureNameReplaces(String name) {
        // The line of a definition is a sentence, so it stands before.
        assertStand("\n\n[one]: 0001-r.md\n\nSupersedes " + name + ".", "no longer counts", "counts", "counts");
    }

    @ParameterizedTest
    @ValueSource(strings = {"[ADR-0001](/adr/0001-r.md)", "[old](//git.example/0001-r.md)",
        "[ADR-0001](0001-r.md?plain=1)", "[old](https://docs.example/adr/0001-r/)",
        "[old](https://docs.example/0001-r.html#top)", "[old](https://docs.example/x?id=ADR-0001)",
        "[old](https://docs.example/0001-an-older-name.md)", "[ADR-0001](0001\\-r.md)", "[old](0001\\-r.md)",
        "[ADR-0001](gone.txt)", "[ADR-0001](https://docs.example/)", "[ADR-0001, the old one](0001-r.md)",
        "[](0001-r.md)", "[ADR-0001: Rule](0001-r.md)", "ADR-0001's first rule", "ADR-0001 (the old one)",
        "[old](0001-r)", "[old](../moved/0001-r.md)"})
    void aNameThatIsNotSureAsks(String name) {
        assertStand("Supersedes " + name + ".", ASK, "counts", "counts");
    }

    @Test
    void aLinkWhoseTextAndTargetDisagreeNamesBoth() {
        assertStand("Supersedes [ADR-0003](0001-r.md).", ASK, "counts", ASK);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADR-0099", "ADR-1234567890", "ADR-0001a", "[old](gone.md)", "[old](guide.md)",
        "[old](sub/gone.md)", "[old](broken.md)"})
    void whatIsNoRecordOfTheSourceAsksAboutTheSpeaker(String name) {
        var standings = read(file(2, "Accepted. We replaced " + name + "."),
                new TextFile("adr/guide.md", "---\nkind: Guide\n---\n"), new TextFile("adr/broken.md", "text"));

        assertEquals(ASK, says(standings, 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../../guide.md", "../../../gone.md", "../notes/gone.md", "https://git.example/gone.md",
        "script.js", "#part"})
    void aTargetOutsideTheFolderNamesNoRecord(String target) {
        assertStand("It supersedes [old](" + target + ").", "counts", "counts", "counts");
        assertStand("Supersedes [old](" + target + ").", "counts", ASK, "counts");
    }

    @Test
    void targetsAreReadRelativeToTheFile() {
        var older = file(1, "Accepted.");
        var newer = file(2, "Accepted. Supersedes [ADR-0001](../a%20b/%C3%BC.md).");
        var standings = read(new TextFile("adr/a b/\u00fc.md", older.text()),
                new TextFile("adr/sub/0002-r.md", newer.text()));

        assertEquals("no longer counts", says(standings, 1));
        assertEquals("counts", says(standings, 2));
    }

    // 3.4: which record is meant

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // Rule 1
        "This record is superseded by ADR-0003.|counts|question, whole|counts",
        "(Superseded by ADR-0003.)|counts|question, whole|counts",
        "[x] Superseded by ADR-0003.|counts|question, whole|counts",
        "It is replaced with ADR-0003.|counts|question, whole|question, whole",
        "Update: replaced by ADR-0003, ADR-0001.|counts|question, whole|counts",
        "Now replaced by ADR-0003 and ADR-0001.|counts|question, whole|counts",
        "Now replaced by the ADR-0003.|counts|question, whole|counts",
        "It was superseded on 2026-05-01 by ADR-0003.|counts|question, whole|counts",
        "It was superseded by decision 2 of ADR-0003.|counts|question, whole|question about 2",
        "Now [superseded by ADR-0003](0003-r.md).|counts|question, whole|counts",
        "Now [superseded by the new rule](0003-r.md).|counts|question, whole|question, whole",
        "X, superseded in part by ADR-0003, explains it.|question, whole|question, whole|counts",
        // Rule 2
        "X is reversed.|question, whole|counts|counts",
        "X and ADR-0003 are withdrawn.|question, whole|counts|question, whole",
        "The rule is revoked.|counts|question, whole|counts",
        "The old rule is replaced by this one.|counts|counts|counts",
        "We rejected JSON.|counts|question, whole|counts",
        // Rule 3
        "As ADR-0003 says, this supersedes X.|question, whole|counts|counts",
        "X: this record supersedes it.|question, whole|counts|counts",
        "It supersedes X as ADR-0002 says.|question, whole|question, whole|counts",
        // Rule 4
        "Accepted, supersedes the older rule.|counts|question, whole|counts",
        "Accepted (2026-05-01) and replaces the older rule.|counts|question, whole|counts",
        "Accepted; superseded, see ADR-0003.|counts|question, whole|question, whole",
        "This record was superseded, see ADR-0003.|counts|question, whole|question, whole",
        "This was withdrawn in favour of ADR-0003.|counts|question, whole|question, whole",
        "Update: superseded, see ADR-0003.|counts|question, whole|question, whole",
        "Decision 2 is superseded, see ADR-0003.|counts|question, whole|question, whole",
        "Replaced by this record: X.|question, whole|question, whole|counts",
        "This record was superseded by this newer one: ADR-0003.|counts|question, whole|question, whole",
        "Update: superseded by this record: ADR-0003.|counts|question, whole|question, whole",
        "This was withdrawn, see ADR-0003 (written by this team).|counts|question, whole|question, whole",
        "As X says, this record was withdrawn in May.|question, whole|question, whole|counts",
        "As X says, this ADR has been withdrawn.|question, whole|question, whole|counts",
        "As X says, this rule was withdrawn.|question, whole|counts|counts",
        "It supersedes 0001-r.md, record 1 and ADR No. 1.|counts|counts|counts",
        "X was superseded, see ADR-0003.|question, whole|counts|question, whole",
        "This record supersedes the previous decision.|counts|question, whole|counts",
        "This decision replaces record 1.|counts|question, whole|counts",
        "Accepted. This supersedes #1.|counts|question, whole|counts",
        "Accepted, this ADR also supercedes 0001-r.md.|counts|question, whole|counts",
        "This record supersedes X.|question, whole|counts|counts",
        "It supersedes the previous decision.|counts|counts|counts",
        "Superseded by ADR-0003, X withdrawn.|counts|question, whole|counts",
        "Superseded ADR-0001.|question, whole|question, whole|counts",
        "Revoked in ADR-0003.|counts|question, whole|question, whole",
        "Superseded: none.|counts|question, whole|counts",
        "It supersedes ADR-0001/3.|question, whole|question, whole|counts",
        "It supersedes ADR-0001 and 3.|question, whole|question, whole|counts",
        "It supersedes ADR-0001, 2, and 3.|question, whole|question, whole|counts",
        "It supersedes ADR-0001 to ADR-0003.|question, whole|question, whole|question, whole",
        "It supersedes ADR-0001 \u2013 0003.|question, whole|question, whole|counts",
    })
    void theRecordThatIsMeant(String status, String one, String two, String three) {
        assertStand(status, one, two, three);
    }

    // 3.5: what follows

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Supersedes X|no longer counts",
        "Replaces X.|no longer counts",
        "Supersedes X. Supersedes ADR-0003.|no longer counts",
        "Only for new sites. Supersedes X.|no longer counts",
        "Supersedes X.\\n\\n### Scope\\n\\nNew sites|question, whole",
        "Supersedes X. Supersedes [old](0003-r.md).|question, whole",
        "Supersedes X. Supersedes ADR-0099.|question, whole",
        "Supersedes X!|question, whole",
        "Supersedes: X.|question, whole",
        "Supersedes X and ADR-0003.|question, whole",
        "Supersedes X. Withdrawn in 2030 at the latest.|question, whole",
        "Supersedes decision 1, 2, and 3 of X.|1 and 2 and 3 no longer count",
        "Supersedes decisions 1 to 2 of X.|1 and 2 no longer count",
        "Supersedes decisions 2-3 of X.|2 and 3 no longer count",
        "Supersedes decisions 1 and 4 of X.|question, whole",
        "Supersedes decisions 3 to 1 of X.|question, whole",
        "Supersedes decisions 0 to 999999999 of X.|question, whole",
        "Supersedes decisions 1 and of X.|question, whole",
        "Supersedes decision 1 of X. Only for new sites.|question about 1",
        "Supersedes the decision 2 of X.|question about 2",
        "Supersedes decision 2 of [old](0001-r.md).|question about 2",
        "Supersedes X (decision 2).|question about 2",
        "Supersedes X (decision 2) and its decision 3.|question about 2 and 3",
        "Supersedes decision 1 of X, and decision 3 of X.|question about 1 and 3",
        "Supersedes decision 1 of X, and X as such.|question about 1",
        "Supersedes X (decision 2) and one more decision.|question, whole",
        "Supersedes X (see decision 2).|question, whole",
        "Supersedes decision 2a of X.|question, whole",
        "Supersedes decision 2.1 of X.|question, whole",
        "Supersedes decision 1 of X and its decision 9.|question, whole",
        "Reverses X and its decision 2.|question, whole",
        "Reverses decision 1 of X, also for ADR-0003 and its decision 2.|question, whole",
    })
    void whatFollowsForTheOlderRecord(String status, String one) {
        assertEquals(one, says(two(status.replace("\\n", "\n")), 1), status);
    }

    @ParameterizedTest
    @ValueSource(strings = {"all", "any", "but", "every", "everything", "except", "excepting", "not", "only", "other",
        "others", "rest", "apart", "without", "unless", "Except"})
    void aWordThatLimitsAsksAboutTheWholeRecord(String word) {
        assertEquals(ASK, says(two("Reverses decision 2 of X, " + word + " the default."), 1));
    }

    /** A browser shows 1, 2, 3 for "1. 3. 4.", so nobody knows which one is "decision 3". */
    @Test
    void aNumberOfAListWithAGapAsksAboutTheWholeRecord() {
        assertEquals(ASK, says(read(file(1, "active", "Accepted.", "1. One.\n3. Three.\n4. Four."),
                file(2, "Accepted. Supersedes decision 3 of ADR-0001.")), 1));
    }

    @Test
    void onlyARecordThatCountsAsAWholeReplaces() {
        var older = file(1, "Accepted.");
        for (var newer : List.of(
                file(2, "Accepted. Withdrawn in part. Supersedes decision 2 of ADR-0001."),
                file(2, "active", "Accepted. Supersedes decision 2 of ADR-0001.", "1. One. Withdrawn."),
                file(2, "draft", "Accepted. Supersedes decision 2 of ADR-0001.", THREE))) {
            assertEquals("question about 2", says(read(older, newer), 1));
        }
        assertEquals("question about 2", says(read(older, file(2, "Accepted. Supersedes decision 2 of ADR-0001."),
                file(3, "Accepted. Reverses decision 1 of ADR-0002 at night.")), 1));
    }

    // 3.6: what a record says about itself

    @ParameterizedTest
    @ValueSource(strings = {"Superseded.", "Withdrawn", "(Superseded by ADR-0002.)", "[x] Superseded.",
        "\u26a0 Superseded, see below.", "Superseded in part.", "Replaced by ADR-0002.", "Rejected by ADR-0002.",
        "Reversed on 5 May 2026.",
        "Revoked 2026-05-01.", "Obsolete.", "Obsoleted by ADR-0002.",
        "Repealed May 2026.", "Withdrawn on May 5.", "Deprecated: use the other.",
        "Now replaced by [the new rule](0002-r.md).", "[Superseded](0002-r.md).",
        "[Superseded by the new rule](0002-r.md).", "Withdrawn as of 2026-05-01.", "Revoked in ADR-0002.",
        "Revoked in the evening.",
        "Superseded in favour of ADR-0002.", "Superseded partly.", "Withdrawn since May.",
        "Deprecated since version 2.",
        "Withdrawn by ADR-0099.", "Superseded by the new cache rule.", "Superseded by 0002.",
        "Superseded by [the rule](https://docs.example/r).", "2026-05-01: Withdrawn.", "On 1 May 2026, revoked.",
        "Now revoked.", "This decision was withdrawn.", "This point is superseded.",
        "This record has been repealed.", "This ADR is superseded.",
        "This ADR has been withdrawn.",
        "2026-05-01: this decision is now reversed.", "This was superseded in part by ADR-0002.",
        "It was superseded by decision 1 of ADR-0002.", "> **Superseded in part by [ADR-0002](0002-r.md).**"})
    void aSentenceInAPointAsksAboutThePoint(String sentence) {
        assertEquals("question about 2", says(decided("1. One.\n2. Two.\n\n   " + sentence + "\n3. Three."), 1));
        assertEquals(ASK, says(decided("1. One.\n2. Two.\n\n" + sentence), 1));
        assertEquals(ASK, says(decided("We keep it.\n\n" + sentence), 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Rejected.", "Deprecated fields are removed.",
        "Replaced files are kept in a backup.",
        "This decision is revoked keys only.", "This key was revoked.", "Now replaced files are kept.",
        "Marked as withdrawn.", "This decision", "This decision has effects.", "This record has revoked, old keys.",
        "`superseded_by` is not shown.", "Refines ADR-0002; superseded by ADR-0003.",
        "The key is replaced by this one.", "Supersedes ADR-0002."})
    void otherSentencesInADecisionAskNothing(String sentence) {
        assertEquals("counts", says(decided("1. " + sentence), 1));
        assertEquals("counts", says(decided("1. " + sentence), 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"~~Two.~~", "~~Two.~~ Withdrawn.", "**~~Two~~**", "<del>Two.</del>",
        "<S>Two.</S>", "<del datetime=\"2026-05-01\">Two.</del>"})
    void aDecisionThatBeginsStruckOutAsks(String point) {
        assertEquals("question about 2", says(decided("1. One.\n2. " + point + "\n3. Three."), 1));
        assertEquals(ASK, says(decided(point), 1));
    }

    @Test
    void aStrikeLaterInADecisionAsksNothing() {
        assertEquals("counts", says(decided("1. One. ~~Two.~~\n2. ~30 days.\n3. <span>Three.</span>"), 1));
    }

    /** The title, the headings and the text above the first section. */
    @ParameterizedTest
    @ValueSource(strings = {"title|Rule 1 (superseded)", "title|Rule 1 - withdrawn",
        "above|> **Superseded by [ADR-0002](0002-r.md)**", "above|> [!WARNING]\n> Superseded by ADR-0002.",
        "above|# ADR-0001: Rule 1 (superseded)", "below|## Update 2026-05-01: superseded by ADR-0002",
        "below|## Update (2026-05-01) - superseded in part by ADR-0002"})
    void whatARecordSaysAtItsTopOrInAHeadingAsks(String row) {
        assertEquals(ASK, says(written(row), 1), row);
        assertEquals("counts", says(written(row), 2), row);
    }

    @ParameterizedTest
    @ValueSource(strings = {"title|Rule 1", "above|This record supersedes ADR-0002.", "below|## Supersedes ADR-0002",
        "below|## Notes\n\nSuperseded by ADR-0002.", "above|It does not supersede ADR-0002.",
        "below|## Considered and rejected"})
    void otherTextOutsideTheTwoSectionsAsksNothing(String row) {
        assertEquals("counts", says(written(row), 1), row);
        assertEquals("counts", says(written(row), 2), row);
    }

    private static Standings written(String row) {
        var says = row.substring(6).replace("\\n", "\n");
        var one = file(1, "Accepted.").text();
        var text = switch (row.substring(0, 5)) {
            case "title" -> one.replace("Rule 1", says);
            case "above" -> one.replace("## Status", says + "\n\n## Status");
            default -> one + "\n" + says + "\n";
        };
        return read(new TextFile("adr/0001-r.md", text), file(2, "Accepted."));
    }

    private static Standings decided(String decision) {
        return read(file(1, "active", "Accepted.", decision), file(2, "Accepted."), file(3, "Accepted."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"The limit is superseded by ADR-0004.", "The limit is replaced by [ADR-0004](0004-r.md).",
        "Two (superseded by ADR-0004)", "The limit is superseded by [the new rule](0004-r.md)."})
    void theFileOfTheNewerRecordMakesNoDifference(String sentence) {
        var older = file(1, "active", "Accepted.", "1. One.\n2. " + sentence);
        var newer = file(4, "Accepted.");
        for (var others : List.<List<FileAt>>of(List.of(newer), List.of(),
                List.of(new TextFile("adr/0004-r.md", "text")),
                List.of(newer, new TextFile("adr/0004-again.md", newer.text())))) {
            var files = new ArrayList<FileAt>(others);
            files.add(older);
            assertEquals("question about 2", says(read(files.toArray(FileAt[]::new)), 1));
        }
    }

    // Hostile texts

    /** One record has many decisions, another names all of them again and again. */
    @ParameterizedTest
    @CsvSource({"500, 1300", "500, 7000"})
    void manyReasonsAreOne(int decisions, int sentences) {
        var says = IntStream.range(0, sentences).mapToObj(k ->
                "Reverses decisions 1 to " + decisions + " of ADR-1, " + k + " x.").collect(Collectors.joining(" "));
        var files = List.<FileAt>of(file(1, "active", "Accepted.", "1. a\n".repeat(decisions)),
                file(2, "Accepted. " + says));

        // "ADR-1, 7" writes more records than it names, so record 2 has one reason for all too.
        assertOneReason(files, 1, (long) decisions * sentences, 2);
    }

    @Test
    void manyRecordsThatNameAllOthersHaveOneReasonEach() {
        var names = IntStream.rangeClosed(1, 1000).mapToObj(n -> "ADR-" + n).collect(Collectors.joining(" "));
        var files = IntStream.rangeClosed(1, 1000).mapToObj(n -> (FileAt) new TextFile("adr/" + n + ".md",
                file(1, "Accepted. It replaces " + names).text().replace("ADR-0001:", "ADR-" + n + ":"))).toList();

        // Each of the others, and its own sentence, which names itself.
        assertOneReason(files, 1, 1000, 1000);
    }

    private static void assertOneReason(List<FileAt> files, int number, long reasons, int records) {
        assertTimeoutPreemptively(Duration.ofSeconds(40), () -> {
            var standings = Standings.of(new FolderAt("r1", files));
            var found = standings.records().get(number).reasons();

            assertEquals(Set.of(Point.WHOLE), found.keySet());
            assertEquals(List.of(Cause.Kind.MANY), found.get(Point.WHOLE).stream().map(Cause::kind).toList());
            var sentence = found.get(Point.WHOLE).getFirst().sentence().orElseThrow();
            assertTrue(sentence.startsWith(reasons + " reasons ("), sentence);
            assertEquals(ASK, says(standings, number));
            var all = standings.records().values().stream()
                    .flatMap(f -> f.reasons().values().stream()).flatMap(List::stream).count();
            assertEquals(records, all);
        });
    }

    @Test
    void theTimeGrowsOnlyWithTheText() {
        for (var part : List.of("supersedes ", "superseded ", "superseded by ", "ADR-1 ", "ADR-1, ", "ADR", "ADR-",
        "- ",
                "decision 1 of ADR-1 ", "decisions 1-3, ", "its decision 2 ", "does not supersede ",
                "does not supersede ADR-1, ", "does not supersede )", "[a](0001-r.md) ", "[a](", "../", "%", "%C3",
                "9", "( ", "superseded in part by the ", "Supersedes ADR-1. ", "Superseded by ADR-3. ")) {
            var status = "Accepted. Supersedes " + part.repeat(256 * 1024 / part.length());
            var link = "Supersedes [a](" + part.strip().repeat(200 * 1024 / part.strip().length()) + ").";
            assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
                for (var text : List.of(status, link)) {
                    Standings.of(new FolderAt("r1", List.of(file(1, "active", "Accepted.", status),
                            file(2, text), file(3, "Accepted."))));
                }
            }, part);
        }
    }

    /** A link is compared with the title, the file name and the path without going over them for each link. */
    @ParameterizedTest
    @CsvSource({"250000, 1", "1, 4000"})
    void theTimeDoesNotGrowWithLinksTimesTitleOrPath(int title, int path) {
        var folder = "d/".repeat(path / 2);
        var one = file(1, "Accepted.").text().replace("Rule 1", "y".repeat(title));
        var links = file(2, "Accepted.\n\n" + "[x](1.md) ".repeat(25_000)).text();
        var files = new ArrayList<FileAt>(List.of(new TextFile(folder + "1.md", one)));
        for (int i = 2; i <= 11; i++) {
            files.add(new TextFile(folder + i + ".md", links.replace("ADR-0002", "ADR-" + i)));
        }

        // Far more than it takes, because other tests may run beside this one.
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> Standings.of(new FolderAt("r1", files)));
    }

    @Test
    void aLinkWithTheTitleOfARecordIsSureAlsoWithSignsThatNobodySees() {
        var one = new TextFile("adr/0001-r.md", file(1, "Accepted.").text().replace("Rule 1", "\u26a0\ufe0f Rule"));

        for (var text : List.of("ADR-0001: \u26a0\ufe0f Rule", "\u26a0 Rule", "0001-r.md")) {
            assertEquals("no longer counts",
                    says(read(one, file(2, "Accepted. Supersedes [" + text + "](0001-r.md).")), 1), text);
        }
    }
}
