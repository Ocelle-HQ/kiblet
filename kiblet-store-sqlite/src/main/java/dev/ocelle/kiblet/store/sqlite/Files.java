// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;

/** Every step that changes a file or a folder, so that a test can stop before each one. */
final class Files {

    interface Action {
        void run() throws IOException;
    }

    private final Action beforeEachStep;

    Files() {
        this(() -> {});
    }

    Files(Action beforeEachStep) {
        this.beforeEachStep = beforeEachStep;
    }

    /** Any step that has no method here. */
    void step(Action step) throws IOException {
        beforeEachStep.run();
        step.run();
    }

    /** After the last step. */
    void end() throws IOException {
        beforeEachStep.run();
    }

    /** Makes an empty file that only this account can read and write. Fails if the name exists. */
    void make(Path file) throws IOException {
        step(() -> {
            if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                java.nio.file.Files.createFile(file,
                        PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            } else {
                java.nio.file.Files.createFile(file);
            }
        });
    }

    void sync(Path file) throws IOException {
        step(() -> force(file, StandardOpenOption.WRITE));
    }

    void syncFolder(Path folder) throws IOException {
        step(() -> force(folder, StandardOpenOption.READ));
    }

    /** Gives a file a second name. Fails if that name exists. */
    void link(Path file, Path name) throws IOException {
        step(() -> java.nio.file.Files.createLink(name, file));
    }

    /** Replaces an existing target without a word, so the caller checks first, under the lock. */
    void move(Path file, Path target) throws IOException {
        step(() -> java.nio.file.Files.move(file, target, StandardCopyOption.ATOMIC_MOVE));
    }

    /** Fine if there is no such file. */
    void delete(Path file) throws IOException {
        step(() -> java.nio.file.Files.deleteIfExists(file));
    }

    /** Also true for a symbolic link to nothing. */
    static boolean exists(Path file) {
        return java.nio.file.Files.exists(file, LinkOption.NOFOLLOW_LINKS);
    }

    private static void force(Path path, StandardOpenOption option) throws IOException {
        try (var channel = FileChannel.open(path, option)) {
            channel.force(true);
        }
    }
}
