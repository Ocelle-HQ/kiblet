# Contract: the source port

Package `dev.ocelle.kiblet.core.source`. The adapter only fetches: it says which files are there and what is in them. What a file means is decided in the core ([reading.md](reading.md)). Names may change slightly in the code; the sentences may not.

```java
/** One folder on one branch of one repository. */
public interface SourceFolder {
    /** Empty if the newest revision is the one that the caller knows. */
    Optional<FolderAt> newest(Optional<String> known) throws SourceFailed;
}
public record FolderAt(String revision, List<FileAt> files) {}
public sealed interface FileAt { String path(); }          // from the root of the repository, with "/"
public record TextFile(String path, String text) implements FileAt {}
public record UnreadableFile(String path, Why why) implements FileAt {}   // NOT_UTF8, TOO_LARGE, SYMBOLIC_LINK, BAD_NAME

public final class SourceFailed extends Exception {        // its text never holds a key
    public Failure failure();   // NOT_REACHED, REFUSED, MOVED, NO_BRANCH, NO_FOLDER, TOO_MUCH, TOO_SLOW, OTHER
}
```

**Sentences.** *Shared*: tested by `SourceContract` in `kiblet-source-tests`. *Adapter*: proven by its own tests.

1. *Shared.* It gives the newest revision of the configured branch, and only that branch. All files are of that one revision.
2. *Shared.* It gives every file ending in `.md` in the folder and its subfolders, once, with its exact text. It gives nothing outside the folder, no other file, and nothing of another repository that is linked in.
3. *Shared.* A file that is not UTF-8, is too large, is a symbolic link, or has a name that cannot be used in a link is given as unreadable, with its path. The others are given as usual.
4. *Shared.* If the caller knows the newest revision, the answer is empty. After a rewritten history the newest revision is given as always.
5. *Shared.* A missing branch, a missing folder or a repository that cannot be reached is a `SourceFailed` with its reason, never an empty folder. The next call works again when the cause is gone.
6. *Shared.* Too many files, or too much text together, is `TOO_MUCH`, and nothing is given. *Adapter.* So is a tree with too many entries or levels.
7. *Adapter.* It writes nothing to the source, not even for a moment, runs nothing, and contacts only the configured host. Every redirect is refused.
8. *Adapter.* The key goes only to the configured host over HTTPS. It is in no message, log or file.
9. *Adapter.* A reading ends after its time limit, a fetch after its size limit. A process killed at any moment leaves nothing that stops the next call or makes it give old files.

The shared tests ask the adapter's test for a repository that they can write to (`write files`, `move the branch back`, `other branch`, `take away`, `bring back`). `MemorySource` passes them. Five broken sources each fail for their named reason: leaves out subfolders, gives another branch, follows a symbolic link, says "empty folder" when the branch is gone, gives an old revision's files with the new name.
