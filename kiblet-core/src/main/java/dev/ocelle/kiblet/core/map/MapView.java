// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What the owner asks about all rules, what they were made from and where they clash: identifiers and numbers, never a
 * text.
 *
 * <p>A <em>current</em> version is in force or waits, and a current rule has one. A current rule <em>comes from</em> an
 * item if a version of it has a counting link to it: a link counts if its version waits or ever had a yes, and does not
 * if the version was rejected. One that became outdated without an answer goes as the next newer version of its rule
 * that is not outdated, and does not count if there is none. A <em>clash</em> is two different current rules of which a
 * current version of one says that it contradicts the other, whichever of them says it, also if both do.
 *
 * <p>A current rule <em>hangs on</em> an item if it comes from it, if a current version of it replaces a part of a rule
 * that hangs on it, or if it clashes with such a rule. The version that the link names can be any of that rule, also an
 * old one. Only a link that names a part connects, not one that replaces a version as a whole, and none connects a rule
 * with itself. The <em>steps</em> are the fewest connections from the item to the rule, so 1 if it comes from it.
 *
 * <p>Shared: each list comes in parts. {@code after} is the key or the identifier of the last entry of the part before,
 * and {@code most}, at least 1, how many entries come at most. What is not in the list any more keeps its place in the
 * order. So nothing comes twice, and nothing that was there all the time is left out. After an identifier that never
 * existed comes nothing. A key of a group has its place whether it exists or not.
 * <p>Shared: rules come in the order of their first version and items in that of their first entry, the last one that
 * was stored first. Never a time decides.
 * <p>In a change, whether it shows what is added after it was asked for is not promised. Ask for a new one.
 * <p>Adapter: it holds no texts and not all items at once. What it holds grows at most with the current rules, their
 * kinds, links and clashes, not with the pairs of groups. {@link Tally} does the counting for who wants it.
 */
public interface MapView {

    /** By project, with "all projects" as one of them, or by kind of work, with "no kind" as one of them. */
    enum By { REACH, KIND }

    /** {@code upTo}: how many entries the history and the records have together in what the answers contain. */
    record Position(long upTo, boolean isNewest) {}

    record Group(GroupKey key, Numbers numbers) {
        public Group {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(numbers, "numbers");
        }
    }

    record Groups(Numbers total, List<Group> part) {
        public Groups {
            Objects.requireNonNull(total, "total");
            part = List.copyOf(part);
        }
    }

    /** In a pair that exists the first one is the smaller. */
    record PairKey(GroupKey first, GroupKey second) {
        public PairKey {
            Objects.requireNonNull(first, "first");
            Objects.requireNonNull(second, "second");
        }
    }

    /**
     * Two groups with at least one of these. {@code itemsUsed}: items that current rules of both come from.
     * {@code clashes}: those of which one rule is in the one group and the other rule in the other.
     */
    record Pair(PairKey key, int itemsUsed, int clashes) {
        public Pair {
            Objects.requireNonNull(key, "key");
        }
    }

    /** {@code itemsUsed}: the items that it comes from. Both numbers are 0 for a rule that is not current. */
    record RuleCounts(RuleId rule, int itemsUsed, int clashes) {
        public RuleCounts {
            Objects.requireNonNull(rule, "rule");
        }
    }

    /**
     * {@code shownFrom}: the first configured source that reads the place of the item and has an entry of it, or else
     * the source whose entry of it was stored last. {@code inSettings}: whether a configured source reads its place.
     * {@code rules}: how many current rules come from it.
     */
    record ItemRow(Item item, int number, SourceKey shownFrom, boolean inSettings, int rules) {
        public ItemRow {
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(shownFrom, "shownFrom");
        }
    }

    /** Who says it: the rule that was asked about, the other one, or both. */
    enum SaidBy { THIS, OTHER, BOTH }

    record Clash(RuleCounts other, SaidBy saidBy) {
        public Clash {
            Objects.requireNonNull(other, "other");
            Objects.requireNonNull(saidBy, "saidBy");
        }
    }

    /** What joins a rule to the item, or to the rule that it hangs on. */
    enum JoinedBy { COMES_FROM, REPLACES_PART, CLASH }

    /**
     * {@code from}: the rule that it hangs on, one step nearer to the item. Empty for one that comes from the item, and
     * only then is {@code by} {@link JoinedBy#COMES_FROM}.
     */
    record Hanging(RuleCounts rule, int steps, Optional<RuleId> from, JoinedBy by) {
        public Hanging {
            Objects.requireNonNull(rule, "rule");
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(by, "by");
        }
    }

    /**
     * Shared: up to which change all answers of this view are complete, and whether there is none after it. It grows
     * with each stored entry of the history and of a record, and does not move with the configured sources.
     */
    Position position();

    /**
     * Shared: the numbers of the whole choice, and its groups. By reach a group comes for "all projects", for each
     * project that exists and for each that a configured source or a held item names, also with zeros; by kind only one
     * that has a current version. "All projects" or "no kind" is first, then they come by name.
     * <p>Shared: a choice that names a reach has no groups by reach, and one that names a kind or "no kind" none by
     * kind. Asking for them, or for what comes after a key of the other sort, is an {@link IllegalArgumentException},
     * here and for the connections.
     */
    Groups groups(Choice choice, By by, Optional<GroupKey> after, int most);

    /**
     * Shared: the pairs of groups of the choice that have a shared item or a clash, in the order of the first key and
     * then of the second, each in the order of the groups.
     */
    List<Pair> connections(Choice choice, By by, Optional<PairKey> after, int most);

    /** Shared: the current rules with a current version in the choice, the newest first. */
    List<RuleCounts> rules(Choice choice, Optional<RuleId> after, int most);

    /** Shared: one rule, also if it has ended; empty if there is none. */
    Optional<RuleCounts> rule(RuleId rule);

    /** Shared: the items that a rule comes from, the newest first; none for a rule that is not current. */
    List<ItemRow> itemsOf(RuleId rule, Optional<ItemId> after, int most);

    /** Shared: the rules that a rule clashes with, the newest first; none for a rule that is not current. */
    List<Clash> clashesOf(RuleId rule, Optional<RuleId> after, int most);

    /**
     * Shared: the items in places that configured sources read from which no current rule comes, the newest first: of
     * all sources, or only of those for this project or for all projects, and of every kind or only of this one.
     */
    List<ItemRow> itemsWithoutRule(Optional<Reach> reach, Optional<ItemKind> kind, Optional<ItemId> after, int most);

    /** Shared: one item, whether a rule comes from it or not; empty if there is none. */
    Optional<ItemRow> item(ItemId item);

    /** Shared: the current rules that come from an item, the newest first. */
    List<RuleCounts> rulesOf(ItemId item, Optional<RuleId> after, int most);

    /**
     * Shared: the current rules that hang on an item, the newest first whatever their steps, each once with its fewest
     * steps. Without clashes, no clash is followed on the whole way, so a rule can have more steps then, or not hang on
     * the item. The numbers of a rule still count its clashes.
     * <p>Shared: of several rules one step nearer, {@code from} is the newest. If that one is joined both ways,
     * {@code by} is {@link JoinedBy#REPLACES_PART}. None of this depends on {@code after} and {@code most}.
     */
    List<Hanging> hanging(ItemId item, boolean withClashes, Optional<RuleId> after, int most);
}
