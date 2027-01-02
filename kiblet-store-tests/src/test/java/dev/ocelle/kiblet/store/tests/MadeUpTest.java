// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ReadingDesk;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MadeUpTest {

    /** So the standings are those that the core finds in the text. */
    @Test
    void theCoreReadsTheRecordsAndFindsNothingNewInThem() {
        var made = new MadeUp(MadeUp.Form.MILD, 2, 260, 1);
        var store = new MemoryStore();
        var newest = new HashMap<SourceKey, Map<String, FileAt>>();
        made.each(batch -> {
            batch.storeIn(store);
            if (batch instanceof MadeUp.Entries some) {
                some.entries().forEach(entry -> newest.computeIfAbsent(some.source(), _ -> new HashMap<>())
                        .put(entry.file(), new FileAt.TextFile(entry.file(), entry.text())));
            }
        });
        var kiblet = new Kiblet(store, Instant::now, UUID::randomUUID, made.configured().stream()
                .map(key -> new Source(key, false, Optional.empty())).toList());

        for (var source : made.configured()) {
            assertEquals(new ReadingDesk.Outcome(true, 0, 0, List.of(), false, false),
                    kiblet.forSource(source).read(new FolderAt("revision-3", List.copyOf(newest.get(source).values()))));
        }
    }

    @Test
    void theSameSeedGivesTheSame() {
        assertEquals(batches(1), batches(1));
        assertNotEquals(batches(1), batches(2));
    }

    /** The additional rule with its 200 versions is in neither. */
    @Test
    void theChainAndTheCircleHangOnTheFirstRecord() {
        assertEquals(List.of("5 REPLACES_PART", "4 REPLACES_PART", "3 REPLACES_PART", "2 REPLACES_PART",
                "1 COMES_FROM"), hanging(MadeUp.Form.CHAIN, false));
        assertEquals(List.of("2 CLASH", "3 CLASH", "3 CLASH", "2 CLASH", "1 COMES_FROM"),
                hanging(MadeUp.Form.CIRCLE, true));
        assertEquals(List.of("1 COMES_FROM"), hanging(MadeUp.Form.CIRCLE, false));
    }

    private static List<String> hanging(MadeUp.Form form, boolean withClashes) {
        var made = new MadeUp(form, 5, 260, 1);
        var store = new MemoryStore();
        made.each(batch -> batch.storeIn(store));
        var first = ItemId.ofRecord(made.configured().getFirst(), 1);
        return store.ask(new Owner(Samples.ALICE), view -> view.map(made.configured())
                .hanging(first, withClashes, Optional.empty(), 100).stream()
                .map(hanging -> hanging.steps() + " " + hanging.by()).toList());
    }

    private static List<MadeUp.Batch> batches(long seed) {
        var batches = new ArrayList<MadeUp.Batch>();
        new MadeUp(MadeUp.Form.MILD, 2, 260, seed).each(batches::add);
        return batches;
    }
}
