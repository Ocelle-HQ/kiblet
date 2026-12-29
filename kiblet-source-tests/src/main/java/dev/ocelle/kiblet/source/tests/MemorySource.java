// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.tests;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.FileAt.UnreadableFile;
import dev.ocelle.kiblet.core.source.FileAt.Why;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.source.tests.SourceContract.Given;
import dev.ocelle.kiblet.source.tests.SourceContract.Limits;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** A repository in memory, for one thread. It shows that {@link SourceContract} can be kept. */
public final class MemorySource implements SourceContract.Repository {

    private static final Pattern CONTROL = Pattern.compile("\\p{Cc}");

    private final Limits limits;
    private final Map<String, List<Given>> revisions = new HashMap<>();
    private final Map<String, String> branches = new HashMap<>();
    private boolean away;

    public MemorySource(Limits limits) {
        this.limits = limits;
    }

    @Override
    public SourceFolder source(String branch, String folder) {
        return known -> newest(branch, folder, known);
    }

    @Override
    public String write(String branch, List<Given> files) {
        var revision = "revision-" + (revisions.size() + 1);
        revisions.put(revision, List.copyOf(files));
        branches.put(branch, revision);
        return revision;
    }

    @Override
    public void moveBack(String branch, String revision) {
        branches.put(branch, revision);
    }

    @Override
    public void removeBranch(String branch) {
        branches.remove(branch);
    }

    @Override
    public void takeAway() {
        away = true;
    }

    @Override
    public void bringBack() {
        away = false;
    }

    private Optional<FolderAt> newest(String branch, String folder, Optional<String> known) throws SourceFailed {
        if (away) {
            throw failed(Failure.NOT_REACHED);
        }
        var revision = branches.get(branch);
        if (revision == null) {
            throw failed(Failure.NO_BRANCH);
        }
        if (known.equals(Optional.of(revision))) {
            return Optional.empty();
        }
        var start = folder.equals(".") ? "" : folder + "/";
        var inside = revisions.get(revision).stream().filter(file -> file.path().startsWith(start)).toList();
        if (inside.isEmpty()) {
            throw failed(Failure.NO_FOLDER);
        }
        return Optional.of(new FolderAt(revision, read(inside)));
    }

    private List<FileAt> read(List<Given> inside) throws SourceFailed {
        var files = new ArrayList<FileAt>();
        var text = 0;
        for (var given : inside) {
            if (given.path().endsWith(".md") && !(given instanceof Given.OtherRepository)) {
                var file = read(given);
                files.add(file);
                text += file instanceof TextFile ? ((Given.File) given).content().length : 0;
            }
        }
        if (files.size() > limits.files() || text > limits.text()) {
            throw failed(Failure.TOO_MUCH);
        }
        return files;
    }

    private FileAt read(Given given) {
        var path = CONTROL.matcher(given.path()).replaceAll(found -> "%%%02X".formatted((int) found.group().charAt(0)));
        if (!path.equals(given.path())) {
            return new UnreadableFile(path, Why.BAD_NAME);
        }
        if (!(given instanceof Given.File file)) {
            return new UnreadableFile(path, Why.SYMBOLIC_LINK);
        }
        if (file.content().length > limits.file()) {
            return new UnreadableFile(path, Why.TOO_LARGE);
        }
        try {
            return new TextFile(path, UTF_8.newDecoder().decode(ByteBuffer.wrap(file.content())).toString());
        } catch (CharacterCodingException e) {
            return new UnreadableFile(path, Why.NOT_UTF8);
        }
    }

    private static SourceFailed failed(Failure failure) {
        return new SourceFailed(failure, "the repository in memory says " + failure, null);
    }
}
