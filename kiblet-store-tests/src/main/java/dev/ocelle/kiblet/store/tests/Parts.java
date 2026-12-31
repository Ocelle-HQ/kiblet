// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the questions about some of the versions must give, made from all rules and the history of the owner. It
 * follows the comments of {@link ProjectView} and {@link OwnerView} word for word and does nothing to be fast.
 */
public final class Parts {

    static final RuleId NO_RULE = new RuleId(new UUID(0, 1));
    static final VersionId NO_VERSION = new VersionId(new UUID(0, 2));

    /** Fewer than there can be, so that it says something. */
    private static final int MOST_ALIKE = 2;

    private final List<Rule> rules;
    private final List<Entry> history;

    /** Of the owner; the rules in any order. */
    public Parts(List<Rule> rules, List<Entry> history) {
        this.rules = rules.stream().map(Parts::sorted).toList();
        this.history = history;
    }

    /** Compares every question of the owner, about every rule and version and about one that does not exist. */
    public void assertOwner(OwnerView view) {
        assertOwner(view, everyRule(), everyVersion());
    }

    /** Compares every question of a project, about every rule and version and about one that does not exist. */
    public void assertProject(ProjectId asker, ProjectView view) {
        assertProject(asker, view, everyRule(), everyVersion());
    }

    /** {@code about} and {@code named}: the rules and versions that are asked for by their identifier. */
    void assertOwner(OwnerView view, Set<RuleId> about, Set<VersionId> named) {
        assertEquals(byId(only(hadAYes())), byId(view.approved()), "approved() of the owner");
        var waiting = new ArrayList<Rule>();
        view.waiting(waiting::add);
        assertEquals(byId(only(Parts::waits)), byId(waiting), "waiting() of the owner");
        for (var id : about) {
            var rule = rules.stream().filter(other -> other.id().equals(id)).findFirst();
            assertEquals(rule, view.rule(id).map(Parts::sorted), () -> "rule() of the owner for " + id.value());
            assertEquals(rule.map(Parts::now), view.now(id).map(Parts::sorted),
                    () -> "now() of the owner for " + id.value());
        }
        for (var id : named) {
            assertEquals(only(version -> version.id().equals(id)).stream().findFirst(), view.version(id),
                    () -> "version() of the owner for " + id.value());
        }
        var known = rules.stream().map(Rule::id).toList();
        for (var question : questions(named)) {
            var found = view.find(question);
            assertTrue(known.containsAll(found), () -> "find() of the owner gives a rule that does not exist");
            assertEquals(found.size(), new HashSet<>(found).size(), "find() of the owner gives a rule twice");
        }
    }

    void assertProject(ProjectId asker, ProjectView view, Set<RuleId> about, Set<VersionId> named) {
        var of = new OfProject(asker);
        assertVisible(of.parts(hadAYes()), view.approved(), "approved() of " + asker.value());
        assertVisible(of.parts(version -> of.isOwn(version) && waits(version)), view.waiting(),
                "waiting() of " + asker.value());
        var settled = of.settled();
        for (var most : new TreeSet<>(List.of(0, 1, 2, settled.size(), settled.size() + 1))) {
            assertEquals(settled.stream().limit(most).toList(), view.settled(most),
                    () -> "settled(" + most + ") of " + asker.value());
        }
        var digests = new HashSet<>(Set.of("no digest"));
        rules.forEach(rule -> rule.versions().forEach(version -> digests.add(version.content().digest())));
        for (var digest : digests) {
            assertEquals(of.closedLike(digest), view.closedLike(digest), () -> "closedLike() of " + asker.value());
        }
        for (var id : about) {
            assertVisible(of.rule(id), view.rule(id).stream().toList(),
                    "rule() of " + asker.value() + " for " + id.value());
        }
        for (var id : named) {
            assertEquals(of.version(id), view.version(id),
                    () -> "version() of " + asker.value() + " for " + id.value());
        }
        var what = "alike() of " + asker.value();
        for (var question : questions(named)) {
            for (var without : Stream.concat(Stream.of(NO_RULE), withText(question, named)).toList()) {
                var alike = view.alike(question, without, MOST_ALIKE);
                assertTrue(alike.size() <= MOST_ALIKE, () -> what + " gives too many");
                assertEquals(alike.size(), alike.stream().map(VisibleRule::id).distinct().count(),
                        () -> what + " gives a rule twice");
                for (var rule : alike) {
                    assertNotEquals(without, rule.id(), () -> what + " gives the rule that it was to leave out");
                    assertEquals(of.alike(rule.id()), Optional.of(rule), () -> what + " for " + rule.id().value());
                }
            }
        }
    }

    /** The texts of these versions. Which rules a text must find is not said here: a search may work in its own way. */
    private Set<String> questions(Set<VersionId> named) {
        return rules.stream().flatMap(rule -> rule.versions().stream())
                .filter(version -> named.contains(version.id()))
                .map(version -> version.content().text()).collect(Collectors.toSet());
    }

    private Set<RuleId> everyRule() {
        var all = new HashSet<>(Set.of(NO_RULE));
        rules.forEach(rule -> all.add(rule.id()));
        return all;
    }

    private Set<VersionId> everyVersion() {
        var all = new HashSet<>(Set.of(NO_VERSION));
        rules.forEach(rule -> rule.versions().forEach(version -> all.add(version.id())));
        return all;
    }

    /** The rules of the versions that have this text. */
    private Stream<RuleId> withText(String text, Set<VersionId> named) {
        return rules.stream().filter(rule -> rule.versions().stream().anyMatch(
                version -> named.contains(version.id()) && version.content().text().equals(text))).map(Rule::id);
    }

    private static boolean waits(Version version) {
        return version.state() == State.WAITING;
    }

    private static Predicate<Version> hadAYes() {
        return version -> version.answer().filter(Answer::yes).isPresent();
    }

    private static Rule now(Rule rule) {
        var now = rule.versions().stream()
                .filter(version -> waits(version) || version.state() == State.IN_FORCE).toList();
        return new Rule(rule.id(), now.isEmpty() ? List.of(rule.versions().getLast()) : now);
    }

    /** Each rule with the versions that are wanted; none without one. */
    private List<Rule> only(Predicate<Version> wanted) {
        return rules.stream().map(rule -> new Rule(rule.id(), rule.versions().stream().filter(wanted).toList()))
                .filter(rule -> !rule.versions().isEmpty()).toList();
    }

    private static Rule sorted(Rule rule) {
        return new Rule(rule.id(),
                rule.versions().stream().sorted(Comparator.comparingInt(Version::number)).toList());
    }

    private static List<Rule> byId(List<Rule> rules) {
        return rules.stream().map(Parts::sorted).sorted(Comparator.comparing(rule -> rule.id().value())).toList();
    }

    private static void assertVisible(List<VisibleRule> expected, List<VisibleRule> given, String what) {
        assertEquals(sortedVisible(expected), sortedVisible(given), what);
    }

    private static List<VisibleRule> sortedVisible(List<VisibleRule> rules) {
        return rules.stream().map(rule -> new VisibleRule(rule.id(),
                        rule.versions().stream().sorted(Comparator.comparingInt(VisibleVersion::number)).toList(),
                        rule.onlyForAsker(), rule.firstProposedByAsker(), rule.everInForce(), rule.newestOfAsker()))
                .sorted(Comparator.comparing(rule -> rule.id().value())).toList();
    }

    /** The same rules as one project may read them. */
    private final class OfProject {

        private final ProjectId asker;
        private final boolean isPublic;
        /** What it proposed, the last one stored first. If it is public now, only since it became public. */
        private final List<VersionId> own = new ArrayList<>();

        OfProject(ProjectId asker) {
            this.asker = asker;
            var beforePublic = new ArrayList<VersionId>();
            var isPublicNow = false;
            for (var entry : history) {
                switch (entry.act()) {
                    case Act.Proposed proposed when entry.project().equals(Optional.of(asker)) ->
                            own.addFirst(proposed.version());
                    case Act.ProjectMade(var project) when project.id().equals(asker) ->
                            isPublicNow = project.isPublic();
                    case Act.ProjectChanged(var project) when project.id().equals(asker) -> {
                        if (project.isPublic() && !isPublicNow) {
                            beforePublic.addAll(own);
                        }
                        isPublicNow = project.isPublic();
                    }
                    default -> { /* Says nothing about whose a proposal is. */ }
                }
            }
            if (isPublicNow) {
                own.removeAll(beforePublic);
            }
            this.isPublic = isPublicNow;
        }

        boolean isOwn(Version version) {
            return own.contains(version.id());
        }

        private boolean isForAskerAlone(Version version) {
            return version.content().reach().equals(new Reach.OneProject(asker));
        }

        private boolean applies(Version version) {
            return isForAskerAlone(version) || version.content().reach().equals(new Reach.AllProjects());
        }

        /** The versions that are wanted and apply to the asker, with the facts about the whole rule. */
        List<VisibleRule> parts(Predicate<Version> wanted) {
            return rules.stream().flatMap(rule -> part(rule, wanted).stream()).toList();
        }

        private Optional<VisibleRule> part(Rule rule, Predicate<Version> wanted) {
            var given = rule.versions().stream().filter(this::applies).filter(wanted)
                    .map(version -> new VisibleVersion(version.id(), version.number(), version.content(),
                            version.state(), isOwn(version), version.publicPermission().isPresent()))
                    .toList();
            return given.isEmpty() ? Optional.empty() : Optional.of(new VisibleRule(rule.id(), given,
                    rule.versions().stream().allMatch(this::isForAskerAlone),
                    isOwn(rule.versions().getFirst()) && rule.versions().getFirst().number() == 1,
                    rule.versions().stream().anyMatch(Parts.hadAYes()),
                    rule.versions().stream().filter(this::isOwn).map(Version::number).max(Integer::compare)));
        }

        List<VisibleRule> settled() {
            return own.stream().flatMap(id -> rules.stream()
                    .filter(rule -> rule.versions().stream().filter(this::isOwn).toList().reversed().stream()
                            .limit(1).anyMatch(newest -> newest.id().equals(id) && !waits(newest)))
                    .flatMap(rule -> part(rule, version -> version.id().equals(id)).stream())).toList();
        }

        Optional<VisibleRule> closedLike(String digest) {
            return Stream.of(State.REJECTED, State.OUTDATED).flatMap(state -> rules.stream()
                            .sorted(Comparator.comparing(rule -> rule.id().value().toString()))
                            .flatMap(rule -> rule.versions().reversed().stream()
                                    .filter(version -> isOwn(version) && version.state() == state
                                            && version.content().digest().equals(digest))
                                    .flatMap(found -> part(rule, version -> version.equals(found)).stream())))
                    .findFirst();
        }

        private boolean isGiven(Version version) {
            return version.state() == State.IN_FORCE && (!isPublic || version.publicPermission().isPresent());
        }

        /** The one version that a search gives of this rule; nothing if the asker may not find the rule. */
        Optional<VisibleRule> alike(RuleId id) {
            return Stream.<Predicate<Version>>of(this::isGiven, this::isOwn).flatMap(wanted -> rules.stream()
                            .filter(rule -> rule.id().equals(id))
                            .flatMap(rule -> rule.versions().reversed().stream().filter(this::applies).filter(wanted)
                                    .limit(1).flatMap(found -> part(rule, version -> version.equals(found)).stream())))
                    .findFirst();
        }

        private boolean mayRead(Version version) {
            return isOwn(version) || isForAskerAlone(version) || Parts.hadAYes().test(version);
        }

        List<VisibleRule> rule(RuleId id) {
            return rules.stream().filter(rule -> rule.id().equals(id))
                    .flatMap(rule -> part(rule, this::mayRead).stream()).toList();
        }

        Optional<VisibleRule> version(VersionId id) {
            return parts(version -> version.id().equals(id) && mayRead(version)).stream().findFirst();
        }
    }
}
