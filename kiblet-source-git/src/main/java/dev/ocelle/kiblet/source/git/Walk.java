// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.FileAt.UnreadableFile;
import dev.ocelle.kiblet.core.source.FileAt.Why;
import dev.ocelle.kiblet.core.source.SourceFailed;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.eclipse.jgit.treewalk.TreeWalk;

/** Gives the ".md" files of one folder at one revision. Everything that it reads may be made to do harm. */
final class Walk {

    static final int LARGEST_FILE = 256 << 10;
    static final int MOST_LEVELS = 50;
    static final int LONGEST_PATH = 4096;

    private static final byte[] ENDING = {'.', 'm', 'd'};
    private static final Pattern CONTROL = Pattern.compile("\\p{Cc}");
    private static final Pattern DOTS = Pattern.compile("(?<=^|/)\\.\\.?(?=/|$)");

    private final ObjectReader objects;
    private final Limits limits;
    private final Reading reading;
    private final List<FileAt> files = new ArrayList<>();
    private long text;

    private Walk(ObjectReader objects, Limits limits, Reading reading) {
        this.objects = objects;
        this.limits = limits;
        this.reading = reading;
    }

    static List<FileAt> files(Repository repository, ObjectId revision, String folder, Limits limits,
            Reading reading) throws IOException, SourceFailed {
        try (var objects = repository.newObjectReader()) {
            var walk = new Walk(objects, limits, reading);
            walk.readAll(revision, folder);
            return walk.files;
        }
    }

    private void readAll(ObjectId revision, String folder) throws IOException, SourceFailed {
        try (var tree = new TreeWalk(objects)) {
            tree.addTree(start(revision, folder));
            var entries = 0;
            while (tree.next()) {
                reading.check();
                entries++;
                if (entries > limits.entries() || tree.getDepth() >= MOST_LEVELS
                        || tree.getPathLength() > LONGEST_PATH) {
                    throw new SourceFailed(Failure.TOO_MUCH, "The folder has too many entries, or too deep ones.",
                            null);
                }
                if (tree.isSubtree()) {
                    tree.enterSubtree();
                } else if (tree.isPathSuffix(ENDING, ENDING.length)) {
                    add(tree);
                }
            }
        }
        var paths = new HashSet<String>();
        for (var file : files) {
            if (!paths.add(file.path())) {
                throw new SourceFailed(Failure.OTHER, "The folder has two files with the same path.", null);
            }
        }
    }

    private CanonicalTreeParser start(ObjectId revision, String folder) throws IOException, SourceFailed {
        try (var commits = new RevWalk(objects)) {
            var root = commits.parseCommit(revision).getTree();
            if (folder.equals(".")) {
                return new CanonicalTreeParser(null, objects, root);
            }
            try (var found = TreeWalk.forPath(objects, folder, root)) {
                if (found == null || !found.isSubtree()) {
                    throw new SourceFailed(Failure.NO_FOLDER, "The branch has no such folder.", null);
                }
                return new CanonicalTreeParser(folder.getBytes(UTF_8), objects, found.getObjectId(0));
            }
        }
    }

    private void add(TreeWalk entry) throws IOException, SourceFailed {
        var mode = entry.getFileMode();
        var link = mode == FileMode.SYMLINK;
        if (!link && mode != FileMode.REGULAR_FILE && mode != FileMode.EXECUTABLE_FILE) {
            return;
        }
        var name = entry.getRawPath();
        var path = usable(name);
        if (!path.equals(new String(name, UTF_8))) {
            files.add(new UnreadableFile(path, Why.BAD_NAME));
        } else if (link) {
            files.add(new UnreadableFile(path, Why.SYMBOLIC_LINK));
        } else {
            files.add(read(path, entry.getObjectId(0)));
        }
        if (files.size() > limits.files() || text > limits.text()) {
            throw new SourceFailed(Failure.TOO_MUCH, "The folder has too many files, or too much text.", null);
        }
    }

    private FileAt read(String path, ObjectId id) throws IOException {
        // The size first: a small pack can hold a huge file.
        var size = objects.getObjectSize(id, Constants.OBJ_BLOB);
        if (size > LARGEST_FILE) {
            return new UnreadableFile(path, Why.TOO_LARGE);
        }
        text += size;
        var bytes = objects.open(id, Constants.OBJ_BLOB).getCachedBytes(LARGEST_FILE);
        try {
            return new TextFile(path, UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
        } catch (CharacterCodingException e) {
            return new UnreadableFile(path, Why.NOT_UTF8);
        }
    }

    /** The path, with "%XX" for each byte that is not UTF-8, for control characters and for the parts "." and "..". */
    private static String usable(byte[] name) {
        var in = ByteBuffer.wrap(name);
        var out = CharBuffer.allocate(name.length);
        var decoder = UTF_8.newDecoder();
        var path = new StringBuilder();
        for (var part = decoder.decode(in, out, true); ; part = decoder.decode(in, out, true)) {
            path.append(out.flip());
            out.clear();
            if (part.isUnderflow()) {
                break;
            }
            for (var i = 0; i < part.length(); i++) {
                path.append("%%%02X".formatted(in.get()));
            }
        }
        var visible = CONTROL.matcher(path).replaceAll(found -> percent(found.group()));
        return DOTS.matcher(visible).replaceAll(found -> percent(found.group()));
    }

    private static String percent(String characters) {
        var text = new StringBuilder();
        for (var one : characters.getBytes(UTF_8)) {
            text.append("%%%02X".formatted(one));
        }
        return text.toString();
    }
}
