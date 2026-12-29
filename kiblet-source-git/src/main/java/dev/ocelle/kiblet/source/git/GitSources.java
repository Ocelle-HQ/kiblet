// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.net.ssl.TrustManager;
import org.eclipse.jgit.lib.Repository;

/**
 * All configured sources in git. From opening to closing it holds a lock on the folder for copies, so two servers
 * never share one.
 *
 * <p>The settings of git on this computer are never read, by nobody in this process who uses JGit.
 */
public final class GitSources implements AutoCloseable {

    /** How long closing waits for readings to end. */
    private static final Duration PATIENCE = Duration.ofSeconds(5);

    static {
        NoSettings.install();
    }

    private final Limits limits;
    private final Optional<TrustManager> trust;
    private final Set<SourceKey> notGiven;
    /** Empty if there is nothing to copy and no folder. */
    private final Optional<Copies> copies;
    private final Set<Reading> running = new HashSet<>();
    private boolean closed;

    GitSources(Limits limits, Set<SourceKey> sources, Optional<TrustManager> trust,
            Optional<Copies> copies) {
        this.limits = limits;
        this.trust = trust;
        this.copies = copies;
        notGiven = new HashSet<>(sources);
    }

    /**
     * Keeps the key out of the log of the JDK, whatever its levels are. The first reading over HTTPS does this too,
     * but then the JDK may already use a logger that is out of reach. So a server calls this before anything else.
     */
    public static void keepKeyOutOfLogs() {
        Door.keepKeyOutOfLogs();
    }

    /**
     * Checks the sources and deletes the copies of all others. Reads no source yet.
     *
     * @param copies  folder for the copies of sources over HTTPS. It is made when there is such a source
     * @param fetch   the most bytes of one fetch
     * @param time    the longest time of one reading
     * @param sources every configured source
     * @throws SourcesRefused if a source or the folder cannot be used, or another server uses the folder
     */
    public static GitSources open(Path copies, long fetch, Duration time, Set<SourceKey> sources) {
        return open(copies, Limits.of(fetch, time), sources, Optional.empty());
    }

    /**
     * @param trust whom to trust in place of the JDK's list
     */
    static GitSources open(Path copies, Limits limits, Set<SourceKey> sources, Optional<TrustManager> trust) {
        sources.forEach(GitSources::check);
        var remote = new HashSet<>(sources);
        remote.removeIf(source -> !source.address().startsWith(GitSource.HTTPS));
        var needed = !remote.isEmpty() || Files.exists(copies, LinkOption.NOFOLLOW_LINKS);
        return new GitSources(limits, sources, trust,
                needed ? Optional.of(new Copies(copies, limits.fetch(), remote)) : Optional.empty());
    }

    /**
     * Gives one of the configured sources, each only once. Its readings run one after the other. A failure's message
     * is finished, and neither it nor its causes hold a key, an address or words of the server.
     *
     * @param key gives the key at the start of every reading over HTTPS; not asked for a repository on this computer
     */
    public synchronized SourceFolder source(SourceKey source, Optional<Supplier<String>> key) {
        if (!notGiven.remove(source)) {
            throw new IllegalArgumentException("not a configured source, or already given: " + source.name());
        }
        return new GitSource(this, source, key, trust);
    }

    /**
     * Ends every running reading as its time limit would, waits for them, at most five seconds, and releases the
     * lock. A reading after this fails with {@link Failure#TOO_SLOW} too.
     */
    @Override
    public void close() {
        List<Reading> last;
        synchronized (this) {
            closed = true;
            last = List.copyOf(running);
        }
        var end = System.nanoTime() + PATIENCE.toNanos();
        try {
            last.forEach(Reading::stop);
            for (var reading : last) {
                reading.waitForEnd(Duration.ofNanos(Math.max(0, end - System.nanoTime())));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            copies.ifPresent(Copies::close);
        }
    }

    Optional<FolderAt> run(Reading reading) throws Throwable {
        synchronized (this) {
            if (closed) {
                throw new SourceFailed(Failure.TOO_SLOW, "Kiblet is stopping.", null);
            }
            // Both under the lock, so that closing never finds a reading without a thread.
            reading.start(limits.time());
            running.add(reading);
        }
        try {
            return reading.result();
        } finally {
            synchronized (this) {
                running.remove(reading);
            }
        }
    }

    Limits limits() {
        return limits;
    }

    Copies copies() {
        return copies.orElseThrow();
    }

    /** No message holds the address, because an operator may have written a key into it. */
    private static void check(SourceKey source) {
        var address = source.address();
        if (!(address.startsWith(GitSource.HTTPS) ? isPlain(address) : isFullPath(address))) {
            throw refused(source, "the address must be https://host/path without user, key, ? and #, or the full path"
                    + " of a repository on this computer");
        }
        if (!Repository.isValidRefName("refs/heads/" + source.branch())) {
            throw refused(source, "this cannot be the name of a branch");
        }
        if (!source.folder().equals(".") && Stream.of(source.folder().split("/", -1))
                .anyMatch(part -> part.isEmpty() || part.equals(".") || part.equals(".."))) {
            throw refused(source, "the folder must be a path inside the repository, or . for all of it");
        }
    }

    private static SourcesRefused refused(SourceKey source, String reason) {
        return new SourcesRefused("Source " + source.name() + ": " + reason + ".");
    }

    private static boolean isPlain(String address) {
        try {
            var parts = new URI(address);
            return parts.getHost() != null && parts.getRawUserInfo() == null && parts.getRawPath().length() > 1
                    && parts.getRawQuery() == null && parts.getRawFragment() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private static boolean isFullPath(String address) {
        // Path.of throws only for the zero byte.
        return address.indexOf('\0') < 0 && Path.of(address).isAbsolute();
    }
}
