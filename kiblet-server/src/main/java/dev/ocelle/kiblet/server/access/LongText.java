// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.server.problem.Problem;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Content of up to 262,144 bytes, for an address that takes it as {@code @RequestBody}. {@link LongTexts} has checked
 * that it is UTF-8 and was sent as JSON. Whether it is JSON is for the address to find out: a JSON reader refuses a
 * mark for the order of bytes at the beginning, which stays in the text.
 *
 * @param utf8 empty after {@link #with}
 */
public record LongText(AtomicReference<ByteBuffer> utf8) {

    static final Duration LONGEST_WAIT = Duration.ofSeconds(10);
    /** For the whole server. To hold many long texts is safe; to read them all at once ends a small server. */
    static final Semaphore PLACES = new Semaphore(2, true);

    private static final int SHORT = 16_384;

    /**
     * Gives the text to the work, once. Long content waits for its turn first; if that takes too long, the work does
     * not run, and the answer is that of a busy store. Give back only something small, because it stays in memory when
     * the next one has its turn, and do not wait for the store inside, because everybody else waits meanwhile.
     * Catch what a JSON reader throws and answer 400: outside, it becomes a 500, and the log gets words of the content.
     */
    public <T> T with(Function<String, T> work) {
        return with(LONGEST_WAIT, work);
    }

    <T> T with(Duration longest, Function<String, T> work) {
        if (stillThere(utf8.get()).remaining() <= SHORT) {
            return work.apply(text());
        }
        takePlace(longest);
        try {
            return work.apply(text());
        } finally {
            PLACES.release();
        }
    }

    private static void takePlace(Duration longest) {
        try {
            if (PLACES.tryAcquire(longest.toNanos(), TimeUnit.NANOSECONDS)) {
                return;
            }
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
        throw Problem.storageFailed();
    }

    /** Spring keeps this record until the answer is sent, so the bytes leave it before the work begins. */
    private String text() {
        var bytes = stillThere(utf8.getAndSet(null));
        return new String(bytes.array(), bytes.position(), bytes.remaining(), StandardCharsets.UTF_8);
    }

    private static ByteBuffer stillThere(ByteBuffer bytes) {
        if (bytes == null) {
            throw new IllegalStateException("the text was already given");
        }
        return bytes;
    }
}
