// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.follow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.follow.HeardStore.Writer;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HeardStoreTest {

    private static final ProjectId SHOP = new ProjectId("shop");
    private static final Identity PERSON = new Identity("Robin Example", Identity.Kind.PERSON);
    private static final Owner OWNER = new Owner(PERSON);
    private static final SourceKey SOURCE = new SourceKey("team", "/made-up/team", "main", "adr",
            Optional.empty());

    private final MemoryStore inner = new MemoryStore();
    private final List<String> heard = new ArrayList<>();
    /** It asks the store, which refuses that inside a change. */
    private final HeardStore store = new HeardStore(inner, writer ->
            heard.add(writer + " " + desk(inner).history().size()));

    private static OwnerDesk desk(Store store) {
        return kiblet(store).forOwner(PERSON);
    }

    private static Kiblet kiblet(Store store) {
        return new Kiblet(store, () -> Instant.EPOCH, UUID::randomUUID);
    }

    @Test
    void everyKindOfWriterIsHeardAfterTheChange() {
        desk(store).makeProject(SHOP, "Shop", Set.of());
        kiblet(store).forProject(SHOP, new Identity("Example agent", Identity.Kind.AGENT)).proposeRule(
                new Content("Use cents.", "Because.", null, new Reach.OneProject(SHOP), Set.of(), Set.of(),
                        List.of()));
        store.change(SOURCE, _ -> "read");

        assertEquals(List.of("OWNER 1", "PROJECT 2", "SOURCE 2"), heard);
    }

    @Test
    void aQuestionARefusalAndAFailedChangeAreNotHeard() {
        desk(inner).makeProject(SHOP, "Shop", Set.of());
        var failed = new StoreFailed("made up", false, null);

        desk(store).projects();
        store.ask(SHOP, view -> view.project());
        assertThrows(Refused.class, () -> desk(store).makeProject(SHOP, "Shop", Set.of()));
        assertSame(failed, assertThrows(StoreFailed.class, () -> store.change(OWNER, _ -> {
            throw failed;
        })));

        assertEquals(List.of(), heard);
    }

    @Test
    void aChangeThatMayHaveBeenStoredIsHeard() {
        var unknown = new StoreFailed("made up", true, null);

        assertSame(unknown, assertThrows(StoreFailed.class, () -> store.change(SHOP, _ -> {
            throw unknown;
        })));

        assertEquals(List.of("PROJECT 0"), heard);
    }

    /** A store that stores each change and then throws this. */
    private Store storingAndThrowing(Throwable thrown) {
        return (Store) Proxy.newProxyInstance(Store.class.getClassLoader(), new Class<?>[] {Store.class},
                (_, method, sent) -> {
                    method.invoke(inner, sent);
                    throw thrown;
                });
    }

    /** With too little memory a store can fail after it has stored. */
    @Test
    void aStoredChangeIsHeardWhateverIsThrownAfterIt() {
        var error = new LinkageError("made up");
        var late = new HeardStore(storingAndThrowing(error), writer -> heard.add(writer.name()));

        assertSame(error, assertThrows(LinkageError.class, () -> desk(late).makeProject(SHOP, "Shop", Set.of())));
        assertSame(error, assertThrows(LinkageError.class, () -> late.change(SHOP, _ -> null)));
        assertSame(error, assertThrows(LinkageError.class, () -> late.change(SOURCE, _ -> null)));

        assertEquals(1, desk(inner).projects().size());
        assertEquals(List.of("OWNER", "PROJECT", "SOURCE"), heard);
    }

    @Test
    void whatTheChangeItselfThrowsAndAKnownFailureAreNotHeard() {
        var error = new LinkageError("made up");
        var failed = new StoreFailed("made up", false, null);
        var failing = new HeardStore(storingAndThrowing(failed), writer -> heard.add(writer.name()));

        assertSame(error, assertThrows(LinkageError.class, () -> store.change(OWNER, _ -> {
            throw error;
        })));
        assertSame(failed, assertThrows(StoreFailed.class, () -> failing.change(OWNER, _ -> null)));

        assertEquals(List.of(), heard);
    }

    @Test
    void whatTheListenerThrowsReachesNobody() {
        var calls = new ArrayList<Writer>();
        var throwing = new HeardStore(inner, writer -> {
            calls.add(writer);
            throw new LinkageError("made up");
        });
        var answer = new Object();
        var unknown = new StoreFailed("made up", true, null);

        assertSame(answer, throwing.change(OWNER, _ -> answer));
        assertSame(answer, throwing.change(SHOP, _ -> answer));
        assertSame(answer, throwing.change(SOURCE, _ -> answer));
        assertSame(unknown, assertThrows(StoreFailed.class, () -> throwing.change(OWNER, _ -> {
            throw unknown;
        })));

        assertEquals(List.of(Writer.OWNER, Writer.PROJECT, Writer.SOURCE, Writer.OWNER), calls);
    }

    @Test
    void answersPassUnchangedAndClosingClosesTheStore() {
        var answer = new Object();

        assertSame(answer, store.ask(OWNER, _ -> answer));
        assertSame(answer, store.ask(SHOP, _ -> answer));
        store.close();

        assertThrows(IllegalStateException.class, () -> inner.ask(OWNER, _ -> answer));
    }
}
