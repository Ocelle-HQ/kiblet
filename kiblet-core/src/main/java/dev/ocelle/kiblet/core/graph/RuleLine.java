// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.graph;

import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.map.ItemId;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A rule as it stands now, with the links that start at it. The words are those of
 * {@link dev.ocelle.kiblet.core.map.MapView}. A rule that is not current has its place and nothing else.
 *
 * <p>A link can name a rule that is not current, the rule itself, or a rule or an item that only a later part has.
 *
 * @param place greater the later its first version was stored
 * @param current its versions that are in force or wait
 * @param comesFrom the items of its links that count, also of those of older versions
 * @param contradicts the rules that a current version says it contradicts
 * @param replacesPartOf the rules of which a current version replaces a part, whichever version of them it names
 */
public record RuleLine(RuleId rule, long place, List<VersionLine> current, Set<ItemId> comesFrom,
        Set<RuleId> contradicts, Set<RuleId> replacesPartOf) {

    public RuleLine {
        Objects.requireNonNull(rule, "rule");
        current = List.copyOf(current);
        comesFrom = Set.copyOf(comesFrom);
        contradicts = Set.copyOf(contradicts);
        replacesPartOf = Set.copyOf(replacesPartOf);
    }
}
