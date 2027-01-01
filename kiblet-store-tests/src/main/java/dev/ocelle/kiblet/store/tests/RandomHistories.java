// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnProposal;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.ProposalState;
import dev.ocelle.kiblet.core.Proposed;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.Work;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Effect;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Store;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Random histories through the core, on the store of an adapter. To test an adapter, extend this class and say how
 * to open a store.
 *
 * <p>After each step the reply, what the owner reads and what every project reads are compared with a small model
 * of the rules. Then each history runs again without the steps of other projects: one project, the compared one,
 * must get the same answers and refusals, also the same list of what may look alike.
 *
 * <p>A failure prints the seed of its history. {@code -Pseed=<number>} (the system property {@code seed}) repeats
 * that one history.
 */
public abstract class RandomHistories {

    private static final int CHANGES = 20;
    /** Far more than a history needs; only a generator that is stuck comes here. */
    private static final int MOST_STEPS = 1_000;

    private static final int MOST_THREADS = 4;

    private static final long FIXED_SEED = 1;
    private static final int FIXED_HISTORIES = 150;

    /** Refusals about records of sources and about exceptions. No history of rules can reach them. */
    private static final Set<String> NOT_BY_RULES = Set.of("refused UnknownReport", "refused UnknownSource",
            "refused UnknownQuestion", "refused RecordChanged", "refused QuestionAnswered",
            "refused UnknownExceptionRequest", "refused ExceptionAnswered", "refused ExceptionEnded",
            "refused ExceptionNotApproved", "refused TooManyWaiting");
    /** Their texts would make every history slow. The tests of the core have them. */
    private static final Set<String> TOO_BIG = Set.of("refused ProposalTooLong", "refused TooMuchNotApproved",
            "refused TooManyVersions");

    /** What a project meets that names its own rule, without a yes so far, after the project was changed. */
    private static final String STARTED_AFRESH = "own rule unknown since the project is public";
    private static final String STAYED_PUBLIC = "own rule known after a change in public";
    private static final String PRIVATE_AGAIN = "own rule known again after a time in public";

    /** A rule that the project gets and that its work leaves out. */
    private static final String LEFT_OUT = "rule left out for the work";

    /** A project proposes again what has a yes that it is not told of. */
    private static final String HIDDEN_YES = "repeat in public of what has a hidden yes";

    /**
     * Works whose files match a path of the generator only where the two are equal, or where the path has a space.
     * No file below {@code docs} is among them, because a pattern of the generator matches those.
     */
    private static final List<Work> WORKS = List.of(
            new Work(List.of("java"), List.of("src")),
            new Work(List.of("docs"), List.of("lib/x.c")),
            new Work(List.of("tests", "java"), List.of()),
            new Work(List.of(), List.of("lib/x.c", "src")),
            new Work(List.of("java", "no-such-kind"), List.of("lib/x.c")),
            new Work(List.of("tests"), List.of("src", "a*")));

    /** What a proposal of a project was answered with; the last two in a project that is public. */
    private static final String LISTED = "something may look alike";
    private static final String LISTED_TWO = "two rules may look alike";
    private static final String LISTED_BESIDE_A_HIDDEN_YES = "something may look alike beside a hidden yes";
    private static final String LISTED_AFTER_A_PERMISSION = "something may look alike after a permission ended";

    private static final Identity READER = new Identity("Reader", Identity.Kind.PERSON);
    private static final ProjectId NOWHERE = new ProjectId("nowhere");
    private static final List<ProjectId> PROJECTS =
            List.of(new ProjectId("apple"), new ProjectId("banana"), new ProjectId("cherry"));

    /** The parts of a content, each of which alone makes a new version. */
    private static final Map<String, Function<Content, Object>> FIELDS = Map.of(
            "text", Content::text, "reason", Content::reason, "priority", Content::priority,
            "reach", Content::reach, "kinds", Content::kinds, "paths", Content::paths, "links", Content::links);

    /**
     * A new, empty place, as in {@link StoreContract#newPlace()}. Only its first store is used.
     *
     * <p>Several threads call this at the same time and use their places side by side, so two places must not share
     * anything. One thread closes the store of its last place before it asks for the next.
     */
    protected abstract Supplier<Store> newPlace();

    /** How many histories run with a fresh seed: 200, unless a subclass asks for more, as for a long weekly run. */
    protected int histories() {
        return 200;
    }

    /**
     * Called after each step that changed something, with the whole history so far, and once more at the end. An
     * adapter can check here what only it promises, such as the exact order of a search.
     */
    protected void afterStep(List<Entry> history, boolean isLast) {
        // Nothing more than the port promises.
    }

    @Test
    void historiesWithFreshSeedsAgreeWithTheModel() {
        var given = System.getProperty("seed");
        if (given != null) {
            run(Long.parseLong(given), new ConcurrentSkipListMap<>());
            return;
        }
        var done = runAll(ThreadLocalRandom.current().longs(histories()).toArray(), new ConcurrentSkipListMap<>());
        System.out.println(done + " random histories of at least " + CHANGES + " changes");
        assertEquals(histories(), done, "the number of histories");
    }

    @Test
    void historiesWithAFixedSeedReachEverything() {
        var counts = new ConcurrentSkipListMap<String, Integer>();
        runAll(new SplittableRandom(FIXED_SEED).longs(FIXED_HISTORIES).toArray(), counts);
        System.out.println(counts);

        var missing = Stream.of(
                        named("act ", Act.class.getPermittedSubclasses()),
                        named("refused ", Reason.class.getPermittedSubclasses()),
                        Stream.of(State.values()).map(state -> "state " + state),
                        FIELDS.keySet().stream().map(field -> "only " + field),
                        Stream.of(ProposalState.values()).map(state -> "repeat " + state),
                        Stream.of(STARTED_AFRESH, STAYED_PUBLIC, PRIVATE_AGAIN, LEFT_OUT, HIDDEN_YES),
                        Stream.of(LISTED, LISTED_TWO, LISTED_BESIDE_A_HIDDEN_YES, LISTED_AFTER_A_PERMISSION),
                        ApprovalSteps.EVERYTHING.stream())
                .flatMap(names -> names)
                .filter(name -> !NOT_BY_RULES.contains(name) && !TOO_BIG.contains(name))
                .filter(name -> !counts.containsKey(name)).toList();
        assertEquals(List.of(), missing, "never happened");
    }

    private static Stream<String> named(String prefix, Class<?>[] types) {
        return Stream.of(types).filter(Class::isRecord).map(type -> prefix + type.getSimpleName());
    }

    /** One step. Its place in the generated list stays its number, also where other steps are left out. */
    private record Numbered(int number, Step step, boolean ofOthers) {}

    private record History(long seed, ProjectId compared, List<Numbered> steps) {}

    /** What the compared project learned at one step; the reply is null if the step was not its own. */
    private record Seen(Object reply, Object rules, Object proposals) {}

    /** What it learned at each step, and what {@link #proposeAtTheEnd} gave. */
    private record Learned(List<Seen> seen, List<Object> atTheEnd) {}

    /** Runs the histories on several threads and returns how many ended well. The first failure ends the run. */
    private int runAll(long[] seeds, ConcurrentMap<String, Integer> counts) {
        var threads = Math.min(MOST_THREADS, Runtime.getRuntime().availableProcessors());
        var next = new AtomicInteger();
        var done = new AtomicInteger();
        var first = new AtomicReference<AssertionError>();
        // Closing the pool waits for all threads.
        try (var pool = Executors.newFixedThreadPool(threads)) {
            for (var thread = 0; thread < threads; thread++) {
                pool.execute(() -> {
                    for (var i = next.getAndIncrement(); i < seeds.length && first.get() == null;
                            i = next.getAndIncrement()) {
                        try {
                            run(seeds[i], counts);
                            done.incrementAndGet();
                        } catch (AssertionError failure) {
                            first.compareAndSet(null, failure);
                        }
                    }
                });
            }
        }
        if (first.get() != null) {
            throw first.get();
        }
        return done.get();
    }

    /** Runs one history. A failure of any kind names the seed. */
    final void run(long seed, ConcurrentMap<String, Integer> counts) {
        try {
            var history = new Generator(seed).generate();
            var seen = compareWithModel(history, counts);
            compareWithoutOthers(history, seen);
        } catch (RuntimeException | Error failure) {
            throw new AssertionError("a random history failed; repeat it with -Pseed=" + seed + "\n"
                    + failure.getMessage(), failure);
        }
    }

    private Learned compareWithModel(History history, ConcurrentMap<String, Integer> counts) {
        var model = new Model();
        var numbers = new Numbers(history.seed());
        var modelNumbers = new Numbers(history.seed());
        var seen = new ArrayList<Seen>();
        List<Object> atTheEnd;
        try (var store = newPlace().get()) {
            var kiblet = new Kiblet(store, numbers, numbers);
            var owner = kiblet.forOwner(READER);
            var approvals = new ApprovalSteps(kiblet, READER, counts);
            eachStep(history, "", numbered -> {
                numbers.startStep(numbered.number());
                modelNumbers.startStep(numbered.number());
                var before = model.rules();
                approvals.before(numbered.step(), before);
                var expected = model.play(numbered.step(), modelNumbers, modelNumbers);
                count(counts, numbered.step(), expected, before, model);

                var reply = reply(() -> numbered.step().perform(kiblet));
                assertEquals(expected, withoutList(reply), "the reply");
                countList(counts, numbered.step(), reply, before, model);
                assertEquals(model.projects(), owner.projects(), "the projects");
                assertEquals(model.rules(), owner.rules(), "the rules of the owner");
                assertEquals(model.history(), owner.history(), "the history");
                // After a refusal the two comparisons above have shown that nothing changed. This saves time.
                if (!(expected instanceof Reason)) {
                    assertEquals(model.rulesInForce(), owner.rulesInForce(), "the rules in force");
                    assertEquals(model.waitingProposals(), owner.waitingProposals(), "the waiting proposals");
                    approvals.after(numbered.step(), reply, before, model.rules());
                    assertParts(store, model, false);
                    afterStep(model.history(), false);
                }
                if (numbered.equals(history.steps().getLast())) {
                    assertParts(store, model, true);
                    afterStep(model.history(), true);
                }
                assertEquals(model.rulesFor(NOWHERE), rules(kiblet, NOWHERE), "the rules of " + NOWHERE);
                assertEquals(model.proposalsOf(NOWHERE), proposals(kiblet, NOWHERE), "the proposals of " + NOWHERE);
                for (var project : PROJECTS) {
                    var rules = rules(kiblet, project);
                    assertEquals(model.rulesFor(project), rules, "the rules of " + project);
                    assertRulesForWork(kiblet, project, rules, numbered.number(), counts);
                    var proposals = proposals(kiblet, project);
                    assertEquals(model.proposalsOf(project), proposals, "the proposals of " + project);
                    if (project.equals(history.compared())) {
                        seen.add(new Seen(ownReply(history, numbered, reply), rules, proposals));
                    }
                }
            });
            atTheEnd = proposeAtTheEnd(history, kiblet, numbers, true);
        }
        return new Learned(seen, atTheEnd);
    }

    /** What may look alike is up to the store, so the model does not say it. */
    private static Object withoutList(Object reply) {
        return reply instanceof Proposed proposed ? proposed.own() : reply;
    }

    /**
     * issue 28, criteria 4 and 5: a public project proposes two rules and then one that shares words with them and with
     * a rule of another project. The answers are the same with and without what is hidden from it: a yes to its first
     * rule, the search words of the other project, and many rules that wait. At last it proposes its first rule once
     * more in nearly the same words, which must be told.
     */
    private static List<Object> proposeAtTheEnd(History history, Kiblet kiblet, Numbers numbers, boolean withHidden) {
        var owner = kiblet.forOwner(READER);
        var project = history.compared();
        if (owner.projects().stream().noneMatch(one -> one.id().equals(project) && one.isPublic())) {
            return List.of();
        }
        var next = history.steps().size();
        numbers.startStep(next++);
        var other = new ProjectId("made-at-the-end");
        owner.makeProject(other, "Made at the end", Set.of());
        var others = kiblet.forProject(other, READER).proposeRule(fresh("Dry the peren and the bramen.",
                new Reach.AllProjects()), withHidden ? List.of("kersen", "pruimen", "vijgen") : List.of(),
                Step.NO_LIMIT).own().version();
        owner.yes(others);
        owner.allowInPublic(others);

        var desk = kiblet.forProject(project, READER);
        var answers = new ArrayList<Object>();
        for (var text : List.of("Wash the kersen and the pruimen.", "Peel the dadels and the vijgen.",
                "Eat kersen, pruimen, dadels, vijgen, peren, bramen, bessen and meloenen.",
                "Wash the kersen and the pruimen first.")) {
            numbers.startStep(next++);
            answers.add(desk.proposeRule(fresh(text, new Reach.OneProject(project)), List.of(), Step.NO_LIMIT));
            if (withHidden && answers.size() == 2) {
                numbers.startStep(next);
                owner.yes(((Proposed) answers.getFirst()).own().version());
                Collections.nCopies(12, "Eat dadels, vijgen, kersen, pruimen, peren, bramen, bessen and meloenen.")
                        .forEach(hidden -> owner.proposeRule(fresh(hidden, new Reach.AllProjects())));
                Collections.nCopies(12, "Peel dadels and vijgen.")
                        .forEach(hidden -> owner.proposeRule(fresh(hidden, new Reach.AllProjects())));
            }
            next++;
        }
        if (!withHidden) {
            var first = ((Proposed) answers.getFirst()).own().rule();
            assertTrue(((Proposed) answers.getLast()).alike().stream().anyMatch(own -> own.rule().equals(first)),
                    "the first rule looks alike at the end");
        }
        return answers;
    }

    private static Content fresh(String text, Reach reach) {
        return new Content(text, "Fresh.", Priority.P0, reach, Set.of(), Set.of(), List.of());
    }

    /**
     * Compares what the store gives of some versions with {@link Parts}. By an identifier it asks only for what the
     * newest entry changed and for what does not exist, and at the end for everything.
     */
    private static void assertParts(Store store, Model model, boolean everything) {
        var parts = new Parts(model.rules(), model.history());
        var changed = Stream.concat(Stream.of(Parts.NO_VERSION),
                model.history().getLast().act().effects().stream().map(Effect::version)).collect(toSet());
        var rules = Stream.concat(Stream.of(Parts.NO_RULE), model.rules().stream()
                .filter(rule -> rule.versions().stream().anyMatch(version -> changed.contains(version.id())))
                .map(Rule::id)).collect(toSet());
        store.ask(new Owner(READER), view -> {
            if (everything) {
                parts.assertOwner(view);
            } else {
                parts.assertOwner(view, rules, changed);
            }
            return null;
        });
        for (var project : Stream.concat(PROJECTS.stream(), Stream.of(NOWHERE)).toList()) {
            store.ask(project, view -> {
                if (everything) {
                    parts.assertProject(project, view);
                } else {
                    parts.assertProject(project, view, rules, changed);
                }
                return null;
            });
        }
    }

    /** The compared project may not notice that the steps of others are missing. */
    private void compareWithoutOthers(History history, Learned withOthers) {
        var numbers = new Numbers(history.seed());
        try (var store = newPlace().get()) {
            var kiblet = new Kiblet(store, numbers, numbers);
            var rules = new AtomicReference<>(rules(kiblet, history.compared()));
            var proposals = new AtomicReference<>(proposals(kiblet, history.compared()));
            eachStep(history, "without the steps of others, ", numbered -> {
                Object reply = null;
                if (!numbered.ofOthers()) {
                    numbers.startStep(numbered.number());
                    reply = reply(() -> numbered.step().perform(kiblet));
                    rules.set(rules(kiblet, history.compared()));
                    proposals.set(proposals(kiblet, history.compared()));
                }
                assertEquals(new Seen(ownReply(history, numbered, reply), rules.get(), proposals.get()),
                        withOthers.seen().get(numbered.number()), "what " + history.compared() + " learns");
            });
            assertEquals(proposeAtTheEnd(history, kiblet, numbers, false), withOthers.atTheEnd(),
                    "what " + history.compared() + " learns at the end");
        }
    }

    private static void eachStep(History history, String how, Consumer<Numbered> action) {
        for (var numbered : history.steps()) {
            try {
                action.accept(numbered);
            } catch (RuntimeException | Error failure) {
                throw new AssertionError(how + "step " + numbered.number() + " of " + history.steps().size() + ": "
                        + numbered.step() + "\n" + failure.getMessage(), failure);
            }
        }
    }

    private static Object ownReply(History history, Numbered numbered, Object reply) {
        return askerOf(numbered.step()).equals(Optional.of(history.compared())) ? reply : null;
    }

    private static Object rules(Kiblet kiblet, ProjectId project) {
        return reply(() -> kiblet.forProject(project, READER).rules());
    }

    private static Object proposals(Kiblet kiblet, ProjectId project) {
        return reply(() -> {
            var list = kiblet.forProject(project, READER).proposals();
            assertFalse(list.someLeftOut(), "no history is long enough to leave some out");
            return list.newest();
        });
    }

    private static boolean isRepeat(Object reply) {
        return reply instanceof OwnProposal own && !own.stored();
    }

    /** {@code rules} is what {@link #rules} gave for the project: its rules, or why it is refused. */
    private static void assertRulesForWork(Kiblet kiblet, ProjectId id, Object rules, int step,
            ConcurrentMap<String, Integer> counts) {
        if (!(rules instanceof List<?> list)) {
            return;
        }
        var desk = kiblet.forProject(id, READER);
        var all = list.stream().map(GivenRule.class::cast).toList();
        assertEquals(all, desk.rulesFor(new Work(List.of(), List.of())).rules(), "nothing named, " + id);

        var work = WORKS.get(step % WORKS.size());
        var known = desk.project().kinds().stream().map(WorkKind::value).collect(toSet());
        var expected = all.stream().filter(rule -> applies(rule.content(), known, work)).toList();
        assertEquals(expected, desk.rulesFor(work).rules(), work + " for " + id);
        if (expected.size() < all.size()) {
            counts.merge(LEFT_OUT, 1, Integer::sum);
        }
    }

    /** Section 2 of the contract, read a second time, for {@link #WORKS} and the paths of the generator. */
    private static boolean applies(Content content, Set<String> known, Work work) {
        var kinds = content.kinds().stream().map(WorkKind::value).toList();
        var namedKinds = known.containsAll(work.kinds()) ? work.kinds() : List.<String>of();
        var namedFiles = work.files().stream().anyMatch(file -> file.contains("*")) ? List.<String>of()
                : work.files();
        if (kinds.isEmpty() && content.paths().isEmpty()) {
            return true;
        }
        var byKind = !kinds.isEmpty() && (namedKinds.isEmpty() || !known.containsAll(kinds)
                || !Collections.disjoint(kinds, namedKinds));
        var byFile = !content.paths().isEmpty()
                && (namedFiles.isEmpty() || !Collections.disjoint(content.paths(), namedFiles)
                        // It can be several patterns, so it matches every file.
                        || content.paths().stream().anyMatch(path -> path.contains(" ")));
        return byKind || byFile;
    }

    private static Object reply(Supplier<Object> call) {
        try {
            return call.get();
        } catch (Refused refused) {
            return refused.reason();
        }
    }

    private static Optional<ProjectId> askerOf(Step step) {
        return switch (step) {
            case Step.ProposeRule propose -> propose.asker();
            case Step.ProposeVersion propose -> propose.asker();
            default -> Optional.empty();
        };
    }

    private static void count(ConcurrentMap<String, Integer> counts, Step step, Object reply, List<Rule> before,
            Model after) {
        if (step instanceof Step.ProposeVersion(_, var asker, var rule, _, _) && asker.isPresent()) {
            var changes = changesSinceItProposed(asker.get(), rule, before, after);
            if (reply.equals(new Reason.UnknownRule(rule)) && !changes.isEmpty()) {
                counts.merge(STARTED_AFRESH, 1, Integer::sum);
            } else if (reply instanceof OwnProposal own && own.stored()
                    && changes.stream().anyMatch(Project::isPublic)) {
                counts.merge(changes.getLast().isPublic() ? STAYED_PUBLIC : PRIVATE_AGAIN, 1, Integer::sum);
            }
        }
        if (reply instanceof Reason) {
            counts.merge("refused " + reply.getClass().getSimpleName(), 1, Integer::sum);
            return;
        }
        if (reply instanceof OwnProposal own && !own.stored()) {
            countRepeat(counts, own, before);
            return;
        }
        counts.merge("act " + after.history().getLast().act().getClass().getSimpleName(), 1, Integer::sum);
        after.rules().stream().flatMap(rule -> rule.versions().stream())
                .forEach(version -> counts.merge("state " + version.state(), 1, Integer::sum));
        if (step instanceof Step.ProposeVersion propose) {
            before.stream().filter(rule -> rule.id().equals(propose.rule()))
                    .flatMap(rule -> rule.versions().stream()).filter(inState(State.IN_FORCE))
                    .map(version -> changedFields(version.content(), propose.content()))
                    .filter(changed -> changed.size() == 1)
                    .forEach(changed -> counts.merge("only " + changed.getFirst(), 1, Integer::sum));
        }
    }

    private static void countList(ConcurrentMap<String, Integer> counts, Step step, Object reply, List<Rule> before,
            Model model) {
        if (!(reply instanceof Proposed proposed) || proposed.alike().isEmpty()) {
            return;
        }
        counts.merge(LISTED, 1, Integer::sum);
        if (proposed.alike().size() > 1) {
            counts.merge(LISTED_TWO, 1, Integer::sum);
        }
        var asker = askerOf(step).orElseThrow();
        if (model.projects().stream().anyMatch(project -> project.id().equals(asker) && project.isPublic())) {
            var approved = before.stream().flatMap(rule -> rule.versions().stream())
                    .filter(version -> version.answer().filter(Answer::yes).isPresent())
                    .filter(version -> !(version.content().reach() instanceof Reach.OneProject(var project))
                            || project.equals(asker)).toList();
            if (approved.stream().anyMatch(version -> version.publicPermission().isEmpty())) {
                counts.merge(LISTED_BESIDE_A_HIDDEN_YES, 1, Integer::sum);
            }
            if (approved.stream().anyMatch(version -> version.publicPermission().isPresent()
                    && version.state() != State.IN_FORCE)) {
                counts.merge(LISTED_AFTER_A_PERMISSION, 1, Integer::sum);
            }
        }
    }

    private static void countRepeat(ConcurrentMap<String, Integer> counts, OwnProposal own, List<Rule> rules) {
        counts.merge("repeat " + own.state(), 1, Integer::sum);
        var hasAYes = rules.stream().flatMap(rule -> rule.versions().stream())
                .filter(version -> version.id().equals(own.version()))
                .anyMatch(version -> version.answer().filter(Answer::yes).isPresent());
        if (own.state() == ProposalState.WAITING && hasAYes) {
            counts.merge(HIDDEN_YES, 1, Integer::sum);
        }
    }

    /** What the project was changed to since it proposed this rule; nothing if it did not, or if there was a yes. */
    private static List<Project> changesSinceItProposed(ProjectId id, RuleId rule, List<Rule> rules, Model model) {
        if (rules.stream().noneMatch(known -> known.id().equals(rule) && isItsWithoutAYes(known, Optional.of(id)))) {
            return List.of();
        }
        return model.history().stream().map(Entry::act)
                .dropWhile(act -> !(act instanceof Act.Proposed proposed && proposed.rule().equals(rule)))
                .filter(Act.ProjectChanged.class::isInstance).map(act -> ((Act.ProjectChanged) act).project())
                .filter(project -> project.id().equals(id)).toList();
    }

    private static boolean isItsWithoutAYes(Rule rule, Optional<ProjectId> project) {
        return rule.versions().getFirst().proposedFor().equals(project)
                && rule.versions().stream().allMatch(version -> version.answer().filter(Answer::yes).isEmpty());
    }

    private static List<String> changedFields(Content one, Content other) {
        return FIELDS.entrySet().stream()
                .filter(field -> !field.getValue().apply(one).equals(field.getValue().apply(other)))
                .map(Map.Entry::getKey).toList();
    }

    private static Predicate<Version> inState(State state) {
        return version -> version.state() == state;
    }

    /** Times and identifiers that depend only on the seed, the number of the step and a counter within the step. */
    private static final class Numbers implements InstantSource, Supplier<UUID> {

        private final long seed;
        private int step;
        private int counter;

        Numbers(long seed) {
            this.seed = seed;
        }

        void startStep(int number) {
            step = number;
            counter = 0;
        }

        @Override
        public UUID get() {
            counter++;
            return UUID.nameUUIDFromBytes((seed + " " + step + " " + counter).getBytes(StandardCharsets.UTF_8));
        }

        /** One minute for each step, but every fifth clock is wrong by an hour. Finer than a millisecond. */
        @Override
        public Instant instant() {
            var time = Instant.parse("2026-01-02T03:00:00.123456789Z").plusSeconds(60L * step);
            return Math.floorMod(seed + step, 5) == 0 ? time.minusSeconds(3_600) : time;
        }
    }

    /**
     * Makes the steps, with a model that says which rules there are. It draws mostly what is likely to be accepted,
     * and sometimes something wrong, hidden or made up.
     */
    private static final class Generator {

        private static final List<Identity> PERSONS = List.of(
                new Identity("Alice", Identity.Kind.PERSON), new Identity("Boris", Identity.Kind.PERSON));
        private static final Identity ROBOT = new Identity("robot", Identity.Kind.AGENT);
        private static final Reach EVERYWHERE = new Reach.AllProjects();
        private static final List<String> TEXTS = List.of("Use tabs.", "Use spaces.", "Write a test first.",
                " Two lines:\r\n\t\uD83D\uDC69\u200D\uD83D\uDCBB ", "Ask before you delete.");
        private static final List<WorkKind> KINDS =
                List.of(new WorkKind("java"), new WorkKind("docs"), new WorkKind("tests"));
        private static final List<String> PATHS = List.of("src", "docs/a guide.md", "docs/**/*.md");
        /** Some are also in a text, in part or with another ending. */
        private static final List<String> SEARCH_WORDS = List.of("kaas", " Kazen en melk", "boter", "C++", "éclair",
                "ключ", "漢字", "tab", "deleting tests");
        private static final String INVISIBLE = "looks\u200B empty";

        private final long seed;
        private final SplittableRandom random;
        private final Numbers numbers;
        private final Model model = new Model();
        private final ProjectId compared;
        private final Deque<Supplier<Step>> planned = new ArrayDeque<>();
        /** The rules that only steps of others have made. The compared project never gets one of them. */
        private final Set<RuleId> rulesOfOthers = new HashSet<>();

        Generator(long seed) {
            this.seed = seed;
            random = new SplittableRandom(seed);
            numbers = new Numbers(seed);
            compared = one(PROJECTS);
        }

        History generate() {
            var steps = new ArrayList<Numbered>();
            var changes = 0;
            while (changes < CHANGES) {
                assertTrue(steps.size() < MOST_STEPS, "too few of the steps change something");
                var step = next();
                var ofOthers = isOfOthers(step);
                if (ofOthers && tiesOthersToCompared(step)) {
                    continue;
                }
                numbers.startStep(steps.size());
                steps.add(new Numbered(steps.size(), step, ofOthers));
                var reply = model.play(step, numbers, numbers);
                if (!(reply instanceof Reason) && !isRepeat(reply)) {
                    changes++;
                    if (ofOthers) {
                        addRuleOfOthers(reply);
                    }
                }
            }
            return new History(seed, compared, steps);
        }

        private void addRuleOfOthers(Object reply) {
            if (reply instanceof Proposal proposal) {
                rulesOfOthers.add(proposal.rule());
            } else if (reply instanceof OwnProposal own) {
                rulesOfOthers.add(own.rule());
            }
        }

        /** Made for another project, or by the owner about another project, its rules or their versions. */
        private boolean isOfOthers(Step step) {
            return switch (step) {
                case Step.MakeProject make -> !make.id().equals(compared);
                case Step.ChangeProject change -> !change.id().equals(compared);
                case Step.SetPublic set -> !set.id().equals(compared);
                case Step.ProposeRule propose -> propose.asker().isPresent()
                        ? !propose.asker().get().equals(compared)
                        : namesOthers(propose.content());
                case Step.ProposeVersion propose -> propose.asker().isPresent()
                        ? !propose.asker().get().equals(compared)
                        : rulesOfOthers.contains(propose.rule()) || namesOthers(propose.content());
                case Step.AnswerVersion answer -> isOfOthers(answer.version());
                case Step.Withdraw withdraw -> isOfOthers(withdraw.version());
                case Step.AllowInPublic allow -> isOfOthers(allow.version());
                case Step.AnswerShown answer -> isOfOthers(answer.version());
                // Without the others, a version of theirs is unknown, and the rest is still rejected.
                case Step.NoToMany many -> many.versions().stream().allMatch(this::isOfOthers);
                case Step.WriteAndApprove write -> isOfOthers(write.id()) || isOfOthers(proposal(write));
            };
        }

        private boolean isOfOthers(VersionId version) {
            return model.rules().stream().filter(rule -> rulesOfOthers.contains(rule.id()))
                    .anyMatch(rule -> rule.versions().stream().anyMatch(other -> other.id().equals(version)));
        }

        private boolean namesOthers(Content content) {
            return isForAnother(content.reach()) || content.links().stream().anyMatch(link -> switch (link) {
                case Link.ComesFrom _ -> false;
                case Link.Contradicts contradicts -> rulesOfOthers.contains(contradicts.rule());
                case Link.Replaces replaces -> isOfOthers(replaces.version());
            });
        }

        private boolean isForAnother(Reach reach) {
            return reach instanceof Reach.OneProject one && !one.project().equals(compared);
        }

        /**
         * A step of others after which the compared project could get something different: a rule that it can get
         * is moved or linked to one of others, or one of others would apply to it too.
         */
        private boolean tiesOthersToCompared(Step step) {
            return switch (step) {
                case Step.ProposeRule propose ->
                        propose.asker().isEmpty() && !isForAnother(propose.content().reach());
                case Step.ProposeVersion propose -> propose.asker().isEmpty()
                        && (!rulesOfOthers.contains(propose.rule()) || !isForAnother(propose.content().reach()));
                case Step.AnswerVersion answer -> answer.yes() && versions(_ -> true).stream()
                        .anyMatch(version -> version.id().equals(answer.version())
                                && !isForAnother(version.content().reach()));
                case Step.AnswerShown answer ->
                        tiesOthersToCompared(new Step.AnswerVersion(answer.by(), answer.version(), true));
                case Step.WriteAndApprove write -> tiesOthersToCompared(proposal(write));
                default -> false;
            };
        }

        private Step next() {
            // Without projects nearly everything is refused, so they come early.
            var missing = PROJECTS.stream()
                    .filter(id -> model.projects().stream().noneMatch(project -> project.id().equals(id))).toList();
            if (!missing.isEmpty() && chance(70)) {
                return makeProject(one(missing));
            }
            if (planned.isEmpty() && chance(4)) {
                planToNameItsOwnRule(project());
            }
            var counting = model.rulesInForce();
            if (planned.isEmpty() && !counting.isEmpty() && chance(3)) {
                planned.addAll(chance(50) ? answerWhatWasReplaced(one(counting)) : repeatAHiddenYes(project()));
            }
            if (!planned.isEmpty()) {
                return planned.removeFirst().get();
            }
            if (!versions(_ -> true).isEmpty() && chance(25)) {
                return approval();
            }
            var kind = random.nextInt(100);
            if (kind < 2) {
                return makeProject(project());
            } else if (kind < 5) {
                return changeProject(project());
            } else if (kind < 7) {
                return setPublic(project());
            } else if (kind < 19 || versions(_ -> true).isEmpty()) {
                return proposeRule(asker());
            } else if (kind < 47) {
                return proposeVersion(asker());
            } else if (kind < 84) {
                // An outdated version has no answer, so each of the other refusals can come.
                return new Step.AnswerVersion(person(), version(inState(chance(85) ? State.WAITING : State.OUTDATED)),
                        chance(85));
            } else if (kind < 87) {
                return new Step.Withdraw(person(), version(inState(State.IN_FORCE)));
            }
            return new Step.AllowInPublic(person(), version(inState(State.IN_FORCE)));
        }

        /** A project proposes a rule, is changed once or twice, and names the rule. By chance this is rare. */
        private void planToNameItsOwnRule(ProjectId id) {
            Supplier<Step> change = () -> chance(40) ? changeProject(id) : setPublic(id);
            planned.addAll(List.of(change, () -> proposeRule(Optional.of(id)), change));
            if (chance(50)) {
                planned.add(change);
            }
            planned.add(() -> proposeVersionOfItsOwn(Optional.of(id)));
        }

        /** Another rule replaces this one while a version of it waits, and that version gets an answer. */
        private List<Supplier<Step>> answerWhatWasReplaced(Rule old) {
            var inForce = old.versions().getFirst();
            var replaces = new Link.Replaces(inForce.id(), Optional.empty());
            var waiting = new AtomicReference<VersionId>();
            return List.of(
                    () -> new Step.ProposeVersion(person(), Optional.empty(), old.id(),
                            withOneChange(Optional.empty(), inForce.content()), List.of()),
                    () -> {
                        waiting.set(lastProposed().version());
                        return new Step.ProposeRule(person(), Optional.empty(), new Content(one(TEXTS), one(TEXTS),
                                Priority.P0, inForce.content().reach(), Set.of(), Set.of(), List.of(replaces)),
                                List.of());
                    },
                    () -> new Step.AnswerVersion(person(), lastProposed().version(), true),
                    () -> new Step.AnswerVersion(person(), waiting.get(), true));
        }

        /** A project that is public proposes a rule, a person says yes, and the project proposes the same again. */
        private List<Supplier<Step>> repeatAHiddenYes(ProjectId id) {
            return List.of(
                    () -> new Step.SetPublic(person(), id, true),
                    () -> proposeRule(Optional.of(id)),
                    () -> new Step.AnswerVersion(person(), lastProposed().version(), true),
                    () -> new Step.ProposeRule(ROBOT, Optional.of(id), lastProposed().content(),
                            searchWords(Optional.of(id))));
        }

        /** Only called when there is a rule. */
        private Act.Proposed lastProposed() {
            return model.history().stream().map(Entry::act).filter(Act.Proposed.class::isInstance)
                    .map(Act.Proposed.class::cast).toList().getLast();
        }

        private Step proposeVersionOfItsOwn(Optional<ProjectId> asker) {
            var own = model.rules().stream().filter(rule -> isItsWithoutAYes(rule, asker)).toList();
            return own.isEmpty() ? proposeRule(asker) : proposeVersion(asker, one(own));
        }

        private Step changeProject(ProjectId id) {
            return new Step.ChangeProject(person(), id, projectName(), kinds(70));
        }

        /** Mostly to what it is not, so that projects go public and back between their proposals. */
        private Step setPublic(ProjectId id) {
            var isPublic = model.projects().stream().anyMatch(project -> project.id().equals(id) && project.isPublic());
            return new Step.SetPublic(person(), id, isPublic != chance(85));
        }

        private Step makeProject(ProjectId id) {
            return new Step.MakeProject(person(), id, projectName(), kinds(70));
        }

        private Step proposeRule(Optional<ProjectId> asker) {
            return new Step.ProposeRule(proposer(asker), asker, sometimesWrong(contentOfARule(asker)),
                    searchWords(asker));
        }

        /** Up to three, and seldom one that is refused. */
        private List<String> searchWords(Optional<ProjectId> asker) {
            if (asker.isEmpty() || chance(40)) {
                return List.of();
            }
            return chance(2) ? List.of("kaas", " \n")
                    : Stream.generate(() -> one(SEARCH_WORDS)).limit(1L + random.nextInt(3)).toList();
        }

        /** Now and then what this project has proposed before, whatever became of it. */
        private Content contentOfARule(Optional<ProjectId> asker) {
            var before = asker.isPresent() && chance(25)
                    ? versions(version -> version.proposedFor().equals(asker)) : List.<Version>of();
            return before.isEmpty() ? content(asker) : one(before).content();
        }

        private Step proposeVersion(Optional<ProjectId> asker) {
            var known = known(asker);
            if (known.isEmpty()) {
                return proposeRule(asker);
            }
            return proposeVersion(asker, one(chance(80) ? known : model.rules()));
        }

        private Step proposeVersion(Optional<ProjectId> asker, Rule rule) {
            var content = contentKnown(asker, rule);
            if (chance(75)) {
                content = withOneChange(asker, content);
            } else if (chance(60)) {
                content = content(asker);
            }
            // Exactly what is stored, as a guess: the refusal may not confirm what is hidden.
            if (asker.isPresent() && chance(20)) {
                content = rule.versions().getLast().content();
            }
            return new Step.ProposeVersion(proposer(asker), asker, chance(97) ? rule.id() : new RuleId(madeUp()),
                    sometimesWrong(content), searchWords(asker));
        }

        /** What the asker would start from: what it gets, or what is stored, as a guess of something hidden. */
        private Content contentKnown(Optional<ProjectId> asker, Rule rule) {
            if (asker.isPresent() && chance(60)) {
                for (var given : given(asker.get())) {
                    if (given.rule().equals(rule.id())) {
                        return given.content();
                    }
                }
            }
            var inForce = rule.versions().stream().filter(inState(State.IN_FORCE)).findFirst();
            return (chance(60) ? inForce : Optional.<Version>empty()).orElse(rule.versions().getLast()).content();
        }

        private Content content(Optional<ProjectId> asker) {
            var reach = reach(asker);
            var links = new ArrayList<Link>();
            while (links.size() < 3 && chance(60)) {
                links.add(link(asker, reach));
            }
            return new Content(one(TEXTS), one(TEXTS), one(List.of(Priority.values())), reach, kinds(20), paths(),
                    withOneSource(links));
        }

        private Content withOneChange(Optional<ProjectId> asker, Content old) {
            var text = old.text();
            var reason = old.reason();
            var priority = old.priority();
            var reach = old.reach();
            var kinds = old.kinds();
            var paths = old.paths();
            var links = new ArrayList<>(old.links());
            switch (random.nextInt(8)) {
                case 0 -> text = one(TEXTS);
                case 1 -> reason = one(TEXTS);
                case 2 -> priority = priority == Priority.P0 ? Priority.P2 : Priority.P0;
                case 3, 7 -> reach = reach(asker);
                case 4 -> kinds = kinds(30);
                case 5 -> paths = paths();
                default -> {
                    if (links.isEmpty() || chance(60)) {
                        links.add(link(asker, reach));
                    } else {
                        links.remove(random.nextInt(links.size()));
                    }
                }
            }
            return new Content(text, reason, priority, reach, kinds, paths, withOneSource(links));
        }

        private static List<Link> withOneSource(List<Link> links) {
            var sources = links.stream().filter(Link.ComesFrom.class::isInstance).skip(1).collect(toSet());
            return links.stream().filter(link -> !sources.contains(link)).toList();
        }

        private Link link(Optional<ProjectId> asker, Reach reach) {
            // The owner links rules of one side, because a link between the sides is never made.
            var near = asker.isPresent() ? known(asker) : model.rules().stream()
                    .filter(rule -> rulesOfOthers.contains(rule.id()) == isForAnother(reach)).toList();
            var rules = chance(90) ? near : model.rules();
            var kind = random.nextInt(6);
            if (kind == 0) {
                return new Link.ComesFrom(one(TEXTS));
            }
            if (rules.isEmpty() || chance(4)) {
                return kind == 1 ? new Link.Contradicts(new RuleId(madeUp()))
                        : new Link.Replaces(new VersionId(madeUp()), Optional.empty());
            }
            // Replacing says something only where a version is in force.
            var counting = rules.stream()
                    .filter(other -> other.versions().stream().anyMatch(inState(State.IN_FORCE))).toList();
            var rule = one(counting.isEmpty() || chance(15) ? rules : counting);
            if (kind == 1) {
                return new Link.Contradicts(rule.id());
            }
            var inForce = rule.versions().stream().filter(inState(State.IN_FORCE)).toList();
            var version = one(inForce.isEmpty() || chance(15) ? rule.versions() : inForce);
            return new Link.Replaces(version.id(), kind == 2 ? Optional.of(one(TEXTS)) : Optional.empty());
        }

        private Reach reach(Optional<ProjectId> asker) {
            if (asker.isPresent() && chance(90)) {
                return chance(70) ? new Reach.OneProject(asker.get()) : EVERYWHERE;
            }
            return chance(40) ? EVERYWHERE : new Reach.OneProject(project());
        }

        /** A few contents that the rules for text refuse, some of them for two reasons. */
        private Content sometimesWrong(Content old) {
            if (chance(94)) {
                return old;
            }
            var text = old.text();
            var reason = old.reason();
            var paths = old.paths();
            var links = new ArrayList<>(old.links());
            switch (random.nextInt(8)) {
                case 0 -> text = INVISIBLE;
                case 1 -> reason = " \n";
                case 2 -> text = "x".repeat(10_001);
                case 3 -> paths = Set.of("docs//guide.md", "src");
                case 4 -> paths = IntStream.range(0, 51).mapToObj(number -> "src/" + number).collect(toSet());
                case 5 -> links.addAll(List.of(new Link.ComesFrom("one"), new Link.ComesFrom("two")));
                case 6 -> links.add(new Link.Replaces(new VersionId(madeUp()), Optional.of(INVISIBLE)));
                default -> links.addAll(Collections.nCopies(51, new Link.Contradicts(new RuleId(madeUp()))));
            }
            return new Content(text, reason, old.priority(), old.reach(), old.kinds(), paths, links);
        }

        /** The rules that an asker would name: those it gets or proposed first; for the owner, all. */
        private List<Rule> known(Optional<ProjectId> asker) {
            if (asker.isEmpty()) {
                return model.rules();
            }
            var given = given(asker.get()).stream().map(GivenRule::rule).collect(toSet());
            return model.rules().stream().filter(rule -> given.contains(rule.id())
                    || rule.versions().getFirst().proposedFor().equals(asker)).toList();
        }

        private List<GivenRule> given(ProjectId asker) {
            return model.rulesFor(asker) instanceof List<?> rules
                    ? rules.stream().map(GivenRule.class::cast).toList() : List.of();
        }

        private List<Version> versions(Predicate<Version> wanted) {
            return model.rules().stream().flatMap(rule -> rule.versions().stream()).filter(wanted).toList();
        }

        private VersionId version(Predicate<Version> likely) {
            var likelyOnes = versions(likely);
            var versions = likelyOnes.isEmpty() || chance(10) ? versions(_ -> true) : likelyOnes;
            return versions.isEmpty() || chance(3) ? new VersionId(madeUp()) : one(versions).id();
        }

        private Optional<ProjectId> asker() {
            return chance(45) ? Optional.empty() : Optional.of(project());
        }

        /** The compared project more often, since its answers count twice. */
        private ProjectId project() {
            if (chance(3)) {
                return NOWHERE;
            }
            return chance(40) ? compared : one(PROJECTS);
        }

        private Identity proposer(Optional<ProjectId> asker) {
            return asker.isPresent() && chance(60) ? ROBOT : person();
        }

        private Identity person() {
            if (chance(2)) {
                return ROBOT;
            }
            return chance(1) ? new Identity(INVISIBLE, Identity.Kind.PERSON) : one(PERSONS);
        }

        private String projectName() {
            return chance(5) ? INVISIBLE : one(TEXTS);
        }

        private Set<WorkKind> kinds(int percent) {
            return KINDS.stream().filter(kind -> chance(percent)).collect(toSet());
        }

        private Set<String> paths() {
            return PATHS.stream().filter(path -> chance(20)).collect(toSet());
        }

        private UUID madeUp() {
            return new UUID(random.nextLong(), random.nextLong());
        }

        private boolean chance(int percent) {
            return random.nextInt(100) < percent;
        }

        private <T> T one(List<T> values) {
            return values.get(random.nextInt(values.size()));
        }

        // The owner's answers in one step.

        private Step approval() {
            // The approval for public projects at once after a yes, so that a preview from before the yes counts.
            if (model.history().getLast().act() instanceof Act.Approved(var version, _, _) && chance(60)) {
                return new Step.AllowInPublic(person(), version);
            }
            if (publicProjects().isEmpty() && chance(50)) {
                return new Step.SetPublic(person(), project(), true);
            }
            var ended = versions(this::waitedWhenItsRuleEnded);
            if (!ended.isEmpty() && chance(50)) {
                return new Step.AnswerShown(person(), one(ended).id(), chance(50));
            }
            return switch (random.nextInt(5)) {
                case 0 -> new Step.NoToMany(person(), Stream.generate(() -> version(inState(State.WAITING)))
                        .limit(1 + random.nextInt(3)).toList());
                case 1, 2 -> new Step.AnswerShown(person(), version(inState(State.WAITING)
                        .and(version -> chance(20) || isForAPublicProject(version.content().reach()))), chance(80));
                default -> writeAndApprove();
            };
        }

        private Step writeAndApprove() {
            var rule = chance(50) ? Optional.<Rule>empty() : Optional.of(one(model.rules()));
            var known = publicProjects();
            var content = rule.isEmpty()
                    ? content(known.isEmpty() || chance(40) ? Optional.empty() : Optional.of(one(known)))
                    : withOneChange(Optional.empty(), contentKnown(Optional.empty(), rule.get()));
            var inForce = rule.flatMap(existing -> existing.versions().stream().filter(inState(State.IN_FORCE))
                    .findFirst()).map(Version::id);
            var seen = chance(90) ? inForce : Optional.of(version(_ -> true)).filter(_ -> chance(50));
            return new Step.WriteAndApprove(person(), chance(95) ? new VersionId(madeUp()) : version(_ -> true),
                    chance(97) ? rule.map(Rule::id) : Optional.of(new RuleId(madeUp())), seen,
                    sometimesWrong(content), chance(isForAPublicProject(content.reach()) ? 70 : 10));
        }

        /** Few versions are like this, and only they are refused because of what happened to their rule. */
        private boolean waitedWhenItsRuleEnded(Version version) {
            return version.state() == State.OUTDATED
                    && model.rules().stream().anyMatch(rule -> rule.versions().getLast().equals(version));
        }

        private List<ProjectId> publicProjects() {
            return model.projects().stream().filter(Project::isPublic).map(Project::id).toList();
        }

        private boolean isForAPublicProject(Reach reach) {
            return reach instanceof Reach.OneProject one && publicProjects().contains(one.project());
        }

        /** The same content as a proposal of the owner: it has the same ties to other rules. */
        private static Step proposal(Step.WriteAndApprove write) {
            return write.rule().isPresent()
                    ? new Step.ProposeVersion(write.by(), Optional.empty(), write.rule().get(), write.content(),
                            List.of())
                    : new Step.ProposeRule(write.by(), Optional.empty(), write.content(), List.of());
        }
    }
}
