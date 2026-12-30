// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import dev.ocelle.kiblet.core.source.Standing.How;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * The text of an entry that a store keeps and does not read, and the text of the messages. The first line names the
 * form. Words are only added and never change their meaning. What is not known is an
 * {@link IllegalArgumentException}, never a guess.
 *
 * <p>{@code differs} belongs to the report of the entry; without one nothing differs. {@code earlierQuestion} is the
 * question that a record had before its file was gone.
 */
public record StandingsText(List<Standing> standings, Report.Differs differs, Optional<QuestionId> earlierQuestion) {

    private static final String FIRST_LINE = "standings 1";
    private static final String MESSAGES = "messages 1";

    public StandingsText {
        standings = List.copyOf(standings);
        Objects.requireNonNull(differs, "differs");
        Objects.requireNonNull(earlierQuestion, "earlierQuestion");
    }

    public String write() {
        var text = new StringBuilder(FIRST_LINE).append('\n');
        for (var standing : standings) {
            var decision = standing.point().decision();
            text.append(decision.isPresent() ? "decision " + decision.getAsInt() : "whole")
                    .append(' ').append(standing.how()).append(standing.given() ? " given\n" : "\n");
            for (var cause : standing.reasons()) {
                text.append("  ").append(cause.kind()).append(' ')
                        .append(cause.other().isPresent() ? String.valueOf(cause.other().getAsInt()) : "-");
                cause.sentence().ifPresent(sentence -> text.append(' ').append(clean(sentence)));
                text.append('\n');
            }
        }
        if (differs.sections().stream().anyMatch(name -> name.contains("\n"))) {
            throw new IllegalArgumentException("The name of a section has a line break");
        }
        differs.sections().forEach(name -> text.append("differs section ").append(name).append('\n'));
        differs.decisions().forEach(number -> text.append("differs decision ").append(number).append('\n'));
        text.append(differs.title() ? "differs title\n" : "");
        text.append(differs.pageStatus() ? "differs page-status\n" : "");
        differs.standings().forEach(number -> text.append("differs standing ").append(number).append('\n'));
        earlierQuestion.ifPresent(question -> text.append("earlier-question ").append(question.value()).append('\n'));
        return text.toString();
    }

    public static StandingsText read(String text) {
        var standings = new ArrayList<Standing>();
        var sections = new ArrayList<String>();
        var decisions = new ArrayList<Integer>();
        var differing = new ArrayList<Integer>();
        boolean title = false;
        boolean pageStatus = false;
        var question = Optional.<QuestionId>empty();
        for (var line : lines(text, FIRST_LINE)) {
            var words = line.split(" ", 3);
            if (line.startsWith("  ")) {
                var above = standings.isEmpty() ? null : standings.removeLast();
                if (above == null) {
                    throw unknown(line);
                }
                var reasons = new ArrayList<>(above.reasons());
                reasons.add(cause(line));
                standings.add(new Standing(above.point(), above.how(), reasons, above.given()));
            } else if (words[0].equals("whole") || words[0].equals("decision")) {
                standings.add(standing(line));
            } else if (line.startsWith("differs section ")) {
                sections.add(words[2]);
            } else if (line.startsWith("differs decision ")) {
                decisions.add(Integer.valueOf(words[2]));
            } else if (line.equals("differs title")) {
                title = true;
            } else if (line.equals("differs page-status")) {
                pageStatus = true;
            } else if (line.startsWith("differs standing ")) {
                differing.add(Integer.valueOf(words[2]));
            } else if (words[0].equals("earlier-question") && words.length == 2) {
                question = Optional.of(new QuestionId(UUID.fromString(words[1])));
            } else {
                throw unknown(line);
            }
        }
        return new StandingsText(standings, new Report.Differs(title, pageStatus, sections, decisions, differing),
                question);
    }

    private static Standing standing(String line) {
        var words = List.of(line.split(" ", -1));
        boolean whole = words.getFirst().equals("whole");
        int how = whole ? 1 : 2;
        boolean given = words.size() == how + 2 && words.get(how + 1).equals("given");
        if (words.size() != how + 1 && !given) {
            throw unknown(line);
        }
        return new Standing(whole ? Point.WHOLE : Point.of(Integer.parseInt(words.get(1))),
                How.valueOf(words.get(how)), List.of(), given);
    }

    private static Cause cause(String line) {
        var words = line.substring(2).split(" ", 3);
        if (words.length < 2) {
            throw unknown(line);
        }
        return new Cause(Cause.Kind.valueOf(words[0]),
                words[1].equals("-") ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(words[1])),
                words.length == 3 ? Optional.of(words[2]) : Optional.empty());
    }

    public static String writeMessages(List<Standings.Message> messages) {
        var text = new StringBuilder(MESSAGES).append('\n');
        messages.forEach(m -> text.append(m.fault()).append(' ').append(clean(m.file())).append('\n'));
        return text.toString();
    }

    public static List<Standings.Message> readMessages(String text) {
        return lines(text, MESSAGES).stream().map(line -> {
            var words = line.split(" ", 2);
            if (words.length < 2) {
                throw unknown(line);
            }
            return new Standings.Message(words[1], FileFault.valueOf(words[0]));
        }).toList();
    }

    /** A line break would make a line of its own. No sentence and no path that a store keeps has one. */
    private static String clean(String written) {
        if (written.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Has a control character: '" + written + "'");
        }
        return written;
    }

    /** The lines after the first one, which must be the expected form. Each line has its line break. */
    private static List<String> lines(String text, String form) {
        if (!text.startsWith(form + "\n") || !text.endsWith("\n")) {
            throw new IllegalArgumentException("Not a text of the form '" + form + "'");
        }
        var lines = List.of(text.split("\n", -1));
        return lines.subList(1, lines.size() - 1);
    }

    private static IllegalArgumentException unknown(String line) {
        return new IllegalArgumentException("Not a known line: '" + line + "'");
    }
}
