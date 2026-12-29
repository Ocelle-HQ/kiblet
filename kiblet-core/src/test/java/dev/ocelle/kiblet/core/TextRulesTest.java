// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.Reason.Field.IDENTITY_NAME;
import static dev.ocelle.kiblet.core.Reason.Field.KINDS;
import static dev.ocelle.kiblet.core.Reason.Field.LINKS;
import static dev.ocelle.kiblet.core.Reason.Field.PART;
import static dev.ocelle.kiblet.core.Reason.Field.PATHS;
import static dev.ocelle.kiblet.core.Reason.Field.PROJECT_NAME;
import static dev.ocelle.kiblet.core.Reason.Field.REASON;
import static dev.ocelle.kiblet.core.Reason.Field.SOURCE;
import static dev.ocelle.kiblet.core.Reason.Field.TEXT;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TextRulesTest {

    private static final VersionId VERSION = new VersionId(new UUID(0, 1));

    @ParameterizedTest
    @ValueSource(ints = {0x00, 0x08, 0x0B, 0x0C, 0x1F, 0x7F, 0x85, 0x9F, 0x2028, 0x2029, 0xFFF9, 0xFFFA, 0xFFFB,
            0xD800, 0xDFFF, 0x00AD, 0x180E, 0x200B, 0x202E, 0x3164, 0xFEFF, 0xE0001})
    void refusesACharacterThatAPersonCannotSee(int codePoint) {
        var text = "ab" + Character.toString(codePoint) + "c";

        assertEquals(new Reason.BadCharacter(TEXT, 3, codePoint), refusal(content(text)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a\tb", "a\nb", "a\r\nb", "a\u200Cb", "a\u200Db", "\u2764\uFE0E", "\u2764\uFE0F",
            "\uD83D\uDE00", "\u00e4 \u4e2d"})
    void acceptsWhatAPersonSees(String text) {
        assertDoesNotThrow(() -> TextRules.check(content(text)));
    }

    @Test
    void refusesAnInvisibleCharacterAtTheLastPosition() {
        var text = "a".repeat(9_999) + "\u200B";

        assertEquals(new Reason.BadCharacter(TEXT, 10_000, 0x200B), refusal(content(text)));
    }

    @Test
    void refusesACarriageReturnWithoutALineFeed() {
        assertEquals(new Reason.BadCharacter(TEXT, 2, '\r'), refusal(content("a\rb")));
        assertEquals(new Reason.BadCharacter(TEXT, 2, '\r'), refusal(content("a\r")));
    }

    @Test
    void refusesAnUnpairedSurrogate() {
        assertEquals(new Reason.BadCharacter(TEXT, 2, 0xDE00), refusal(content("a\uDE00")));
        assertEquals(new Reason.BadCharacter(TEXT, 1, 0xD83D), refusal(content("\uD83Da")));
    }

    @Test
    void countsPositionsInCodePoints() {
        assertEquals(new Reason.BadCharacter(TEXT, 2, 0x200B), refusal(content("\uD83D\uDE00\u200B")));
    }

    @Test
    void namesTheFirstBadCharacter() {
        assertEquals(new Reason.BadCharacter(TEXT, 2, 0x2028), refusal(content("a\u2028\u200B")));
    }

    /**
     * Unicode 16.0.0, which Java 25 implements. Taken from the npm package {@code @unicode/unicode-16.0.0}
     * 2.1.1, which is generated from the Unicode Character Database, not from the database files themselves.
     */
    @Test
    void theTableOfIgnorableCodePointsIsThatOfUnicode16() {
        var ignorable = IntStream.rangeClosed(0, Character.MAX_CODE_POINT)
                .filter(TextRules::isDefaultIgnorable).boxed().toList();
        var edges = ignorable.stream()
                .filter(c -> !TextRules.isDefaultIgnorable(c - 1) || !TextRules.isDefaultIgnorable(c + 1))
                .map(Integer::toHexString)
                .collect(Collectors.joining(" "));

        assertEquals(4174, ignorable.size());
        // First and last of each range; a range of one code point is named once.
        assertEquals("ad 34f 61c 115f 1160 17b4 17b5 180b 180f 200b 200f 202a 202e 2060 206f 3164 fe00 fe0f feff "
                + "ffa0 fff0 fff8 1bca0 1bca3 1d173 1d17a e0000 e0fff", edges);
    }

    @Test
    void acceptsTenThousandCodePointsAndRefusesOneMore() {
        var longest = "\uD83D\uDE00".repeat(10_000);

        assertDoesNotThrow(() -> TextRules.check(content(longest)));
        assertEquals(new Reason.TooLong(TEXT, 10_000), refusal(content(longest + "a")));
    }

    @Test
    void checksTheLengthBeforeTheCharacters() {
        assertEquals(new Reason.TooLong(TEXT, 10_000), refusal(content("\u200B".repeat(10_001))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t\r\n", "\u3000"})
    void refusesBlankText(String text) {
        assertEquals(new Reason.Blank(TEXT), refusal(content(text)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\u00A0", "\u2007", "\u202F", "\u200C", "\u200D", "\uFE0E", "\uFE0F",
            " \u200D\n\u00A0\uFE0F\u3000\u200C"})
    void refusesTextInWhichNothingIsVisibleAsBlank(String text) {
        assertEquals(new Reason.Blank(TEXT), refusal(content(text)));
        assertEquals(new Reason.Blank(PATHS), refusal(paths(text)));
        assertEquals(new Reason.Blank(IDENTITY_NAME),
                refusal(() -> TextRules.check(new Identity(text, Identity.Kind.PERSON))));
    }

    /** A family, a red heart, a Persian word and a Sinhala one. */
    @ParameterizedTest
    @ValueSource(strings = {"\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", "\u2764\uFE0F",
            "\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645", "\u0DC1\u0DCA\u200D\u0DBB\u0DD3"})
    void acceptsEmojiAndScriptsThatNeedInvisibleCharacters(String text) {
        assertDoesNotThrow(() -> TextRules.check(content(text)));
    }

    @Test
    void checksEveryTextOfAContent() {
        assertEquals(new Reason.Blank(REASON), refusal(content("a", " ", Set.of(), Set.of(), List.of())));
        assertEquals(new Reason.Blank(SOURCE), refusal(links(new Link.ComesFrom(" "))));
        assertEquals(new Reason.Blank(PART), refusal(links(new Link.Replaces(VERSION, Optional.of(" ")))));
        assertEquals(new Reason.Blank(PATHS), refusal(paths(" ")));
    }

    @Test
    void acceptsFiftyEntriesAndRefusesFiftyOne() {
        assertDoesNotThrow(() -> TextRules.check(
                content("a", "b", kinds(50), Set.copyOf(names(50)), replacing(50))));
        assertEquals(new Reason.TooMany(PATHS, 50),
                refusal(content("a", "b", Set.of(), Set.copyOf(names(51)), List.of())));
        assertEquals(new Reason.TooMany(KINDS, 50), refusal(content("a", "b", kinds(51), Set.of(), List.of())));
        assertEquals(new Reason.TooMany(LINKS, 50),
                refusal(content("a", "b", Set.of(), Set.of(), replacing(51))));
    }

    @Test
    void refusesASecondSourceBeforeItReadsOne() {
        assertEquals(new Reason.TooMany(SOURCE, 1),
                refusal(links(new Link.ComesFrom(" "), new Link.ComesFrom("b"))));
    }

    @Test
    void goesThroughTheFieldsInTheirOrder() {
        var badPart = new Link.Replaces(VERSION, Optional.of(" "));
        var links = new ArrayList<Link>(replacing(50));
        links.add(new Link.ComesFrom(" "));

        assertEquals(new Reason.Blank(TEXT), refusal(content(" ", " ", kinds(51), Set.of("/"), links)));
        assertEquals(new Reason.Blank(REASON), refusal(content("a", " ", kinds(51), Set.of("/"), links)));
        assertEquals(new Reason.Blank(SOURCE), refusal(content("a", "b", kinds(51), Set.of("/"), links)));
        assertEquals(new Reason.Blank(PART),
                refusal(content("a", "b", kinds(51), Set.of("/"), List.of(badPart))));
        assertEquals(new Reason.BadPath("/"), refusal(content("a", "b", kinds(51), Set.of("/"), replacing(51))));
        assertEquals(new Reason.TooMany(KINDS, 50),
                refusal(content("a", "b", kinds(51), Set.of(), replacing(51))));
    }

    @Test
    void goesThroughPathsInTheOrderOfTheirText() {
        assertEquals(new Reason.BadPath("a//"), refusal(paths("c/..", "b/.", "a//")));
    }

    @Test
    void countsThePathsBeforeItReadsOne() {
        var paths = new HashSet<>(names(50));
        paths.add("/");

        assertEquals(new Reason.TooMany(PATHS, 50), refusal(content("a", "b", Set.of(), paths, List.of())));
    }

    @Test
    void goesThroughLinksInTheirOwnOrder() {
        var first = new Link.Replaces(VERSION, Optional.of("z\u200B"));
        var second = new Link.Replaces(VERSION, Optional.of(" "));

        assertEquals(new Reason.BadCharacter(PART, 2, 0x200B), refusal(links(first, second)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "src/main/App.java", "src/**/*.java", ".github/x", "a..b", "...", "a\\b", "C:/x"})
    void acceptsARelativePath(String path) {
        assertDoesNotThrow(() -> TextRules.check(paths(path)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/a", "a/", "a//b", ".", "..", "./a", "a/./b", "../a", "a/.."})
    void refusesAnotherFormOfPath(String path) {
        assertEquals(new Reason.BadPath(path), refusal(paths(path)));
    }

    @Test
    void readsNoTextOfALinkThatHasNone() {
        assertDoesNotThrow(() -> TextRules.check(links(
                new Link.Replaces(VERSION, Optional.empty()), new Link.Contradicts(new RuleId(new UUID(0, 2))))));
    }

    @Test
    void checksAProject() {
        var id = new ProjectId("demo");

        assertDoesNotThrow(() -> TextRules.check(new Project(id, "Demo", false, kinds(50))));
        assertEquals(new Reason.Blank(PROJECT_NAME),
                refusal(() -> TextRules.check(new Project(id, " ", false, Set.of()))));
        assertEquals(new Reason.TooMany(KINDS, 50),
                refusal(() -> TextRules.check(new Project(id, " ", false, kinds(51)))));
    }

    @Test
    void checksAnIdentity() {
        assertDoesNotThrow(() -> TextRules.check(new Identity("Ada Example", Identity.Kind.PERSON)));
        assertEquals(new Reason.BadCharacter(IDENTITY_NAME, 4, 0x202E),
                refusal(() -> TextRules.check(new Identity("Ada\u202E", Identity.Kind.PERSON))));
    }

    private static Content content(String text) {
        return content(text, "because", Set.of(), Set.of(), List.of());
    }

    private static Content links(Link... links) {
        return content("a", "b", Set.of(), Set.of(), List.of(links));
    }

    private static Content paths(String... paths) {
        return content("a", "b", Set.of(), Set.of(paths), List.of());
    }

    private static Content content(String text, String reason, Set<WorkKind> kinds, Set<String> paths,
            List<Link> links) {
        return new Content(text, reason, Priority.P0, new Reach.AllProjects(), kinds, paths, links);
    }

    private static List<String> names(int count) {
        return IntStream.range(0, count).mapToObj(i -> "n" + i).toList();
    }

    private static Set<WorkKind> kinds(int count) {
        return names(count).stream().map(WorkKind::new).collect(Collectors.toSet());
    }

    private static List<Link> replacing(int count) {
        return IntStream.range(0, count)
                .<Link>mapToObj(i -> new Link.Replaces(VERSION, Optional.of("part " + i))).toList();
    }

    private static Reason refusal(Content content) {
        return refusal(() -> TextRules.check(content));
    }

    private static Reason refusal(Runnable check) {
        return assertThrows(Refused.class, check::run).reason();
    }
}
