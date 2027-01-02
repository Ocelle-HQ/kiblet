// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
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
import dev.ocelle.kiblet.core.source.SourceKey;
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
 * Random edits, readings and answers on a folder of three records. Two sources for all projects and one for the
 * project apple read it, each when its turn comes, and one of them gets another name and its old one back. After
 * each step the lists are compared with a small model. It knows what the generator meant when it wrote the files and
 * never asks the code what a file says or how a decision stands. Every reading is done again, with the files in
 * another order, and must add nothing.
 *
 * <p>The title, a heading, each decision and the sentence of a record about itself say from which text they are. So the
 * model also finds words of a text that the owner refused, wherever a report has them.
 *
 * <p>Whether a decision was left out before, the model finds by looking back through all that was ever said about its
 * record: what counted, each yes and each no.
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
    /** It has the files of {@code TEAM}, and {@code RENAMED} others. */
    private static final SourceKey SECOND =
            new SourceKey("second", TEAM.address(), TEAM.branch(), TEAM.folder(), Optional.empty());
    private static final SourceKey RENAMED = SourceFixture.key("renamed", Optional.empty());
    private static final SourceKey OF_APPLE = SourceFixture.key("apples", Optional.of(APPLE));
    private static final String LEFT_OUT = "You left out this text, or a sentence in it, before, here or in a "
            + "source whose answers also count here. So Kiblet asks before it counts again.";
    private static final String REPORT_LEFT_OUT = "You left out the text that was last reported, or a sentence in it, "
            + "before, here or in a source whose answers also count here. So Kiblet asks before it counts again.";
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
                                "a sentence of a refused record is left out",
                                "left out before", "left out before, with another reason", "a repair",
                                "a return of a decision", "a return of a list", "a yes after a no", "a no after a yes",
                                "a no of a sibling", "a no holds for a text that was left out before",
                                "a no of a sibling after a yes", "a missing file again",
                                "a missing file left out before",
                                "a changed source", "another source", "other settings",
                                "a no that does not count here", "a part of a refused text",
                                "a list made of a text without one", "a yes to other decisions with all these words",
                                "a return beside a replaced decision", "a list brings a decision back",
                                "a refused decision whose sentences stood in others too",
                                "a no was about the words of a decision in a list",
                                "a missing file again beside a list that is left out",
                                "a missing file of a list that is left out",
                                "a yes only to struck-out words", "a refused text with other struck-out words",
                                "an answer to the words of a decision that had ended",
                                "a report that may be named", "a report that may not be named"))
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

    private enum Edit { WORDS, CONTEXT, FORM, RENAME, LIST, RENUMBER, STRIKE, OWN, SAYS, FILE, BACK, ANSWER }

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

    /**
     * One record as it was meant. {@code words} has one number for each decision; without a list it has one. Another
     * 100 or 200 strikes out a part of its first sentence. If {@code around}, tags in the sections before and after
     * strike out all.
     */
    private record Doc(int number, FileIs file, Own own, boolean list, List<Integer> words, int context,
            boolean bold, boolean moved, Says says, int target, int decision, boolean variant, boolean around) {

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
            var all = own.name() + list + words + around + context + says("itself");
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

        /** The sentences of a decision. A number of two digits has two. Those with struck-out words are others. */
        private static Set<Integer> sentences(int word) {
            int first = (word >= 100 ? 100 : 0) + (word % 100 < 10 ? word % 100 : word % 100 / 10);
            return word % 100 < 10 ? Set.of(first) : new HashSet<>(List.of(first, word % 10));
        }

        static String says(int word) {
            int first = word % 100 < 10 ? word % 100 : word % 100 / 10;
            return "Word " + List.of("" + first, "~~" + first + "~~", "<s>" + first + "</s>").get(word / 100) + "."
                    + (word % 100 < 10 ? "" : " Word " + word % 10 + ".");
        }

        Set<Integer> sentencesOf(int point) {
            return of(words.get(Math.max(1, point) - 1));
        }

        private Set<Integer> of(int word) {
            return around ? plain(sentences(word)).stream().map(sentence -> 200 + sentence).collect(Collectors.toSet())
                    : sentences(word);
        }

        /** The same as if nothing were struck out. */
        static Set<Integer> plain(Set<Integer> sentences) {
            return sentences.stream().map(sentence -> sentence % 100).collect(Collectors.toSet());
        }

        Set<Integer> section() {
            return words.stream().flatMap(word -> of(word).stream()).collect(Collectors.toSet());
        }

        /** What a report speaks about: the decisions, or the record without a list. */
        Set<Integer> offered() {
            return list ? decisions() : Set.of(WHOLE);
        }

        String text() {
            var decision = list ? decisions().stream().map(d -> d + ". " + (bold ? says(words.get(d - 1))
                    .replaceFirst("Word", "**Word**") : says(words.get(d - 1)))).collect(Collectors.joining("\n"))
                    : says(words.getFirst());
            return SourceFixture.text(number, own.page, own.text + " " + sentence(), decision)
                    .replace("Rule " + number, "Rule " + mark())
                    .replace("## Decision", around ? "## Notes\n\nNote this. <del>\n\n## Decision" : "## Decision")
                    + "\n## Context " + mark() + "\n\n" + (around ? "</del>" : "") + "Word " + context + ".\n";
        }

        String title() {
            return "ADR-000" + number + ": Rule " + mark();
        }

        String path() {
            return "adr/" + (moved ? "moved-" : "") + number + ".md";
        }

        /** What a report compares: everything but the form and the place. */
        List<Object> compared() {
            return List.of(own, list, words, around, context, sentence());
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

    /**
     * What a question is about: it is the same as long as none of this changes. The marks of a list are no words.
     * {@code again} has the texts that are asked about only because they were left out before.
     */
    private record Asked(Map<Integer, Set<Why>> points, Own own, Map<Integer, Object> words,
            Set<Set<Integer>> again) {

        /** Some of those can be gone since. */
        boolean isStill(Asked before) {
            return before != null && points.equals(before.points) && words.equals(before.words)
                    && (points.isEmpty() || own == before.own) && before.again.containsAll(again);
        }

        boolean isEmpty() {
            return points.isEmpty() && again.isEmpty();
        }
    }

    /**
     * {@code hows} has what the report shows, {@code all} the whole record too, which stands for lost decisions.
     */
    private record Told(EntryId id, List<Object> words, Map<Integer, How> hows, Map<Integer, How> all, Doc doc) {}

    private enum Voice { COUNTS, YES, NO }

    /**
     * What was once said about a text: that these decisions count without an answer, or an answer about them.
     *
     * @param list whether the text had a list
     * @param refused the sentences that a no left out
     * @param all whether nothing counted beside an answer
     * @param texts all decisions that the answer was about, also those of the last report if there was no file
     */
    private record Said(SourceKey source, Voice voice, boolean list, Set<Integer> section, Set<Set<Integer>> decisions,
            Set<Integer> refused, boolean all, Set<Set<Integer>> texts) {

        /** Whether a no was about a changed list: nothing counted beside it, and a text of it never had before. */
        boolean isAboutAList(List<Said> before) {
            return all && texts.stream().anyMatch(text -> before.stream()
                    .noneMatch(one -> one.voice != Voice.NO && one.isAbout(text)));
        }

        boolean isAbout(Set<Integer> decision) {
            return decisions.contains(decision);
        }
    }

    private static final class Memory {
        /** The last text that could be read. */
        private Doc doc;
        private Map<Integer, Set<Why>> reasons = new HashMap<>();
        private Map<Integer, How> hows = Map.of();
        private Asked asked;
        private Boolean answer;
        private boolean noFile;
        private Boolean answerWithoutFile;
        /** What was left out before, by the newest entry. */
        private Set<Integer> left = Set.of();
        /** What the last entry says. Only another one says again what counts. */
        private List<Object> entry = List.of();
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
        private final Set<EntryId> everListed = new HashSet<>();
        private final Random random;
        private final SourceFixture source = new SourceFixture();
        private final Map<Integer, Doc> docs = new TreeMap<>();
        private final Map<Integer, Doc> before = new HashMap<>();
        private final Map<SourceKey, Map<Integer, Memory>> memoriesOfAll = new HashMap<>();
        private final List<String> log = new ArrayList<>();
        /** All that was said about a record, in all sources. */
        private final Map<Integer, List<Said>> history = new HashMap<>();
        /** The sources that are open to public projects. */
        private final Set<SourceKey> open = new HashSet<>();
        /** While the past is gone through again, nothing is counted. */
        private boolean isLookingBack;
        private List<SourceKey> configured = List.of(TEAM, SECOND, OF_APPLE);
        private SourceKey spare = RENAMED;
        /** The source whose turn it is. */
        private SourceKey current = TEAM;
        private Map<Integer, Memory> memories = new TreeMap<>();

        Sequence(long seed) {
            random = new Random(seed);
            memoriesOfAll.put(current, memories);
            source.desks.setPublic(BANANA, true);
            openSome();
            configure();
        }

        private void openSome() {
            open.clear();
            Stream.of(TEAM, SECOND, RENAMED, OF_APPLE).filter(_ -> random.nextInt(3) == 0).forEach(open::add);
        }

        private void configure() {
            log.add("start with " + configured.stream()
                    .map(key -> key.name() + (open.contains(key) ? " open" : "")).toList());
            source.configure(configured.stream().map(key -> new Source(key, open.contains(key), Optional.empty()))
                    .toArray(Source[]::new));
        }

        /** A new start with other settings, and then a source reads. */
        private void restart() {
            count("other settings");
            openSome();
            if (random.nextBoolean()) {
                rename();
            } else {
                configure();
                turnTo(configured.get(random.nextInt(configured.size())));
            }
        }

        /** Whether answers of the other source count in this one. */
        private boolean isShared(SourceKey key, SourceKey other) {
            if (key.equals(other)) {
                return true;
            }
            if (key.equals(OF_APPLE) || other.equals(OF_APPLE)) {
                return false;
            }
            boolean sameFiles = !key.equals(RENAMED) && !other.equals(RENAMED);
            if (!configured.contains(other)) {
                return sameFiles || !open.contains(key);
            }
            return sameFiles && (!open.contains(key) || open.contains(other));
        }

        /** From now on this source reads and is asked. It first reads what was changed meanwhile. */
        private void turnTo(SourceKey key) {
            log.add("turn to " + key.name());
            current = key;
            source.on(key);
            memories = memoriesOfAll.computeIfAbsent(key, _ -> new TreeMap<>());
            read();
        }

        private void rename() {
            count("a changed source");
            var renamed = new ArrayList<>(configured);
            var name = spare;
            spare = renamed.set(random.nextInt(2), name);
            configured = List.copyOf(renamed);
            configure();
            turnTo(name);
        }

        private SourceView ofCurrent() {
            return sources.get(configured.indexOf(current));
        }

        /**
         * What was said about a record where it counts in this source. A text that counted elsewhere while a no to it
         * did not count there has not counted for this source.
         */
        private List<Said> said(SourceKey key, int number) {
            var said = new ArrayList<Said>();
            boolean before = isLookingBack;
            isLookingBack = true;
            for (var one : history.getOrDefault(number, List.of())) {
                if (isShared(key, one.source)) {
                    var decisions = one.voice != Voice.COUNTS ? one.decisions : one.decisions.stream()
                            .filter(decision -> !isLeftOut(said, one.section, one.list, decision))
                            .collect(Collectors.toSet());
                    said.add(new Said(one.source, one.voice, one.list, one.section, decisions, one.refused,
                            one.isAboutAList(said), one.texts));
                }
            }
            isLookingBack = before;
            return said;
        }

        private void countNow(String what) {
            if (!isLookingBack) {
                count(what);
            }
        }

        void run() {
            source.desks.inForce("a rule", EVERYWHERE, new Link.ComesFrom("ADR-0001"));
            var rules = List.of(source.owner.rules(), source.owner.history());
            for (int number = 1; number <= RECORDS; number++) {
                var doc = new Doc(number, FileIs.THERE, Own.ACCEPTED, random.nextInt(4) > 0, List.of(1, 2), 0, false,
                        false, Says.NOTHING, other(number), 1, false, false);
                docs.put(number, doc.list ? doc : with(doc, List.of(1)));
            }
            read();
            for (int step = 0; step < STEPS; step++) {
                var edit = Edit.values()[random.nextInt(Edit.values().length)];
                int seldom = random.nextInt(29);
                if (edit == Edit.ANSWER) {
                    answer();
                } else if (seldom < 2) {
                    together();
                } else if (seldom == 2) {
                    refusedAgain();
                } else if (seldom == 3) {
                    refusedInPart();
                } else if (seldom == 4) {
                    rename();
                } else if (seldom == 5) {
                    refusedByASibling();
                } else if (seldom == 6) {
                    repaired();
                } else if (seldom == 7) {
                    listed();
                } else if (seldom == 8) {
                    joined();
                } else if (seldom == 9) {
                    returned();
                } else if (seldom == 10) {
                    returnedAlone();
                } else if (seldom == 11) {
                    refusedByASiblingLater();
                } else if (seldom == 12) {
                    refusedBesideTheSameSentence();
                } else if (seldom == 13) {
                    returnedAfterAYes();
                } else if (seldom < 16) {
                    restart();
                } else if (seldom == 19) {
                    struckOut();
                } else if (seldom < 19) {
                    count("another source");
                    turnTo(configured.get(random.nextInt(configured.size())));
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
                    d.decision, d.variant, d.around);
        }

        private void edit(Edit edit) {
            count("step " + edit);
            var d = docs.get(1 + random.nextInt(RECORDS));
            var words = new ArrayList<>(d.words);
            words.replaceAll(word -> word % 100 > 9 && random.nextInt(4) == 0 ? word / 100 * 100 + word % 100 / 10
                    : word);
            words.set(random.nextInt(words.size()), random.nextInt(3) > 0 ? random.nextInt(5)
                    : 10 + random.nextInt(50));
            var own = random.nextBoolean() ? Own.ACCEPTED : pick(Own.values());
            var file = random.nextBoolean() ? FileIs.THERE : pick(FileIs.values());
            var next = switch (edit) {
                case WORDS -> with(d, words);
                case CONTEXT -> new Doc(d.number, d.file, d.own, d.list, d.words, random.nextInt(5), d.bold, d.moved,
                        d.says, d.target, d.decision, d.variant, d.around);
                case FORM -> new Doc(d.number, d.file, d.own, d.list, d.words, d.context, !d.bold, d.moved, d.says,
                        d.target, d.decision, d.variant, d.around);
                case RENAME -> new Doc(d.number, d.file, d.own, d.list, d.words, d.context, d.bold, !d.moved, d.says,
                        d.target, d.decision, d.variant, d.around);
                case LIST -> {
                    boolean list = random.nextInt(4) > 0;
                    int size = list ? 1 + random.nextInt(3) : 1;
                    var all = new ArrayList<>(d.words);
                    while (all.size() < size) {
                        all.add(random.nextInt(5));
                    }
                    yield new Doc(d.number, d.file, d.own, list, List.copyOf(all.subList(0, size)), d.context, d.bold,
                            d.moved, d.says, d.target, d.decision, d.variant, d.around);
                }
                case RENUMBER -> {
                    var turned = new ArrayList<>(d.words);
                    Collections.rotate(turned, 1);
                    yield with(d, List.copyOf(turned));
                }
                case STRIKE -> struck(d, random.nextInt(4));
                case OWN -> new Doc(d.number, d.file, own, d.list, d.words, d.context, d.bold, d.moved, d.says,
                        d.target, d.decision, d.variant, d.around);
                case SAYS -> new Doc(d.number, d.file, d.own, d.list, d.words, d.context, d.bold, d.moved,
                        pick(Says.values()), other(d.number), 1 + random.nextInt(2), random.nextBoolean(), d.around);
                case FILE -> new Doc(d.number, file, d.own, d.list, d.words, d.context, d.bold, d.moved, d.says,
                        d.target, d.decision, d.variant, d.around);
                case BACK -> before.getOrDefault(d.number, d);
                case ANSWER -> throw new IllegalStateException();
            };
            before.put(d.number, d);
            docs.put(d.number, next);
            count("file " + next.file);
            count("own " + next.own);
            count("says " + next.says);
        }

        /** The first decision with no mark or one of the two, or, for 3, all as it is with or without tags around. */
        private static Doc struck(Doc d, int how) {
            var words = new ArrayList<>(d.words);
            words.set(0, words.getFirst() % 100 + 100 * (how % 3));
            return new Doc(d.number, d.file, d.own, d.list, how == 3 ? d.words : List.copyOf(words), d.context, d.bold,
                    d.moved, d.says, d.target, d.decision, d.variant, how == 3 && !d.around);
        }

        /** A text gets a no with or without struck-out words, then a yes with others, and then it is as before. */
        private void struckOut() {
            var number = 1 + random.nextInt(RECORDS);
            int first = random.nextInt(4);
            int second = (first + 1 + random.nextInt(3)) % 4;
            put(struck(docs.get(number), first), FileIs.THERE, Own.DISAGREE);
            read();
            answerAbout(number, false);
            put(struck(docs.get(number), second), FileIs.THERE, Own.ACCEPTED);
            read();
            answerAbout(number, random.nextInt(4) > 0);
            put(struck(docs.get(number), first), FileIs.THERE, Own.ACCEPTED);
            read();
        }

        /** Two cases that single edits seldom reach. */
        private void together() {
            var d = docs.get(1 + random.nextInt(RECORDS));
            var o = docs.get(other(d.number));
            boolean leaves = random.nextBoolean();
            docs.put(d.number, new Doc(d.number, FileIs.THERE, Own.ACCEPTED, d.list, leaves ? d.words.subList(0, 1)
                    : d.words.stream().map(word -> word + 1).toList(), d.context, d.bold, d.moved, Says.NOTHING,
                    d.target, d.decision, d.variant, d.around));
            docs.put(o.number, new Doc(o.number, FileIs.THERE, Own.ACCEPTED, o.list, o.words, o.context, o.bold,
                    o.moved, leaves ? Says.REPLACES_ONE : Says.ASKS, d.number, 1, true, o.around));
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
                    Says.NOTHING, d.target, d.decision, d.variant, d.around);
            var second = new Doc(d.number, FileIs.THERE, Own.ACCEPTED, d.list,
                    d.words.stream().map(word -> word + 1).toList(), d.context, d.bold, d.moved, Says.UNCLEAR_ITSELF,
                    d.target, d.decision, d.variant, d.around);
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
                    d.context, d.bold, d.moved, Says.NOTHING, d.target, d.decision, d.variant, d.around));
            docs.put(o.number, new Doc(o.number, FileIs.THERE, Own.ACCEPTED, o.list, o.words, o.context, o.bold,
                    o.moved, Says.ASKS_ONE, d.number, 1, random.nextBoolean(), o.around));
            read();
            answerAbout(d.number, false);
        }

        /** The second source gets a no to a text that the first one has: with its file, or after that was gone. */
        private void refusedByASibling() {
            var d = docs.get(1 + random.nextInt(RECORDS));
            boolean gone = random.nextBoolean();
            put(d, FileIs.THERE, gone ? Own.ACCEPTED : Own.DISAGREE);
            turnTo(configured.get(0));
            if (gone) {
                put(d, FileIs.GONE, Own.ACCEPTED);
                read();
            }
            if (random.nextInt(4) > 0) {
                answerAbout(d.number, random.nextInt(4) > 0);
            }
            put(d, FileIs.THERE, Own.DISAGREE);
            turnTo(configured.get(1));
            answerAbout(d.number, false);
            put(d, gone ? FileIs.GONE : FileIs.THERE, Own.DISAGREE);
            turnTo(configured.get(0));
        }

        /** A text gets a no, and then its status is repaired, sometimes with only a part of its words. */
        private void repaired() {
            var number = 1 + random.nextInt(RECORDS);
            var words = new ArrayList<>(docs.get(number).words);
            words.set(0, 10 + random.nextInt(50));
            docs.put(number, with(docs.get(number), List.copyOf(words)));
            put(docs.get(number), FileIs.THERE, Own.DISAGREE);
            read();
            answerAbout(number, false);
            if (random.nextBoolean()) {
                words.set(0, words.get(0) / 10);
            }
            put(with(docs.get(number), List.copyOf(words)), FileIs.THERE, Own.ACCEPTED);
            read();
            answerAbout(number, random.nextInt(3) == 0);
            edit(Edit.CONTEXT);
            read();
        }

        /** A refused text gets a sentence more, becomes a list with it, and stands alone again. */
        private void listed() {
            var number = 1 + random.nextInt(RECORDS);
            int refused = 1 + random.nextInt(4);
            int more = 5 + random.nextInt(4);
            unlisted(number, List.of(refused), Own.DISAGREE);
            answerAbout(number, false);
            unlisted(number, List.of(refused), Own.ACCEPTED);
            answerAbout(number, false);
            unlisted(number, List.of(10 * more + refused), Own.ACCEPTED);
            list(number, List.of(more, refused), Own.ACCEPTED);
            if (random.nextBoolean()) {
                answerAbout(number, random.nextInt(3) == 0);
            }
            unlisted(number, List.of(refused), Own.ACCEPTED);
        }

        /** A list, or one text, gets a no, then each of its sentences a yes, and they are joined. */
        private void joined() {
            var number = 1 + random.nextInt(RECORDS);
            int one = 1 + random.nextInt(4);
            int two = 5 + random.nextInt(4);
            if (random.nextBoolean()) {
                list(number, List.of(one, two), Own.DISAGREE);
            } else {
                unlisted(number, List.of(10 * one + two), Own.DISAGREE);
            }
            answerAbout(number, false);
            for (int word : List.of(one, two)) {
                unlisted(number, List.of(word), Own.ACCEPTED);
                answerAbout(number, true);
            }
            unlisted(number, List.of(10 * one + two), Own.ACCEPTED);
        }

        /** A list of which decision 2 is replaced gets another decision 1 and a no, and is then as before. */
        private void returned() {
            var number = 1 + random.nextInt(RECORDS);
            var o = docs.get(other(number));
            docs.put(o.number, new Doc(o.number, FileIs.THERE, Own.ACCEPTED, o.list, o.words, o.context, o.bold,
                    o.moved, Says.REPLACES_ONE, number, 2, o.variant, o.around));
            var words = List.of(random.nextInt(5), random.nextInt(5), 5 + random.nextInt(5));
            list(number, words, Own.ACCEPTED);
            list(number, List.of(5 + random.nextInt(5), words.get(1), words.get(2)), Own.DISAGREE);
            answerAbout(number, false);
            list(number, words, Own.ACCEPTED);
            count("a return beside a replaced decision");
        }

        /** Only decision 1 gets a no, while decision 2 is new and replaced. Then the list is as before. */
        private void returnedAlone() {
            var number = 1 + random.nextInt(RECORDS);
            int one = number % RECORDS + 1;
            int two = one % RECORDS + 1;
            var words = List.of(random.nextInt(5), 5);
            says(one, Says.NOTHING, number, 1);
            says(two, Says.NOTHING, number, 2);
            list(number, words, Own.ACCEPTED);
            says(one, Says.ASKS_ONE, number, 1);
            says(two, Says.REPLACES_ONE, number, 2);
            list(number, List.of(words.getFirst(), 6), Own.ACCEPTED);
            answerAbout(number, false);
            says(one, Says.NOTHING, number, 1);
            list(number, words, Own.ACCEPTED);
        }

        /** Decision 1 has the sentence of decision 2 too, which gets a no. Then nothing keeps decision 2 back. */
        private void refusedBesideTheSameSentence() {
            var number = 1 + random.nextInt(RECORDS);
            int one = number % RECORDS + 1;
            int two = one % RECORDS + 1;
            int shared = 1 + random.nextInt(4);
            var words = List.of(50 + shared, shared, 6);
            says(one, random.nextBoolean() ? Says.REPLACES_ONE : Says.NOTHING, number, 1);
            says(two, Says.ASKS_ONE, number, 2);
            list(number, words, Own.ACCEPTED);
            answerAbout(number, false);
            says(one, Says.REPLACES_ONE, number, 1);
            says(two, Says.NOTHING, number, 2);
            list(number, words, Own.ACCEPTED);
        }

        /** Decision 2 alone gets a no and then a yes. The list gets a no with a new decision 1, and is as before. */
        private void returnedAfterAYes() {
            var number = 1 + random.nextInt(RECORDS);
            int one = number % RECORDS + 1;
            var words = List.of(random.nextInt(5), 5);
            says(one, Says.ASKS_ONE, number, 2);
            says(one % RECORDS + 1, Says.NOTHING, number, 1);
            list(number, words, Own.ACCEPTED);
            answerAbout(number, false);
            says(one, Says.NOTHING, number, 2);
            list(number, words, Own.ACCEPTED);
            answerAbout(number, true);
            list(number, List.of(6 + random.nextInt(4), 5), Own.DISAGREE);
            answerAbout(number, false);
            list(number, words, Own.ACCEPTED);
        }

        /** A yes to a missing file gives the last report, and then the second source gets a no to that. */
        private void refusedByASiblingLater() {
            var number = 1 + random.nextInt(RECORDS);
            says(other(number), Says.ASKS_ONE, number, 1);
            turnTo(configured.get(0));
            list(number, List.of(random.nextInt(5), 5), Own.ACCEPTED);
            answerAbout(number, false);
            turnTo(configured.get(1));
            answerAbout(number, false);
            turnTo(configured.get(0));
            list(number, List.of(6), Own.DISAGREE);
            edit(docs.get(number), FileIs.GONE);
            read();
            answerAbout(number, true);
            turnTo(configured.get(1));
            answerAbout(number, false);
            turnTo(configured.get(0));
        }

        private void says(int number, Says says, int target, int decision) {
            var d = docs.get(number);
            docs.put(number, new Doc(number, FileIs.THERE, Own.ACCEPTED, d.list, d.words, d.context, d.bold, d.moved,
                    says, target, decision, d.variant, d.around));
        }

        private void list(int number, List<Integer> words, Own own) {
            var d = docs.get(number);
            docs.put(number, new Doc(number, FileIs.THERE, own, true, words, d.context, d.bold, d.moved, Says.NOTHING,
                    d.target, d.decision, d.variant, d.around));
            read();
        }

        private void unlisted(int number, List<Integer> words, Own own) {
            var d = docs.get(number);
            docs.put(number, new Doc(number, FileIs.THERE, own, false, words, d.context, d.bold, d.moved,
                    Says.NOTHING, d.target, d.decision, d.variant, d.around));
            read();
        }

        private void put(Doc d, FileIs file, Own own) {
            docs.put(d.number, new Doc(d.number, file, own, d.list, d.words, d.context, d.bold, d.moved, Says.NOTHING,
                    d.target, d.decision, d.variant, d.around));
        }

        private void answerAbout(int number, boolean yes) {
            ofCurrent().questions().stream().filter(q -> q.record().number() == number).findFirst()
                    .ifPresent(question -> answer(question, yes));
        }

        private void edit(Doc of, FileIs file) {
            var d = docs.get(of.number);
            docs.put(d.number, new Doc(d.number, file, d.own, d.list, d.words, d.context, d.bold, d.moved, d.says,
                    d.target, d.decision, d.variant, d.around));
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
                } else {
                    withoutFile(memory);
                }
                made += check(memory) ? 1 : 0;
            }
            assertEquals(made, outcome.reports());
            assertEquals(newQuestions, outcome.questions());
            checkReports();
            again();
        }

        private void withoutFile(Memory memory) {
            if (memory.doc == null) {
                return;
            }
            memory.left = leftOut(memory.doc);
            boolean isListLeftOut = memory.doc.list && memory.doc.decisions().stream()
                    .allMatch(point -> memory.hows.get(point) == How.LEFT_OUT);
            if (isListLeftOut) {
                count("a missing file of a list that is left out");
            }
            boolean asks = memory.noFile ? memory.hows.containsValue(How.COUNTS) && isReportLeftOut(memory)
                    : !isListLeftOut
                            && (memory.hows.containsValue(How.COUNTS) || memory.hows.containsValue(How.WAITS));
            if (asks && isListLeftOut) {
                count("a missing file again beside a list that is left out");
            }
            if (asks) {
                count(memory.noFile ? "a missing file again" : "reason no file");
                memory.noFile = true;
                memory.answerWithoutFile = null;
                newQuestions++;
                memory.hows = memory.hows.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                        e -> e.getValue() == How.COUNTS ? How.WAITS : e.getValue()));
            }
            if (memory.noFile && !memory.doc.list) {
                memory.left = isReportLeftOut(memory) ? Set.of(WHOLE) : Set.of();
            }
        }

        // What was said before

        /** @param beside the decisions that counted without this answer */
        private void say(Voice voice, Doc doc, Set<Integer> points, Set<Integer> beside, boolean all,
                Set<Set<Integer>> texts) {
            if (points.isEmpty()) {
                return;
            }
            var refused = new HashSet<Integer>();
            points.forEach(point -> refused.addAll(doc.sentencesOf(point)));
            beside.forEach(point -> refused.removeAll(doc.sentencesOf(point)));
            history.computeIfAbsent(doc.number, _ -> new ArrayList<>()).add(new Said(current, voice, doc.list,
                    doc.section(), points.stream().map(doc::sentencesOf).collect(Collectors.toSet()), refused, all, texts));
        }

        private boolean isReportLeftOut(Memory memory) {
            return memory.told != null && counted(memory.told).stream()
                    .anyMatch(point -> isLeftOut(memory.told.doc, point));
        }

        private Set<Integer> leftOut(Doc doc) {
            return doc.offered().stream().filter(point -> isLeftOut(doc, point)).collect(Collectors.toSet());
        }

        /** Whether some no is still about this decision, and it does not return. */
        private boolean isLeftOut(Doc doc, int point) {
            var all = said(current, doc.number);
            boolean isLeftOut = isLeftOut(all, doc.section(), doc.list, doc.sentencesOf(point));
            if (!isLeftOut && history.getOrDefault(doc.number, List.of()).stream()
                    .anyMatch(one -> one.voice == Voice.NO && one.isAbout(doc.sentencesOf(point))
                            && !isShared(current, one.source))) {
                count("a no that does not count here");
            }
            return isLeftOut;
        }

        private boolean isLeftOut(List<Said> all, Set<Integer> section, boolean list, Set<Integer> decision) {
            var open = IntStream.range(0, all.size()).filter(i -> all.get(i).voice == Voice.NO
                            && Doc.plain(all.get(i).section).containsAll(Doc.plain(decision))
                            && (isTextStillRefused(decision, all, i) || isPartStillRefused(decision, all, i)))
                    .mapToObj(all::get).toList();
            if (open.isEmpty()) {
                if (all.stream().anyMatch(one -> one.voice == Voice.NO && one.section.containsAll(decision)
                                && decision.stream().anyMatch(one.refused::contains))
                        && all.stream().noneMatch(one -> one.isAbout(decision))) {
                    countNow("a yes to other decisions with all these words");
                }
                return false;
            }
            if (open.stream().noneMatch(one -> one.section.containsAll(decision))) {
                countNow("a refused text with other struck-out words");
            }
            var last = all.stream().filter(one -> one.isAbout(decision)).reduce((_, later) -> later);
            if (last.filter(one -> one.voice != Voice.NO).isPresent()) {
                countNow("a return of a decision");
                return false;
            }
            if (returnsWithItsList(section, list, decision, all)) {
                countNow("a return of a list");
                return false;
            }
            countNow(open.getLast().isAbout(decision) ? "left out before" : "a part of a refused text");
            if (!open.getLast().source.equals(current)) {
                countNow("a no of a sibling");
            }
            return true;
        }

        /** Whether this no left out exactly this decision, and not all of its sentences got a yes since. */
        private boolean isTextStillRefused(Set<Integer> decision, List<Said> all, int no) {
            var later = agreed(all, no);
            boolean still = all.get(no).decisions.stream()
                    .anyMatch(text -> Doc.plain(text).equals(Doc.plain(decision)) && !later.containsAll(text));
            if (still && Collections.disjoint(Doc.plain(decision), Doc.plain(all.get(no).refused))) {
                countNow("a refused decision whose sentences stood in others too");
            }
            return still;
        }

        /** Whether this no left a sentence of it out, and no later yes was about a decision that has it just so. */
        private boolean isPartStillRefused(Set<Integer> decision, List<Said> all, int no) {
            var refused = all.get(no).refused.stream()
                    .filter(sentence -> Doc.plain(decision).contains(sentence % 100)).collect(Collectors.toSet());
            var later = agreed(all, no);
            if (!refused.isEmpty() && !later.containsAll(refused) && Doc.plain(later).containsAll(Doc.plain(refused))) {
                countNow("a yes only to struck-out words");
            }
            return !later.containsAll(refused);
        }

        /** All sentences that got a yes after this no. */
        private static Set<Integer> agreed(List<Said> all, int no) {
            return all.stream().skip(no).filter(later -> later.voice == Voice.YES)
                    .flatMap(later -> later.decisions.stream()).flatMap(Set::stream).collect(Collectors.toSet());
        }

        /** The last answer about the section was a yes, or it had none, and since then the decision counted in it. */
        private boolean returnsWithItsList(Set<Integer> section, boolean list, Set<Integer> decision,
                List<Said> all) {
            var ofSection = all.stream().filter(one -> one.section.equals(section)).toList();
            int answer = IntStream.range(0, ofSection.size())
                    .filter(i -> ofSection.get(i).voice != Voice.COUNTS).max().orElse(-1);
            if (answer >= 0 && ofSection.get(answer).voice == Voice.NO) {
                return false;
            }
            int no = IntStream.range(0, ofSection.size()).filter(i -> ofSection.get(i).voice == Voice.NO).max()
                    .orElse(-1);
            // What counted between a no and the next yes was about single decisions.
            int from = no < 0 ? 0 : IntStream.range(no, ofSection.size())
                    .filter(i -> ofSection.get(i).voice == Voice.YES).findFirst().orElseThrow();
            if (ofSection.stream().skip(from).noneMatch(one -> one.isAbout(decision))) {
                if (list && ofSection.stream().skip(from).anyMatch(one -> !one.list)) {
                    countNow("a list made of a text without one");
                }
                return false;
            }
            // A yes to the decision ends what an earlier no said about it alone.
            int yes = IntStream.range(0, all.size())
                    .filter(i -> all.get(i).voice == Voice.YES && all.get(i).isAbout(decision)).max().orElse(0);
            boolean returns = all.stream().skip(yes).filter(one -> one.voice == Voice.NO && one.isAbout(decision))
                    .allMatch(Said::all);
            countNow(returns ? "a list brings a decision back" : "a no was about the words of a decision in a list");
            return returns;
        }

        /** The same files in another order, sometimes after a new start. */
        private void again() {
            if (random.nextInt(4) == 0) {
                configure();
            }
            var files = new ArrayList<FileAt>(source.files.values());
            Collections.shuffle(files, random);
            assertEquals(new ReadingDesk.Outcome(false, 0, 0, List.of(), false, false),
                    source.reader(current).read(new FolderAt("r" + source.revision, files)));
            assertEquals(sources, source.owner.sources());
            assertEquals(reports, reportsOfCurrent());
        }

        private List<WaitingReport> reportsOfCurrent() {
            return source.apple.reports().stream()
                    .filter(report -> report.record().source().equals(current.name())).toList();
        }

        private Reason refusal(QuestionId question, EntryId entry) {
            return assertThrows(Refused.class, () -> source.owner.answer(question, entry, true)).reason();
        }

        private void look() {
            sources = source.owner.sources();
            ofCurrent().questions().forEach(question -> seen.putIfAbsent(question.id(), question.entry()));
            reports = reportsOfCurrent();
        }

        private void answer() {
            var questions = ofCurrent().questions();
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
            tellHistory(memory, yes);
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
                memory.hows.replaceAll((_, how) -> how != How.WAITS ? how : yes ? How.COUNTS : How.LEFT_OUT);
            }
            check(memory);
            // Those of the other records too: they can have a sentence of this one.
            checkReports();
            var ended = memory.doc.offered().stream().filter(point -> memory.hows.get(point) == How.NO_LONGER_COUNTS
                    || memory.hows.get(point) == How.NOT_ACCEPTED_YET).collect(Collectors.toSet());
            if (ended.stream().anyMatch(point -> memory.left.contains(point) != isLeftOut(memory.doc, point))) {
                // It has the words of the answer too. That makes no new entry.
                count("an answer to the words of a decision that had ended");
            }
            again();
        }

        /** An answer without a file is about what counted in the last report, and a no about the newest text too. */
        private void tellHistory(Memory memory, boolean yes) {
            var asked = memory.doc.offered().stream().filter(point -> memory.hows.get(point) == How.WAITS)
                    .collect(Collectors.toSet());
            var had = memory.told == null ? Set.<Integer>of() : counted(memory.told);
            var before = said(current, memory.doc.number);
            asked.stream().map(memory.doc::sentencesOf).forEach(decision -> {
                if (yes && memory.left.stream().anyMatch(point -> memory.doc.sentencesOf(point).equals(decision))) {
                    count("a yes after a no");
                }
                if (!yes && before.stream().anyMatch(one -> one.voice == Voice.YES && one.isAbout(decision))) {
                    count("a no after a yes");
                }
            });
            var texts = asked.stream().map(memory.doc::sentencesOf).collect(Collectors.toSet());
            if (memory.noFile && memory.told != null) {
                had.stream().map(memory.told.doc::sentencesOf).forEach(texts::add);
            }
            boolean all = countingWithout(memory, asked).isEmpty();
            if (memory.noFile && memory.told != null) {
                say(yes ? Voice.YES : Voice.NO, memory.told.doc, had, Set.of(), all, texts);
            }
            if (!memory.noFile || !yes) {
                var others = countingWithout(memory, asked).stream().map(memory.doc::sentencesOf).toList();
                say(yes ? Voice.YES : Voice.NO, memory.doc, asked.stream()
                        .filter(point -> yes || !others.contains(memory.doc.sentencesOf(point)))
                        .collect(Collectors.toSet()), countingWithout(memory, asked), all, texts);
            }
            if (!memory.noFile) {
                say(Voice.COUNTS, memory.doc, countingWithout(memory, asked), Set.of(), all, Set.of());
            }
        }

        private static Set<Integer> countingWithout(Memory memory, Set<Integer> asked) {
            return memory.doc.offered().stream().filter(point -> memory.hows.get(point) == How.COUNTS
                    && !asked.contains(point)).collect(Collectors.toSet());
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
            var again = new TreeSet<Integer>();
            memory.left = leftOut(doc);
            for (int point : doc.points()) {
                var all = new HashSet<>(memory.reasons.get(WHOLE));
                all.addAll(memory.reasons.get(point));
                if (doc.own == Own.PROPOSED) {
                    hows.put(point, How.NOT_ACCEPTED_YET);
                } else if (doc.own == Own.ENDED || all.stream().anyMatch(r -> r.kind.equals("replaced"))) {
                    hows.put(point, How.NO_LONGER_COUNTS);
                } else if (all.isEmpty() && memory.left.contains(point)) {
                    again.add(point);
                } else if (all.isEmpty()) {
                    hows.put(point, How.COUNTS);
                } else {
                    points.put(point, memory.reasons.get(point));
                    words.put(point, point == WHOLE ? doc.words : doc.words.get(point - 1));
                }
            }
            var asked = new Asked(points, doc.own, words,
                    again.stream().map(doc::sentencesOf).map(Doc::plain).collect(Collectors.toSet()));
            var inQuestion = Stream.concat(points.keySet().stream(), again.stream()).toList();
            boolean isOverruled = Boolean.TRUE.equals(memory.answer)
                    && inQuestion.stream().anyMatch(memory.left::contains);
            if (!asked.isStill(memory.asked) || isOverruled) {
                count(isOverruled ? "a no of a sibling after a yes" : "a new question or none");
                memory.answer = null;
                newQuestions += asked.isEmpty() ? 0 : 1;
                again.forEach(_ -> count("a repair"));
            }
            memory.asked = asked;
            if (memory.answer != null && !asked.isEmpty()) {
                count(again.isEmpty() ? "an answer that holds" : "a no holds for a text that was left out before");
            }
            if (points.keySet().stream().anyMatch(memory.left::contains)) {
                count("left out before, with another reason");
            }
            inQuestion.forEach(point -> hows.put(point, memory.answer == null ? How.WAITS
                    : memory.answer ? How.COUNTS : How.LEFT_OUT));
            memory.hows = hows;
            var waiting = memory.left.stream().filter(point -> hows.get(point) == How.WAITS)
                    .collect(Collectors.toSet());
            var entry = List.<Object>of(doc.text(), doc.path(), memory.reasons, hows, waiting);
            if (!entry.equals(memory.entry)) {
                say(Voice.COUNTS, doc, countingWithout(memory, Set.of()), Set.of(), false, Set.of());
            }
            memory.entry = entry;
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
            assertEquals(waiting, ofCurrent().questions().stream()
                    .filter(question -> question.record().number() == doc.number)
                    .flatMap(question -> question.about().stream())
                    .map(point -> point.decision().orElse(WHOLE)).toList(), "in question");
            if (!waiting.isEmpty()) {
                assertEquals(asked(memory, waiting), Set.copyOf(source.reasons(doc.number)), "reasons");
                assertEquals(memory.noFile && isNewer(memory) ? Optional.of(memory.told.doc.text())
                                : Optional.empty(),
                        source.question(doc.number).yesGives().flatMap(WaitingReport.Shown::text), "a yes gives");
            }

            var offered = doc.offered();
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
                if (isReportLeftOut(memory)) {
                    count("a missing file left out before");
                    asked.add("whole: " + REPORT_LEFT_OUT);
                }
            } else {
                waiting.stream().filter(memory.left::contains).forEach(point -> asked.add((point == WHOLE ? "whole"
                        : point) + ": " + LEFT_OUT + " A yes lets it count, a no leaves it out again."));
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
            if (memory.noFile && !Boolean.FALSE.equals(memory.answerWithoutFile) && otherWords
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
                if (!isRefused(current, memory.doc.number) || isWhole(memory)) {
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

        /** Whether this source, or one whose answers count in it, ever had a no to it. */
        private boolean isRefused(SourceKey key, int number) {
            return said(key, number).stream().anyMatch(one -> one.voice == Voice.NO)
                    || memoriesOfAll.entrySet().stream().anyMatch(of -> isShared(key, of.getKey())
                            && of.getValue().containsKey(number) && !of.getValue().get(number).refused.isEmpty());
        }

        /** A public project gets the same of the open sources, and nothing of the others. */
        private void checkReports() {
            var given = source.apple.reports();
            given.forEach(this::checkWords);
            var ofOpen = configured.stream().filter(open::contains).filter(key -> !key.equals(OF_APPLE))
                    .map(SourceKey::name).toList();
            assertEquals(given.stream().filter(report -> ofOpen.contains(report.record().source())).toList(),
                    source.banana.reports());
            checkNames(given);
        }

        /** issue 32: a proposal may name exactly the reports of the list, as nobody is done with one here. */
        private void checkNames(List<WaitingReport> given) {
            var listed = given.stream().map(WaitingReport::id).collect(Collectors.toSet());
            everListed.addAll(listed);
            for (var report : everListed) {
                assertEquals(listed.contains(report), mayBeNamed(report), "a proposal from " + report);
                count(listed.contains(report) ? "a report that may be named" : "a report that may not be named");
            }
        }

        /** Without storing one: the limit is asked last. */
        private boolean mayBeNamed(EntryId report) {
            var refused = assertThrows(RuntimeException.class, () -> source.apple.proposeRule(
                    DeskFixture.content("from a record", DeskFixture.IN_APPLE), List.of(), (_, _) -> {
                        throw new IllegalStateException("the limit");
                    }, Optional.of(report)));
            return !(refused instanceof Refused);
        }

        /** Every string of a report: what the owner refused is nowhere, and nothing else is missing. */
        private void checkWords(WaitingReport report) {
            var record = report.record();
            int number = record.number();
            var key = configured.stream().filter(one -> one.name().equals(record.source())).findFirst().orElseThrow();
            var memory = memoriesOfAll.get(key).get(number);
            var ofOwner = sources.get(configured.indexOf(key)).reports().stream()
                    .filter(r -> r.id().equals(report.id())).findFirst().orElseThrow();
            assertEquals(Optional.of(shown(memory).title()), ofOwner.record().title(), "the owner's title");
            assertEquals(Optional.of(shown(memory).text()), ofOwner.record().text(), "the owner's text");
            for (var why : record.decisions().stream().flatMap(decision -> decision.unclear().stream()).toList()) {
                assertTrue(!why.number().equals(OptionalInt.of(number)) || why.sentence().isPresent(), "own number");
                if (why.number().isPresent() && why.number().getAsInt() != number) {
                    boolean isLeftOut = isRefused(key, why.number().getAsInt());
                    assertEquals(isLeftOut, why.sentence().isEmpty(), "a sentence of another record");
                    count(isLeftOut ? "a sentence of a refused record is left out" : "a sentence of another record");
                }
            }
            if (!isRefused(key, number)) {
                boolean ofRefused = ofOwner.record().decisions().stream().flatMap(d -> d.unclear().stream())
                        .anyMatch(why -> why.number().isPresent() && isRefused(key, why.number().getAsInt()));
                assertEquals(ofOwner.record().text(), record.text(), "the whole text");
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
                                ? Optional.of(Doc.says(doc.words.get(point - 1))) : Optional.empty(),
                        decision.words(), "words of " + point);
            }
            // In the whole report as a string, so that no part of it is forgotten.
            assertEquals(List.of(), MARK.matcher(report.toString()).results().map(MatchResult::group)
                    .filter(mark -> !isWhole || !mark.equals(doc.mark())).toList(), "from another text");
        }
    }
}
