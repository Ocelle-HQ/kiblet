// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.graph;

import dev.ocelle.kiblet.core.ProjectId;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A part of what a store has, for a graph. It holds no text, title, address or person, but in
 * {@link ItemLine#shownFrom}.
 *
 * <p>What comes again takes the place of what came before, with all links that start at it. The links of others that
 * lead to it stay. Nothing ever goes.
 *
 * @param projects all that exist, in each part
 * @param upTo where the next part begins
 * @param isNewest whether nothing was stored after {@code upTo} when this part was read
 */
public record Part(Set<ProjectId> projects, List<ItemLine> items, List<RuleLine> rules, FeedPosition upTo,
        boolean isNewest) {

    public Part {
        projects = Set.copyOf(projects);
        items = List.copyOf(items);
        rules = List.copyOf(rules);
        Objects.requireNonNull(upTo, "upTo");
    }
}
