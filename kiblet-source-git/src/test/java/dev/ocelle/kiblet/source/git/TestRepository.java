// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;

import dev.ocelle.kiblet.source.tests.SourceContract.Given;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.internal.storage.file.FileRepository;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.TreeFormatter;

/** A repository in a folder that a test writes to. It also writes what git itself would never write. */
final class TestRepository implements AutoCloseable {

    static final String MAIN = "refs/heads/main";

    private static final PersonIdent ALICE = new PersonIdent("Alice", "alice@example.org");

    private final FileRepository repository;

    /** One entry of a tree: kind and identifier. */
    record Node(FileMode mode, ObjectId id) {}

    private TestRepository(FileRepository repository) {
        this.repository = repository;
    }

    static TestRepository bare(Path folder) throws IOException {
        return make(folder, true);
    }

    static TestRepository withWorkingFolder(Path folder) throws IOException {
        return make(folder.resolve(".git"), false);
    }

    private static TestRepository make(Path folder, boolean bare) throws IOException {
        NoSettings.install();
        var repository = new FileRepository(folder.toFile());
        repository.create(bare);
        return new TestRepository(repository);
    }

    FileRepository repository() {
        return repository;
    }

    /** A revision with one file on the main branch. */
    String write(String path, String text) {
        return write(MAIN, List.of(new Given.File(path, text.getBytes(UTF_8))));
    }

    String write(String ref, List<Given> files) {
        try (var objects = repository.newObjectInserter()) {
            var root = tree(objects, files.stream().collect(LinkedHashMap::new,
                    (paths, file) -> paths.put(file.path(), file), Map::putAll));
            return commit(ref, root).name();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ObjectId tree(ObjectInserter objects, Map<String, Given> files) throws IOException {
        var nodes = new LinkedHashMap<String, Node>();
        var folders = new LinkedHashMap<String, Map<String, Given>>();
        for (var file : files.entrySet()) {
            var slash = file.getKey().indexOf('/');
            if (slash < 0) {
                nodes.put(file.getKey(), node(objects, file.getValue()));
            } else {
                folders.computeIfAbsent(file.getKey().substring(0, slash), name -> new LinkedHashMap<>())
                        .put(file.getKey().substring(slash + 1), file.getValue());
            }
        }
        for (var folder : folders.entrySet()) {
            nodes.put(folder.getKey(), new Node(FileMode.TREE, tree(objects, folder.getValue())));
        }
        var tree = new TreeFormatter();
        nodes.forEach((name, node) -> append(tree, name.getBytes(UTF_8), node));
        return objects.insert(tree);
    }

    private static Node node(ObjectInserter objects, Given given) throws IOException {
        return switch (given) {
            case Given.File file ->
                new Node(FileMode.REGULAR_FILE, objects.insert(Constants.OBJ_BLOB, file.content()));
            case Given.SymbolicLink link ->
                new Node(FileMode.SYMLINK, objects.insert(Constants.OBJ_BLOB, link.target().getBytes(UTF_8)));
            case Given.OtherRepository other ->
                new Node(FileMode.GITLINK, ObjectId.fromString("1234567890123456789012345678901234567890"));
        };
    }

    private static void append(TreeFormatter tree, byte[] name, Node node) {
        tree.append(name, 0, name.length, node.mode(), node.id());
    }

    ObjectId blob(String text) throws IOException {
        try (var objects = repository.newObjectInserter()) {
            var id = objects.insert(Constants.OBJ_BLOB, text.getBytes(UTF_8));
            objects.flush();
            return id;
        }
    }

    /** A tree with names of any bytes: each character is one byte. Names may come twice. */
    ObjectId tree(List<Map.Entry<String, Node>> nodes) throws IOException {
        try (var objects = repository.newObjectInserter()) {
            var tree = new TreeFormatter();
            nodes.forEach(node -> append(tree, node.getKey().getBytes(ISO_8859_1), node.getValue()));
            var id = objects.insert(tree);
            objects.flush();
            return id;
        }
    }

    /** Puts a new revision with this tree on top of the branch. */
    ObjectId commit(String ref, ObjectId tree) throws IOException {
        try (var objects = repository.newObjectInserter()) {
            var commit = new CommitBuilder();
            commit.setTreeId(tree);
            var parent = repository.exactRef(ref);
            if (parent != null) {
                commit.setParentId(parent.getObjectId());
            }
            commit.setAuthor(ALICE);
            commit.setCommitter(ALICE);
            commit.setMessage("a change");
            var id = objects.insert(commit);
            objects.flush();
            point(ref, id);
            return id;
        }
    }

    void point(String ref, ObjectId revision) throws IOException {
        var update = repository.updateRef(ref);
        update.setNewObjectId(revision);
        update.setForceUpdate(true);
        update.setRefLogIdent(ALICE);
        update.update();
    }

    void remove(String ref) throws IOException {
        var update = repository.updateRef(ref);
        update.setForceUpdate(true);
        update.delete();
    }

    @Override
    public void close() {
        repository.close();
    }
}
