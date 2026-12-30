// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import javax.net.ssl.TrustManager;
import org.eclipse.jgit.errors.LargeObjectException;
import org.eclipse.jgit.errors.RemoteRepositoryException;
import org.eclipse.jgit.errors.RepositoryNotFoundException;
import org.eclipse.jgit.errors.TooLargeObjectInPackException;
import org.eclipse.jgit.errors.TooLargePackException;
import org.eclipse.jgit.lib.EmptyProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import org.eclipse.jgit.transport.Transport;
import org.eclipse.jgit.transport.TransportHttp;
import org.eclipse.jgit.transport.URIish;

/** One source in git: a repository on this computer, read where it is, or one over HTTPS, read through a copy. */
final class GitSource implements SourceFolder {

    static final String HTTPS = "https://";

    /** The most bytes of the answer to the question for the newest revision. */
    static final long LARGEST_ANSWER = 10L << 20;

    /** Names what the copy has, so that the next fetch asks only for what is new. */
    private static final String FETCHED = "refs/kiblet/head";

    private final GitSources sources;
    private final SourceKey source;
    private final Optional<Supplier<String>> key;
    private final Optional<TrustManager> trust;
    private final String branch;

    GitSource(GitSources sources, SourceKey source, Optional<Supplier<String>> key, Optional<TrustManager> trust) {
        this.sources = sources;
        this.source = source;
        this.key = key;
        this.trust = trust;
        branch = "refs/heads/" + source.branch();
    }

    /** One reading at a time: a copy never has two users. */
    @Override
    public synchronized Optional<FolderAt> newest(Optional<String> known) throws SourceFailed {
        var reading = source.address().startsWith(HTTPS)
                ? new Reading(Thread.ofVirtual(), running -> readOverHttps(known, running))
                : new Reading(Thread.ofPlatform().daemon(), running -> readHere(known, running));
        try {
            return sources.run(reading);
        } catch (Throwable e) {
            throw failed(e, reading);
        }
    }

    private Optional<FolderAt> readHere(Optional<String> known, Reading reading) throws Exception {
        try (var repository = openHere(Path.of(source.address()))) {
            var newest = repository.exactRef(branch);
            // JGit passes over a damaged file of a branch and gives an older entry of "packed-refs", or none.
            var name = newest == null ? branch : newest.getLeaf().getName();
            if ((newest == null || !newest.getLeaf().getStorage().isLoose())
                    && Files.isRegularFile(repository.getCommonDirectory().toPath().resolve(name))) {
                throw new SourceFailed(Failure.OTHER, "The file of the branch is damaged.", null);
            }
            return read(repository, newest == null ? null : newest.getObjectId(), known, reading);
        }
    }

    private Optional<FolderAt> readOverHttps(Optional<String> known, Reading reading) throws Exception {
        var door = new Door(source.address(), key.map(Supplier::get), trust, reading);
        var copy = sources.copies().ready(source);
        try {
            return readThrough(door, copy, known, reading);
        } catch (Throwable e) {
            if (door.failed().isPresent()) {
                throw door.failed().get();
            }
            if (!(e instanceof SourceFailed || e instanceof RemoteRepositoryException) && !reading.isOver()) {
                // The copy may be the cause. The next reading begins with a new one.
                sources.copies().begin(copy);
            }
            throw e;
        }
    }

    private Optional<FolderAt> readThrough(Door door, Path copy, Optional<String> known, Reading reading)
            throws Exception {
        try (var repository = new Copy(copy);
                var transport = (TransportHttp) Transport.open(repository, new URIish(source.address()))) {
            transport.setHttpConnectionFactory(door);
            transport.setDepth(1);
            door.allow(LARGEST_ANSWER);
            ObjectId revision;
            try (var connection = transport.openFetch(List.of(new RefSpec(branch)))) {
                var newest = connection.getRef(branch);
                revision = newest == null ? null : newest.getObjectId();
                if (revision != null && !known.equals(Optional.of(revision.name()))
                        && !repository.getObjectDatabase().has(revision)) {
                    sources.copies().begin(copy);
                    door.allow(sources.limits().fetch());
                    connection.fetch(new Watch(reading), List.of(newest), Set.of());
                    remember(repository, revision);
                    sources.copies().done(copy);
                }
            }
            return read(repository, revision, known, reading);
        }
    }

    /**
     * @param revision the newest one, or null if there is no such branch
     */
    private Optional<FolderAt> read(Repository repository, ObjectId revision, Optional<String> known, Reading reading)
            throws IOException, SourceFailed {
        if (revision == null) {
            throw new SourceFailed(Failure.NO_BRANCH, "The repository has no such branch.", null);
        }
        if (known.equals(Optional.of(revision.name()))) {
            return Optional.empty();
        }
        return Optional.of(new FolderAt(revision.name(),
                Walk.files(repository, revision, source.folder(), sources.limits(), reading)));
    }

    /** Opens exactly this folder, or the ".git" in it, and looks nowhere else. */
    private Repository openHere(Path folder) throws IOException, SourceFailed {
        var builder = new FileRepositoryBuilder().setMustExist(true);
        File place = folder.toFile();
        if (Files.exists(folder.resolve(".git"))) {
            builder.setWorkTree(place);
        } else {
            builder.setGitDir(place).setBare();
        }
        builder.setup();
        // An interrupt does not end the opening of a pipe, so a reading would outlast its time limit. That is still
        // so for a file that "config" includes, and for a network folder that no longer answers.
        for (var name : List.of("config", "packed-refs", branch)) {
            var file = builder.getGitCommonDir().toPath().resolve(name);
            if (Files.exists(file) && Files.readAttributes(file, BasicFileAttributes.class).isOther()) {
                throw new SourceFailed(Failure.OTHER, "A file of the repository is not an ordinary file.", null);
            }
        }
        return builder.build();
    }

    private static void remember(Repository copy, ObjectId revision) throws IOException {
        var update = copy.updateRef(FETCHED);
        update.setNewObjectId(revision);
        update.setForceUpdate(true);
        update.disableRefLog();
        var result = update.update();
        if (result == RefUpdate.Result.LOCK_FAILURE || result == RefUpdate.Result.IO_FAILURE) {
            throw new IOException("the copy cannot be changed: " + result);
        }
    }

    /** Ends JGit's work on a pack. JGit asks isCancelled too rarely, so this throws. */
    private static final class Watch extends EmptyProgressMonitor {

        private final Reading reading;

        Watch(Reading reading) {
            this.reading = reading;
        }

        @Override
        public void update(int completed) {
            reading.check();
        }
    }

    private static SourceFailed failed(Throwable e, Reading reading) {
        if (reading.isOver()) {
            return new SourceFailed(Failure.TOO_SLOW, "The reading was ended before it was complete.",
                    withoutText(e));
        }
        if (e instanceof SourceFailed known) {
            return known;
        }
        if (e instanceof RepositoryNotFoundException) {
            return new SourceFailed(Failure.NOT_REACHED,
                    "There is no repository at this path, or Kiblet may not read it.", withoutText(e));
        }
        for (var cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof TooLargeObjectInPackException || cause instanceof TooLargePackException
                    || cause instanceof LargeObjectException) {
                return new SourceFailed(Failure.TOO_MUCH,
                        "The repository has too many objects, or one that is too large.", withoutText(e));
            }
            if (cause instanceof OutOfMemoryError) {
                return new SourceFailed(Failure.TOO_MUCH, "Java does not have enough memory for this reading.",
                        withoutText(e));
            }
        }
        return new SourceFailed(Failure.OTHER, "The repository cannot be read (" + e.getClass().getSimpleName() + ").",
                withoutText(e));
    }

    /**
     * What was thrown, and where, without any message. A server can write what it likes into a message, also the key
     * that it got.
     */
    static Throwable withoutText(Throwable e) {
        if (e == null) {
            return null;
        }
        var plain = new Exception(e.getClass().getName(), withoutText(e.getCause()));
        plain.setStackTrace(e.getStackTrace());
        return plain;
    }
}
