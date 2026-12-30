// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.ReadingDesk;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileFault;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads each source again and again, and says in the log what was noticed. No source is read twice at once, the time
 * between two readings counts from the end of one, and nothing that one reading throws ends another.
 */
final class SourceRunner implements AutoCloseable {

    private static final int THREAD_COUNT = 4;
    /** The most lines about files that one reading writes. */
    private static final int FILE_LINES = 20;
    /** How long closing waits for readings, after they were told to end. */
    private static final Duration PATIENCE = Duration.ofSeconds(2);
    /** The least time after a reading that was over a limit: the next one may fetch as much again, for nothing. */
    private static final Duration AFTER_A_LIMIT = Duration.ofHours(1);
    private static final Logger LOG = LoggerFactory.getLogger(SourceRunner.class);

    /**
     * @param missing the project of the source, if it does not exist at the start
     */
    record Watched(String name, Duration every, Optional<ProjectId> missing, SourceFolder folder, ReadingDesk desk) {}

    final List<Watched> sources;
    private final Runnable endReadings;
    /** It makes its threads only when there is work. */
    final ScheduledThreadPoolExecutor threads = new ScheduledThreadPoolExecutor(THREAD_COUNT,
            Thread.ofPlatform().daemon().name("source-", 1).factory());
    volatile boolean stopping;

    /**
     * @param endReadings ends the readings that are running
     */
    SourceRunner(List<Watched> sources, Runnable endReadings) {
        this.sources = List.copyOf(sources);
        this.endReadings = endReadings;
        threads.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
    }

    void start() {
        for (var source : sources) {
            source.missing().ifPresent(project -> LOG.warn("Source {}: the project {} does not exist yet",
                    source.name(), project.value()));
            new Watch(source).readAfter(Duration.ZERO);
        }
    }

    /** Starts no more readings, ends the running ones, and waits a few seconds at most. */
    @Override
    public void close() {
        stopping = true;
        threads.shutdown();
        endReadings.run();
        try {
            if (!threads.awaitTermination(PATIENCE.toMillis(), TimeUnit.MILLISECONDS)) {
                threads.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** One source, and what is remembered of it until the server stops. */
    private final class Watch {

        private final Watched source;
        private Optional<String> revision = Optional.empty();
        private boolean storeFails;
        /** A failure that began before this start is not new, and is said all the same. */
        private boolean failureSaid;

        Watch(Watched source) {
            this.source = source;
        }

        /** Refused once the server stops, and then nobody asks for the result. */
        void readAfter(Duration wait) {
            threads.schedule(() -> readAfter(read()), wait.toMillis(), TimeUnit.MILLISECONDS);
        }

        /**
         * Throws nothing: an exception would end all later readings of this source.
         *
         * @return the time until the next reading
         */
        private Duration read() {
            try {
                var found = source.folder().newest(revision);
                if (found.isPresent() && !stopping) {
                    var outcome = source.desk().read(found.get());
                    storeFails = false;
                    revision = Optional.of(found.get().revision());
                    say(found.get().revision(), outcome);
                }
            } catch (SourceFailed e) {
                failed(e.failure(), e.getMessage());
                if (e.failure() == Failure.TOO_MUCH || e.failure() == Failure.TOO_SLOW) {
                    return afterALimit();
                }
            } catch (StoreFailed e) {
                if (Stream.iterate((Throwable) e, Objects::nonNull, Throwable::getCause)
                        .anyMatch(OutOfMemoryError.class::isInstance)) {
                    return tooLittleMemory();
                }
                // The source is not to blame, and the same revision is read again.
                notStored(e);
            } catch (OutOfMemoryError e) {
                return tooLittleMemory();
            } catch (Throwable e) {
                // Only the kind: the message of anything unexpected is not known to be free of a key.
                failed(Failure.OTHER, e.getClass().getSimpleName());
            }
            return source.every();
        }

        private Duration tooLittleMemory() {
            failed(Failure.TOO_MUCH, "Java does not have enough memory to compare this folder.");
            return afterALimit();
        }

        private Duration afterALimit() {
            return source.every().compareTo(AFTER_A_LIMIT) < 0 ? AFTER_A_LIMIT : source.every();
        }

        private void failed(Failure failure, String why) {
            // The next good reading is then a complete one, which also stores that the failure is over.
            revision = Optional.empty();
            if (stopping) {
                return;
            }
            try {
                var outcome = source.desk().failed(failure);
                storeFails = false;
                // Stored if the failure began or has another reason now.
                if (outcome.stored() || !failureSaid) {
                    failureSaid = true;
                    LOG.warn("Source {}: cannot be read: {}, {}", source.name(), failure, shown(why));
                }
            } catch (Throwable e) {
                notStored(e);
            }
        }

        private void notStored(Throwable e) {
            if (!storeFails && !stopping) {
                storeFails = true;
                LOG.warn("Source {}: the result of a reading cannot be stored: {}", source.name(),
                        shown(e.toString()));
            }
        }

        private void say(String read, ReadingDesk.Outcome outcome) {
            if (outcome.failureEnded()) {
                LOG.info("Source {}: can be read again", source.name());
            }
            if (outcome.stored()) {
                LOG.info("Source {}: read revision {}, {} reports, {} questions", source.name(), shown(read),
                        outcome.reports(), outcome.questions());
            }
            var messages = outcome.newMessages();
            messages.stream().limit(FILE_LINES).forEach(message -> LOG.warn("Source {}: file {}: {}", source.name(),
                    shown(message.file()), reason(message.fault())));
            if (messages.size() > FILE_LINES) {
                LOG.warn("Source {}: {} more files have a message", source.name(), messages.size() - FILE_LINES);
            }
        }
    }

    /**
     * Text from outside, with every character that cannot be seen, breaks a line or turns the direction of writing
     * written as its number.
     */
    static String shown(String text) {
        var shown = new StringBuilder();
        text.codePoints().forEach(c -> {
            switch (Character.getType(c)) {
                case Character.CONTROL, Character.FORMAT, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR,
                        Character.SURROGATE, Character.PRIVATE_USE, Character.UNASSIGNED ->
                    shown.append("\\u{").append(Integer.toHexString(c)).append('}');
                default -> shown.appendCodePoint(c);
            }
        });
        return shown.toString();
    }

    static String reason(FileFault fault) {
        return switch (fault) {
            case NO_FIELDS -> "it has no fields at the start";
            case BROKEN_FIELDS -> "its fields cannot be read, one of them is there twice, or there is no kind: ADR";
            case SECTIONS -> "it needs exactly one section \"Status\" and one section \"Decision\"";
            case NO_NUMBER -> "its title has no record number";
            case UNKNOWN_DOC_STATUS -> "its doc_status is missing or not known";
            case NOT_UTF8 -> "it is not UTF-8";
            case TOO_LARGE -> "it is too large";
            case SYMBOLIC_LINK -> "it is a symbolic link";
            case BAD_NAME -> "its name cannot be used in a link";
            case NUMBER_TWICE -> "another file has the same record number";
        };
    }
}
