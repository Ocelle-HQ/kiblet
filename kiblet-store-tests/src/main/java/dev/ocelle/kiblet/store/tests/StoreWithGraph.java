// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Samples.ALICE;

import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.Store;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * A store whose overview is answered by a graph, so that the tests of a store test the graph and what the store feeds it
 * with. One graph, for one list of sources, follows from the first change to the last. For another list one is made for
 * each call and filled from the beginning.
 */
final class StoreWithGraph implements Store {

    /** Small, so that even a short story comes in several parts. */
    private static final int AT_ONCE = 10;

    private final Store store;
    private final Function<List<SourceKey>, Graph> graphs;
    private final List<SourceKey> followed;
    private final Graph graph;
    private FeedPosition upTo = FeedPosition.START;

    StoreWithGraph(Store store, Function<List<SourceKey>, Graph> graphs, List<SourceKey> followed) {
        this.store = store;
        this.graphs = graphs;
        this.followed = followed;
        graph = graphs.apply(followed);
        follow();
    }

    /** After each change, so that what comes later cannot hide that the feed missed it. */
    private void follow() {
        var isNewest = false;
        while (!isNewest) {
            var part = store.ask(new Owner(ALICE), view -> view.since(followed, upTo, AT_ONCE));
            graph.put(part);
            upTo = part.upTo();
            isNewest = part.isNewest();
        }
    }

    private <T> T followed(T result) {
        follow();
        return result;
    }

    @Override
    public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
        return store.ask(asker, question);
    }

    @Override
    public <T> T ask(Owner asker, Function<OwnerView, T> question) {
        var made = new ArrayList<Graph>();
        try {
            return store.ask(asker, view -> question.apply(withGraph(view, made)));
        } finally {
            made.forEach(Graph::close);
        }
    }

    /** The view as it is, but for the overview. */
    private OwnerView withGraph(OwnerView view, List<Graph> made) {
        return (OwnerView) Proxy.newProxyInstance(OwnerView.class.getClassLoader(), new Class<?>[] {OwnerView.class},
                (_, method, arguments) -> {
                    if (method.getName().equals("map")) {
                        var configured = ((List<?>) arguments[0]).stream().map(SourceKey.class::cast).toList();
                        return configured.equals(followed) ? graph.map() : filled(view, configured, made).map();
                    }
                    try {
                        return method.invoke(view, arguments);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    private Graph filled(OwnerView view, List<SourceKey> configured, List<Graph> made) {
        var other = graphs.apply(configured);
        made.add(other);
        var part = view.since(configured, FeedPosition.START, AT_ONCE);
        other.put(part);
        while (!part.isNewest()) {
            part = view.since(configured, part.upTo(), AT_ONCE);
            other.put(part);
        }
        return other;
    }

    @Override
    public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
        return followed(store.change(asker, change));
    }

    @Override
    public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
        return followed(store.change(asker, change));
    }

    @Override
    public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
        return followed(store.change(reader, change));
    }

    @Override
    public void close() {
        graph.close();
        store.close();
    }
}
