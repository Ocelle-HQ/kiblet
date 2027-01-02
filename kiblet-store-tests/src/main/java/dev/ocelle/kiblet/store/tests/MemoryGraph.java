// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.graph.ItemLine;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.MapView.Position;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** A graph in memory, for tests. It keeps what the parts have and counts everything anew for each {@link #map}. */
public final class MemoryGraph implements Graph {

    private final List<SourceKey> configured;
    private final Map<ItemId, ItemLine> items = new HashMap<>();
    private final Map<RuleId, RuleLine> rules = new HashMap<>();
    private Set<ProjectId> projects = Set.of();
    private Position position = new Position(0, false);

    public MemoryGraph(List<SourceKey> configured) {
        this.configured = List.copyOf(configured);
    }

    @Override
    public void put(Part part) {
        part.items().forEach(item -> items.put(item.item().id(), item));
        part.rules().forEach(rule -> rules.put(rule.rule(), rule));
        projects = part.projects();
        position = new Position(part.upTo().upTo(), part.isNewest());
    }

    @Override
    public MapView map() {
        return new MemoryMap(position, projects, items.values(),
                rules.values().stream().map(this::withItemsThatCame).toList(), configured);
    }

    private RuleLine withItemsThatCame(RuleLine rule) {
        return new RuleLine(rule.rule(), rule.place(), rule.current(),
                rule.comesFrom().stream().filter(items::containsKey).collect(Collectors.toSet()), rule.contradicts(),
                rule.replacesPartOf());
    }

    @Override
    public void close() {
        // There is nothing to give back.
    }
}
