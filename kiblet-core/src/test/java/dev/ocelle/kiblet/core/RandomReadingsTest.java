// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.SourceFixture.TEAM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Random edits, readings and answers on a folder of three records. After each step the lists are compared with a small
 * model. It knows what the generator meant when it wrote the files and never asks the code what a file says or how a
 * decision stands. Every reading is done again, with the files in another order, and must add nothing.
 *
 * <p>The title, a heading, each decision and the sentence of a record about itself say from which text they are. So the
 * model also finds words of a text that the owner refused, wherever a report has them.
 *
 * <p>A failure prints the seed of its sequence. {@code -Pseed=<number>} repeats that one sequence. More than 20
 * reasons for one record do not come up here; {@code StandingsTest} has them.
 */
class RandomReadingsTest {

    private static final long FIXED_SEED = 1;
    private static final int SEQUENCES = 60;
    private static final int STEPS = 16;
    private static final int RECORDS = 3;
    private static final int WHOLE = 0;
    /** What {@link Doc#mark} gives. */
    private static final Pattern MARK = Pattern.compile("\\bx[0-9a-f]{1,8}y\\b");

    private final Map<String, Integer> counts = new TreeMap<>();

    @Test
    void sequencesWithFreshSeedsAgreeWithTheModel() {
        var given = System.getProperty("seed");
        (given != null ? LongStream.of(Long.parseLong(given)) : ThreadLocalRandom.current().longs(SEQUENCES))
                .forEach(this::run);
    }

    @Test
    void sequencesWithAFixedSeedReachEverything() {
        new SplittableRandom(FIXED_SEED).longs(SEQUENCES).forEach(this::run);
        System.out.println(counts);

        var missing = Stream.of(names("step ", Edit.values()), names("file ", FileIs.values()),
                        names("own ", Own.values()), names("says ", Says.values()),
                        names("report ", ReportKind.values()), names("stands ", How.values()),
                        Stream.of("reason replaced", "reason had", "reason asked", "reason statuses", "reason itself",
                                "reason no file", "answer true", "answer false", "answer true without a file",
                                "answer false without a file", "an answer to what was seen before",
                                "an answer to an answered question",
                                "a missing file with a newer text", "a missing file with the reported text",
                                "a missing file never given", "a missing file with open reasons",
                                "an answer that holds", "a report that waits again",
                                "a decision left the text while another ended",
                                "a replaced decision under a new number",
                                "a yes without a file while other words were in question",
                                "a yes without a file after a no to the same words",
                                "refused, given whole", "refused, given in part", "refused, given without words",
                                "a sentence of a refused record is left out"))
                .flatMap(names -> names).filter(name -> !counts.containsKey(name)).toList();
        assertEquals(List.of(), missing, "never happened");
    }

    private static Stream<String> names(String prefix, Enum<?>[] values) {
        return Stream.of(values).map(value -> prefix + value);
    }

    private void count(String what) {
        counts.merge(what, 1, Integer::sum);
    }

    private void run(long seed) {
        var sequence = new Sequence(seed);
        try {
            sequence.run();
        } catch (RuntimeException | AssertionError e) {
            throw new AssertionError("a random sequence failed; repeat it with -Pseed=" + seed + "\n"
                    + String.join("\n", sequence.log), e);
        }
    }

    // What the generator writes

    private enum Edit { WORDS, CONTEXT, FORM, RENAME, LIST, RENUMBER, OWN, SAYS, FILE, BACK, ANSWER }

    private enum FileIs { THERE, GONE, BROKEN, TWICE, OTHER_KIND }

    private enum Own {
        ACCEPTED("active", "Accepted."), PROPOSED("active", "Proposed."), DISAGREE("draft", "Accepted."),
        ENDED("deprecated", "Deprecated.");

        private final String page;
        private final String text;

        Own(String page, String text) {
            this.page = page;
            this.text = text;
        }
    }

    private enum Says { NOTHING, AMENDS, REPLACES, REPLACES_ONE, ASKS, ASKS_ONE, UNCLEAR_ITSELF }

    /** One record as it was meant. {@code words} has one number for each decision; without a list it has one. */
    private record Doc(int number, FileIs file, Own own, boolean list, List<Integer> words, int context,
            boolean bold, boolean moved, Says says, int target, int decision, boolean variant) {

        Set<Integer> decisions() {
            return list ? IntStream.rangeClosed(1, words.size()).boxed().collect(Collectors.toCollection(TreeSet::new))
                    : Set.of();
        }

        /** The whole record first, then each decision. */
        List<Integer> points() {
            return Stream.concat(Stream.of(WHOLE), decisions().stream()).toList();
        }

        /** The same for texts that differ only in their form or place. */
        String mark() {
            var all = own.name() + list + words + context + says("itself");
            return "x" + Integer.toHexString(all.hashCode()) + "y";
        }

        String sentence() {
            return says("Supersedes the previous rule " + mark() + ".");
        }

        private String says(String itself) {
            var other = "ADR-000" + target;
            return switch (says) {
                case NOTHING -> "";
                case AMENDS -> "Amends " + other + ".";
                case REPLACES -> (variant ? "Supersedes " : "Replaces ") + other + ".";
                case REPLACES_ONE -> (variant ? "Supersedes" : "Replaces") + " decision " + decision + " of " + other
                        + ".";
                case ASKS -> "Supersedes " + other + " in part" + (variant ? "." : " for some sites.");
                case ASKS_ONE -> "Reverses decision " + decision + " of " + other
                        + (variant ? "." : " for some sites.");
                case UNCLEAR_ITSELF -> itself;
            };
        }

        String text() {
            var marks = bold ? "**" : "";
            var decision = list ? decisions().stream().map(d -> d + ". " + marks + "Word" + marks + " "
                    + words.get(d - 1) + ".").collect(Collectors.joining("\n")) : "Word " + words.getFirst() + ".";
            return SourceFixture.text(number, own.page, own.text + " " + sentence(), decision)
                    .replace("Rule " + number, "Rule " + mark()) + "\n## Context " + mark() + "\n\nWord " + context
                    + ".\n";
        }

        String title() {
            return "ADR-000" + number + ": Rule " + mark();
        }

        String path() {
            return "adr/" + (moved ? "moved-" : "") + number + ".md";
        }

        /** What a report compares: everything but the form and the place. */
        List<Object> compared() {
            return List.of(own, list, words, context, sentence());
        }

        boolean isThere() {
            return file == FileIs.THERE;
        }
    }

    // What the model remembers of one record

    private record Why(String kind, int other, String sentence) {

        String words() {
            return switch (kind) {
                case "had" -> "ADR-" + other + " replaced it before, but does not any more. / " + sentence;
                case "asked" -> "ADR-" + other + " says something about it that is not clear. / " + sentence;
                case "statuses" -> "The page status and the text of \"Status\" do not agree.";
                case "itself" -> "Its sentence is not clear, or the record that it names is missing or cannot be read."
                        + " / " + sentence;
                default -> throw new IllegalStateException(kind);
            };
        }
    }

    /** What a question is about: it is the same as long as none of this changes. The marks of a list are no words. */
    private record Asked(Map<Integer, Set<Why>> points, Own own, Map<Integer, Object> words) {}

    /** {@code hows} has what the report shows, {@code all} the whole record too, which stands for lost decisions. */
    private record Told(EntryId id, List<Object> words, Map<Integer, How> hows, Map<Integer, How> all, Doc doc) {}

    private static final class Memory {
        /** The last text that could be read. */
        private Doc doc;
        private Map<Integer, Set<Why>> reasons = new HashMap<>();
        private Map<Integer, How> hows = Map.of();
        private Asked asked;
        private Boolean answer;
        private boolean noFile;
        private Boolean answerWithoutFile;
        /** What agents have: decisions, and WHOLE for a record without a list or for decisions that left the text. */
        private Set<Integer> given = Set.of();
        private Told told;
        private boolean wasHeld;
        /** The words of each text that got a no. A record with one is refused for ever. */
        private final Set<List<Object>> refused = new HashSet<>();
    }

    private final class Sequence {

        /** The lists after the last step. */
        private List<SourceView> sources;
        private List<WaitingReport> reports;
        /** Those that the model expects from this reading. */
        private int newQuestions;
        /** What the owner saw when a question was new. */
        private final Map<QuestionId, EntryId> seen = new HashMap<>();
        private final Random random;
        private final SourceFixture source = new SourceFixture();
        private final Map<Integer, Doc> docs = new TreeMap<>();
        private final Map<Integer, Doc> before = new HashMap<>();
        private final Map<Integer, Memory> memories = new TreeMap<>();
        private final List<String> log = new ArrayList<>();

        Sequence(long seed) {
            random = new Random(seed);
        }

        void run() {
            source.desks.inForce("a rule", EVERYWHERE, new Link.ComesFrom("ADR-0001"));
            var rules = List.of(source.owner.rules(), source.owner.history());
            for (int number = 1; number <= RECORDS; number++) {
                var doc = new Doc(number, FileIs.THERE, Own.ACCEPTED, random.nextInt(4) > 0, List.of(1, 2), 0, false,
                        false, Says.NOTHING, other(number), 1, false);
                docs.put(number, doc.list ? doc : with(doc, List.of(1)));
            }
            read();
            for (int step = 0; step < STEPS; step++) {
                var edit = Edit.values()[random.nextInt(Edit.values().length)];
                int seldom = random.nextInt(24);
                if (edit == Edit.ANSWER) {
                    answer();
                } else if (seldom < 2) {
                    together();
                } else if (seldom == 2) {
                    refusedAgain();
                } else if (seldom == 3) {
                    refusedInPart();
                } else {
                    // Sometimes two edits arrive in one revision.
                    edit(edit);
                    if (random.nextInt(3) == 0) {
                        edit(Edit.values()[random.nextInt(Edit.ANSWER.ordinal())]);
                    }
                    read();
                }
            }
            assertEquals(rules, List.of(source.owner.rules(), source.owner.history()));
        }

        private int other(int number) {
            return (number + random.nextInt(RECORDS - 1)) % RECORDS + 1;
        }

        private static Doc with(Doc d, List<Integer> words) {
            return new Doc(d.number, d.file, d.own, d.list, words, d.context, d.bold, d.moved, d.says, d.target,
                    d.decision, d.variant);
        }

        private void edit(Edit edit) {
            count("step " + edit);
            var d = docs.get(1 + random.nextInt(RECORDS));
            var words = new ArrayList<>(d.words);
            words.set(random.nextInt(words.size()), random.nextInt(5));
            var own = random.nextBoolean() ? Own.ACCEPTED : pick(Own.values());
            var file = random.nextBoolean() ? FileIs.THERE : pick(FileIs.values());
            var next = switch (edit) {
                case WORDS -> with(d, words);
                case CONTEXT -> new Doc(d.number, d.file, d.own, d.list, d.words, random.nextInt(5), d.bold, d.moved,
                        d.says, d.target, d.decision, d.variant);
                case FORM -> new Doc(d.number, d.file, d.own, d.list, d.words, d.context, !d.bold, d.moved, d.says,
                        d.target, d.decision, d.variant);
                case RENAME -> new Doc(d.number, d.file, d.own, d.list, d.words, d.context, d.bold, !d.moved, d.says,
                        d.target, d.decision, d.variant);
                case LIST -> {
                    boolean list = random.nextInt(4) > 0;
                    int size = list ? 1 + random.nextInt(3) : 1;
                    var all = new ArrayList<>(d.words);
                    while (all.size() < size) {
                        all.add(random.nextInt(5));
                    }
                    yield new Doc(d.number, d.file, d.own, list, List.copyOf(all.subList(0, size)), d.context, d.bold,
                            d.moved, d.says, d.target, d.decision, d.variant);
                }
                case RENUMBER -> {
                    var turned = new ArrayList<>(d.words);
                    Collections.rotate(turned, 1);
                    yield with(d, List.copyOf(turned));
                }
                case OWN -> new Doc(d.number, d.file, own, d.list, d.words, d.context, d.bold, d.moved, d.says,
                        d.target, d.decision, d.variant);
                case SAYS -> new Doc(d.number, d.file, d.own, d.list, d.words, d.context, d.bold, d.moved,
                        pick(Says.values()), other(d.number), 1 + random.nextInt(2), random.nextBoolean());
                case FILE -> new Doc(d.number, file, d.own, d.list, d.words, d.context, d.bold, d.moved, d.says,
                        d.target, d.decision, d.variant);
                case BACK -> before.getOrDefault(d.number, d);
                case ANSWER -> throw new IllegalStateException();
            };
            before.put(d.number, d);
            docs.put(d.number, next);
            count("file " + next.file);
            count("own " + next.own);
            count("says " + next.says);
        }

        /** Two cases that single edits seldom reach. */
        private void together() {
            var d = docs.get(1 + random.nextInt(RECORDS));
            var o = docs.get(other(d.number));
            boolean leaves = random.nextBoolean();
            docs.put(d.number, new Doc(d.number, FileIs.THERE, Own.ACCEPTED, d.list, leaves ? d.words.subList(0, 1)
                    : d.words.stream().map(word -> word + 1).toList(), d.context, d.bold, d.moved, Says.NOTHING,
                    d.target, d.decision, d.variant));
            docs.put(o.number, new Doc(o.number, FileIs.THERE, Own.ACCEPTED, o.list, o.words, o.context, o.bold,
                    o.moved, leaves ? Says.REPLACES_ONE : Says.ASKS, d.number, 1, true));
            read();
            if (!leaves) {
                edit(d, FileIs.GONE);
                read();
                answerAbout(d.number, true);
            }
        }

        /** A text with a sentence about itself is refused, goes, comes back, and then its file is gone. */
        private void refusedAgain() {
            var d = docs.get(1 + random.nextInt(RECORDS));
            var first = new Doc(d.number, FileIs.THERE, Own.ACCEPTED, d.list, d.words, d.context, d.bold, d.moved,
                    Says.NOTHING, d.target, d.decision, d.variant);
            var second = new Doc(d.number, FileIs.THERE, Own.ACCEPTED, d.list,
                    d.words.stream().map(word -> word + 1).toList(), d.context, d.bold, d.moved, Says.UNCLEAR_ITSELF,
                    d.target, d.decision, d.variant);
            for (var doc : List.of(first, second, first, second)) {
                docs.put(d.number, doc);
                read();
                if (doc == second && memories.get(d.number).refused.isEmpty()) {
                    answerAbout(d.number, false);
                }
            }
            edit(d, FileIs.GONE);
            read();
            answerAbout(d.number, true);
        }

        /** Decision 1 of a list is refused and 2 counts. */
        private void refusedInPart() {
            var d = docs.get(1 + random.nextInt(RECORDS));
            var o = docs.get(other(d.number));
            docs.put(d.number, new Doc(d.number, FileIs.THERE, Own.ACCEPTED, true, List.of(random.nextInt(5), 5),
                    d.context, d.bold, d.moved, Says.NOTHING, d.target, d.decision, d.variant));
            docs.put(o.number, new Doc(o.number, FileIs.THERE, Own.ACCEPTED, o.list, o.words, o.context, o.bold,
                    o.moved, Says.ASKS_ONE, d.number, 1, random.nextBoolean()));
            read();
            answerAbout(d.number, false);
        }

        private void answerAbout(int number, boolean yes) {
            sources.getFirst().questions().stream().filter(q -> q.record().number() == number).findFirst()
                    .ifPresent(question -> answer(question, yes));
        }

        private void edit(Doc of, FileIs file) {
            var d = docs.get(of.number);
            docs.put(d.number, new Doc(d.number, file, d.own, d.list, d.words, d.context, d.bold, d.moved, d.says,
                    d.target, d.decision, d.variant));
        }

        private <T> T pick(T[] values) {
            return values[random.nextInt(values.length)];
        }

        // Steps

        private void read() {
            log.add("read " + docs.values());
            source.files.clear();
            for (var doc : docs.values()) {
                switch (doc.file) {
                    case THERE -> source.put(doc.path(), doc.text());
                    case GONE -> { }
                    case BROKEN -> source.put(doc.path(), "broken");
                    case TWICE -> source.put(doc.path(), doc.text())
                            .put("adr/twice-" + doc.number + ".md", doc.text());
                    case OTHER_KIND -> source.put(doc.path(), "---\nkind: Guide\n---\n");
                }
            }
            var outcome = source.readOnce();
            look();
            int made = 0;
            newQuestions = 0;
            for (var doc : docs.values()) {
                var memory = memories.computeIfAbsent(doc.number, _ -> new Memory());
                if (doc.isThere()) {
                    memory.reasons = reasons(doc, memory);
                    memory.doc = doc;
                    memory.noFile = false;
                    memory.answerWithoutFile = null;
                    stand(memory);
                } else if (!memory.noFile && memory.hows.values().stream()
                        .anyMatch(how -> how == How.COUNTS || how == How.WAITS)) {
                    memory.noFile = true;
                    newQuestions++;
                    memory.hows = memory.hows.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                            e -> e.getValue() == How.COUNTS ? How.WAITS : e.getValue()));
                    count("reason no file");
                }
                made += check(memory) ? 1 : 0;
            }
            assertEquals(made, outcome.reports());
            assertEquals(newQuestions, outcome.questions());
            reports.forEach(this::checkWords);
            again();
        }

        /** The same files in another order, sometimes after a new start. */
        private void again() {
            if (random.nextInt(4) == 0) {
                source.configure(new Source(TEAM, false, Optional.empty()));
            }
            var files = new ArrayList<FileAt>(source.files.values());
            Collections.shuffle(files, random);
            assertEquals(new ReadingDesk.Outcome(false, 0, 0, List.of(), false, false),
                    source.kiblet.forSource(TEAM).read(new FolderAt("r" + source.revision, files)));
            assertEquals(sources, source.owner.sources());
            assertEquals(reports, source.apple.reports());
        }

        private Reason refusal(QuestionId question, EntryId entry) {
            return assertThrows(Refused.class, () -> source.owner.answer(question, entry, true)).reason();
        }

        private void look() {
            sources = source.owner.sources();
            sources.getFirst().questions().forEach(question -> seen.putIfAbsent(question.id(), question.entry()));
            reports = source.apple.reports();
        }

        private void answer() {
            var questions = sources.getFirst().questions();
            if (!questions.isEmpty()) {
                count("step ANSWER");
                answer(questions.get(random.nextInt(questions.size())), random.nextInt(3) > 0);
            }
        }

        private void answer(SourceView.Question question, boolean yes) {
            var memory = memories.get(question.record().number());
            log.add("answer " + yes + " about " + question.record().number());
            var last = seen.put(question.id(), question.entry());
            if (last != null && !last.equals(question.entry())) {
                // Seen some steps ago; the question is the same, but the record is not.
                count("an answer to what was seen before");
                assertEquals(new Reason.RecordChanged(), refusal(question.id(), last));
            }
            source.owner.answer(question.id(), question.entry(), yes);
            count("an answer to an answered question");
            assertInstanceOf(Reason.QuestionAnswered.class, refusal(question.id(), question.entry()));
            look();
            count("answer " + yes + (memory.noFile ? " without a file" : ""));
            if (!yes) {
                memory.refused.add(memory.doc.compared());
            } else if (memory.noFile && isNewer(memory) && memory.refused.contains(memory.doc.compared())) {
                count("a yes without a file after a no to the same words");
            }
            if (memory.noFile) {
                memory.answerWithoutFile = yes;
                var had = memory.told == null ? Map.<Integer, How>of() : memory.told.hows;
                var hows = new HashMap<>(memory.hows);
                // What counted in the last report; the whole record counted if anything of it did.
                hows.replaceAll((point, how) -> how != How.WAITS ? how
                        : yes && (had.containsKey(WHOLE) || point == WHOLE ? had.containsValue(How.COUNTS)
                                : had.get(point) == How.COUNTS) ? How.COUNTS : How.LEFT_OUT);
                memory.hows = hows;
            } else {
                memory.answer = yes;
                stand(memory);
            }
            check(memory);
            // Those of the other records too: they can have a sentence of this one.
            reports.forEach(this::checkWords);
            again();
        }

        // What the files mean

        private boolean isThere(int number) {
            return docs.get(number).isThere();
        }

        /** Whether what {@code doc} says has any effect. */
        private static boolean speaks(Doc doc) {
            return doc.isThere() && doc.own != Own.PROPOSED
                    && doc.says != Says.NOTHING && doc.says != Says.AMENDS;
        }

        /** Whether it is about another record that is there. */
        private boolean isAboutAnother(Doc doc) {
            return speaks(doc) && doc.says != Says.UNCLEAR_ITSELF && isThere(doc.target);
        }

        private boolean isTouched(int number) {
            return docs.values().stream().anyMatch(d -> isAboutAnother(d) && d.target == number);
        }

        /** The reasons of this revision and those that go on. */
        private Map<Integer, Set<Why>> reasons(Doc doc, Memory memory) {
            var reasons = new HashMap<Integer, Set<Why>>();
            doc.points().forEach(point -> reasons.put(point, new HashSet<>()));
            if (doc.own == Own.DISAGREE) {
                reasons.get(WHOLE).add(new Why("statuses", 0, ""));
            }
            if (speaks(doc) && !isAboutAnother(doc)) {
                reasons.get(WHOLE).add(new Why("itself", 0, doc.sentence()));
            }
            for (var newer : docs.values()) {
                if (!isAboutAnother(newer) || newer.target != doc.number) {
                    continue;
                }
                boolean one = newer.says == Says.REPLACES_ONE || newer.says == Says.ASKS_ONE;
                boolean found = !one || doc.decisions().contains(newer.decision);
                boolean clear = (newer.says == Says.REPLACES || newer.says == Says.REPLACES_ONE) && found
                        && newer.own == Own.ACCEPTED && !isTouched(newer.number);
                reasons.get(one && found ? newer.decision : WHOLE)
                        .add(new Why(clear ? "replaced" : "asked", newer.number, newer.sentence()));
            }
            var goOn = new HashMap<Integer, Set<Why>>();
            memory.reasons.forEach((point, earlier) -> {
                int now = reasons.containsKey(point) ? point : WHOLE;
                for (var reason : earlier) {
                    boolean replaced = Stream.of(now, WHOLE).flatMap(p -> reasons.get(p).stream())
                            .anyMatch(r -> r.kind.equals("replaced") && r.other == reason.other);
                    if ((reason.kind.equals("replaced") || reason.kind.equals("had")) && !replaced) {
                        goOn.computeIfAbsent(now, _ -> new HashSet<>())
                                .add(new Why("had", reason.other, reason.sentence));
                    }
                    if (reason.kind.equals("asked")
                            && (!isThere(reason.other) || docs.get(reason.other).own != Own.ACCEPTED)) {
                        goOn.computeIfAbsent(now, _ -> new HashSet<>()).add(reason);
                    }
                }
            });
            memory.reasons.forEach((point, earlier) -> {
                for (int to : movedTo(point, memory.doc, doc)) {
                    earlier.stream().filter(r -> r.kind.equals("replaced") || r.kind.equals("had"))
                            .filter(r -> Stream.of(to, WHOLE).flatMap(p -> reasons.get(p).stream())
                                    .noneMatch(now -> now.kind.equals("replaced") && now.other == r.other))
                            .forEach(r -> {
                                count("a replaced decision under a new number");
                                goOn.computeIfAbsent(to, _ -> new HashSet<>())
                                        .add(new Why("had", r.other, r.sentence));
                            });
                }
            });
            goOn.forEach((point, more) -> reasons.get(point).addAll(more));
            reasons.values().forEach(all -> all.forEach(reason -> count("reason " + reason.kind)));
            return reasons;
        }

        /** The other numbers under which the words of a decision stand now and did not stand before. */
        private static List<Integer> movedTo(int point, Doc before, Doc now) {
            return point == WHOLE || !now.list ? List.of() : now.decisions().stream()
                    .filter(to -> to != point && now.words.get(to - 1).equals(before.words.get(point - 1))
                            && !(to <= before.words.size() && now.words.get(to - 1).equals(before.words.get(to - 1))))
                    .toList();
        }

        /** How each point stands. An answer holds as long as the question is the same. */
        private void stand(Memory memory) {
            var doc = memory.doc;
            var hows = new HashMap<Integer, How>();
            var points = new HashMap<Integer, Set<Why>>();
            var words = new HashMap<Integer, Object>();
            for (int point : doc.points()) {
                var all = new HashSet<>(memory.reasons.get(WHOLE));
                all.addAll(memory.reasons.get(point));
                if (doc.own == Own.PROPOSED) {
                    hows.put(point, How.NOT_ACCEPTED_YET);
                } else if (doc.own == Own.ENDED || all.stream().anyMatch(r -> r.kind.equals("replaced"))) {
                    hows.put(point, How.NO_LONGER_COUNTS);
                } else if (all.isEmpty()) {
                    hows.put(point, How.COUNTS);
                } else {
                    points.put(point, memory.reasons.get(point));
                    words.put(point, point == WHOLE ? doc.words : doc.words.get(point - 1));
                }
            }
            var asked = new Asked(points, doc.own, words);
            if (!asked.equals(memory.asked)) {
                memory.answer = null;
                newQuestions += points.isEmpty() ? 0 : 1;
            }
            memory.asked = asked;
            if (memory.answer != null && !points.isEmpty()) {
                count("an answer that holds");
            }
            points.keySet().forEach(point -> hows.put(point, memory.answer == null ? How.WAITS
                    : memory.answer ? How.COUNTS : How.LEFT_OUT));
            memory.hows = hows;
        }

        // What the lists must say

        /** Compares the lists with the model. True if there must be a new report. */
        private boolean check(Memory memory) {
            if (memory.doc == null) {
                return false;
            }
            var doc = memory.doc;
            var hows = memory.hows;
            hows.values().forEach(how -> count("stands " + how));
            var waiting = doc.points().stream().filter(point -> hows.get(point) == How.WAITS).toList();
            assertEquals(waiting, sources.getFirst().questions().stream()
                    .filter(question -> question.record().number() == doc.number)
                    .flatMap(question -> question.about().stream())
                    .map(point -> point.decision().orElse(WHOLE)).toList(), "in question");
            if (!waiting.isEmpty()) {
                assertEquals(asked(memory, waiting), Set.copyOf(source.reasons(doc.number)), "reasons");
                assertEquals(memory.noFile && isNewer(memory) ? Optional.of(memory.told.doc.text())
                                : Optional.empty(),
                        source.question(doc.number).yesGives().flatMap(WaitingReport.Shown::text), "a yes gives");
            }

            var offered = doc.list ? doc.decisions() : Set.of(WHOLE);
            var counting = offered.stream().filter(point -> hows.get(point) == How.COUNTS).collect(Collectors.toSet());
            var given = memory.given.stream().flatMap(point -> doc.list && memory.told.hows.containsKey(WHOLE)
                            ? offered.stream() : Stream.of(offered.contains(point) ? point : WHOLE))
                    .collect(Collectors.toSet());
            var ended = given.stream().filter(point -> switch (hows.get(point)) {
                case NOT_ACCEPTED_YET, NO_LONGER_COUNTS, LEFT_OUT -> true;
                case COUNTS -> !offered.contains(point) && !memory.noFile;
                case WAITS -> false;
            }).collect(Collectors.toSet());
            if (counting.isEmpty() && doc.list && ended.contains(WHOLE) && hows.get(WHOLE) == How.COUNTS) {
                count("a decision left the text while another ended");
            }
            var due = due(memory, counting, given, ended);
            var listed = reports.stream()
                    .filter(report -> report.record().number() == doc.number).findFirst();
            boolean isNew = listed.isPresent()
                    && (memory.told == null || !listed.get().id().equals(memory.told.id));
            assertEquals(due, listed.filter(_ -> isNew).map(report -> report.report().kind()), "a new report");
            if (isNew) {
                tell(memory, listed.get(), counting, given);
            }
            checkListed(memory, listed, counting);
            return isNew;
        }

        /** Whether agents have words of a decision that counts, and the record has others now. */
        private static boolean isNewer(Memory memory) {
            return memory.told != null && !counted(memory.told).isEmpty()
                    && !memory.told.words.equals(memory.doc.compared());
        }

        /** The reasons that a question must show. Without a file those that were open before it, too. */
        private Set<String> asked(Memory memory, List<Integer> waiting) {
            var asked = new HashSet<String>();
            if (memory.noFile) {
                boolean had = memory.told != null && !counted(memory.told).isEmpty();
                boolean newer = isNewer(memory);
                asked.add("whole: Its file is gone or broken, or two files have its number."
                        + (had ? " A yes gives agents again what was last reported." : " A yes gives agents nothing.")
                        + (newer ? " The text shown here is newer: it is not that text." : ""));
                count("a missing file " + (!had ? "never given"
                        : newer ? "with a newer text" : "with the reported text"));
            }
            if (!memory.noFile || memory.answer == null) {
                waiting.forEach(point -> memory.reasons.get(point).forEach(why -> asked.add(
                        (point == WHOLE ? "whole" : point) + ": " + why.words())));
                if (memory.noFile && asked.size() > 1) {
                    count("a missing file with open reasons");
                }
            }
            return asked;
        }

        private Optional<ReportKind> due(Memory memory, Set<Integer> counting, Set<Integer> given,
                Set<Integer> ended) {
            boolean otherWords = memory.told != null && !memory.told.words.equals(memory.doc.compared());
            if (memory.noFile && Boolean.TRUE.equals(memory.answerWithoutFile) && otherWords
                    && memory.told.hows.containsValue(How.COUNTS)) {
                count("a yes without a file while other words were in question");
                return Optional.empty();
            }
            if (counting.isEmpty()) {
                return ended.isEmpty() ? Optional.empty() : Optional.of(ended.equals(given)
                        ? ReportKind.NO_LONGER_COUNTS : ReportKind.CHANGED);
            }
            if (given.isEmpty()) {
                return Optional.of(ReportKind.NEW);
            }
            return otherWords || !ended.isEmpty() || !counting.equals(counted(memory.told))
                    ? Optional.of(ReportKind.CHANGED) : Optional.empty();
        }

        private static Set<Integer> counted(Told told) {
            return told.hows.entrySet().stream().filter(e -> e.getValue() == How.COUNTS).map(Map.Entry::getKey)
                    .collect(Collectors.toSet());
        }

        private void tell(Memory memory, WaitingReport report, Set<Integer> counting, Set<Integer> given) {
            count("report " + report.report().kind());
            var hows = report.record().decisions().stream()
                    .collect(Collectors.toMap(d -> d.point().decision().orElse(WHOLE), WaitingReport.Decision::how));
            var told = new Told(report.id(), memory.doc.compared(), hows, Map.copyOf(memory.hows),
                    memory.doc);
            hows.forEach((point, how) -> assertEquals(memory.hows.get(point), how, "shown"));
            if (memory.told != null) {
                assertNotEquals(List.of(memory.told.words, memory.told.all), List.of(told.words, told.all),
                        "the same report twice");
            }
            memory.told = told;
            memory.given = Stream.concat(counting.stream(),
                    given.stream().filter(point -> memory.hows.get(point) == How.WAITS)).collect(Collectors.toSet());
        }

        /** What counts is offered with its newest words, and nothing else is offered. */
        private void checkListed(Memory memory, Optional<WaitingReport> listed, Set<Integer> counting) {
            var offered = listed.map(report -> report.record().decisions().stream().filter(d -> d.how() == How.COUNTS)
                    .map(d -> d.point().decision().orElse(WHOLE)).collect(Collectors.toSet())).orElse(Set.of());
            boolean yes = Boolean.TRUE.equals(memory.answerWithoutFile);
            assertEquals(memory.noFile && yes && memory.told != null ? counted(memory.told) : counting, offered,
                    "offered");
            if (!offered.isEmpty()) {
                boolean same = memory.told.words.equals(memory.doc.compared());
                if (memory.refused.isEmpty() || isWhole(memory)) {
                    assertEquals(same ? memory.doc.text() : memory.told.doc.text(),
                            listed.orElseThrow().record().text().orElseThrow());
                }
                if (memory.wasHeld && listed.get().id().equals(memory.told.id)) {
                    count("a report that waits again");
                }
            }
            memory.wasHeld = listed.isEmpty() && memory.told != null;
        }

        /** The document whose text a report shows. */
        private static Doc shown(Memory memory) {
            return memory.told.words.equals(memory.doc.compared()) ? memory.doc : memory.told.doc;
        }

        /** The points of the shown text that count by its report and now. A lost decision stands as the whole does. */
        private static Set<Integer> counting(Memory memory) {
            var doc = shown(memory);
            var hows = doc == memory.doc ? memory.hows : memory.told.hows;
            return (doc.list ? doc.decisions() : Set.of(WHOLE)).stream().filter(point -> hows.get(point) == How.COUNTS
                            && memory.hows.getOrDefault(point, memory.hows.get(WHOLE)) == How.COUNTS)
                    .collect(Collectors.toSet());
        }

        private static boolean isWhole(Memory memory) {
            return counting(memory).size() == (shown(memory).list ? shown(memory).words.size() : 1);
        }

        private boolean isRefused(int number) {
            return !memories.get(number).refused.isEmpty();
        }

        /** Every string of a report: what the owner refused is nowhere, and nothing else is missing. */
        private void checkWords(WaitingReport report) {
            var record = report.record();
            int number = record.number();
            var memory = memories.get(number);
            var ofOwner = sources.getFirst().reports().stream().filter(r -> r.id().equals(report.id())).findFirst()
                    .orElseThrow();
            assertEquals(Optional.of(shown(memory).title()), ofOwner.record().title(), "the owner's title");
            assertEquals(Optional.of(shown(memory).text()), ofOwner.record().text(), "the owner's text");
            for (var why : record.decisions().stream().flatMap(decision -> decision.unclear().stream()).toList()) {
                assertTrue(!why.number().equals(OptionalInt.of(number)) || why.sentence().isPresent(), "own number");
                if (why.number().isPresent() && why.number().getAsInt() != number) {
                    boolean isLeftOut = isRefused(why.number().getAsInt());
                    assertEquals(isLeftOut, why.sentence().isEmpty(), "a sentence of another record");
                    count(isLeftOut ? "a sentence of a refused record is left out" : "a sentence of another record");
                }
            }
            if (!isRefused(number)) {
                boolean ofRefused = ofOwner.record().decisions().stream().flatMap(d -> d.unclear().stream())
                        .anyMatch(why -> why.number().isPresent() && isRefused(why.number().getAsInt()));
                if (!ofRefused) {
                    assertEquals(new WaitingReport(ofOwner.id(), ofOwner.report(), ofOwner.record(), Optional.empty()),
                            report, "never refused");
                }
                return;
            }
            var doc = shown(memory);
            var counting = counting(memory);
            boolean isWhole = isWhole(memory);
            count("refused, given " + (isWhole ? "whole" : counting.isEmpty() ? "without words" : "in part"));
            assertEquals(isWhole ? Optional.of(doc.title()) : Optional.empty(), record.title(), "title");
            assertEquals(isWhole ? Optional.of(doc.text()) : Optional.empty(), record.text(), "text");
            for (var decision : record.decisions()) {
                int point = decision.point().decision().orElse(WHOLE);
                assertEquals(!isWhole && counting.contains(point)
                                ? Optional.of("Word " + doc.words.get(point - 1) + ".") : Optional.empty(),
                        decision.words(), "words of " + point);
            }
            // In the whole report as a string, so that no part of it is forgotten.
            assertEquals(List.of(), MARK.matcher(report.toString()).results().map(MatchResult::group)
                    .filter(mark -> !isWhole || !mark.equals(doc.mark())).toList(), "from another text");
        }
    }
}
