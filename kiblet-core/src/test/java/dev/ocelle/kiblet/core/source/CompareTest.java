// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import java.util.stream.Stream;

class CompareTest {

    private static final Report.Differs NOTHING = new Report.Differs(false, false, List.of(), List.of(), List.of());

    private static final String FIELDS = "---\ntitle: \"ADR-0012: Keep logs\"\ndoc_status: active\nkind: ADR\n---\n";

    private static Page page(String text) {
        return new Page("docs/adr/0012.md", "r1", text);
    }

    private static Page context(String body) {
        return page(FIELDS + "## Status\nAccepted.\n## Decision\n1. a\n2. b\n## Context\n" + body + "\n");
    }

    private static void assertDiffers(Report.Differs expected, Page one, Page other) {
        assertEquals(expected, Compare.pages(one, other));
        assertEquals(expected, Compare.pages(other, one));
    }

    private static Report.Differs sections(String... names) {
        return new Report.Differs(false, false, List.of(names), List.of(), List.of());
    }

    /** What is no change, and the nearest thing that is one. */
    private static Stream<Arguments> items() {
        return Stream.of(
                // line breaks
                Arguments.of("one two", "one\ntwo", "onetwo"),
                Arguments.of("one two", "one\n\ntwo", "one.\ntwo"),
                Arguments.of("one two", "one\\\ntwo", "one\\ two"),
                // runs of spaces
                Arguments.of("one two", "one   \t two  ", "on e two"),
                Arguments.of("one two", "one\u00a0two", "onetwo"),
                Arguments.of("one two", "one&nbsp;two", "one&amp;two"),
                Arguments.of("`&nbsp;`", "`&nbsp;`", "` `"),
                // comments
                Arguments.of("one two", "one <!-- note --> two", "one (note) two"),
                Arguments.of("one two", "one\n<!--\n## Gone\n-->\ntwo", "one\n### Gone\ntwo"),
                Arguments.of("`a` b", "`a` <!-- c --> b", "`a <!-- c -->` b"),
                // emphasis, also inside a word
                Arguments.of("one two", "**one** _two_", "`one` two"),
                Arguments.of("unbelievable", "un*believ*able", "un believ able"),
                Arguments.of("a_b_c", "a_b_c", "abc"),
                Arguments.of("2 * 3", "2 * 3", "2 3"),
                Arguments.of("one", "***one***", "~~one~~"),
                // lists, also nested
                Arguments.of("one two", "- one\n- two", "- one\n- three"),
                Arguments.of("one two", "* one\n    + two", "one - two"),
                Arguments.of("one two", "1. one\n2. two", "1\\. one two"),
                Arguments.of("> one two", "> - one\n> - two", "one two"),
                Arguments.of("> one two", "> one\n>\n> two", "> one two three"),
                // tables
                Arguments.of("a b c d", "| a | b |\n|---|---|\n| c | d |", "| a | b |\n|---|---|\n| c | e |"),
                Arguments.of("a b", "a | b\n--|--", "a | b"),
                // code blocks
                Arguments.of("```\nx  *y*\n```", "~~~\nx  *y*\n~~~", "```\nx *y*\n```"),
                Arguments.of("```\n<!-- c -->\n```", "  ```\n  <!-- c -->\n  ```", "```\n<!-- d -->\n```"),
                Arguments.of("```\nx\n```", "```\nx\n```", "x"),
                Arguments.of("```java\nx\n```", "````java\nx\n````", "```\nx\n```"),
                Arguments.of("```\n  x\n\ny\n```", "text\n\n      x\n\n    y\n", "text\n\n    x\n    y\n"),
                // links keep their target
                Arguments.of("[a](b.md) c", "[a](b.md)\nc", "[a](d.md) c"),
                Arguments.of("[a][r]\n\n[r]: b.md", "[a][r]\n[r]:  b.md", "[a][r]\n\n[r]: c.md"),
                // headings below level two
                Arguments.of("### S\n\nx", "### S ###\nx", "#### S\nx"));
    }

    @ParameterizedTest
    @MethodSource("items")
    void theNormalFormDropsWhatIsNoChange(String base, String same, String other) {
        // Two code blocks of the same content, written in two forms, are the only texts that start differently.
        var first = base.equals("```\n  x\n\ny\n```") ? "text\n\n```\n  x\n\ny\n```" : base;

        assertDiffers(NOTHING, context(first), context(same));
        assertDiffers(sections("Context"), context(first), context(other));
    }

    @Test
    void otherFieldsAreNotCompared() {
        var now = page(context("x").text().replace("kind: ADR\n", "kind: ADR\nowner: Ann\n"));

        assertDiffers(NOTHING, context("x"), now);
    }

    @Test
    void theTitleAndThePageStatusAreCompared() {
        var base = context("x").text();

        assertDiffers(NOTHING, page(base), page(base.replace("Keep logs\"", "Keep   *logs*\"")));
        assertDiffers(new Report.Differs(true, false, List.of(), List.of(), List.of()),
                page(base), page(base.replace("Keep logs", "Keep all logs")));
        assertDiffers(new Report.Differs(false, true, List.of(), List.of(), List.of()),
                page(base), page(base.replace("active", "durable")));
    }

    @Test
    void aSectionThatIsNewOrGoneOrHasAnotherNameDiffers() {
        var base = context("x").text();

        assertDiffers(sections("Notes"), page(base), page(base + "## Notes\ny\n"));
        assertDiffers(sections("Notes"), page(base), page(base + "## Notes\n"));
        var renamed = page(base.replace("Context", "Background"));
        assertEquals(sections("Background", "Context"), Compare.pages(page(base), renamed));
        assertEquals(sections("Context", "Background"), Compare.pages(renamed, page(base)));
        assertDiffers(sections(""), page(base), page(base.replace("## Status", "No longer in force.\n## Status")));
    }

    @Test
    void decisionsAreComparedByNumber() {
        var base = context("x").text();

        assertDiffers(new Report.Differs(false, false, List.of("Decision"), List.of(2), List.of()),
                page(base), page(base.replace("2. b", "2. c")));
        assertDiffers(new Report.Differs(false, false, List.of("Decision"), List.of(3), List.of()),
                page(base), page(base.replace("2. b", "2. b\n3. c")));
        assertDiffers(new Report.Differs(false, false, List.of(), List.of(1, 2, 3), List.of()),
                page(base), page(base.replace("1. a\n2. b", "2. a\n3. b")));
    }

    @Test
    void aTextThatCannotBeReadDiffersFromEveryOther() {
        var good = context("x");
        var bad = page("nothing to read");

        assertDiffers(NOTHING, bad, page("nothing to read"));
        assertDiffers(new Report.Differs(true, true, List.of("Status", "Decision", "Context"), List.of(1, 2),
                List.of()), good, bad);
        assertDiffers(new Report.Differs(true, true, List.of(), List.of(), List.of()), bad, page("other"));
        assertEquals("12", Page.title(bad.adr(), 12));
        assertEquals("ADR-0012: Keep logs", Page.title(good.adr(), 12));
    }
}
