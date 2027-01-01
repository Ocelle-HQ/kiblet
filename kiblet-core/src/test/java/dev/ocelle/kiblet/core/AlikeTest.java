// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.against;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What a proposal of a project may look like, and that this list shows nothing hidden. */
class AlikeTest {

    private static final String WORDS = "Sort the walnoot before the vlinder.";
    private static final Limit NO_LIMIT = (_, _) -> { };

    private final MemoryStore store = new MemoryStore();
    private final DeskFixture desks = new DeskFixture(store);
    private final OwnerDesk owner = desks.owner;
    private final ProjectDesk apple = desks.apple;
    private final AtomicInteger searches = new AtomicInteger();

    private static Proposed propose(ProjectDesk desk, String text, String... searchWords) {
        return desk.proposeRule(content(text, IN_APPLE), List.of(searchWords), NO_LIMIT);
    }

    /** Without identifiers, which differ if something hidden got some. */
    private static List<String> lines(Proposed proposed) {
        return proposed.alike().stream()
                .map(own -> own.content().text() + " " + own.number() + " " + own.state()).toList();
    }

    @Test
    void whatTheProjectGetsAndWhatItProposedIsListed() {
        desks.inForce("Keep each walnoot with its vlinder.", EVERYWHERE);
        apple.proposeRule(content("Never sort a walnoot before a vlinder.", EVERYWHERE));
        apple.proposeRule(content("Paint the lantaarn.", IN_APPLE));
        owner.proposeRule(content(WORDS, IN_APPLE));
        desks.banana.proposeRule(content(WORDS, EVERYWHERE));
        var before = apple.rules();
        var entries = owner.history().size();

        var proposed = propose(apple, WORDS);

        assertTrue(proposed.own().stored());
        assertEquals(List.of("Never sort a walnoot before a vlinder. 1 WAITING",
                "Keep each walnoot with its vlinder. 1 APPROVED"), lines(proposed));
        // The list is advice.
        assertEquals(before, apple.rules());
        assertEquals(entries + 1, owner.history().size());
    }

    @Test
    void theRuleOfTheProposalIsNeverListed() {
        var first = propose(apple, WORDS);
        assertEquals(List.of(), first.alike());

        var second = apple.proposeVersion(first.own().rule(), content(WORDS + " Always.", IN_APPLE), List.of(),
                NO_LIMIT);
        assertTrue(second.own().stored());
        assertEquals(List.of(), second.alike());

        assertEquals(List.of(WORDS + " Always. 2 WAITING"), lines(propose(apple, "A walnoot and a vlinder.")));
    }

    @Test
    void atMostTenAreListed() {
        for (var number = 0; number < 12; number++) {
            desks.inForce(WORDS + " Number" + number, EVERYWHERE);
        }

        assertEquals(IntStream.range(2, 12).mapToObj(number -> WORDS + " Number" + number + " 1 APPROVED").toList()
                .reversed(), lines(propose(apple, WORDS)));
    }

    @Test
    void theSearchWordsOfANewProposalCountInItsQuestion() {
        desks.inForce(WORDS, EVERYWHERE);

        assertEquals(List.of(WORDS + " 1 APPROVED"), lines(propose(apple, "Something else.", "walnoot", "vlinder")));
        // The reason of the proposal is not in its question.
        assertEquals(List.of(), apple.proposeRule(new Content("Another thing.", WORDS, null, IN_APPLE, Set.of(),
                Set.of(), List.of()), List.of(), NO_LIMIT).alike());
    }

    /** Only 50 words of a question count, so after a long text the search words would be lost. */
    @Test
    void theSearchWordsComeBeforeALongText() {
        desks.inForce(WORDS, EVERYWHERE);
        var text = IntStream.rangeClosed(1, 60).mapToObj(number -> "word" + number).collect(Collectors.joining(" "));

        assertEquals(List.of(WORDS + " 1 APPROVED"), lines(propose(apple, text, "walnoot", "vlinder")));
    }

    /** issue 28: the text and the reason of a rule of others count, its search words do not. */
    @Test
    void theSearchWordsOfOthersFindNothing() {
        var theirs = desks.banana.proposeRule(new Content("Paint it.", "A lantaarn is on a zeilboot.", null, EVERYWHERE,
                Set.of(), Set.of(), List.of()), List.of("walnoot", "vlinder"), NO_LIMIT).own();
        owner.yes(theirs.version());

        assertEquals(List.of(), propose(apple, "walnoot vlinder").alike());
        assertEquals(List.of("Paint it. 1 APPROVED"), lines(propose(apple, "zeilboot lantaarn")));
        // Its own do.
        propose(apple, "Own.", "perzik", "trompet");
        assertEquals(List.of("Own. 1 WAITING"), lines(propose(apple, "perzik trompet")));
    }

    /** Each line is that of the list of proposals. */
    private static void assertAsInTheList(ProjectDesk desk, List<ProposalState> states) {
        var newest = desk.proposals().newest();
        var alike = propose(desk, WORDS).alike();
        assertEquals(states, alike.stream().map(OwnProposal::state).toList());
        for (var line : alike) {
            assertEquals(newest.stream().filter(own -> own.rule().equals(line.rule())).toList(), List.of(line));
        }
    }

    @Test
    void eachLineHasTheStateOfTheListOfProposals() {
        propose(apple, WORDS + " One waits.");
        owner.no(propose(apple, WORDS + " One is rejected.").own().version());
        var ended = propose(apple, WORDS + " One has ended.").own();
        owner.yes(ended.version());
        owner.withdraw(ended.version());
        owner.yes(propose(apple, WORDS + " One is approved.").own().version());

        assertAsInTheList(apple, List.of(ProposalState.APPROVED, ProposalState.WAITING, ProposalState.ENDED,
                ProposalState.REJECTED));
    }

    private ProjectDesk countingSearches() {
        return new Kiblet(WatchedStore.of(store, (question, _) -> {
            if (question.equals("alike")) {
                searches.incrementAndGet();
            }
        }), () -> Instant.EPOCH, UUID::randomUUID).forProject(APPLE, DeskFixture.ROBOT);
    }

    /**
     * A search takes long, and only what is stored counts in the limit of a key. So nothing else may start one, or one
     * key could keep the store busy without an end.
     */
    @Test
    void onlyAProposalThatIsStoredStartsASearch() {
        var desk = countingSearches();
        var rule = propose(desk, WORDS).own().rule();
        desk.proposeVersion(rule, content("Another version.", IN_APPLE), List.of(), NO_LIMIT);
        assertEquals(2, searches.getAndSet(0), "the searches are not counted");

        assertEquals(List.of(), propose(desk, "Another version.").alike(), "a repeat");
        assertEquals(List.of(), desk.proposeVersion(rule, content(WORDS, IN_APPLE), List.of(), NO_LIMIT).alike(),
                "a repeat of an older version");
        assertEquals(0, searches.get(), "after repeats");

        Limit full = (_, _) -> {
            throw new IllegalStateException("the limit is reached");
        };
        var fresh = content("Something new.", IN_APPLE);
        assertThrows(IllegalStateException.class, () -> desk.proposeRule(fresh, List.of(), full));
        assertThrows(IllegalStateException.class, () -> desk.proposeVersion(rule, fresh, List.of(), full));
        var unknown = DeskFixture.NO_RULE;
        for (var refused : List.of(content(" ", IN_APPLE), content("For another.", IN_BANANA),
                content("With a link.", IN_APPLE, new Link.Contradicts(unknown)), content("With another.", IN_APPLE,
                        DeskFixture.whole(DeskFixture.NO_VERSION)),
                new Content("With a kind.", "why", null, IN_APPLE, Set.of(new WorkKind("unknown")), Set.of(),
                        List.of()))) {
            assertThrows(Refused.class, () -> desk.proposeRule(refused, List.of(), NO_LIMIT), refused::text);
            assertThrows(Refused.class, () -> desk.proposeVersion(rule, refused, List.of(), NO_LIMIT), refused::text);
        }
        assertThrows(Refused.class, () -> desk.proposeVersion(unknown, fresh, List.of(), NO_LIMIT));
        var forAll = content("For all.", EVERYWHERE);
        assertThrows(Refused.class, () -> desk.proposeVersion(rule, forAll, List.of(), NO_LIMIT));
        var blank = List.of(" ");
        assertThrows(Refused.class, () -> desk.proposeRule(fresh, blank, NO_LIMIT));
        assertEquals(0, searches.get(), "after refusals");
    }

    /** Also when the rule has all its versions, or the project has no room left. */
    @Test
    void aFullRuleOrProjectStartsNoSearch() {
        var rule = propose(apple, "Version 1.").own().rule();
        IntStream.rangeClosed(2, 200).forEach(number -> apple.proposeVersion(rule,
                content("Version " + number + ".", IN_APPLE)));
        var desk = countingSearches();
        var oneMore = content("Version 201.", IN_APPLE);
        assertEquals(new Reason.TooManyVersions(), assertThrows(Refused.class, () ->
                desk.proposeVersion(rule, oneMore, List.of(), NO_LIMIT)).reason());

        store.change(APPLE, changes -> {
            changes.propose(DeskFixture.NOW, DeskFixture.ROBOT, new Act.Proposed(new RuleId(UUID.randomUUID()),
                    new VersionId(UUID.randomUUID()), 1, content("x".repeat(5_000_000), IN_APPLE), Optional.empty()));
            return null;
        });
        assertEquals(new Reason.TooMuchNotApproved(5_000_000), assertThrows(Refused.class, () ->
                propose(desk, "One more.")).reason());
        assertEquals(0, searches.get());
    }

    /** It would be last if the order knew of the yes: that is what a public project may not hear. */
    @Test
    void aHiddenYesDoesNotMoveARuleAmongEquals() {
        desks.setPublic(APPLE, true);
        var own = IntStream.range(0, 3).mapToObj(number ->
                propose(apple, WORDS + " Number" + number).own()).toList();
        var expected = List.of(WORDS + " Number2 1 WAITING", WORDS + " Number1 1 WAITING",
                WORDS + " Number0 1 WAITING");
        owner.yes(own.getFirst().version());
        assertEquals(expected, lines(propose(apple, "A walnoot and a vlinder.")), "a yes");
        owner.withdraw(own.getFirst().version());
        owner.yes(own.getLast().version());
        owner.withdraw(own.getLast().version());
        assertEquals(expected, lines(propose(apple, "The walnoot or the vlinder.")).stream()
                .filter(line -> line.contains("Number")).toList(), "a withdrawal");
    }

    @Test
    void aHiddenYesLooksLikeNoneAndAHiddenLinkIsLeftOut() {
        var secret = desks.inForce("Secret.", IN_APPLE);
        apple.proposeRule(content(WORDS + " With a link.", IN_APPLE, against(secret)));
        desks.setPublic(APPLE, true);
        var hidden = desks.yes(apple.proposeRule(content(WORDS + " With a source.", IN_APPLE,
                new Link.ComesFrom("a private talk"))));
        assertAsInTheList(apple, List.of(ProposalState.WAITING));

        // Now the project knows of a version of this rule that was in force.
        desks.released(desks.inForce(hidden, "Nothing of that.", IN_APPLE));
        var newest = apple.proposeVersion(hidden.rule(), content("Nothing of that either.", IN_APPLE));
        assertEquals(List.of("Nothing of that. 2 APPROVED", WORDS + " 1 WAITING"),
                lines(propose(apple, "walnoot vlinder")));
        owner.withdraw(owner.rule(hidden.rule()).versions().get(1).id());

        // Only an older own version has the words, and the line is that of the newest one.
        var line = propose(apple, "vlinder walnoot").alike().stream()
                .filter(own -> own.rule().equals(hidden.rule())).toList();
        assertEquals(List.of(newest.version()), line.stream().map(OwnProposal::version).toList());
        assertEquals(List.of(ProposalState.ENDED), line.stream().map(OwnProposal::state).toList());
    }

    /** The version that it knows of was read for the proposal, and is not in what the search gives. */
    @Test
    void aHiddenYesAfterAVersionThatItGotHasEnded() {
        desks.setPublic(APPLE, true);
        var first = desks.released(desks.yes(apple.proposeRule(content("At first.", IN_APPLE))));
        owner.yes(apple.proposeVersion(first.rule(), content(WORDS + " A second one.", IN_APPLE)).version());

        assertAsInTheList(apple, List.of(ProposalState.ENDED));
    }

    // Two desks that differ in something hidden

    private static final List<String> SHOWN = List.of("vlinder trompet", "walnoot perzik", "kapstok zeilboot",
            "kapstok perzik", "kapstok perzik and more", "zeilboot perzik", "zeilboot perzik and more",
            "perzik lantaarn one", "perzik lantaarn two", "perzik lantaarn six", "perzik lantaarn ten",
            "perzik lantaarn red");
    private static final String QUESTION = "walnoot perzik kapstok zeilboot lantaarn vlinder trompet";
    /** Better than all, and enough to make a rare word a common one. */
    private static final List<String> HIDDEN = Stream.of(List.of("vlinder trompet kapstok"),
            Collections.nCopies(4, "walnoot"), Collections.nCopies(20, "nothing")).flatMap(List::stream).toList();
    private static final Consumer<DeskFixture> NOTHING = _ -> { };

    /** What a public project hears of what it may see, with something else done half way. */
    private static List<List<String>> heard(Consumer<DeskFixture> hide) {
        var twin = new DeskFixture();
        twin.setPublic(APPLE, true);
        var own = twin.apple.proposeRule(content("Own, zeilboot and kapstok.", IN_APPLE));
        SHOWN.subList(0, 6).forEach(text -> twin.released(twin.inForce(text, EVERYWHERE)));
        hide.accept(twin);
        SHOWN.subList(6, 12).forEach(text -> twin.released(twin.inForce(text, EVERYWHERE)));
        assertEquals(1, own.number());
        return Stream.of(QUESTION, "kapstok zeilboot", "walnoot lantaarn", QUESTION)
                .map(text -> lines(propose(twin.apple, text))).toList();
    }

    private static OwnProposal own(DeskFixture twin) {
        return twin.apple.proposals().newest().getFirst();
    }

    /** issue 28, criteria 4 and 5. */
    @Test
    void nothingHiddenChangesTheListOrItsOrder() {
        var expected = heard(NOTHING);
        assertEquals(10, expected.getFirst().size());
        assertTrue(expected.get(1).contains("Own, zeilboot and kapstok. 1 WAITING"), expected::toString);

        assertEquals(expected, heard(twin -> HIDDEN.forEach(text -> twin.inForce(text, EVERYWHERE))),
                "rules without a permission");
        assertEquals(expected, heard(twin -> HIDDEN.forEach(text ->
                twin.released(twin.inForce(text, IN_BANANA)))), "rules of another project");
        assertEquals(expected, heard(twin -> HIDDEN.forEach(text ->
                twin.banana.proposeRule(content(text + " for all", EVERYWHERE)))), "proposals of another project");
        assertEquals(expected, heard(twin -> HIDDEN.forEach(text ->
                twin.owner.withdraw(twin.released(twin.inForce(text, EVERYWHERE)).version()))),
                "a permission that came and went");
        assertEquals(heard(twin -> {
            twin.setPublic(APPLE, false);
            twin.setPublic(APPLE, true);
        }), heard(twin -> {
            twin.setPublic(APPLE, false);
            HIDDEN.forEach(text -> twin.apple.proposeRule(content(text, IN_APPLE), List.of(QUESTION.substring(0, 50)),
                    NO_LIMIT));
            twin.setPublic(APPLE, true);
        }), "what it proposed before it was public");
    }

    @Test
    void aHiddenYesAndWhatFollowsItChangeNothing() {
        var expected = heard(NOTHING);
        assertEquals(expected, heard(twin -> twin.owner.yes(own(twin).version())), "a yes");
        assertEquals(expected, heard(twin -> {
            twin.owner.yes(own(twin).version());
            twin.owner.withdraw(own(twin).version());
        }), "a withdrawal");
        assertEquals(expected, heard(twin -> {
            var own = own(twin);
            twin.owner.yes(own.version());
            twin.inForce(new Proposal(own.rule(), own.version(), 1), "walnoot vlinder trompet", IN_APPLE);
        }), "a newer version");
    }

    /** An older own version has the words, and the newest has not. */
    @Test
    void aHiddenYesOnAnOlderVersionChangesNeitherTheLineNorItsPlace() {
        assertEquals(heard(twin -> fourVersions(twin, false)), heard(twin -> fourVersions(twin, true)));
        assertTrue(heard(twin -> fourVersions(twin, true)).get(1).contains("Nothing of that. 3 ENDED"));
    }

    private static void fourVersions(DeskFixture twin, boolean isApproved) {
        var own = own(twin);
        if (isApproved) {
            twin.owner.yes(own.version());
        }
        var second = twin.released(twin.inForce(new Proposal(own.rule(), own.version(), 1), "In force.", IN_APPLE));
        twin.apple.proposeVersion(own.rule(), content("Nothing of that.", IN_APPLE));
        twin.owner.withdraw(second.version());
    }

    /** issue 28, criterion 5: with other search words of others, the same list. */
    @Test
    void theSearchWordsOfAnotherProjectChangeNothing() {
        assertEquals(heard(twin -> sentByBanana(twin, List.of())),
                heard(twin -> sentByBanana(twin, List.of("walnoot", "vlinder", "trompet", "kapstok"))));
    }

    private static void sentByBanana(DeskFixture twin, List<String> searchWords) {
        var theirs = twin.banana.proposeRule(content("perzik lantaarn of banana", EVERYWHERE), searchWords, NO_LIMIT)
                .own();
        twin.owner.yes(theirs.version());
        twin.owner.allowInPublic(theirs.version());
    }
}
