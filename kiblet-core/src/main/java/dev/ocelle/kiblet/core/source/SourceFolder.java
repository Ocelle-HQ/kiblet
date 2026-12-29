// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Optional;

/**
 * One folder on one branch of one repository: the source port. An adapter only fetches. What a file means is
 * decided in the core. "Shared" sentences are tested by the shared source tests, "adapter" ones by each adapter's
 * own tests.
 *
 * <p>Shared: it gives the newest revision of the configured branch, and only that branch. All files are of that
 * one revision.
 * <p>Shared: it gives every file ending in {@code .md} in the folder and its subfolders, once, with its exact text.
 * It gives nothing outside the folder, no other file, and nothing of another repository that is linked in.
 * <p>Shared: a file that is not UTF-8, is too large, is a symbolic link, or has a name that cannot be used in a
 * link is given as unreadable, with its path. The others are given as usual.
 * <p>Shared: if the caller knows the newest revision, the answer is empty. After a rewritten history the newest
 * revision is given as always.
 * <p>Shared: a missing branch, a missing folder or a repository that cannot be reached is a {@link SourceFailed}
 * with its reason, never an empty folder. The next call works again when the cause is gone.
 * <p>Shared: too many files, or too much text together, is {@link Failure#TOO_MUCH}, and nothing is given.
 * Adapter: so is a tree with too many entries or levels.
 * <p>Adapter: it writes nothing to the source, not even for a moment, runs nothing, and contacts only the
 * configured host. Every redirect is refused.
 * <p>Adapter: the key goes only to the configured host over HTTPS. It is in no message, log or file.
 * <p>Adapter: a reading ends after its time limit, a fetch after its size limit. A process killed at any moment
 * leaves nothing that stops the next call or makes it give old files.
 */
public interface SourceFolder {

    /** Empty if the newest revision is the one that the caller knows. */
    Optional<FolderAt> newest(Optional<String> known) throws SourceFailed;
}
