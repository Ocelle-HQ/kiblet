// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.ocelle.kiblet.core.source.SourceKey;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Kiblet's own copies of sources over HTTPS: one bare repository for each, in one folder that one server uses at a
 * time.
 *
 * <p>While a copy changes, the empty file "fetching" is in it. A copy that is found with this file is thrown away,
 * so it does not matter what a killed fetch has left.
 */
class Copies implements AutoCloseable {

    static final String FETCHING = "fetching";
    static final int MOST_PACKS = 50;

    private static final String SETTINGS = """
            [core]
            	repositoryformatversion = 0
            	bare = true
            """;

    private static final String PRIVATE = "rwx------";
    private static final Pattern NAME = Pattern.compile("[0-9a-f]{64}");

    private final Path folder;
    private final long largest;
    private final FileChannel lock;
    private final UserPrincipal account;

    /**
     * Takes the lock and deletes the copies of all other sources.
     *
     * @param fetch the most bytes of one fetch. A copy may have twice as many
     */
    Copies(Path folder, long fetch, Set<SourceKey> sources) {
        this.folder = folder;
        largest = 2 * fetch;
        try {
            Files.createDirectories(folder, onlyForThisAccount(folder));
            lock = lock(folder.resolve("lock"));
        } catch (IOException e) {
            throw new SourcesRefused(folder, e);
        }
        try {
            account = account(folder);
            deleteOthers(sources.stream().map(Copies::name).collect(Collectors.toSet()));
        } catch (IOException e) {
            close();
            throw new SourcesRefused(folder, e);
        }
    }

    /** Gives the copy of this source, a new and empty one if there is none that can be used. */
    Path ready(SourceKey source) throws IOException {
        var copy = folder.resolve(name(source));
        if (exists(copy) && !isUsable(copy)) {
            delete(copy);
        }
        if (!exists(copy)) {
            make(copy);
        }
        return copy;
    }

    /** Before the first change. Until {@link #done} the copy counts as broken. */
    void begin(Path copy) throws IOException {
        if (!exists(copy.resolve(FETCHING))) {
            Files.createFile(copy.resolve(FETCHING));
        }
    }

    /** After the last change. */
    void done(Path copy) throws IOException {
        Files.delete(copy.resolve(FETCHING));
    }

    /** Releases the lock. */
    @Override
    public void close() {
        try {
            lock.close();
        } catch (IOException e) {
            throw new SourcesRefused(folder, e);
        }
    }

    static String name(SourceKey source) {
        try {
            var hash = MessageDigest.getInstance("SHA-256");
            for (var part : new String[] {source.name(), source.address(), source.branch(), source.folder(),
                    source.project().map(project -> "project " + project.value()).orElse("all")}) {
                var bytes = part.getBytes(UTF_8);
                hash.update((bytes.length + ":").getBytes(UTF_8));
                hash.update(bytes);
            }
            return HexFormat.of().formatHex(hash.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static FileChannel lock(Path file) throws IOException {
        var channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        var isLocked = false;
        try {
            isLocked = channel.tryLock() != null;
        } catch (OverlappingFileLockException e) {
            // Another server in this process, which happens in tests.
        } finally {
            if (!isLocked) {
                channel.close();
            }
        }
        if (isLocked) {
            return channel;
        }
        throw new SourcesRefused(file + ": another Kiblet uses this folder. Stop it, or set another folder with"
                + " kiblet.source-copies.");
    }

    private void deleteOthers(Set<String> wanted) throws IOException {
        try (var entries = Files.newDirectoryStream(folder)) {
            for (var entry : entries) {
                var name = entry.getFileName().toString();
                if (NAME.matcher(name).matches() && !wanted.contains(name)
                        && Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)) {
                    delete(entry);
                }
            }
        }
    }

    private boolean isUsable(Path copy) throws IOException {
        if (!Files.isDirectory(copy, LinkOption.NOFOLLOW_LINKS) || !isPrivate(copy) || exists(copy.resolve(FETCHING))
                || !exists(copy.resolve("HEAD"))) {
            return false;
        }
        var sizes = new SimpleFileVisitor<Path>() {
            private long bytes;
            private int packs;

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                bytes += attributes.size();
                packs += file.toString().endsWith(".pack") ? 1 : 0;
                return FileVisitResult.CONTINUE;
            }
        };
        Files.walkFileTree(copy, sizes);
        return sizes.packs <= MOST_PACKS && sizes.bytes <= largest;
    }

    /** Whether this account made the copy and nobody else may open it. */
    private boolean isPrivate(Path copy) throws IOException {
        return !hasRights(copy) || Files.getOwner(copy).equals(account)
                && Files.getPosixFilePermissions(copy).equals(PosixFilePermissions.fromString(PRIVATE));
    }

    /** By hand and not with JGit, which starts a program to learn the permissions of new files. */
    private void make(Path copy) throws IOException {
        Files.createDirectory(copy, onlyForThisAccount(copy));
        begin(copy);
        Files.createDirectories(copy.resolve("objects/pack"));
        Files.createDirectories(copy.resolve("refs/heads"));
        Files.writeString(copy.resolve("config"), SETTINGS);
        Files.writeString(copy.resolve("HEAD"), "ref: refs/heads/none\n");
        done(copy);
    }

    /** The file "fetching" goes last, so that a copy that is only half deleted is never used. No link is followed. */
    private void delete(Path copy) throws IOException {
        if (!Files.isDirectory(copy, LinkOption.NOFOLLOW_LINKS)) {
            Files.delete(copy);
            return;
        }
        begin(copy);
        var fetching = copy.resolve(FETCHING);
        Files.walkFileTree(copy, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                if (!file.equals(fetching)) {
                    Files.delete(file);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path done, IOException e) throws IOException {
                if (e != null) {
                    throw e;
                }
                if (!done.equals(copy)) {
                    Files.delete(done);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        done(copy);
        Files.delete(copy);
    }

    private static boolean exists(Path file) {
        return Files.exists(file, LinkOption.NOFOLLOW_LINKS);
    }

    private static FileAttribute<?>[] onlyForThisAccount(Path path) {
        return hasRights(path)
                ? new FileAttribute<?>[] {
                        PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(PRIVATE))}
                : new FileAttribute<?>[0];
    }

    private static boolean hasRights(Path path) {
        return path.getFileSystem().supportedFileAttributeViews().contains("posix");
    }

    /** The owner of a new file. */
    private static UserPrincipal account(Path folder) throws IOException {
        var file = Files.createTempFile(folder, "owner", null);
        try {
            return Files.getOwner(file);
        } finally {
            Files.delete(file);
        }
    }
}
