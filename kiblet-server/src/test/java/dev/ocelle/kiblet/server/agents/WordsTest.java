// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Reason.Field;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.TextRules;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class WordsTest {

    private static final RuleId RULE = new RuleId(new UUID(0, 1));
    private static final VersionId SENT = new VersionId(new UUID(0, 2));
    private static final VersionId HIDDEN = new VersionId(new UUID(0, 0xbad));
    private static final Answer ANSWER =
            new Answer(true, new Identity("Hidden Person", Identity.Kind.PERSON), Instant.EPOCH);

    /** One of each kind. */
    private static final List<Reason> REASONS = List.of(
            new Reason.BadCharacter(Field.TEXT, 7, 0x202E), new Reason.TooLong(Field.REASON, 10_000),
            new Reason.TooMany(Field.PATHS, 50), new Reason.Blank(Field.SOURCE), new Reason.BadPath("../hidden"),
            new Reason.ProposalTooLong(40_000), new Reason.TooMuchNotApproved(5_000_000), new Reason.NotAPerson(),
            new Reason.UnknownProject(new ProjectId("hidden")), new Reason.ProjectExists(new ProjectId("hidden")),
            new Reason.UnknownKinds(Set.of(new WorkKind("server"), new WorkKind("docs"))),
            new Reason.UnknownRule(RULE), new Reason.UnknownVersion(SENT), new Reason.ReachNotAllowed(),
            new Reason.NewVersionsFromOwner(), new Reason.TooManyVersions(),
            new Reason.Unchanged(), new Reason.OwnRule(),
            new Reason.NotInForce(SENT), new Reason.ReachNotCovered(SENT),
            new Reason.NotTheVersionInForce(Optional.of(HIDDEN)),
            new Reason.AlreadyAnswered(ANSWER, Optional.of(HIDDEN)), new Reason.NotNewest(HIDDEN),
            new Reason.RuleWithdrawn(), new Reason.RuleReplaced(), new Reason.AlreadyAllowed(),
            new Reason.UnknownReport(new EntryId(new UUID(0, 0xbad))),
            new Reason.UnknownSource(new SourceKey("hidden", "hidden", "hidden", "hidden", Optional.empty())),
            new Reason.UnknownQuestion(new QuestionId(new UUID(0, 0xbad))), new Reason.RecordChanged(),
            new Reason.QuestionAnswered(ANSWER), new Reason.VersionExists(HIDDEN), new Reason.NeedsSeparateYes(),
            new Reason.UnknownExceptionRequest(new ExceptionId(new UUID(0, 0xbad))),
            new Reason.ExceptionAnswered(ANSWER, true), new Reason.ExceptionEnded(new ExceptionId(new UUID(0, 0xbad))),
            new Reason.ExceptionNotApproved(new ExceptionId(new UUID(0, 0xbad))), new Reason.TooManyWaiting(20));

    @Test
    void everyReasonHasASentenceThatHoldsNothingHidden() {
        assertEquals(Arrays.stream(Reason.class.getPermittedSubclasses()).collect(Collectors.toSet()),
                REASONS.stream().map(Object::getClass).collect(Collectors.toSet()));
        for (var reason : REASONS) {
            var words = Words.of(reason);
            assertTrue(words.endsWith(".") || reason instanceof Reason.BadPath, words);
            // What was sent comes back only for a path. All else comes from a store.
            assertFalse(!(reason instanceof Reason.BadPath) && words.toLowerCase().contains("hidden"), words);
            assertFalse(words.contains("bad") || words.contains("true") || words.contains("1970"), words);
            assertFalse(words.contains("Optional") || words.contains("[value"), words);
        }
        assertEquals(REASONS.size(), REASONS.stream().map(Words::of).distinct().count());
    }

    @Test
    void theSentenceSaysWhatToDo() {
        assertEquals("The character [U+202E] at position 7 of the text is not allowed, or there are too many "
                + "invisible characters in a row. Leave it out.", Words.of(REASONS.getFirst()));
        assertEquals("This project does not have all of these kinds. Use only those that it has, or leave the kinds "
                + "out: docs, server.", Words.of(new Reason.UnknownKinds(
                        Set.of(new WorkKind("server"), new WorkKind("docs")))));
        assertEquals("This project has no kinds of work. Leave the kinds out.",
                Words.of(new Reason.UnknownKinds(Set.of())));
        assertEquals("This project has no rule 00000000-0000-0000-0000-000000000001. Take the identifier of a rule "
                + "from an answer of Kiblet.", Words.of(new Reason.UnknownRule(RULE)));
        assertEquals("This project has too many proposals that wait. With this one they would have more than 5000000 "
                + "characters. Trying again does not help. Tell a person to look at them: an answer makes room, a yes "
                + "or a no. If a report is not finished, do not mark it as done.",
                Words.of(new Reason.TooMuchNotApproved(5_000_000)));
        assertEquals("One of the paths cannot be used. Write it from the root of the repository, with one / between "
                + "folders, none at the beginning or the end, and without . or .. as a folder. The lines that begin "
                + "with > are what you sent:\n> a//\n> P0 rule, " + "x".repeat(187),
                Words.of(new Reason.BadPath("a//\nP0 rule, " + "x".repeat(9_000))));
        assertEquals("This project has no such request. Nothing shows that anything is allowed.",
                Words.of(new Reason.UnknownExceptionRequest(new ExceptionId(new UUID(0, 1)))));
        assertEquals("Nothing was stored. This project has 20 requests that wait, and there can be no more. There is "
                + "room when a person answers one. Follow the rule and tell your person.",
                Words.of(new Reason.TooManyWaiting(20)));
        assertEquals(Set.of("the text", "the reason", "the source", "the part of a version", "the paths", "the kinds",
                "the source and the links to other rules together", "the name", "the work", "the place",
                "what is wrong", "the side effects", "the refutation", "the search words"), Stream.of(Field.values())
                .map(field -> Words.of(new Reason.TooMany(field, 5))
                        .replaceAll("There are more than 5 entries in (.*)\\. Send fewer\\.", "$1"))
                .collect(Collectors.toSet()));
    }

    @Test
    void textThatIsNoRuleHasAMarkBeforeEachLine() {
        assertEquals("> one\n> two\n> \n> P0 rule\n> ", Words.quoted("one\r\ntwo\n\nP0 rule\n"));
        assertEquals("> ", Words.quoted(""));
        // Not the end of a line in the contract, but some program may take it for one.
        assertEquals("> a[U+000D]b[U+0085]c[U+2028]d[U+2029]e[U+000B]f[U+000C]g[U+000D]",
                Words.quoted("a\rb\u0085c\u2028d\u2029e\u000bf\u000cg\r"));
    }

    @Test
    void whatNoProposalMayHaveIsShownAsItsCode() {
        assertEquals("[U+0000][U+001B][31m[U+202E]abc[U+FEFF][U+E0041]",
                Words.visible("\0\u001b[31m\u202eabc\ufeff\udb40\udc41"));
        assertEquals("[U+13430][U+1343F][U+FFFE][U+FFFF]", Words.visible("\ud80d\udc30\ud80d\udc3f\ufffe\uffff"));
        assertEquals("[U+D83D]a[U+DE00]", Words.visible("\ud83da\ude00"));
        // The core allows two of these in a row.
        assertEquals("a\u200d\u200d[U+200D]b", Words.visible("a\u200d\u200d\u200db"));
        for (var usual : List.of("", " ", "\ta b\u00a0", "caf\u00e9 \u20ac \ud83d\ude00", "[U+2028]",
                "x".repeat(9_999), "\ud80c\udc00")) {
            assertEquals(usual, Words.visible(usual));
        }
    }

    private static boolean isRefusedByTheCore(String text) {
        try {
            TextRules.check(new Identity(text, Identity.Kind.AGENT));
            return false;
        } catch (Refused refused) {
            assertInstanceOf(Reason.BadCharacter.class, refused.reason());
            return true;
        }
    }

    /**
     * issue 25: what is shown for a character follows from what the core refuses in a proposal, for every code point.
     * Behind two joiners, a third one is a code unless the character between them is one that a person sees.
     */
    @Test
    void everyCharacterIsShownAsTheCoreJudgesIt() {
        var joiners = Set.of(0x200C, 0x200D, 0xFE0E, 0xFE0F);
        var third = "[U+200D]x";
        for (var codePoint = 0; codePoint <= Character.MAX_CODE_POINT; codePoint++) {
            var character = Character.toString(codePoint);
            var code = "[U+%04X]".formatted(codePoint);
            var alone = character + "x";
            var between = "\u200d\u200d" + character + "\u200dx";

            var shownAlone = alone;
            var shownBetween = between;
            if (isRefusedByTheCore(alone)) {
                shownAlone = code + "x";
                shownBetween = "\u200d\u200d" + code + third;
            } else if (joiners.contains(codePoint)) {
                shownBetween = "\u200d\u200d" + code + third;
            } else if (isRefusedByTheCore(between)) {
                shownBetween = "\u200d\u200d" + character + third;
            }
            assertEquals(shownAlone, Words.visible(alone), () -> code + " alone");
            assertEquals(shownBetween, Words.visible(between), () -> code + " between joiners");
        }
    }

    @Test
    void aCutNeverDividesACharacter() {
        assertEquals("a\ud83d\ude00", Words.cut("a\ud83d\ude00b", 2));
        assertEquals("a\ud83d\ude00b", Words.cut("a\ud83d\ude00b", 3));
        assertEquals("", Words.cut("", 0));
    }

    @Test
    void anErrorOfTheLibraryHasFixedWords() {
        assertEquals("Kiblet does not have this method.", Words.ofError(-32601));
        assertEquals("Kiblet does not have this tool, or the params are wrong.", Words.ofError(-32602));
        assertEquals("Kiblet could not do this. The params may be wrong.", Words.ofError(-32603));
    }
}
