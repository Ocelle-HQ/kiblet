// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * What a reading keeps in memory while it holds all records of a folder, for the limits in {@code docs/sources.md}.
 * It is measured after the garbage is gone, when the first entry is about to be stored: then all are compared.
 */
class ReadingMemoryTest {

    private static final int RECORDS = 50;
    private static final int POINTS = 7;
    private static final int SENTENCES = 20;
    /**
     * Bytes for each character of the files, with the collector G1: 3.8 are needed, up to 4.4 were seen on a busy
     * computer, and a second copy of all sentences takes at least 2 more.
     */
    private static final double MOST = 5.0;

    private final MemoryStore store = new MemoryStore();
    private final SourceFixture source = new SourceFixture(store);

    /** issue 37: what is needed to ask again is not kept for records that never got a no. */
    @Test
    void aFirstReadingKeepsLittle() {
        write("active", 0);

        assertKeepsLittle();
    }

    /** issue 37: nor is the past of a record kept after the record is compared. */
    @Test
    void aReadingOfRecordsWithOldAnswersKeepsLittle() {
        for (int version = 0; version < 5; version++) {
            write("draft", version);
            source.readOnce();
            var questions = source.team().questions();
            assertEquals(RECORDS, questions.size());
            questions.forEach(question -> source.owner.answer(question.id(), question.entry(), false));
        }
        write("active", 0);

        assertKeepsLittle();
        assertEquals(RECORDS, source.questions().size());
    }

    /** About 14 KB for each record, in sentences of about 100 characters that no other record has. */
    private void write(String docStatus, int version) {
        for (int number = 1; number <= RECORDS; number++) {
            int record = number;
            source.put(number, docStatus, "Accepted.", IntStream.rangeClosed(1, POINTS).mapToObj(point -> point + ". "
                    + IntStream.range(0, SENTENCES).mapToObj(sentence -> ("Record %d says in version %d under point "
                            + "%d with its sentence %d that the walls of each new house are painted again.")
                            .formatted(record, version, point, sentence)).collect(Collectors.joining(" ")))
                    .collect(Collectors.joining("\n")));
        }
    }

    private void assertKeepsLittle() {
        var kept = new ArrayList<Long>();
        var watched = WatchedStore.of(store, (question, _) -> {
            if (question.equals("noticed") && kept.isEmpty()) {
                kept.add(used());
            }
        });
        var desk = new Kiblet(watched, () -> NOW, UUID::randomUUID,
                List.of(new Source(SourceFixture.TEAM, false, Optional.empty()))).forSource(SourceFixture.TEAM);
        var folder = source.folder();
        long before = used();

        desk.read(folder);

        long characters = source.files.values().stream().mapToLong(file -> file.toString().length()).sum();
        double each = (double) (kept.getFirst() - before) / characters;
        assertTrue(each < MOST, () -> each + " bytes are kept for each character");
    }

    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }
}
