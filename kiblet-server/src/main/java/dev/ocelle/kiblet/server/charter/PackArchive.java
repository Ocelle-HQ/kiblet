// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPOutputStream;

/** Writes the files of a pack as {@code tar.gz}: plain files with fixed times, owners and rights, in one order. */
final class PackArchive {

    private static final int BLOCK = 512;
    private static final int MOST_IN_NAME = 100;
    private static final int MOST_IN_PREFIX = 155;
    /** Where the prefix stands, and where the checksum. */
    private static final int PREFIX = 345;
    private static final int CHECKSUM = 148;

    private PackArchive() {}

    /**
     * @param folder what each path begins with
     * @throws IllegalArgumentException if a path is too long for the format
     */
    static byte[] of(String folder, Map<String, byte[]> files) {
        var bytes = new ByteArrayOutputStream();
        // Java writes no time into the header of gzip.
        try (var out = new GZIPOutputStream(bytes)) {
            for (var file : new TreeMap<>(files).entrySet()) {
                var content = file.getValue();
                out.write(header(folder + "/" + file.getKey(), content.length));
                out.write(content);
                out.write(new byte[-content.length & (BLOCK - 1)]);
            }
            out.write(new byte[2 * BLOCK]);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        return bytes.toByteArray();
    }

    private static byte[] header(String path, int size) {
        var cut = path.length() <= MOST_IN_NAME ? -1 : path.lastIndexOf('/', MOST_IN_PREFIX);
        var name = path.substring(cut + 1);
        if (name.length() > MOST_IN_NAME) {
            throw new IllegalArgumentException("a path is too long: " + path);
        }
        var header = new byte[BLOCK];
        // Name, rights, user, group, size, time, room for the checksum, a plain file, no link, the format.
        put(header, 0, name);
        put(header, MOST_IN_NAME, "0000644\0" + "0000000\0" + "0000000\0" + "%011o\0".formatted(size)
                + "00000000000\0" + " ".repeat(8) + "0" + "\0".repeat(100) + "ustar\0" + "00");
        put(header, PREFIX, path.substring(0, Math.max(cut, 0)));
        var sum = 0;
        for (var one : header) {
            sum += one;
        }
        put(header, CHECKSUM, "%06o\0".formatted(sum));
        return header;
    }

    private static void put(byte[] header, int at, String text) {
        var bytes = text.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(bytes, 0, header, at, bytes.length);
    }
}
