// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import dev.ocelle.kiblet.core.source.FolderAt;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;

/**
 * One reading of a source, which can be ended from outside. It has a thread of its own. Over HTTPS that is a virtual
 * one, because only there an interrupt ends a wait on a connection. On this computer it is not: a file that hangs
 * when it is opened keeps the carrier of a virtual thread, and with one processor there is no other. An interrupt
 * does not end work, so the work calls {@link #check()}.
 */
class Reading {

    interface Work {
        Optional<FolderAt> run(Reading reading) throws Exception;
    }

    private final FutureTask<Optional<FolderAt>> result;
    private final Thread thread;
    private final CountDownLatch started = new CountDownLatch(1);
    private volatile boolean over;

    Reading(Thread.Builder kind, Work work) {
        result = new FutureTask<>(() -> work.run(this));
        thread = kind.unstarted(result);
    }

    /** Starts the work, and before it the thread that ends it, so that it never runs without a limit. */
    void start(Duration limit) {
        // Not a virtual thread: with one processor that might not run while the work computes.
        Thread.ofPlatform().daemon().start(() -> endAfter(limit));
        try {
            thread.start();
        } finally {
            started.countDown();
        }
    }

    /** Returns when the thread has ended. Throws whatever the work throws. */
    Optional<FolderAt> result() throws Throwable {
        var interrupted = false;
        while (!waitForEnd()) {
            interrupted = true;
            stop();
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
        if (result.state() == FutureTask.State.SUCCESS) {
            return result.resultNow();
        }
        throw result.exceptionNow();
    }

    /** Ends the work soon, at the latest when it checks next. */
    void stop() {
        over = true;
        thread.interrupt();
    }

    boolean isOver() {
        return over;
    }

    /** Throws if the reading has to end. */
    void check() {
        if (over) {
            throw new IllegalStateException("the reading has to end");
        }
    }

    /** Waits for the end of the thread, but not longer than this. */
    boolean waitForEnd(Duration most) throws InterruptedException {
        return thread.join(most);
    }

    /** False if the caller was interrupted. */
    private boolean waitForEnd() {
        try {
            thread.join();
            return true;
        } catch (InterruptedException e) {
            return false;
        }
    }

    private void endAfter(Duration limit) {
        try {
            started.await();
            // Again each second, because a library may have swallowed the interrupt.
            for (var wait = limit; !thread.join(wait); wait = Duration.ofSeconds(1)) {
                stop();
            }
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
