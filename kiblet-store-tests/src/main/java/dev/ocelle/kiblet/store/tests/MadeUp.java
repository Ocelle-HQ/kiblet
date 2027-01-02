// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.Report;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.source.Standing;
import dev.ocelle.kiblet.core.source.StandingsText;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.Store;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Made-up rules, records and links of any size. The same seed gives the same data. Each rule has ten versions, of which
 * one is in force and, for every fifth rule, one waits. For every 500 rules, and at least once, one more has 200
 * versions, each with a yes and a record of its own, so there must be at least 251 records. Each record has
 * three entries: the first one before all rules, the others after them.
 */
public final class MadeUp {

    /** MILD has 30 projects, ten kinds of work and a link in half of the versions. The others differ in one thing. */
    public enum Form {
        MILD,
        /** One project, one kind of work, one source. */
        ONE_GROUP,
        /** Each version has 50 kinds and a link. */
        MANY_KINDS,
        /** Each version contradicts 20 rules. */
        MANY_CLASHES,
        /** Rules of 9,000 and records of 15,000 characters. */
        LONG,
        /** Texts of 40 characters, and ten more versions of each rule that were rejected. */
        SHORT,
        /** One record led to all rules. */
        ONE_RECORD,
        /** Each rule is for all projects and has 50 kinds that no other has. */
        DIFFERENT_KINDS,
        /** The first record led to the first rule, and each other rule replaces a part of the one before. No clashes. */
        CHAIN,
        /** The same, but each rule contradicts the one after it, and the last one the first. */
        CIRCLE
    }

    /** What is stored in one change. */
    public sealed interface Batch {

        void storeIn(Store store);
    }

    /** By the owner. */
    public record Acts(Instant at, List<Act> acts) implements Batch {
        @Override
        public void storeIn(Store store) {
            store.change(new Owner(OWNER), changes -> {
                acts.forEach(act -> changes.add(at, act));
                return null;
            });
        }
    }

    /** By a reading of the source. */
    public record Entries(Instant at, SourceKey source, List<Noticed> entries) implements Batch {
        @Override
        public void storeIn(Store store) {
            store.change(source, changes -> {
                entries.forEach(entry -> changes.noticed(at, entry));
                return null;
            });
        }
    }

    private static final Identity OWNER = new Identity("Olivia", Identity.Kind.PERSON);
    private static final Instant START = Instant.parse("2026-03-01T08:00:00Z");
    private static final int AT_ONCE = 200;
    private static final int ENTRIES = 3;
    private static final int VERSIONS = 10;
    private static final int VERSIONS_OF_LONG = 200;
    private static final int LONG_AT_ONCE = 50;
    private static final int KINDS_OF_ONE = 50;
    private static final int CONTRADICTIONS = 20;

    private final Form form;
    private final int rules;
    private final int records;
    private final long seed;
    private final List<Optional<ProjectId>> projects;

    public MadeUp(Form form, int rules, int records, long seed) {
        this.form = form;
        this.rules = rules;
        this.records = records;
        this.seed = seed;
        projects = Stream.concat(form == Form.ONE_GROUP ? Stream.of() : Stream.of(Optional.<ProjectId>empty()),
                IntStream.rangeClosed(1, form == Form.ONE_GROUP ? 1 : 30)
                        .mapToObj(number -> Optional.of(new ProjectId("project-" + number)))).toList();
    }

    /** One for each project and one for all projects, in the order of the settings. */
    public List<SourceKey> configured() {
        return projects.stream().map(project -> new SourceKey("records-" + project.map(ProjectId::value).orElse("all"),
                "https://example.org/made-up.git", "main", "docs/adr", project)).toList();
    }

    /** Hands out the batches one after the other, in the order in which they must be stored. */
    public void each(Consumer<Batch> each) {
        each.accept(new Acts(START, projects.stream().flatMap(Optional::stream)
                .<Act>map(project -> new Act.ProjectMade(new Project(project, project.value(), false, Set.of())))
                .toList()));
        read(0, each);
        for (var number = 1; number <= VERSIONS + more(); number++) {
            for (var from = 0; from < rules; from += AT_ONCE) {
                propose(from, Math.min(from + AT_ONCE, rules), number, number, each);
            }
        }
        for (var number = 1; number <= VERSIONS_OF_LONG; number += LONG_AT_ONCE) {
            propose(rules, rules + Math.max(1, rules / 500), number, number + LONG_AT_ONCE - 1, each);
        }
        for (var round = 1; round < ENTRIES; round++) {
            read(round, each);
        }
    }

    private int more() {
        return form == Form.SHORT ? 10 : 0;
    }

    // Records. The record with the index 0 is the first one of the first source, 1 that of the second, and so on.

    private void read(int round, Consumer<Batch> each) {
        var configured = configured();
        for (var source = 0; source < configured.size(); source++) {
            var of = source;
            var indexes = IntStream.range(0, records).filter(index -> index % configured.size() == of).boxed().toList();
            for (var from = 0; from < indexes.size(); from += AT_ONCE) {
                each.accept(new Entries(START.plusSeconds(round), configured.get(source),
                        indexes.subList(from, Math.min(from + AT_ONCE, indexes.size())).stream()
                                .map(index -> entry(index, round)).toList()));
            }
        }
    }

    private int number(int index) {
        return index / projects.size() + 1;
    }

    private Noticed entry(int index, int round) {
        var number = number(index);
        var text = """
                ---
                title: "ADR-%04d: Choice %d"
                doc_status: active
                kind: ADR
                ---
                ## Status

                Accepted.

                ## Decision

                1. Keep it.
                2. %s
                """.formatted(number, number, text("Choice " + number + " " + round, 15_000, 1_500));
        return new Noticed(new EntryId(id("entry", index, round)), number, "docs/adr/%04d-choice.md".formatted(number),
                "revision-" + round, text, standings(),
                round == 1 ? Optional.empty() : Optional.of(round == 0 ? ReportKind.NEW : ReportKind.CHANGED),
                Optional.empty());
    }

    /** As the core says them of the text of an entry. */
    private static String standings() {
        var standings = Stream.of(Point.WHOLE, Point.of(1), Point.of(2))
                .map(point -> new Standing(point, Standing.How.COUNTS, List.of(), point != Point.WHOLE)).toList();
        return new StandingsText(standings, new Report.Differs(false, false, List.of(), List.of(), List.of()),
                Optional.empty()).write();
    }

    private String text(String beginning, int ifLong, int normal) {
        var length = switch (form) {
            case LONG -> ifLong;
            case SHORT -> 40;
            default -> normal;
        };
        return beginning + ".".repeat(Math.max(0, length - beginning.length()));
    }

    private UUID id(String what, int first, int second) {
        var name = seed + " " + what + " " + first + " " + second;
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    // Rules. All first versions come first, then all second ones, and so on.

    private void propose(int firstRule, int endOfRules, int firstNumber, int lastNumber, Consumer<Batch> each) {
        each.accept(new Acts(START.plusSeconds(firstNumber), IntStream.rangeClosed(firstNumber, lastNumber).boxed()
                .flatMap(number -> IntStream.range(firstRule, endOfRules).boxed()
                        .flatMap(rule -> version(rule, number).stream())).toList()));
    }

    /**
     * The odd ones get a yes and each takes the place of the one before. The even ones get a no, but the sixth becomes
     * outdated by the seventh, and the tenth of every fifth rule waits. The additional ones come first and get a no.
     */
    private List<Act> version(int rule, int number) {
        var id = new VersionId(id("version", rule, number));
        var isLong = rule >= rules;
        var step = isLong ? number * 2 - 1 : number - more();
        var outdated = Optional.of(new VersionId(id("version", rule, number - 1))).filter(_ -> !isLong && step == 7);
        var proposed = new Act.Proposed(new RuleId(id("rule", rule, 0)), id, number, content(rule, number), outdated,
                List.of(), madeFrom(rule, number, isLong));
        if (step > 0 && step % 2 == 1) {
            var before = new VersionId(id("version", rule, number - (isLong ? 1 : 2)));
            return List.of(proposed, new Act.Approved(id, step == 1 ? Set.of() : Set.of(before), Set.of()));
        }
        return step == 6 || step == VERSIONS && rule % 5 == 0 ? List.of(proposed)
                : List.of(proposed, new Act.Rejected(id));
    }

    private SplittableRandom random(int rule, int number) {
        return new SplittableRandom(id("random", rule, number).getMostSignificantBits());
    }

    /** From the first fifth of the records; the long ones from others. */
    private List<Item> madeFrom(int rule, int number, boolean isLong) {
        if (isLong) {
            return List.of(record(records / 5 + (rule - rules) * VERSIONS_OF_LONG + number));
        }
        var random = random(rule, -number);
        return switch (form) {
            case ONE_RECORD -> List.of(record(0));
            case MANY_KINDS -> List.of(record(random.nextInt(records / 5)));
            case CHAIN, CIRCLE -> rule == 0 ? List.of(record(0)) : List.of();
            default -> random.nextBoolean() ? List.of(record(random.nextInt(records / 5))) : List.of();
        };
    }

    private Item record(int index) {
        return new Item(ItemKind.RECORD, ItemId.ofRecord(configured().get(index % projects.size()), number(index)));
    }

    private Content content(int rule, int number) {
        var random = random(rule, number);
        var project = form == Form.DIFFERENT_KINDS ? Optional.<ProjectId>empty() : projects.get(rule % projects.size());
        var links = Stream.concat(Stream.<Link>of(new Link.ComesFrom("Choice " + rule)),
                toOthers(rule, number, random)).toList();
        return new Content(text("Rule " + rule + " as of version " + number, 9_000, 400), "Because.", Priority.P0,
                project.<Reach>map(Reach.OneProject::new).orElseGet(Reach.AllProjects::new), kinds(rule, random),
                Set.of(), links);
    }

    /** The additional rules are not in the chain or the circle. Every rule exists after the first versions. */
    private Stream<Link> toOthers(int rule, int number, SplittableRandom random) {
        return switch (form) {
            case CHAIN -> Stream.of(rule - 1).filter(_ -> rule > 0 && rule < rules).map(before -> new Link.Replaces(
                    new VersionId(id("version", before, 1)), Optional.of("The first sentence.")));
            case CIRCLE -> Stream.of((rule + 1) % rules).filter(_ -> number > 1 && rule < rules)
                    .map(this::contradicts);
            default -> {
                var most = form == Form.MANY_CLASHES ? Math.min(CONTRADICTIONS, rules) : random.nextInt(2);
                // One can contradict itself here. That is no clash.
                yield random.ints(0, rules).distinct().limit(number == 1 ? 0 : most).mapToObj(this::contradicts);
            }
        };
    }

    private Link contradicts(int rule) {
        return new Link.Contradicts(new RuleId(id("rule", rule, 0)));
    }

    private Set<WorkKind> kinds(int rule, SplittableRandom random) {
        return switch (form) {
            case ONE_GROUP -> Set.of(new WorkKind("kind-0"));
            case DIFFERENT_KINDS -> IntStream.range(0, KINDS_OF_ONE)
                    .mapToObj(number -> new WorkKind("kind-" + rule + "-" + number)).collect(Collectors.toSet());
            case MANY_KINDS -> someKinds(random, KINDS_OF_ONE, 2 * KINDS_OF_ONE);
            default -> someKinds(random, random.nextInt(4), 10);
        };
    }

    private static Set<WorkKind> someKinds(SplittableRandom random, int howMany, int among) {
        return random.ints(0, among).distinct().limit(howMany).mapToObj(number -> new WorkKind("kind-" + number))
                .collect(Collectors.toSet());
    }
}
