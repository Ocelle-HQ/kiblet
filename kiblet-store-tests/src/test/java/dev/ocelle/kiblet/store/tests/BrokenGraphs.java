// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.graph.VersionLine;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Graphs with one mistake each. Each is {@link MemoryGraph} but for what it does to a part, or to an answer. */
final class BrokenGraphs {

    private interface Change {
        /** {@code before}: the rules that have come already, each as it came last. */
        RuleLine of(RuleLine rule, Map<RuleId, RuleLine> before);
    }

    private static class Wrong implements Graph {

        private final MemoryGraph graph;
        private final Change change;
        private final Map<RuleId, RuleLine> before = new HashMap<>();

        Wrong(List<SourceKey> configured, Change change) {
            graph = new MemoryGraph(configured);
            this.change = change;
        }

        @Override
        public void put(Part part) {
            graph.put(withRules(part, part.rules().stream().map(rule -> change.of(rule, before)).toList()));
            part.rules().forEach(rule -> before.put(rule.rule(), rule));
        }

        @Override
        public MapView map() {
            return graph.map();
        }

        @Override
        public void close() {
            graph.close();
        }
    }

    private BrokenGraphs() {}

    private static Part withRules(Part part, List<RuleLine> rules) {
        return new Part(part.projects(), part.items(), rules, part.upTo(), part.isNewest());
    }

    private static RuleLine withVersions(RuleLine rule, List<VersionLine> current) {
        return new RuleLine(rule.rule(), rule.place(), current, rule.comesFrom(), rule.contradicts(),
                rule.replacesPartOf());
    }

    private static RuleLine withItems(RuleLine rule, Predicate<ItemId> wanted) {
        return new RuleLine(rule.rule(), rule.place(), rule.current(), only(rule.comesFrom(), wanted),
                rule.contradicts(), rule.replacesPartOf());
    }

    private static RuleLine withOthers(RuleLine rule, Set<RuleId> contradicts, Set<RuleId> replacesPartOf) {
        return new RuleLine(rule.rule(), rule.place(), rule.current(), rule.comesFrom(), contradicts, replacesPartOf);
    }

    private static <T> Set<T> only(Set<T> all, Predicate<T> wanted) {
        return all.stream().filter(wanted).collect(Collectors.toSet());
    }

    private static <T> Set<T> withoutOne(Set<T> links) {
        return links.stream().sorted(Comparator.comparing(Object::toString)).skip(1).collect(Collectors.toSet());
    }

    static Graph leavesOutAnItem(List<SourceKey> configured) {
        return new Wrong(configured, (rule, _) -> withItems(rule, withoutOne(rule.comesFrom())::contains));
    }

    static Graph leavesOutAClash(List<SourceKey> configured) {
        return new Wrong(configured,
                (rule, _) -> withOthers(rule, withoutOne(rule.contradicts()), rule.replacesPartOf()));
    }

    static Graph leavesOutARuleThatIsReplacedInPart(List<SourceKey> configured) {
        return new Wrong(configured,
                (rule, _) -> withOthers(rule, rule.contradicts(), withoutOne(rule.replacesPartOf())));
    }

    static Graph dropsALinkToALaterRule(List<SourceKey> configured) {
        return new Wrong(configured, (rule, before) -> withOthers(rule,
                only(rule.contradicts(), before::containsKey), only(rule.replacesPartOf(), before::containsKey)));
    }

    /** When a rule comes again with another version, only what is new in it stays. */
    static Graph leavesOutWhatAReplacedVersionCameFrom(List<SourceKey> configured) {
        return new Wrong(configured, (rule, before) -> {
            var last = before.get(rule.rule());
            return last == null ? rule : withItems(rule, item -> !last.comesFrom().contains(item));
        });
    }

    static Graph keepsAVersionThatWasReplaced(List<SourceKey> configured) {
        return new Wrong(configured, (rule, before) -> {
            var last = before.getOrDefault(rule.rule(), rule);
            return withVersions(rule,
                    Stream.concat(rule.current().stream(), last.current().stream()).distinct().toList());
        });
    }

    /** What hangs on an item by way of another rule is missing. */
    static Graph leavesOutAStep(List<SourceKey> configured) {
        return new Wrong(configured, (rule, _) -> rule) {
            @Override
            public MapView map() {
                var map = super.map();
                return (MapView) Proxy.newProxyInstance(MapView.class.getClassLoader(), new Class<?>[] {MapView.class},
                        (_, method, arguments) -> {
                            try {
                                var answer = method.invoke(map, arguments);
                                return method.getName().equals("hanging") ? firstStep((List<?>) answer) : answer;
                            } catch (InvocationTargetException e) {
                                throw e.getCause();
                            }
                        });
            }
        };
    }

    private static List<MapView.Hanging> firstStep(List<?> hanging) {
        return hanging.stream().map(MapView.Hanging.class::cast).filter(rule -> rule.from().isEmpty()).toList();
    }

    /** As if an item that comes again were a new one. */
    static Graph losesTheLinksOfAnItemThatComesAgain(List<SourceKey> configured) {
        var items = new HashSet<ItemId>();
        var rules = new HashMap<RuleId, RuleLine>();
        return new Wrong(configured, (rule, _) -> rule) {
            @Override
            public void put(Part part) {
                for (var item : part.items()) {
                    if (!items.add(item.item().id())) {
                        rules.replaceAll((_, rule) -> withItems(rule, other -> !other.equals(item.item().id())));
                    }
                }
                part.rules().forEach(rule -> rules.put(rule.rule(), rule));
                super.put(withRules(part, List.copyOf(rules.values())));
            }
        };
    }
}
