// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static java.util.stream.Collectors.toSet;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * What a test did with a Kiblet, in a list of its own. It says what the shop gets without asking the classes of
 * Kiblet, and does the same again without what the shop may not see.
 */
final class OwnList {

    static final ProjectId SHOP = new ProjectId("shop");
    static final ProjectId OTHER = new ProjectId("elsewhere");
    static final Reach IN_SHOP = new Reach.OneProject(SHOP);
    static final Reach IN_OTHER = new Reach.OneProject(OTHER);
    static final Reach EVERYWHERE = new Reach.AllProjects();

    private static final List<String> KINDS_OF_SHOP = List.of("kind-a", "kind-b", "kind--c", "kind-d");
    private static final List<String> KINDS_OF_OTHER = List.of("kind-a", "kind-e", "kind-f");
    private static final int CHANGES = 40;

    /** One version and what became of it. */
    static final class Listed {

        final RuleId rule;
        final VersionId id;
        final int number;
        final Content content;
        State state = State.WAITING;
        boolean isAllowedInPublic;

        private Listed(RuleId rule, VersionId id, int number, Content content) {
            this.rule = rule;
            this.id = id;
            this.number = number;
            this.content = content;
        }

        boolean hadYes() {
            return state == State.IN_FORCE || state == State.REPLACED || state == State.WITHDRAWN;
        }

        private Stream<VersionId> replacesAsWhole() {
            return content.links().stream().filter(OwnList::isWhole).map(link -> ((Link.Replaces) link).version());
        }

        @Override
        public String toString() {
            return "version " + number + " " + state + (isAllowedInPublic ? " in public" : "") + " " + content;
        }
    }

    /** A Kiblet on which the steps are done. */
    static final class Server {

        final OwnerDesk owner;
        final ProjectDesk shop;
        private final boolean isTwin;
        private final Deque<UUID> ids = new ArrayDeque<>();

        private Server(boolean isTwin) {
            var kiblet = new Kiblet(new MemoryStore(), () -> Instant.EPOCH, ids::remove);
            owner = kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON));
            shop = kiblet.forProject(SHOP, new Identity("agent", Identity.Kind.AGENT));
            this.isTwin = isTwin;
        }
    }

    final RandomGenerator random;
    final List<Listed> versions = new ArrayList<>();
    /** Each is used once, and none is a part of another. */
    final List<String> words = new ArrayList<>();
    final Server server = new Server(false);
    final List<String> done = new ArrayList<>();
    boolean isPublic;
    Set<String> kinds = Set.of();
    private Set<String> kindsOfOther = Set.of();
    private final List<Consumer<Server>> steps = new ArrayList<>();

    OwnList(RandomGenerator random) {
        this.random = random;
        play("the projects", at -> {
            at.owner.makeProject(SHOP, "Shop", Set.of());
            at.owner.makeProject(OTHER, "Elsewhere", Set.of());
        });
    }

    private void play(String what, Consumer<Server> step) {
        done.add(what);
        step.accept(server);
        steps.add(step);
    }

    /** The same without all that the shop may not see, or with other words where it left a trace. */
    Server twin() {
        var twin = new Server(true);
        steps.forEach(step -> step.accept(twin));
        return twin;
    }

    String word() {
        words.add("w%06dz".formatted(words.size()));
        return words.getLast();
    }

    // Steps

    Listed propose(RuleId known, boolean byShop, Content content) {
        var rule = known == null ? new RuleId(id()) : known;
        var number = 1 + (int) ofRule(rule).count();
        waiting(rule).ifPresent(old -> old.state = State.OUTDATED);
        var listed = new Listed(rule, new VersionId(id()), number, content);
        versions.add(listed);
        play("proposed " + listed.id, at -> {
            if (at.isTwin && isLeftOut(listed)) {
                return;
            }
            var sent = at.isTwin ? inTheTwin(listed) : content;
            if (number > 1) {
                at.ids.add(listed.id.value());
                at.owner.proposeVersion(rule, sent);
                return;
            }
            at.ids.addAll(List.of(rule.value(), listed.id.value()));
            if (byShop && !at.isTwin) {
                at.shop.proposeRule(sent);
            } else {
                at.owner.proposeRule(sent);
            }
        });
        return listed;
    }

    void yes(Listed version) {
        on(version, "yes", at -> at.owner.yes(version.id));
        version.replacesAsWhole().map(this::find).forEach(old -> {
            old.state = State.REPLACED;
            waiting(old.rule).ifPresent(other -> other.state = State.OUTDATED);
        });
        inForce(version.rule).ifPresent(old -> old.state = State.REPLACED);
        version.state = State.IN_FORCE;
    }

    void no(Listed version) {
        on(version, "no", at -> at.owner.no(version.id));
        version.state = State.REJECTED;
    }

    void withdraw(Listed version) {
        on(version, "withdrawn", at -> at.owner.withdraw(version.id));
        waiting(version.rule).ifPresent(other -> other.state = State.OUTDATED);
        version.state = State.WITHDRAWN;
    }

    void allow(Listed version) {
        on(version, "allowed in public", at -> at.owner.allowInPublic(version.id));
        version.isAllowedInPublic = true;
    }

    private void on(Listed version, String what, Consumer<Server> step) {
        play(what + " " + version.id, at -> {
            if (!at.isTwin || !isLeftOut(version)) {
                step.accept(at);
            }
        });
    }

    /** The twin is only what the shop is at the end. */
    void setPublic(boolean now) {
        isPublic = now;
        play(now ? "public" : "private", at -> at.owner.setPublic(SHOP, at.isTwin ? isPublic : now));
    }

    void changeShop(Set<String> now) {
        kinds = now;
        var name = word();
        play("kinds " + now, at -> at.owner.changeProject(SHOP, at.isTwin ? "Shop" : name, workKinds(now)));
    }

    void changeOther(Set<String> now) {
        kindsOfOther = now;
        var name = word();
        play("kinds elsewhere " + now, at -> {
            if (!at.isTwin) {
                at.owner.changeProject(OTHER, name, workKinds(now));
            }
        });
    }

    /** From a version that the shop gets now. */
    void exception(Listed version, boolean isAllowed) {
        var id = id();
        var about = new Case(word(), word());
        var wrong = word();
        var texts = new RequestTexts(word(), word(), Optional.empty());
        play("exception from " + version.id, at -> {
            if (at.isTwin) {
                return;
            }
            at.ids.add(id);
            var answer = at.shop.askException(version.id, about, wrong, texts, _ -> { });
            var waits = assertInstanceOf(AskAnswer.Waits.class, answer);
            if (isAllowed) {
                at.owner.yes(waits.id());
            }
        });
    }

    // What the shop gets

    List<Listed> given() {
        return versions.stream().filter(this::isGiven).toList();
    }

    boolean isGiven(Listed version) {
        return version.state == State.IN_FORCE && isKnown(version);
    }

    /** It is or was in force for the shop, which may know of it. */
    boolean isKnown(Listed version) {
        return version.hadYes() && !version.content.reach().equals(IN_OTHER)
                && (!isPublic || version.isAllowedInPublic);
    }

    boolean isSeen(Link link) {
        return switch (link) {
            case Link.ComesFrom _ -> !isPublic;
            case Link.Contradicts(var rule) -> ofRule(rule).anyMatch(this::isGiven);
            case Link.Replaces(var version, _) -> isKnown(find(version));
        };
    }

    List<Link> linksSeen(Listed version) {
        return version.content.links().stream().filter(this::isSeen).toList();
    }

    // The twin

    /**
     * Whether the shop gets the same without it. Not so if it took away something that the shop got, or if a later
     * version, whose number the shop can see, counted.
     */
    boolean isLeftOut(Listed version) {
        var isWithoutTrace = ofRule(version.rule).noneMatch(one -> isKnown(one)
                || one.hadYes() && one.replacesAsWhole().map(this::find).anyMatch(this::isKnown));
        return isWithoutTrace
                || ofRule(version.rule).noneMatch(one -> one.number >= version.number && one.hadYes());
    }

    private Content inTheTwin(Listed version) {
        var content = version.content;
        if (isGiven(version)) {
            return new Content(content.text(), content.reason(), content.priority(), content.reach(), content.kinds(),
                    content.paths(), linksSeen(version));
        }
        var links = content.links().stream()
                .filter(link -> isWhole(link) && !isLeftOut(find(((Link.Replaces) link).version()))).toList();
        return new Content("Twin of " + version.id.value(), "Twin.",
                content.priority() == Priority.P0 ? Priority.P2 : Priority.P0, content.reach(), Set.of(),
                Set.of("twin/**"), links);
    }

    private static boolean isWhole(Link link) {
        return link instanceof Link.Replaces(_, var part) && part.isEmpty();
    }

    Listed find(VersionId id) {
        return versions.stream().filter(version -> version.id.equals(id)).findFirst().orElseThrow();
    }

    Stream<Listed> ofRule(RuleId rule) {
        return versions.stream().filter(version -> version.rule.equals(rule));
    }

    private Optional<Listed> waiting(RuleId rule) {
        return ofRule(rule).filter(version -> version.state == State.WAITING).findFirst();
    }

    private Optional<Listed> inForce(RuleId rule) {
        return ofRule(rule).filter(version -> version.state == State.IN_FORCE).findFirst();
    }

    static Set<WorkKind> workKinds(Set<String> kinds) {
        return kinds.stream().map(WorkKind::new).collect(toSet());
    }

    // By chance

    /** @param endsPublic what the shop is at the end; it can have changed before */
    static OwnList random(RandomGenerator random, boolean endsPublic) {
        var list = new OwnList(random);
        list.changeShop(list.someOf(KINDS_OF_SHOP));
        list.changeOther(list.someOf(KINDS_OF_OTHER));
        if (random.nextBoolean()) {
            list.setPublic(endsPublic);
        }
        for (var change = 0; change < CHANGES; change++) {
            list.randomStep();
        }
        list.setPublic(endsPublic);
        return list;
    }

    private void randomStep() {
        switch (random.nextInt(20)) {
            case 0, 1, 2, 3, 4 -> propose(null, false, randomContent(null));
            case 5 -> propose(null, true, new Content(text(), word(), null, IN_SHOP, workKinds(someOf(kinds)),
                    Set.of(), List.of()));
            case 6, 7 -> one(_ -> true).ifPresent(old -> propose(old.rule, false, randomContent(old.rule)));
            case 8, 9, 10, 11, 12 -> one(version -> version.state == State.WAITING && version.replacesAsWhole()
                    .allMatch(old -> find(old).state == State.IN_FORCE)).ifPresent(this::yes);
            case 13 -> one(version -> version.state == State.WAITING).ifPresent(this::no);
            case 14 -> one(version -> version.state == State.IN_FORCE).ifPresent(this::withdraw);
            case 15, 16, 17 -> one(version -> version.state == State.IN_FORCE && !version.isAllowedInPublic)
                    .ifPresent(this::allow);
            case 18 -> one(this::isGiven).ifPresent(version -> exception(version, random.nextInt(4) > 0));
            default -> randomProject();
        }
    }

    private void randomProject() {
        switch (random.nextInt(3)) {
            case 0 -> setPublic(!isPublic);
            case 1 -> changeShop(someOf(KINDS_OF_SHOP));
            default -> changeOther(someOf(KINDS_OF_OTHER));
        }
    }

    /** @param own the rule that it is for, which it cannot link to; null for a new one */
    private Content randomContent(RuleId own) {
        var reach = List.of(IN_SHOP, IN_SHOP, IN_SHOP, EVERYWHERE, EVERYWHERE, IN_OTHER).get(random.nextInt(6));
        var from = reach.equals(IN_SHOP) ? kinds : reach.equals(IN_OTHER) ? kindsOfOther
                : Stream.concat(KINDS_OF_SHOP.stream(), KINDS_OF_OTHER.stream()).collect(toSet());
        var links = new ArrayList<Link>();
        if (random.nextInt(3) == 0) {
            links.add(new Link.ComesFrom(word()));
        }
        Predicate<Listed> isOther = version -> !version.rule.equals(own);
        if (random.nextInt(4) == 0) {
            one(isOther).ifPresent(old -> links.add(new Link.Contradicts(old.rule)));
        }
        if (random.nextInt(4) == 0) {
            one(isOther).ifPresent(old -> links.add(new Link.Replaces(old.id, Optional.of(word()))));
        }
        if (random.nextInt(4) == 0) {
            one(isOther.and(old -> old.state == State.IN_FORCE
                    && (reach.equals(EVERYWHERE) || reach.equals(old.content.reach()))))
                    .ifPresent(old -> links.add(new Link.Replaces(old.id, Optional.empty())));
        }
        return new Content(text(), word() + "\n" + word(), random.nextBoolean() ? Priority.P0 : Priority.P2, reach,
                workKinds(random.nextBoolean() ? Set.of() : someOf(from)),
                random.nextInt(4) == 0 ? Set.of(word() + "/**", word()) : Set.of(), links);
    }

    /** Sometimes with a first line that is too long for a title. */
    private String text() {
        return word() + (random.nextInt(3) == 0 ? " \ud83d\ude80".repeat(50) : "") + "\n" + word();
    }

    private Optional<Listed> one(Predicate<Listed> fits) {
        var all = versions.stream().filter(fits).toList();
        return all.isEmpty() ? Optional.empty() : Optional.of(all.get(random.nextInt(all.size())));
    }

    /** In one order, so that a seed gives the same history again. */
    private Set<String> someOf(Collection<String> all) {
        return all.stream().sorted().filter(_ -> random.nextBoolean()).collect(toSet());
    }

    private UUID id() {
        return new UUID(random.nextLong(), random.nextLong());
    }
}
