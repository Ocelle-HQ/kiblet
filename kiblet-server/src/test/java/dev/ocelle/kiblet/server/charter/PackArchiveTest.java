// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackArchiveTest {

    private static final int BLOCK = 512;
    private static final Map<String, byte[]> FILES = Map.of("pack.yaml", bytes("{}"), "empty.yaml", bytes(""),
            "directives/one.yaml", bytes("x".repeat(BLOCK)), "directives/two.yaml", bytes("y".repeat(BLOCK + 1)));

    private static byte[] bytes(String text) {
        return text.getBytes(UTF_8);
    }

    /** What stands in an archive, by path, in its order. Also for the other tests of this package. */
    static Map<String, String> unpack(byte[] archive) {
        var tar = unzip(archive);
        var files = new LinkedHashMap<String, String>();
        for (var at = 0; tar[at] != 0;) {
            var size = Integer.parseInt(field(tar, at + 124, 12), 8);
            var prefix = field(tar, at + 345, 155);
            var path = (prefix.isEmpty() ? "" : prefix + "/") + field(tar, at, 100);
            var before = files.put(path, new String(tar, at + BLOCK, size, UTF_8));
            assertEquals(null, before, () -> path + " is there twice");
            at += BLOCK + (size + BLOCK - 1) / BLOCK * BLOCK;
        }
        return files;
    }

    private static byte[] unzip(byte[] archive) {
        try (var in = new GZIPInputStream(new ByteArrayInputStream(archive))) {
            return in.readAllBytes();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static String field(byte[] tar, int from, int length) {
        return new String(tar, from, length, US_ASCII).split("\0", 2)[0];
    }

    @Test
    void theTarOfTheSystemUnpacksIt(@TempDir Path folder) throws Exception {
        var longPath = "p".repeat(150) + "/" + "f".repeat(99);
        var files = new TreeMap<>(FILES);
        files.put(longPath, bytes("long"));
        Files.write(folder.resolve("pack.tar.gz"), PackArchive.of("shop", files));

        var tar = new ProcessBuilder("tar", "-xzf", "pack.tar.gz").directory(folder.toFile()).redirectErrorStream(true)
                .start();

        assertEquals("", new String(tar.getInputStream().readAllBytes(), UTF_8));
        assertEquals(0, tar.waitFor());
        assertEquals(255, ("shop/" + longPath).length());
        for (var file : files.entrySet()) {
            assertArrayEquals(file.getValue(), Files.readAllBytes(folder.resolve("shop").resolve(file.getKey())));
        }
        try (var all = Files.walk(folder.resolve("shop"))) {
            assertEquals(files.size(), all.filter(Files::isRegularFile).count());
        }
    }

    @Test
    void thePathsStandInTheirOrderBelowTheFolder() {
        assertEquals(List.of("shop/directives/one.yaml", "shop/directives/two.yaml", "shop/empty.yaml",
                "shop/pack.yaml"), List.copyOf(unpack(PackArchive.of("shop", FILES)).keySet()));
    }

    @Test
    void theOrderInWhichTheFilesAreGivenChangesNoByte() {
        var paths = FILES.keySet().stream().sorted().toList();
        var one = new LinkedHashMap<String, byte[]>();
        paths.forEach(path -> one.put(path, FILES.get(path)));
        var other = new LinkedHashMap<String, byte[]>();
        paths.reversed().forEach(path -> other.put(path, FILES.get(path)));

        assertArrayEquals(PackArchive.of("shop", one), PackArchive.of("shop", other));
    }

    @Test
    void timesOwnersAndRightsAreFixed() {
        var archive = PackArchive.of("shop", FILES);
        assertArrayEquals(new byte[4], Arrays.copyOfRange(archive, 4, 8), "the time of gzip");
        assertEquals(0, archive[3], "gzip has no name and no comment");

        var tar = unzip(archive);
        var entries = 0;
        for (var at = 0; tar[at] != 0; entries++) {
            assertEquals("0000644", field(tar, at + 100, 8), "rights");
            assertEquals("0000000", field(tar, at + 108, 8), "user");
            assertEquals("0000000", field(tar, at + 116, 8), "group");
            assertEquals("00000000000", field(tar, at + 136, 12), "time");
            assertEquals('0', tar[at + 156], "a plain file");
            assertEquals("", field(tar, at + 157, 100), "link");
            assertEquals("ustar", field(tar, at + 257, 6));
            assertEquals("", field(tar, at + 265, 32), "name of the user");
            assertEquals("", field(tar, at + 297, 32), "name of the group");
            at += BLOCK + (Integer.parseInt(field(tar, at + 124, 12), 8) + BLOCK - 1) / BLOCK * BLOCK;
        }
        assertEquals(FILES.size(), entries);
    }

    @Test
    void aPathThatDoesNotFitIsRefused() {
        var files = Map.of("f".repeat(101), bytes(""));
        assertThrows(IllegalArgumentException.class, () -> PackArchive.of("shop", files));
    }
}
