// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import org.eclipse.jgit.errors.TooLargePackException;
import org.eclipse.jgit.internal.storage.file.FileRepository;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.transport.PackParser;

/** Kiblet's copy of a source. It takes no pack that is small when it arrives and huge in memory. */
final class Copy extends FileRepository {

    static final long LARGEST_OBJECT = 100L << 20;

    static final int MOST_OBJECTS = 1_000_000;

    /** A pack begins with "PACK", its version and the number of its objects, four bytes each. */
    private static final int HEADER = 12;
    private static final int COUNT = 8;

    Copy(Path folder) throws IOException {
        super(folder.toFile());
    }

    /** JGit has no settings for these limits when it fetches, only when it receives a push. */
    @Override
    public ObjectInserter newObjectInserter() {
        var objects = super.newObjectInserter();
        return new ObjectInserter.Filter() {
            @Override
            protected ObjectInserter delegate() {
                return objects;
            }

            @Override
            public PackParser newPackParser(InputStream in) throws IOException {
                // JGit makes room for as many objects as the first bytes claim.
                var start = in.readNBytes(HEADER);
                if (start.length == HEADER
                        && Integer.compareUnsigned(ByteBuffer.wrap(start).getInt(COUNT), MOST_OBJECTS) > 0) {
                    throw new TooLargePackException(MOST_OBJECTS);
                }
                var parser = objects.newPackParser(new SequenceInputStream(new ByteArrayInputStream(start), in));
                parser.setMaxObjectSizeLimit(LARGEST_OBJECT);
                return parser;
            }
        };
    }
}
