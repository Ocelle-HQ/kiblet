// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.map.MapView.JoinedBy;
import dev.ocelle.kiblet.core.map.MapView.RuleCounts;
import dev.ocelle.kiblet.core.map.MapView.SaidBy;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A rule in the overview, without its whole texts.
 *
 * @param isCurrent whether a version of it is in force or waits
 * @param itemsUsed how many items it comes from
 * @param clashes how many rules it clashes with
 * @param versions those in force and waiting, or else the newest, sorted by number
 */
public record OverviewRule(RuleId rule, boolean isCurrent, int itemsUsed, int clashes, List<ShortVersion> versions) {

    public OverviewRule {
        Objects.requireNonNull(rule, "rule");
        versions = List.copyOf(versions);
    }

    /** {@code hiddenCharacters} is about the whole content, as in {@link HiddenCharacters#in(Content)}. */
    public record ShortVersion(VersionId id, int number, State state, Priority priority, Reach reach,
            Set<WorkKind> kinds, Set<Reason.Field> hiddenCharacters, Beginning text, Optional<Beginning> source) {

        public ShortVersion {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(state, "state");
            Objects.requireNonNull(priority, "priority");
            Objects.requireNonNull(reach, "reach");
            kinds = Set.copyOf(kinds);
            hiddenCharacters = Set.copyOf(hiddenCharacters);
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(source, "source");
        }

        private static ShortVersion of(Version version) {
            var content = version.content();
            var source = content.links().stream().filter(Link.ComesFrom.class::isInstance)
                    .map(link -> Beginning.of(((Link.ComesFrom) link).text())).findFirst();
            return new ShortVersion(version.id(), version.number(), version.state(), content.priority(),
                    content.reach(), content.kinds(), HiddenCharacters.in(content), Beginning.of(content.text()), source);
        }
    }

    /** The first 200 characters (code points) of a text, or all of it if it is not longer. */
    public record Beginning(String text, boolean isCut) {

        private static final int LENGTH = 200;

        public Beginning {
            Objects.requireNonNull(text, "text");
        }

        static Beginning of(String whole) {
            return whole.codePointCount(0, whole.length()) <= LENGTH ? new Beginning(whole, false)
                    : new Beginning(whole.substring(0, whole.offsetByCodePoints(0, LENGTH)), true);
        }
    }

    /** Another rule that a rule clashes with, and which of the two says so. */
    public record Clash(OverviewRule other, SaidBy saidBy) {
        public Clash {
            Objects.requireNonNull(other, "other");
            Objects.requireNonNull(saidBy, "saidBy");
        }
    }

    /** A rule that hangs on an item, and how: as {@link dev.ocelle.kiblet.core.map.MapView.Hanging}. */
    public record Hanging(OverviewRule rule, int steps, Optional<RuleId> from, JoinedBy by) {
        public Hanging {
            Objects.requireNonNull(rule, "rule");
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(by, "by");
        }
    }

    /** @param now the rule with its versions in force and waiting, or else the newest */
    static OverviewRule of(RuleCounts counts, Rule now) {
        return new OverviewRule(counts.rule(), now.versions().stream().anyMatch(version ->
                version.state() == State.IN_FORCE || version.state() == State.WAITING),
                counts.itemsUsed(), counts.clashes(), now.versions().stream().map(ShortVersion::of).toList());
    }
}
