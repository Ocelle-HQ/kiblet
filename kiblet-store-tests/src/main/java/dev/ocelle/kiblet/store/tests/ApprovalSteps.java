// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Look;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Preview;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * What the steps of one random history that approve something must keep to: a yes ends exactly what the look showed
 * before the step, public projects get exactly what the preview showed, and nothing comes into force or is approved for
 * public projects that the step did not name.
 */
final class ApprovalSteps {

    /** What the histories with a fixed seed have to reach. */
    static final List<String> EVERYTHING = List.of("wrote a rule", "wrote a version", "wrote, shown as public",
            "yes, shown as public", "yes that outdates in another rule", "no to many: rejected",
            "no to many: not rejected", "preview of one that waited", "preview of one in force",
            "preview of one that replaces another",
            "preview for all that names a private project", "left out, can appear: true",
            "left out, can appear: false");

    private static final ProjectId LATER = new ProjectId("later");

    /** A version with what the owner was shown of it before a step. */
    private record Shown(Version version, Look look, List<Preview> previews) {}

    private final Kiblet kiblet;
    private final OwnerDesk owner;
    private final Identity reader;
    private final ConcurrentMap<String, Integer> counts;
    private Optional<Shown> shown = Optional.empty();
    /** As shown before the yes, while nothing has changed since. */
    private Optional<Shown> approved = Optional.empty();

    ApprovalSteps(Kiblet kiblet, Identity reader, ConcurrentMap<String, Integer> counts) {
        this.kiblet = kiblet;
        this.owner = kiblet.forOwner(reader);
        this.reader = reader;
        this.counts = counts;
    }

    /** @param rules all rules before the step */
    void before(Step step, List<Rule> rules) {
        shown = switch (step) {
            case Step.AnswerVersion answer when answer.yes() -> look(answer.version(), rules);
            case Step.AnswerShown answer -> look(answer.version(), rules);
            case Step.AllowInPublic allow -> look(allow.version(), rules);
            default -> Optional.empty();
        };
    }

    private Optional<Shown> look(VersionId id, List<Rule> rules) {
        try {
            var previews = owner.preview(id);
            return Optional.of(new Shown(versions(rules, is(id)).get(id), owner.look(id), previews));
        } catch (Refused _) {
            return Optional.empty();
        }
    }

    /** Only for a step that was accepted. */
    void after(Step step, Object reply, List<Rule> before, List<Rule> after) {
        onlyWhatTheStepNamed(step, before, after);
        var earlier = approved;
        approved = Optional.empty();
        if (step instanceof Step.AnswerVersion answer && answer.yes() || step instanceof Step.AnswerShown) {
            endsWhatWasShown(shown.orElseThrow());
        }
        switch (step) {
            case Step.AnswerVersion answer when answer.yes() -> approved = shown;
            case Step.AnswerShown answer when answer.shownPublic() -> {
                count("yes, shown as public");
                compare(shown.orElseThrow());
            }
            case Step.AnswerShown _ -> approved = shown;
            case Step.AllowInPublic allow -> {
                compare(shown.orElseThrow());
                earlier.filter(yes -> yes.version().id().equals(allow.version()))
                        .ifPresent(this::compare);
            }
            case Step.WriteAndApprove write -> {
                count(write.rule().isPresent() ? "wrote a version" : "wrote a rule");
                if (write.shownPublic()) {
                    count("wrote, shown as public");
                }
            }
            case Step.NoToMany many -> {
                var refused = ((Map<?, ?>) reply).size();
                countIf(refused > 0, "no to many: not rejected");
                countIf(Set.copyOf(many.versions()).size() > refused, "no to many: rejected");
            }
            default -> {
                // Nothing more to count.
            }
        }
    }

    private void endsWhatWasShown(Shown before) {
        var approval = owner.history().reversed().stream().map(Entry::act)
                .filter(Act.Approved.class::isInstance).map(Act.Approved.class::cast).findFirst().orElseThrow();
        var look = before.look();
        assertEquals(before.version().id(), approval.version(), "what was approved");
        assertEquals(Stream.concat(look.inForce().stream(), look.ends().stream().map(Look.Named::version))
                .map(Version::id).collect(toSet()), approval.replaced(), "what the yes replaced");
        assertEquals(look.outdates().stream().map(other -> other.version().id()).collect(toSet()),
                approval.outdated(), "what the yes outdated");
        countIf(!look.outdates().isEmpty(), "yes that outdates in another rule");
    }

    private static void onlyWhatTheStepNamed(Step step, List<Rule> before, List<Rule> after) {
        Map<VersionId, Content> named = switch (step) {
            case Step.AnswerVersion answer when answer.yes() -> contents(before, is(answer.version()));
            case Step.AnswerShown answer -> contents(before, is(answer.version()));
            case Step.WriteAndApprove write -> Map.of(write.id(), write.content());
            default -> Map.of();
        };
        Set<VersionId> allowed = switch (step) {
            case Step.AllowInPublic allow -> Set.of(allow.version());
            case Step.AnswerShown answer when answer.shownPublic() -> Set.of(answer.version());
            case Step.WriteAndApprove write when write.shownPublic() -> Set.of(write.id());
            default -> Set.of();
        };

        Predicate<Version> inForce = version -> version.state() == State.IN_FORCE;
        assertEquals(named, contents(after, inForce.and(notIn(before, inForce))), "what came into force");
        Predicate<Version> isPublic = version -> version.publicPermission().isPresent();
        assertEquals(allowed, versions(after, isPublic.and(notIn(before, isPublic))).keySet(),
                "what was approved for public projects");
    }

    private static Predicate<Version> is(VersionId id) {
        return version -> version.id().equals(id);
    }

    private static Predicate<Version> notIn(List<Rule> rules, Predicate<Version> wanted) {
        var known = versions(rules, wanted).keySet();
        return version -> !known.contains(version.id());
    }

    private static Map<VersionId, Content> contents(List<Rule> rules, Predicate<Version> wanted) {
        return versions(rules, wanted).values().stream().collect(toMap(Version::id, Version::content));
    }

    private static Map<VersionId, Version> versions(List<Rule> rules, Predicate<Version> wanted) {
        return rules.stream().flatMap(rule -> rule.versions().stream()).filter(wanted)
                .collect(toMap(Version::id, version -> version));
    }

    /**
     * Compares with what each public project gets now. On a copy, so that the history stays as it is, also with a
     * public project that is made only now, and with every private project made public.
     */
    private void compare(Shown before) {
        var id = before.version().id();
        var copy = copy();
        var publicProjects = owner.projects().stream().filter(Project::isPublic).map(Project::id).collect(toSet());
        owner.projects().stream().filter(project -> !project.isPublic())
                .forEach(project -> copy.forOwner(reader).setPublic(project.id(), true));
        var named = before.previews().stream().flatMap(preview -> preview.projects().stream()).collect(toSet());
        switch (before.version().content().reach()) {
            case Reach.OneProject one -> assertEquals(Set.of(one.project()), named, "the project of the preview");
            case Reach.AllProjects _ -> {
                var expected = owner.projects().stream().filter(project -> project.isPublic()
                        || !given(copy, project.id(), id).equals(given(copy, LATER, id))
                        || canAppearOnlyIn(project.id(), before)).map(Project::id).collect(toSet());
                assertEquals(expected, named, "the projects of the preview");
                countIf(!publicProjects.containsAll(named), "preview for all that names a private project");
            }
        }

        for (var preview : before.previews()) {
            for (var project : preview.projects()) {
                assertEquals(Optional.of(preview.rule()),
                        given(publicProjects.contains(project) ? kiblet : copy, project, id),
                        "the preview for " + project);
            }
            assertEquals(before.version().content().links().stream()
                            .filter(link -> !preview.rule().content().links().contains(link)).toList(),
                    preview.leftOut().stream().map(Preview.LeftOut::link).toList(), "the links left out");
            preview.leftOut().forEach(link -> count("left out, can appear: " + link.canAppear()));
        }
        if (before.version().content().reach() instanceof Reach.AllProjects) {
            var later = before.previews().stream().filter(preview -> preview.projects().isEmpty()).findFirst();
            var rule = given(copy, LATER, id).orElseThrow();
            assertEquals(rule, later.or(() -> before.previews().stream()
                    .filter(preview -> preview.rule().equals(rule)).findFirst()).map(Preview::rule).orElse(null),
                    "the preview for a project made later");
        }

        count(before.version().state() == State.WAITING ? "preview of one that waited" : "preview of one in force");
        countIf(before.version().state() == State.WAITING && before.version().content().links().stream()
                .anyMatch(link -> link instanceof Link.Replaces replaces && replaces.part().isEmpty()
                        && endedWith(before, replaces.version())), "preview of one that replaces another");
    }

    /** True if a link is left out only until something that applies to this project alone is approved. */
    private boolean canAppearOnlyIn(ProjectId project, Shown before) {
        var there = versions(owner.rules(), version -> version.content().reach().equals(new Reach.OneProject(project))
                && (version.state() == State.WAITING || version.state() == State.IN_FORCE)).keySet();
        return before.version().content().links().stream()
                .anyMatch(link -> link instanceof Link.Replaces replaces && there.contains(replaces.version()));
    }

    /** True if the yes ended this version, so the link is not one that was only kept. */
    private boolean endedWith(Shown yes, VersionId old) {
        return owner.history().stream().map(Entry::act)
                .anyMatch(act -> act instanceof Act.Approved approval
                        && approval.version().equals(yes.version().id()) && approval.replaced().contains(old));
    }

    private Optional<GivenRule> given(Kiblet from, ProjectId project, VersionId version) {
        return from.forProject(project, reader).rules().stream().filter(rule -> rule.version().equals(version))
                .findFirst();
    }

    /**
     * The same history in a store of its own, with one more public project. Who proposed something is not kept: it
     * decides what a project may name, not what it gets.
     */
    private Kiblet copy() {
        var store = new MemoryStore();
        for (var entry : owner.history()) {
            store.change(new Owner(new Identity(entry.by().name(), Identity.Kind.PERSON)), changes -> {
                changes.add(entry.at(), entry.act());
                return null;
            });
        }
        var copy = new Kiblet(store, () -> Instant.EPOCH, UUID::randomUUID);
        copy.forOwner(reader).makeProject(LATER, "Later", Set.of());
        copy.forOwner(reader).setPublic(LATER, true);
        return copy;
    }

    private void count(String what) {
        counts.merge(what, 1, Integer::sum);
    }

    private void countIf(boolean happened, String what) {
        if (happened) {
            count(what);
        }
    }
}
