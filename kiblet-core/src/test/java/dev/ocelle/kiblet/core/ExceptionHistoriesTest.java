// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NO_VERSION;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static dev.ocelle.kiblet.core.DeskFixture.whole;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.DriftAnswer.InForce;
import dev.ocelle.kiblet.core.DriftAnswer.Stored;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Random histories of rules, projects, requests and answers. After each step a small model, written from the
 * specification without the classes that it judges, says what every project and the owner must be told. The seeds are
 * fixed, and a failure names its seed and step.
 */
class ExceptionHistoriesTest {

    private static final int HISTORIES = 40;
    private static final int STEPS = 60;
    private static final int PROBES = 1;

    private static final List<ProjectId> PROJECTS = List.of(APPLE, BANANA);
    /** Pairs that differ in one visible letter. */
    private static final List<String> WORKS = List.of("shop pull request 42", "shop pull request 43");
    private static final List<String> PLACES = List.of("src/Csv.java", "src/Csw.java");
    private static final List<String> WRONGS = List.of("It rounds\nup.", "It uses a float.", "It has no test.",
            "It hides an error.");
    private static final List<String> WHITE = List.of("", " ", "\t", "\u00A0", " \t ");

    private static final Pattern WHITE_SPACE = Pattern.compile("[\\s\u00A0]+");
    private static final Pattern OUTER = Pattern.compile("\\A[\\s\u00A0]+|[\\s\u00A0]+\\z");

    @Test
    void everyAnswerIsThatOfTheModel() {
        var counts = new TreeMap<String, Integer>();
        for (var seed = 1; seed <= HISTORIES; seed++) {
            new History(seed, counts).run();
        }

        var expected = Stream.of(Stream.of("row InForce", "row CountedBefore", "row CountedBefore with another rule",
                        "row CountedBefore with a version", "row OwnProposal", "row OwnProposal with a version",
                        "row Unknown", "allowed", "elsewhere", "asked", "nearby", "others", "filtered by version",
                        "filtered by work", "filtered by place", "a no hidden by a later yes", "Waits", "Full",
                        "NotGiven", "TooManyWaiting", "from before"),
                Stream.of(RequestState.values()).map(state -> "state " + state),
                Stream.of(RequestState.values()).filter(state -> state != RequestState.ENDED)
                        .map(state -> "Already " + state),
                Stream.of(ProposalState.WAITING, ProposalState.REJECTED, ProposalState.ENDED)
                        .map(state -> "proposal " + state),
                Stream.of(Stored.ALREADY, Stored.NEW).map(stored -> "report " + stored),
                Stream.of("ExceptionAnswered", "ExceptionEnded", "ExceptionNotApproved", "stored")
                        .map(outcome -> "answer " + outcome)).flatMap(names -> names).collect(Collectors.toSet());
        expected.removeAll(counts.keySet());
        assertEquals(Set.of(), expected, "never happened");
    }

    /** What an agent is told, with identifiers in place of requests. */
    private record Told(String row, Object about, List<ExceptionId> allowed, int moreAllowed, List<String> asked,
            int moreAsked, List<ExceptionId> elsewhere, int nearby, int others) {

        static Told of(DriftAnswer answer) {
            return switch (answer) {
                case InForce in -> new Told("InForce", "", ids(in.allowed()), in.moreAllowed(),
                        in.asked().stream().map(asked -> asked.request().id() + " " + asked.state()).toList(),
                        in.moreAsked(), ids(in.elsewhere()), in.nearby(), in.others());
                case DriftAnswer.CountedBefore before -> other("CountedBefore", before.current());
                case DriftAnswer.OwnProposal own -> other("OwnProposal", List.of(own.state(), own.current()));
                case DriftAnswer.Unknown _ -> other("Unknown", "");
            };
        }

        static Told other(String row, Object about) {
            return new Told(row, about, List.of(), 0, List.of(), 0, List.of(), 0, 0);
        }

        private static List<ExceptionId> ids(List<ExceptionRequest> requests) {
            return requests.stream().map(ExceptionRequest::id).toList();
        }
    }

    /** A request as the model keeps it. */
    private static final class Kept {
        private final ExceptionId id;
        private final ProjectId project;
        private final VersionId version;
        private final Case about;
        private final String wrong;
        private final RequestTexts texts;
        private final Case compared;
        private final String comparedWrong;
        private final String words;
        private final int at;
        private Boolean yes;
        private boolean withdrawn;

        Kept(ExceptionId id, ProjectId project, VersionId version, Case about, String wrong, RequestTexts texts,
                String words, int at) {
            this.id = id;
            this.project = project;
            this.version = version;
            this.about = about;
            this.wrong = wrong;
            this.texts = texts;
            this.compared = compared(about);
            this.comparedWrong = trimmed(wrong);
            this.words = words;
            this.at = at;
        }

        /** @param where as {@link #compared} gives it, like the next one */
        boolean isHere(ProjectId asker, VersionId other, Case where) {
            return isAtPlace(asker, other, where) && compared.work().equals(where.work());
        }

        boolean isAtPlace(ProjectId asker, VersionId other, Case where) {
            return project.equals(asker) && version.equals(other) && compared.place().equals(where.place());
        }
    }

    /** With only the white space that counts. */
    private static Case compared(Case about) {
        return new Case(Stream.of(WHITE_SPACE.split(about.work())).filter(word -> !word.isEmpty())
                .collect(Collectors.joining(" ")), trimmed(about.place()));
    }

    private static String trimmed(String text) {
        return OUTER.matcher(text.replace("\r", "")).replaceAll("");
    }

    /** One history, and all that the model knows of it. What it knows of rules is what the owner reads. */
    private static final class History {

        private final int seed;
        private final Map<String, Integer> counts;
        private final SplittableRandom random;
        /** Of its own, so that what is looked up changes no history. */
        private final SplittableRandom probes;
        private final DeskFixture desks = new DeskFixture();
        private final OwnerDesk owner = desks.owner;
        private final Map<ProjectId, ProjectDesk> agents = Map.of(APPLE, desks.apple, BANANA, desks.banana);

        private final Set<ProjectId> isPublic = new HashSet<>();
        /** The step in which a project last became public. */
        private final Map<ProjectId, Integer> becamePublic = new HashMap<>();
        private final Map<VersionId, Integer> proposed = new HashMap<>();
        /** In the order of storing. */
        private final List<Kept> requests = new ArrayList<>();
        private final Set<String> reports = new HashSet<>();
        private List<Rule> rules = List.of();
        private int step;

        History(int seed, Map<String, Integer> counts) {
            this.seed = seed;
            this.counts = counts;
            this.random = new SplittableRandom(seed);
            this.probes = new SplittableRandom(-seed);
        }

        void run() {
            try {
                newRule(EVERYWHERE);
                for (step = 1; step <= STEPS; step++) {
                    act();
                    check();
                }
            } catch (RuntimeException | AssertionError failure) {
                throw new AssertionError("seed " + seed + ", step " + step + ": " + failure.getMessage(), failure);
            }
        }

        private void count(String what) {
            counts.merge(what, 1, Integer::sum);
        }

        private <T> T any(List<T> among) {
            return among.get(random.nextInt(among.size()));
        }

        // Steps

        private void act() {
            var kind = random.nextInt(170);
            if (kind < 30) {
                changeRules(kind);
                rules = owner.rules();
                rules.stream().flatMap(rule -> rule.versions().stream())
                        .forEach(version -> proposed.putIfAbsent(version.id(), step));
                return;
            }
            var history = owner.history();
            var project = project();
            // Late, because after it nearly every request is refused.
            if (step == 50 && seed % 4 == 0) {
                var version = version(project);
                IntStream.range(0, 20).forEach(i -> ask(project, version, new Case("work " + i, any(PLACES))));
            } else if (kind < 40 && !requests.isEmpty()) {
                askAgain(any(requests));
            } else if (kind < 110) {
                ask(project, version(project), anyCase());
            } else if (kind < 125) {
                report(project);
            } else {
                answer();
            }
            assertEquals(history, owner.history(), "the history");
            assertEquals(rules, owner.rules(), "the rules");
        }

        private void changeRules(int what) {
            var inForce = versions().filter(version -> version.state() == State.IN_FORCE).toList();
            var waiting = versions().filter(version -> version.state() == State.WAITING).toList();
            if (what < 5 || inForce.isEmpty()) {
                newRule(any(List.of(EVERYWHERE, IN_APPLE, IN_BANANA)));
            } else if (what < 10) {
                var version = any(inForce);
                allow(() -> desks.yes(owner.proposeVersion(ruleOf(version).id(),
                        content("text " + step, version.content().reach(), maybeInsteadOf(inForce)))));
            } else if (what < 12) {
                owner.withdraw(any(inForce).id());
            } else if (what < 17) {
                allow(() -> owner.allowInPublic(any(inForce).id()));
            } else if (what < 20) {
                var project = any(PROJECTS);
                if (isPublic.add(project)) {
                    becamePublic.put(project, step);
                } else {
                    isPublic.remove(project);
                }
                owner.setPublic(project, isPublic.contains(project));
            } else if (what < 23) {
                var project = any(PROJECTS);
                allow(() -> agents.get(project).proposeRule(content("text " + step, new Reach.OneProject(project))));
            } else if (what < 26) {
                var project = any(PROJECTS);
                var reach = new Reach.OneProject(project);
                // A new version of any other rule is refused.
                rules.stream().filter(rule -> rule.versions().getFirst().content().reach().equals(reach)).findFirst()
                        .ifPresent(rule -> allow(() -> agents.get(project)
                                .proposeVersion(rule.id(), content("text " + step, reach))));
            } else if (!waiting.isEmpty()) {
                var version = any(waiting).id();
                allow(random.nextBoolean() ? () -> owner.yes(version) : () -> owner.no(version));
            }
        }

        private void newRule(Reach reach) {
            var inForce = versions().filter(version -> version.state() == State.IN_FORCE).toList();
            allow(() -> desks.yes(owner.proposeRule(content("text " + step, reach, maybeInsteadOf(inForce)))));
            rules = owner.rules();
            versions().forEach(version -> proposed.putIfAbsent(version.id(), step));
        }

        private Link[] maybeInsteadOf(List<Version> inForce) {
            return inForce.isEmpty() || random.nextInt(3) > 0 ? new Link[0]
                    : new Link[] {whole(any(inForce).id())};
        }

        /** Which rules there can be is not the matter here. */
        private static void allow(Runnable change) {
            try {
                change.run();
            } catch (Refused _) {
                // Another history has it.
            }
        }

        private void ask(ProjectId project, VersionId version, Case about) {
            ask(project, version, about, spelled(any(WRONGS)), new RequestTexts(spelled(any(List.of("one", "two"))),
                    "none", random.nextInt(8) == 0 ? Optional.of("none") : Optional.empty()));
        }

        private void askAgain(Kept request) {
            ask(request.project, request.version, request.about, spelled(request.comparedWrong), request.texts);
        }

        private void ask(ProjectId project, VersionId version, Case about, String wrong, RequestTexts texts) {
            var words = List.of(trimmed(wrong), trimmed(texts.reason()), texts.refutation()).toString();
            var limits = new AtomicInteger();
            var expected = expectedAnswer(project, version, about, wrong, words);
            Object told;
            try {
                var answer = agents.get(project)
                        .askException(version, about, wrong, texts, _ -> limits.incrementAndGet());
                told = switch (answer) {
                    case AskAnswer.Waits(var id) -> {
                        requests.add(new Kept(id, project, version, about, wrong, texts, words, step));
                        yield "Waits";
                    }
                    case AskAnswer.Already(var asked) -> "Already " + asked.state() + " " + asked.request().id();
                    case AskAnswer.Full(var waiting) ->
                            "Full " + waiting.stream().map(asked -> asked.request().id()).toList();
                    case AskAnswer.NotGiven(var answered) -> Told.of(answered);
                };
            } catch (Refused refused) {
                told = refused.reason().toString();
            }
            assertEquals(expected, told, "the answer to a request");
            assertEquals("Waits".equals(told) ? 1 : 0, limits.get(), "how often the limit was asked");
            count(told instanceof Told ? "NotGiven" : told.toString().startsWith("Already")
                    ? told.toString().replaceAll("(Already \\w+).*", "$1") : told.toString().replaceAll("\\W.*", ""));
        }

        private void report(ProjectId project) {
            var report = new DriftReport(version(project), anyCase(), spelled(any(WRONGS)));
            var expected = expectedStored(project, report, true);
            var answer = agents.get(project).reportDrift(report.version(), report.about(), report.wrong(), _ -> true);
            assertEquals(told(project, report.version(), report.about()), Told.of(answer), "the answer to a report");
            if (answer instanceof InForce in) {
                assertEquals(expected, in.stored(), "whether a report is stored");
                reports.add(key(project, report));
                count("report " + in.stored());
            }
        }

        private void answer() {
            if (requests.isEmpty()) {
                return;
            }
            // Mostly a new one, because the old ones have their answer.
            var request = random.nextInt(3) == 0 ? any(requests)
                    : requests.get(requests.size() - 1 - random.nextInt(Math.min(5, requests.size())));
            var what = random.nextInt(8);
            var state = stateForOwner(request);
            if (what < 2) {
                var expected = request.withdrawn ? "ExceptionAnswered"
                        : !Boolean.TRUE.equals(request.yes) ? "ExceptionNotApproved"
                        : state == RequestState.ENDED ? "ExceptionEnded" : "stored";
                assertAnswer(expected, () -> owner.withdraw(request.id));
                request.withdrawn |= "stored".equals(expected);
                return;
            }
            var expected = request.yes != null ? "ExceptionAnswered"
                    : state == RequestState.ENDED ? "ExceptionEnded" : "stored";
            var yes = what > 3;
            assertAnswer(expected, () -> {
                if (yes) {
                    owner.yes(request.id);
                } else {
                    owner.no(request.id);
                }
            });
            if ("stored".equals(expected)) {
                request.yes = yes;
                if (yes) {
                    assertCoversOnlyItsCase(request);
                }
            }
        }

        private void assertAnswer(String expected, Runnable call) {
            var told = "stored";
            try {
                call.run();
            } catch (Refused refused) {
                told = refused.reason().getClass().getSimpleName();
            }
            assertEquals(expected, told, "an answer of the owner");
            count("answer " + told);
        }

        /** Issue 9, criterion 7 and SC-003, without the model: one visible letter, another version, another project. */
        private void assertCoversOnlyItsCase(Kept yes) {
            if (!gets(yes.project, yes.version)) {
                return;
            }
            var about = yes.about;
            var white = any(WHITE);
            assertTrue(isAllowed(yes, yes.project, yes.version,
                    new Case(white + about.work().replace(" ", " \t") + white, white + about.place() + white)));

            assertFalse(isAllowed(yes, yes.project, yes.version, new Case(otherLetter(about.work()), about.place())));
            assertFalse(isAllowed(yes, yes.project, yes.version, new Case(about.work(), otherLetter(about.place()))));
            versions().map(Version::id).filter(other -> !other.equals(yes.version))
                    .forEach(other -> assertFalse(isAllowed(yes, yes.project, other, about)));
            PROJECTS.stream().filter(other -> !other.equals(yes.project))
                    .forEach(other -> assertFalse(isAllowed(yes, other, yes.version, about)));
        }

        private boolean isAllowed(Kept yes, ProjectId project, VersionId version, Case about) {
            return agents.get(project).reportDrift(version, about, yes.wrong, _ -> false) instanceof InForce in
                    && in.allowed().stream().anyMatch(request -> request.id().equals(yes.id));
        }

        private String otherLetter(String text) {
            var visible = IntStream.range(0, text.length())
                    .filter(at -> !Character.isSpaceChar(text.charAt(at)) && text.charAt(at) != '\t').boxed().toList();
            var at = any(visible);
            return text.substring(0, at) + (text.charAt(at) == 'x' ? 'y' : 'x') + text.substring(at + 1);
        }

        // What is asked about

        /** Mostly the same, so that its requests meet. */
        private ProjectId project() {
            return random.nextInt(4) == 0 ? BANANA : APPLE;
        }

        /** Mostly one of the first two that the project gets, for the same reason. */
        private VersionId version(ProjectId project) {
            var given = versions().filter(version -> gets(project, version)).limit(2).toList();
            var kind = random.nextInt(20);
            if (kind == 0) {
                return NO_VERSION;
            }
            var own = versions().filter(version -> version.proposedFor().equals(Optional.of(project))).toList();
            if (kind < 3 && !own.isEmpty()) {
                return any(own).id();
            }
            return any(kind < 6 || given.isEmpty() ? versions().toList() : given).id();
        }

        private Case anyCase() {
            return new Case(spelled(any(WORKS)).replace("pull request", "pull" + any(WHITE.subList(1, 5)) + "request"),
                    spelled(any(PLACES)));
        }

        /** Another way to write the same. */
        private String spelled(String text) {
            return any(WHITE) + (random.nextBoolean() ? text.replace("\n", "\r\n") : text) + any(WHITE);
        }

        // What must be so after every step

        private void check() {
            for (var project : PROJECTS) {
                var agent = agents.get(project);
                for (var i = 0; i < PROBES; i++) {
                    var report = new DriftReport(version(project), anyCase(), spelled(any(WRONGS)));
                    var answer = agent.reportDrift(report.version(), report.about(), report.wrong(), _ -> false);
                    var expected = told(project, report.version(), report.about());
                    assertEquals(expected, Told.of(answer), project + " about " + report);
                    if (answer instanceof InForce in) {
                        assertEquals(expectedStored(project, report, false), in.stored(), "whether it is there");
                    }
                    countRow(project, report, expected);
                }
                assertEquals(visible(project).map(request -> request.id + " " + stateFor(project, request))
                        .limit(100).toList(), shown(agent.exceptions()), "the requests of " + project);
                assertEquals(visible(project).filter(request -> stateFor(project, request) == RequestState.APPROVED)
                                .collect(Collectors.groupingBy(request -> request.version,
                                        Collectors.summingInt(_ -> 1))),
                        agent.rulesFor(new Work(List.of(), List.of())).exceptions(),
                        "the exceptions with the rules of " + project);
                checkWhatCounts(project);
                visible(project).forEach(request -> count("state " + stateFor(project, request)));
                if (visible(project).count() < requests.stream().filter(r -> r.project.equals(project)).count()) {
                    count("from before");
                }
            }
            assertEquals(requests.reversed().stream()
                            .map(request -> request.id + " " + stateForOwner(request)).toList(),
                    shown(owner.exceptions()), "the requests of the owner");
            assertPlaces();
        }

        /** With each of the three filters given or not, in every mix, mostly with the values of a request. */
        private void checkWhatCounts(ProjectId project) {
            if (requests.isEmpty()) {
                return;
            }
            var request = requests.get(probes.nextInt(requests.size()));
            var white = WHITE.get(probes.nextInt(WHITE.size()));
            var version = probes.nextBoolean() ? Optional.of(request.version) : Optional.<VersionId>empty();
            var work = probes.nextBoolean() ? Optional.of(white + request.about.work()) : Optional.<String>empty();
            var place = probes.nextBoolean() ? Optional.of(request.about.place() + white) : Optional.<String>empty();
            var expected = visible(project)
                    .filter(other -> stateFor(project, other) == RequestState.APPROVED)
                    .filter(other -> version.map(other.version::equals).orElse(true))
                    .filter(other -> work.isEmpty() || other.compared.work().equals(request.compared.work()))
                    .filter(other -> place.isEmpty() || other.compared.place().equals(request.compared.place()))
                    .map(other -> other.id + " " + RequestState.APPROVED).toList();
            assertEquals(expected, shown(agents.get(project).exceptionsThatCount(version, work, place)),
                    "what counts for " + project + ": " + version + " " + work + " " + place);
            if (!expected.isEmpty()) {
                version.ifPresent(_ -> count("filtered by version"));
                work.ifPresent(_ -> count("filtered by work"));
                place.ifPresent(_ -> count("filtered by place"));
            }
        }

        private static List<String> shown(List<Asked> all) {
            return all.stream().map(asked -> asked.request().id() + " " + asked.state()).toList();
        }

        /** Read from the core, not from the model. */
        private void assertPlaces() {
            var open = new TreeMap<String, Integer>();
            for (var asked : owner.exceptions()) {
                var request = asked.request();
                var here = request.project() + " " + request.version() + " " + compared(request.about());
                if (asked.state() == RequestState.WAITING) {
                    assertTrue(open.merge("waits " + here, 1, Integer::sum) <= 3, "more than 3 wait for " + here);
                    assertTrue(open.merge("waits " + request.project(), 1, Integer::sum) <= 20, "more than 20 wait");
                }
                if (asked.state() == RequestState.WAITING || asked.state() == RequestState.APPROVED) {
                    assertEquals(1, open.merge(here + " " + trimmed(request.wrong()), 1, Integer::sum),
                            "two for one break");
                }
            }
        }

        private void countRow(ProjectId project, DriftReport report, Told told) {
            count("row " + told.row);
            if (told.about instanceof Optional<?> current && current.isPresent()) {
                var rule = ((DriftAnswer.Current) current.get()).rule();
                count("row CountedBefore with " + (rule.equals(ruleOf(report.version()).orElseThrow().id())
                        ? "a version" : "another rule"));
            }
            if (told.about instanceof List<?> own) {
                count("proposal " + own.getFirst());
                if (((Optional<?>) own.getLast()).isPresent()) {
                    count("row OwnProposal with a version");
                }
            }
            Map.of("allowed", told.allowed, "asked", told.asked, "elsewhere", told.elsewhere).forEach((name, list) -> {
                if (!list.isEmpty()) {
                    count(name);
                }
            });
            Map.of("nearby", told.nearby, "others", told.others).forEach((name, number) -> {
                if (number > 0) {
                    count(name);
                }
            });
            if (!told.allowed.isEmpty() && here(project, report.version(), compared(report.about()),
                    RequestState.REJECTED).anyMatch(no -> isSettled(project, no))) {
                count("a no hidden by a later yes");
            }
        }

        // The model

        private Stream<Version> versions() {
            return rules.stream().flatMap(rule -> rule.versions().stream());
        }

        private Rule ruleOf(Version version) {
            return ruleOf(version.id()).orElseThrow();
        }

        private Optional<Rule> ruleOf(VersionId id) {
            return rules.stream().filter(rule -> rule.versions().stream().anyMatch(v -> v.id().equals(id))).findFirst();
        }

        private boolean mayBeShown(ProjectId project, Version version) {
            return (version.content().reach().equals(EVERYWHERE)
                    || version.content().reach().equals(new Reach.OneProject(project)))
                    && (!isPublic.contains(project) || version.publicPermission().isPresent());
        }

        private boolean gets(ProjectId project, Version version) {
            return version.state() == State.IN_FORCE && mayBeShown(project, version);
        }

        private boolean gets(ProjectId project, VersionId id) {
            return versions().anyMatch(version -> version.id().equals(id) && gets(project, version));
        }

        private boolean knows(ProjectId project, Version version) {
            return Set.of(State.IN_FORCE, State.REPLACED, State.WITHDRAWN).contains(version.state())
                    && mayBeShown(project, version);
        }

        private Optional<DriftAnswer.Current> current(ProjectId project, Rule rule) {
            return rule.versions().stream().filter(version -> gets(project, version))
                    .map(version -> new DriftAnswer.Current(rule.id(), version.id(), version.number())).findFirst();
        }

        /** Rules at distance 0, 1, 2 and so on along the replacements; no way without a circle is longer. */
        private Optional<DriftAnswer.Current> insteadOf(ProjectId project, Rule first) {
            var reached = Set.of(first.id());
            for (var distance = 0; distance <= rules.size(); distance++) {
                var from = reached;
                var found = rules.stream().filter(rule -> from.contains(rule.id()))
                        .flatMap(rule -> current(project, rule).stream())
                        .min(Comparator.comparing(current -> current.rule().value().toString()));
                if (found.isPresent()) {
                    return found;
                }
                reached = rules.stream().filter(rule -> rule.versions().stream().anyMatch(newer ->
                                knows(project, newer) && replaces(project, newer, from)))
                        .map(Rule::id).collect(Collectors.toSet());
            }
            return Optional.empty();
        }

        private boolean replaces(ProjectId project, Version newer, Set<RuleId> old) {
            return rules.stream().filter(rule -> old.contains(rule.id())).flatMap(rule -> rule.versions().stream())
                    .anyMatch(version -> knows(project, version)
                            && newer.content().links().contains(whole(version.id())));
        }

        /** For a public project only what it proposed since it became public. */
        private boolean isOwn(ProjectId project, Version version) {
            return version.proposedFor().equals(Optional.of(project)) && (!isPublic.contains(project)
                    || proposed.get(version.id()) > becamePublic.get(project));
        }

        private ProposalState proposalState(ProjectId project, Rule rule, Version version) {
            var gotAYes = version.answer().filter(Answer::yes).isPresent();
            if (version.state() == State.WAITING || gotAYes && isPublic.contains(project)
                    && rule.versions().stream().noneMatch(other -> knows(project, other))) {
                return ProposalState.WAITING;
            }
            return version.state() == State.REJECTED ? ProposalState.REJECTED : ProposalState.ENDED;
        }

        private Told told(ProjectId project, VersionId id, Case about) {
            var rule = ruleOf(id);
            if (rule.isEmpty()) {
                return Told.other("Unknown", "");
            }
            var version = rule.get().versions().stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
            if (gets(project, version)) {
                return inForce(project, id, about);
            }
            if (knows(project, version)) {
                return Told.other("CountedBefore", insteadOf(project, rule.get()));
            }
            return isOwn(project, version) ? Told.other("OwnProposal",
                    List.of(proposalState(project, rule.get(), version), current(project, rule.get())))
                    : Told.other("Unknown", "");
        }

        private Told inForce(ProjectId project, VersionId id, Case where) {
            var about = compared(where);
            var allowed = here(project, id, about, RequestState.APPROVED).map(request -> request.id).toList();
            var notAllowed = visible(project).filter(request -> request.isHere(project, id, about)
                    && Set.of(RequestState.REJECTED, RequestState.WITHDRAWN).contains(stateFor(project, request)));
            var asked = Stream.concat(here(project, id, about, RequestState.WAITING), notAllowed)
                    .filter(request -> !isSettled(project, request))
                    .map(request -> request.id + " " + stateFor(project, request)).toList();
            var elsewhere = !allowed.isEmpty() ? List.<ExceptionId>of()
                    : visible(project).filter(request -> request.isAtPlace(project, id, about)
                            && stateFor(project, request) == RequestState.APPROVED).map(request -> request.id).toList();
            var counting = visible(project).filter(request -> request.version.equals(id)
                    && stateFor(project, request) == RequestState.APPROVED).toList();
            var notHere = counting.stream().filter(request -> !request.isHere(project, id, about)).toList();
            var near = !allowed.isEmpty() ? 0 : (int) notHere.stream().filter(request ->
                    request.compared.place().equals(about.place()) || request.compared.work().equals(about.work()))
                    .count();
            return new Told("InForce", "", cut(allowed, 10), rest(allowed, 10), cut(asked, 5), rest(asked, 5),
                    cut(elsewhere, 3), near - cut(elsewhere, 3).size(), notHere.size() - near);
        }

        private static <T> List<T> cut(List<T> all, int most) {
            return all.subList(0, Math.min(all.size(), most));
        }

        private static int rest(List<?> all, int most) {
            return all.size() - Math.min(all.size(), most);
        }

        /** Whether the same break is allowed in the same case by now. */
        private boolean isSettled(ProjectId project, Kept request) {
            return here(project, request.version, request.compared, RequestState.APPROVED)
                    .anyMatch(yes -> yes.comparedWrong.equals(request.comparedWrong));
        }

        private boolean isFromBefore(Kept request) {
            return becamePublic.getOrDefault(request.project, -1) >= request.at;
        }

        /** The newest first. */
        private Stream<Kept> visible(ProjectId project) {
            return requests.reversed().stream()
                    .filter(request -> request.project.equals(project) && !isFromBefore(request));
        }

        private Stream<Kept> here(ProjectId project, VersionId version, Case about, RequestState state) {
            return visible(project).filter(request -> request.isHere(project, version, about)
                    && stateFor(project, request) == state);
        }

        private RequestState stateFor(ProjectId project, Kept request) {
            return gets(project, request.version) ? answered(request) : RequestState.ENDED;
        }

        private RequestState stateForOwner(Kept request) {
            var isInForce = versions().anyMatch(version -> version.id().equals(request.version)
                    && version.state() == State.IN_FORCE);
            return isInForce && !isFromBefore(request) ? answered(request) : RequestState.ENDED;
        }

        private static RequestState answered(Kept request) {
            if (request.yes == null) {
                return RequestState.WAITING;
            }
            return request.withdrawn ? RequestState.WITHDRAWN
                    : request.yes ? RequestState.APPROVED : RequestState.REJECTED;
        }

        /** The order of the contract. */
        private Object expectedAnswer(ProjectId project, VersionId version, Case asked, String wrong, String words) {
            var about = compared(asked);
            var comparedWrong = trimmed(wrong);
            var told = told(project, version, about);
            if (!"InForce".equals(told.row)) {
                return told;
            }
            for (var state : List.of(RequestState.WAITING, RequestState.APPROVED)) {
                var same = here(project, version, about, state)
                        .filter(request -> request.comparedWrong.equals(comparedWrong)).findFirst();
                if (same.isPresent()) {
                    return "Already " + state + " " + same.get().id;
                }
            }
            var before = visible(project).filter(request -> request.isHere(project, version, about)
                    && request.words.equals(words)).findFirst();
            if (before.isPresent()) {
                return "Already " + stateFor(project, before.get()) + " " + before.get().id;
            }
            var waiting = here(project, version, about, RequestState.WAITING).map(request -> request.id).toList();
            if (waiting.size() == 3) {
                return "Full " + waiting;
            }
            var all = visible(project).filter(request -> stateFor(project, request) == RequestState.WAITING).count();
            return all == 20 ? new Reason.TooManyWaiting(20).toString() : "Waits";
        }

        private Stored expectedStored(ProjectId project, DriftReport report, boolean mayStore) {
            if (reports.contains(key(project, report))) {
                return Stored.ALREADY;
            }
            return mayStore ? Stored.NEW : Stored.NOT_LIMIT;
        }

        /** What was reported before the project last became public is not there. */
        private String key(ProjectId project, DriftReport report) {
            return List.of(project, becamePublic.getOrDefault(project, 0), report.version(),
                    compared(report.about()), trimmed(report.wrong())).toString();
        }
    }
}
