// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.EVERYWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.IN_APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.content;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What the owner finds by words. */
class SearchTest {

    private static final int ALL = 100;

    private final MemoryStore store = new MemoryStore();
    private final DeskFixture desks = new DeskFixture(store);
    private final OwnerDesk owner = desks.owner;

    private OwnProposal sent(String text, String... searchWords) {
        return desks.apple.proposeRule(content(text, IN_APPLE), List.of(searchWords), (_, _) -> { }).own();
    }

    private List<String> found(String words) {
        return shown(owner.search(words, 0, ALL));
    }

    /** Each rule in the order found, with the numbers and states of its versions. */
    private static List<String> shown(List<Rule> rules) {
        return rules.stream().map(rule -> rule.versions().getFirst().content().text() + rule.versions().stream()
                .map(version -> " " + version.number() + " " + version.state()).toList()).toList();
    }

    /** issue 28, criterion 1. */
    @Test
    void aRuleInEachStateIsFoundAndSaysItsState() {
        sent("waits", "zuivel", "dairy");
        owner.yes(sent("in force", "zuivel", "dairy").version());
        owner.no(sent("rejected", "zuivel", "dairy").version());
        var ended = sent("withdrawn", "zuivel", "dairy").version();
        owner.yes(ended);
        owner.withdraw(ended);
        var replaced = sent("replaced", "zuivel", "dairy").version();
        owner.yes(replaced);
        desks.inForce("takes its place", EVERYWHERE, DeskFixture.whole(replaced));

        for (var words : List.of("zuivel", "Dairy?")) {
            // They fit equally well, so what is in force comes first, then what waits, then the last one stored.
            assertEquals(List.of("in force[ 1 IN_FORCE]", "waits[ 1 WAITING]", "replaced[ 1 REPLACED]",
                    "withdrawn[ 1 WITHDRAWN]", "rejected[ 1 REJECTED]"), found(words));
        }
        // Without search words by its text.
        assertEquals(List.of("takes its place[ 1 IN_FORCE]"), found("places"));
        assertEquals(List.of(), found("botervloot"));
        assertEquals(List.of(), found(" ?! "));
    }

    @Test
    void anEarlierSearchWordStillFindsTheRuleAfterTheOwnerChangedItsText() {
        var proposal = sent("first", "zuivel");
        owner.proposeVersion(proposal.rule(), content("changed before the yes", IN_APPLE));
        assertEquals(List.of("changed before the yes[ 2 WAITING]"), found("zuivel"));

        owner.yes(owner.search("zuivel", 0, 1).getFirst().versions().getFirst().id());
        desks.inForce(new Proposal(proposal.rule(), proposal.version(), 1), "changed later", IN_APPLE);
        assertEquals(List.of("changed later[ 3 IN_FORCE]"), found("zuivel"));
    }

    @Test
    void aRuleWithManyVersionsIsOneHitWithWhatCountsNow() {
        var first = desks.inForce("walnoot one", IN_APPLE);
        IntStream.rangeClosed(2, 30).forEach(number ->
                owner.proposeVersion(first.rule(), content("walnoot " + number, IN_APPLE)));
        assertEquals(List.of("walnoot one[ 1 IN_FORCE,  30 WAITING]"), found("walnoot"));

        owner.withdraw(first.version());
        assertEquals(List.of("walnoot 30[ 30 OUTDATED]"), found("walnoot"));
    }

    @Test
    void aPartOfTheListReadsOnlyItsRules() {
        IntStream.range(0, 12).forEach(number -> sent("walnoot " + number));
        var all = found("walnoot");
        assertEquals(12, all.size());
        var read = new ArrayList<String>();
        var desk = new Kiblet(WatchedStore.of(store, (question, _) -> read.add(question)), () -> Instant.EPOCH,
                UUID::randomUUID).forOwner(DeskFixture.ALICE);

        assertEquals(all.subList(5, 8), shown(desk.search("walnoot", 5, 3)));
        assertEquals(Stream.concat(Stream.of("find"), Stream.of("now", "now", "now")).toList(), read);
        assertEquals(all.subList(10, 12), shown(desk.search("walnoot", 10, 3)));
        assertEquals(List.of(), desk.search("walnoot", 12, 3));
        assertEquals(List.of(), desk.search("walnoot", Long.MAX_VALUE, 3));
    }
}
